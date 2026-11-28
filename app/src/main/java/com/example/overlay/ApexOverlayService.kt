package com.example.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.MainActivity
import com.example.R
import com.example.domain.ApexFileCoordinator
import com.example.domain.OverlayDisplayMode
import com.example.ui.theme.MyApplicationTheme
import kotlin.math.roundToInt

class ApexOverlayService :
    Service(),
    LifecycleOwner,
    ViewModelStoreOwner,
    SavedStateRegistryOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val store = ViewModelStore()
    private val savedStateRegistryController = SavedStateRegistryController.create(this)

    override val lifecycle: Lifecycle
        get() = lifecycleRegistry

    override val viewModelStore: ViewModelStore
        get() = store

    override val savedStateRegistry: SavedStateRegistry
        get() = savedStateRegistryController.savedStateRegistry

    private lateinit var windowManager: WindowManager
    private var overlayComposeView: ComposeView? = null
    private lateinit var windowLayoutParams: WindowManager.LayoutParams
    private lateinit var coordinator: ApexFileCoordinator

    override fun onCreate() {
        super.onCreate()
        savedStateRegistryController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)

        coordinator = ApexFileCoordinator.getInstance(applicationContext)
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager

        startOverlayForegroundNotification()

        if (coordinator.canDrawOverlays()) {
            attachFloatingOverlayView()
            coordinator.markOverlayServiceRunning(true)
        } else {
            coordinator.markOverlayServiceRunning(false)
            stopSelf()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP_OVERLAY -> {
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_STOP_AND_EXIT_APP -> {
                coordinator.requestStopOverlayAndExitApp()
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_SHOW_EXPANDED_OVERLAY -> {
                coordinator.setOverlayDisplayMode(OverlayDisplayMode.EXPANDED)
            }
        }

        if (!coordinator.canDrawOverlays()) {
            coordinator.markOverlayServiceRunning(false)
            stopSelf()
            return START_NOT_STICKY
        }
        if (overlayComposeView == null) {
            attachFloatingOverlayView()
        } else {
            applyWindowVisibilityForMode(coordinator.overlayDisplayMode.value)
        }
        coordinator.markOverlayServiceRunning(true)
        return START_STICKY
    }

    private fun startOverlayForegroundNotification() {
        val channelId = "apex_overlay_channel"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                getString(R.string.overlay_notification_channel),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Persistent floating terminal overlay for APEX ID UNBAN VIP"
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm?.createNotificationChannel(channel)
        }

        val showOverlayIntent = Intent(this, ApexOverlayService::class.java).apply {
            action = ACTION_SHOW_EXPANDED_OVERLAY
        }
        val pendingShowOverlay = PendingIntent.getService(
            this,
            102,
            showOverlayIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingOpen = PendingIntent.getActivity(
            this,
            100,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopAppIntent = Intent(this, ApexOverlayService::class.java).apply {
            action = ACTION_STOP_AND_EXIT_APP
        }
        val pendingStopApp = PendingIntent.getService(
            this,
            101,
            stopAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification: Notification = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(android.R.drawable.ic_menu_manage)
            .setContentTitle(getString(R.string.overlay_notification_title))
            .setContentText("Tap 'Show Overlay' anytime if hidden, or 'Stop App' to exit.")
            .setContentIntent(pendingOpen)
            .setOngoing(true)
            .addAction(android.R.drawable.ic_menu_view, "Show Overlay", pendingShowOverlay)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Stop App", pendingStopApp)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun applyWindowVisibilityForMode(mode: OverlayDisplayMode) {
        val view = overlayComposeView ?: return
        try {
            if (mode == OverlayDisplayMode.HIDDEN) {
                view.visibility = View.GONE
                windowLayoutParams.width = 0
                windowLayoutParams.height = 0
                windowLayoutParams.flags =
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
            } else {
                view.visibility = View.VISIBLE
                windowLayoutParams.width = WindowManager.LayoutParams.WRAP_CONTENT
                windowLayoutParams.height = WindowManager.LayoutParams.WRAP_CONTENT
                windowLayoutParams.flags =
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
            }
            windowManager.updateViewLayout(view, windowLayoutParams)
        } catch (_: Throwable) {
        }
    }

    private fun attachFloatingOverlayView() {
        val windowType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        windowLayoutParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            windowType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 24
            y = 180
        }

        val composeView = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@ApexOverlayService)
            setViewTreeViewModelStoreOwner(this@ApexOverlayService)
            setViewTreeSavedStateRegistryOwner(this@ApexOverlayService)

            setContent {
                val displayMode by coordinator.overlayDisplayMode.collectAsState()
                val isAutoLockExpired by coordinator.isAutoLockExpired.collectAsState()
                val appControlState by coordinator.appControlState.collectAsState()
                val globalConfig by coordinator.globalAppConfig.collectAsState()

                LaunchedEffect(isAutoLockExpired, appControlState.isWipedAndLocked, globalConfig.isAppLocked) {
                    if (isAutoLockExpired || appControlState.isWipedAndLocked || globalConfig.isAppLocked) {
                        stopSelf()
                    }
                }

                LaunchedEffect(displayMode) {
                    applyWindowVisibilityForMode(displayMode)
                }

                MyApplicationTheme {
                    when (displayMode) {
                        OverlayDisplayMode.EXPANDED -> {
                            FloatingOverlayCompactCard(
                                coordinator = coordinator,
                                onDragBy = { dx, dy ->
                                    windowLayoutParams.x += dx.roundToInt()
                                    windowLayoutParams.y += dy.roundToInt()
                                    try {
                                        windowManager.updateViewLayout(this, windowLayoutParams)
                                    } catch (_: Throwable) {
                                    }
                                },
                                onOpenDashboard = {
                                    val launch = Intent(this@ApexOverlayService, MainActivity::class.java).apply {
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                                    }
                                    startActivity(launch)
                                },
                                onMinimizeToLogo = {
                                    coordinator.setOverlayDisplayMode(OverlayDisplayMode.MINIMIZED)
                                },
                                onHideOverlay = {
                                    coordinator.setOverlayDisplayMode(OverlayDisplayMode.HIDDEN)
                                },
                                onStopAndExitApp = {
                                    coordinator.setOverlaySwitch(turnOn = false, triggeredFromOverlay = true)
                                    stopSelf()
                                }
                            )
                        }

                        OverlayDisplayMode.MINIMIZED -> {
                            MinimizedAppLogoBubble(
                                coordinator = coordinator,
                                onDragBy = { dx, dy ->
                                    windowLayoutParams.x += dx.roundToInt()
                                    windowLayoutParams.y += dy.roundToInt()
                                    try {
                                        windowManager.updateViewLayout(this, windowLayoutParams)
                                    } catch (_: Throwable) {
                                    }
                                },
                                onExpandOverlay = {
                                    coordinator.setOverlayDisplayMode(OverlayDisplayMode.EXPANDED)
                                }
                            )
                        }

                        OverlayDisplayMode.HIDDEN -> {
                            Box(modifier = Modifier.size(0.dp))
                        }
                    }
                }
            }
        }

        try {
            windowManager.addView(composeView, windowLayoutParams)
            overlayComposeView = composeView
        } catch (_: Throwable) {
            coordinator.markOverlayServiceRunning(false)
            stopSelf()
        }
    }

    override fun onDestroy() {
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        store.clear()
        overlayComposeView?.let { view ->
            try {
                windowManager.removeView(view)
            } catch (_: Throwable) {
            }
        }
        overlayComposeView = null
        coordinator.markOverlayServiceRunning(false)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_STOP_OVERLAY = "com.example.overlay.ACTION_STOP_OVERLAY"
        const val ACTION_STOP_AND_EXIT_APP = "com.example.overlay.ACTION_STOP_AND_EXIT_APP"
        const val ACTION_SHOW_EXPANDED_OVERLAY = "com.example.overlay.ACTION_SHOW_EXPANDED_OVERLAY"
        private const val NOTIFICATION_ID = 7701

        fun startOverlay(context: Context) {
            val intent = Intent(context, ApexOverlayService::class.java).apply {
                action = ACTION_SHOW_EXPANDED_OVERLAY
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stopOverlay(context: Context) {
            val intent = Intent(context, ApexOverlayService::class.java).apply {
                action = ACTION_STOP_OVERLAY
            }
            context.startService(intent)
        }
    }
}
