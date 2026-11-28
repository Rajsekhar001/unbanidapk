package com.example.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class ApexVoiceCue(
    val rawResId: Int,
    val endsBgSongPermanently: Boolean = false
) {
    WRONG_KEY(R.raw.voice_wrong_key),
    WELCOME(R.raw.voice_welcome),
    FLOAT_PERMISSION(R.raw.voice_float),
    UID_SUBMIT_BOX(R.raw.voice_uid_submit),
    END_SMS(R.raw.voice_end_sms, endsBgSongPermanently = true)
}

object ApexAudioCueManager {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var bgPlayer: MediaPlayer? = null
    private var voicePlayer: MediaPlayer? = null
    private var fadeJob: Job? = null

    private var currentBgVolume: Float = 1.0f
    private var isBgRequested: Boolean = false
    private var isVoicePlaying: Boolean = false
    private var activeVoiceCue: ApexVoiceCue? = null
    private var lastBgTriggerCount: Long = 0L

    private const val DUCKED_BG_VOLUME = 0.05f // 5% volume during voice prompts
    private const val FULL_BG_VOLUME = 1.0f

    private fun isRobolectric(): Boolean {
        return Build.FINGERPRINT.contains("robolectric", ignoreCase = true) ||
            Build.HARDWARE.contains("robolectric", ignoreCase = true)
    }

    fun startOrUpdateBackgroundSong(
        context: Context,
        shouldPlay: Boolean,
        triggerCount: Long
    ) {
        if (isRobolectric()) return
        isBgRequested = shouldPlay && triggerCount > 0L

        if (!isBgRequested) {
            lastBgTriggerCount = 0L
            stopBackgroundSongSmoothly()
            return
        }

        // If the final END_SMS voice is currently playing, keep background song ended
        if (activeVoiceCue?.endsBgSongPermanently == true && isVoicePlaying) {
            isBgRequested = false
            stopBackgroundSongSmoothly()
            return
        }

        val existing = bgPlayer
        if (existing != null && triggerCount == lastBgTriggerCount) {
            try {
                if (!existing.isPlaying) {
                    existing.start()
                }
            } catch (_: Throwable) {
            }
            return
        }

        lastBgTriggerCount = triggerCount
        ensureBackgroundPlayerStarted(context.applicationContext)
    }

    private fun ensureBackgroundPlayerStarted(appContext: Context) {
        if (isRobolectric()) return
        val current = bgPlayer
        if (current != null) {
            try {
                if (!current.isPlaying) {
                    current.start()
                }
                return
            } catch (_: Throwable) {
                releaseBgPlayerOnly()
            }
        }

        try {
            val targetVol = if (isVoicePlaying) DUCKED_BG_VOLUME else FULL_BG_VOLUME
            currentBgVolume = targetVol
            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                appContext.resources.openRawResourceFd(R.raw.apex_login_song).use { afd ->
                    setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                }
                prepare()
                isLooping = true
                setVolume(targetVol, targetVol)
                start()
            }
            bgPlayer = player
        } catch (_: Throwable) {
            releaseBgPlayerOnly()
        }
    }

    fun playVoiceCue(
        context: Context,
        cue: ApexVoiceCue,
        ensureBgSongAtLowVolume: Boolean = false
    ) {
        if (isRobolectric()) return
        val appContext = context.applicationContext

        // If END_SMS is already playing, allow it to play in full without interruption
        if (activeVoiceCue == ApexVoiceCue.END_SMS && isVoicePlaying) {
            val existingVoice = voicePlayer
            val stillRunning = try {
                existingVoice?.isPlaying == true
            } catch (_: Throwable) {
                false
            }
            if (stillRunning) {
                if (cue.endsBgSongPermanently) {
                    isBgRequested = false
                    stopBackgroundSongSmoothly()
                }
                return
            }
        }

        if (cue.endsBgSongPermanently) {
            // Final voice cue: permanently fade out and stop the background song
            isBgRequested = false
            lastBgTriggerCount = 0L
            stopBackgroundSongSmoothly()
        } else {
            if (ensureBgSongAtLowVolume || isBgRequested) {
                if (ensureBgSongAtLowVolume) {
                    isBgRequested = true
                }
                ensureBackgroundPlayerStarted(appContext)
            }
            smoothFadeBgVolume(targetVolume = DUCKED_BG_VOLUME, durationMs = 240L)
        }

        isVoicePlaying = true
        activeVoiceCue = cue

        releaseVoicePlayerOnly()
        try {
            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                appContext.resources.openRawResourceFd(cue.rawResId).use { afd ->
                    setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                }
                setOnCompletionListener { mp ->
                    try {
                        mp.release()
                    } catch (_: Throwable) {
                    }
                    if (voicePlayer === mp) {
                        voicePlayer = null
                    }
                    onVoiceCueFinished(appContext, cue)
                }
                setOnErrorListener { mp, _, _ ->
                    try {
                        mp.release()
                    } catch (_: Throwable) {
                    }
                    if (voicePlayer === mp) {
                        voicePlayer = null
                    }
                    onVoiceCueFinished(appContext, cue)
                    true
                }
                prepare()
                isLooping = false
                setVolume(1.0f, 1.0f)
                start()
            }
            voicePlayer = player
        } catch (_: Throwable) {
            releaseVoicePlayerOnly()
            onVoiceCueFinished(appContext, cue)
        }
    }

    private fun onVoiceCueFinished(appContext: Context, finishedCue: ApexVoiceCue) {
        isVoicePlaying = false
        if (activeVoiceCue == finishedCue) {
            activeVoiceCue = null
        }
        if (finishedCue.endsBgSongPermanently) {
            isBgRequested = false
            stopBackgroundSong()
            return
        }
        if (isBgRequested) {
            ensureBackgroundPlayerStarted(appContext)
            smoothFadeBgVolume(targetVolume = FULL_BG_VOLUME, durationMs = 450L)
        }
    }

    private fun stopBackgroundSongSmoothly() {
        fadeJob?.cancel()
        val player = bgPlayer ?: run {
            currentBgVolume = 0f
            return
        }
        val startVol = currentBgVolume
        if (startVol <= 0.01f) {
            stopBackgroundSong()
            return
        }
        fadeJob = scope.launch {
            val steps = 10
            val stepDelay = 30L
            for (i in 1..steps) {
                val fraction = i.toFloat() / steps.toFloat()
                val nextVol = (startVol * (1f - fraction)).coerceIn(0f, 1f)
                currentBgVolume = nextVol
                try {
                    bgPlayer?.setVolume(nextVol, nextVol)
                } catch (_: Throwable) {
                    break
                }
                delay(stepDelay)
            }
            currentBgVolume = 0f
            releaseBgPlayerOnly()
        }
    }

    private fun smoothFadeBgVolume(targetVolume: Float, durationMs: Long) {
        fadeJob?.cancel()
        val player = bgPlayer ?: run {
            currentBgVolume = targetVolume
            return
        }
        val startVol = currentBgVolume
        if (kotlin.math.abs(startVol - targetVolume) < 0.01f) {
            currentBgVolume = targetVolume
            try {
                player.setVolume(targetVolume, targetVolume)
            } catch (_: Throwable) {
            }
            return
        }
        fadeJob = scope.launch {
            val steps = 12
            val stepDelay = (durationMs / steps).coerceAtLeast(15L)
            for (i in 1..steps) {
                val fraction = i.toFloat() / steps.toFloat()
                val nextVol = (startVol + (targetVolume - startVol) * fraction).coerceIn(0f, 1f)
                currentBgVolume = nextVol
                try {
                    bgPlayer?.setVolume(nextVol, nextVol)
                } catch (_: Throwable) {
                    break
                }
                delay(stepDelay)
            }
            currentBgVolume = targetVolume
            try {
                bgPlayer?.setVolume(targetVolume, targetVolume)
            } catch (_: Throwable) {
            }
        }
    }

    fun onAppResume() {
        if (isRobolectric()) return
        if (isBgRequested && activeVoiceCue?.endsBgSongPermanently != true) {
            try {
                bgPlayer?.let { player ->
                    if (!player.isPlaying) {
                        player.start()
                    }
                }
            } catch (_: Throwable) {
            }
        }
    }

    fun stopBackgroundSong() {
        fadeJob?.cancel()
        fadeJob = null
        currentBgVolume = 0f
        releaseBgPlayerOnly()
    }

    private fun releaseVoicePlayerOnly() {
        val current = voicePlayer
        voicePlayer = null
        if (current != null) {
            try {
                if (current.isPlaying) {
                    current.stop()
                }
            } catch (_: Throwable) {
            }
            try {
                current.release()
            } catch (_: Throwable) {
            }
        }
    }

    private fun releaseBgPlayerOnly() {
        val current = bgPlayer
        bgPlayer = null
        if (current != null) {
            try {
                if (current.isPlaying) {
                    current.stop()
                }
            } catch (_: Throwable) {
            }
            try {
                current.release()
            } catch (_: Throwable) {
            }
        }
    }
}

@Composable
fun ApexLoginSongPlayer(
    shouldPlay: Boolean,
    triggerCount: Long
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isRobolectric = remember {
        Build.FINGERPRINT.contains("robolectric", ignoreCase = true) ||
            Build.HARDWARE.contains("robolectric", ignoreCase = true)
    }

    if (isRobolectric) return

    LaunchedEffect(shouldPlay, triggerCount) {
        ApexAudioCueManager.startOrUpdateBackgroundSong(
            context = context,
            shouldPlay = shouldPlay,
            triggerCount = triggerCount
        )
    }

    DisposableEffect(lifecycleOwner, shouldPlay) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && shouldPlay) {
                ApexAudioCueManager.onAppResume()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }
}
