package com.example.ui

import android.net.Uri
import android.os.Build
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.compose.ContentFrame
import androidx.media3.ui.compose.SURFACE_TYPE_TEXTURE_VIEW
import com.example.R
import com.example.cloud.AdminConfig

@OptIn(UnstableApi::class)
@Composable
fun ApexBackgroundVideoLayer(
    videoUrl: String,
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isRobolectric = remember {
        Build.FINGERPRINT.contains("robolectric", ignoreCase = true) ||
            Build.HARDWARE.contains("robolectric", ignoreCase = true)
    }

    if (!enabled || isRobolectric) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFFF3F6F4),
                            Color(0xFFE6ECE8),
                            Color(0xFFF3F6F4)
                        )
                    )
                )
        )
        return
    }

    val bundledVideoUri = remember(context.packageName) {
        "android.resource://${context.packageName}/${R.raw.bg_terminal_video}"
    }
    val remoteVideoUri = remember(videoUrl) {
        val clean = videoUrl.trim()
        if (clean.isNotEmpty()) {
            AdminConfig.normalizeGitHubServerUrl(clean)
        } else {
            ""
        }
    }

    var fallbackToBundled by remember(remoteVideoUri) { mutableStateOf(false) }
    val activeUriString = if (!fallbackToBundled && remoteVideoUri.isNotBlank()) {
        remoteVideoUri
    } else {
        bundledVideoUri
    }

    val exoPlayer = remember(context) {
        ExoPlayer.Builder(context).build().apply {
            trackSelectionParameters = trackSelectionParameters
                .buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, true)
                .build()
            repeatMode = Player.REPEAT_MODE_ALL
            volume = 0f
            playWhenReady = true
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                if (!fallbackToBundled && remoteVideoUri.isNotBlank()) {
                    fallbackToBundled = true
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    LaunchedEffect(activeUriString) {
        try {
            val mediaItem = MediaItem.fromUri(Uri.parse(activeUriString))
            exoPlayer.setMediaItem(mediaItem)
            exoPlayer.prepare()
            exoPlayer.playWhenReady = true
        } catch (_: Throwable) {
            if (!fallbackToBundled) {
                fallbackToBundled = true
            }
        }
    }

    DisposableEffect(lifecycleOwner, exoPlayer) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    exoPlayer.playWhenReady = true
                    exoPlayer.play()
                }
                Lifecycle.Event.ON_PAUSE -> {
                    exoPlayer.pause()
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        ContentFrame(
            player = exoPlayer,
            modifier = Modifier.fillMaxSize(),
            surfaceType = SURFACE_TYPE_TEXTURE_VIEW,
            contentScale = ContentScale.Crop,
            keepContentOnReset = true,
            shutter = {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFFEFF3F1))
                )
            }
        )

        // Light translucent veil so the looping video stays visible behind transparent boxes while keeping black text legible
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.44f),
                            Color.White.copy(alpha = 0.36f),
                            Color.White.copy(alpha = 0.48f)
                        )
                    )
                )
        )
    }
}
