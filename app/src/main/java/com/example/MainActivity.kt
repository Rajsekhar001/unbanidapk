package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.cloud.AdminConfig
import com.example.data.ShizukuConnectionState
import com.example.ui.ApexAppFooter
import com.example.ui.ApexAudioCueManager
import com.example.ui.ApexBackgroundVideoLayer
import com.example.ui.ApexConfirmationDialog
import com.example.ui.ApexLicenseActivationScreen
import com.example.ui.ApexLicenseExpiredScreen
import com.example.ui.ApexLoginSongPlayer
import com.example.ui.ApexViewModel
import com.example.ui.ApexVoiceCue
import com.example.ui.DeviceRemoteLockedOrMaintenanceScreen
import com.example.ui.ShizukuSetupReadmeSheet
import com.example.ui.VipDashboardTab
import com.example.ui.WipedTelegramLockScreen
import com.example.ui.theme.MyApplicationTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                ApexIdUnbanScreen()
            }
        }
    }
}

@Composable
fun ApexIdUnbanScreen(
    viewModel: ApexViewModel = viewModel()
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val fullLogoutAction: () -> Unit = {
        viewModel.logoutUserLicenseSession()
    }

    val openSecretAdminActivity: () -> Unit = {
        try {
            context.startActivity(Intent(context, AdminPanelActivity::class.java))
        } catch (_: Throwable) {
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> {
                    viewModel.onAppForeground()
                }
                Lifecycle.Event.ON_RESUME -> {
                    viewModel.refreshSystemStates()
                    viewModel.onAppForeground()
                }
                Lifecycle.Event.ON_STOP -> {
                    viewModel.onAppBackground()
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val shizukuState by viewModel.shizukuState.collectAsStateWithLifecycle()
    val isRootModeActive by viewModel.isRootModeActive.collectAsStateWithLifecycle()
    val shizukuPermissionDeniedEvent by viewModel.shizukuPermissionDeniedEvent.collectAsStateWithLifecycle()
    val isOverlayPermissionGranted by viewModel.isOverlayPermissionGranted.collectAsStateWithLifecycle()
    val isOverlayServiceRunning by viewModel.isOverlayServiceRunning.collectAsStateWithLifecycle()
    val overlayDisplayMode by viewModel.overlayDisplayMode.collectAsStateWithLifecycle()
    val shouldExitApp by viewModel.shouldExitApp.collectAsStateWithLifecycle()
    val isOverlaySwitchOn by viewModel.isOverlaySwitchOn.collectAsStateWithLifecycle()
    val activeLicenseRecord by viewModel.activeLicenseRecord.collectAsStateWithLifecycle()
    val isAutoLockExpired by viewModel.isAutoLockExpired.collectAsStateWithLifecycle()
    val autoLockRemainingSeconds by viewModel.autoLockRemainingSeconds.collectAsStateWithLifecycle()
    val isAutoLockWarning by viewModel.isAutoLockWarning.collectAsStateWithLifecycle()
    val licenseActivationMessage by viewModel.licenseActivationMessage.collectAsStateWithLifecycle()
    val licenseActivationIsError by viewModel.licenseActivationIsError.collectAsStateWithLifecycle()
    val userAuthLockoutRemainingSec by viewModel.userAuthLockoutRemainingSec.collectAsStateWithLifecycle()
    val globalAppConfig by viewModel.globalAppConfig.collectAsStateWithLifecycle()
    val localManagedDevice by viewModel.localManagedDevice.collectAsStateWithLifecycle()
    val cleanupStatus by viewModel.cleanupStatus.collectAsStateWithLifecycle()
    val cleanupLastError by viewModel.cleanupLastError.collectAsStateWithLifecycle()
    val isIntegrityVerified by viewModel.isIntegrityVerified.collectAsStateWithLifecycle()
    val voiceCueEvent by viewModel.voiceCueEvent.collectAsStateWithLifecycle()

    LaunchedEffect(voiceCueEvent) {
        voiceCueEvent?.let { (_, cue) ->
            ApexAudioCueManager.playVoiceCue(
                context = context,
                cue = cue,
                ensureBgSongAtLowVolume = (cue == ApexVoiceCue.WRONG_KEY || cue == ApexVoiceCue.WELCOME)
            )
        }
    }

    LaunchedEffect(shouldExitApp) {
        if (shouldExitApp) {
            viewModel.clearExitAppSignal()
            (context as? ComponentActivity)?.let { act ->
                try {
                    act.finishAndRemoveTask()
                } catch (_: Throwable) {
                    act.finishAffinity()
                }
            }
        }
    }

    val isOperationInProgress by viewModel.isOperationInProgress.collectAsStateWithLifecycle()
    val pendingConfirmation by viewModel.pendingConfirmation.collectAsStateWithLifecycle()
    val isSetupGuideVisible by viewModel.isSetupGuideVisible.collectAsStateWithLifecycle()

    val appControlState by viewModel.appControlState.collectAsStateWithLifecycle()
    val isCloudSyncActive by viewModel.isCloudSyncActive.collectAsStateWithLifecycle()
    val lastWipedFilesCount by viewModel.lastWipedFilesCount.collectAsStateWithLifecycle()

    val enteredGameUid by viewModel.enteredGameUid.collectAsStateWithLifecycle()
    val uidValidationError by viewModel.uidValidationError.collectAsStateWithLifecycle()
    val uidSubmissionMessage by viewModel.uidSubmissionMessage.collectAsStateWithLifecycle()
    val uidRequestsForDevice by viewModel.uidRequestsForDevice.collectAsStateWithLifecycle()
    val countdownSecondsRemaining by viewModel.countdownSecondsRemaining.collectAsStateWithLifecycle()
    val githubSyncStatus by viewModel.githubSyncStatus.collectAsStateWithLifecycle()
    val shouldPlayLoginSong by viewModel.shouldPlayLoginSong.collectAsStateWithLifecycle()
    val loginSongTriggerCount by viewModel.loginSongTriggerCount.collectAsStateWithLifecycle()
    val postLoginPermissionTrigger by viewModel.postLoginPermissionTrigger.collectAsStateWithLifecycle()
    val shouldShowRootUserPrompt by viewModel.shouldShowRootUserPrompt.collectAsStateWithLifecycle()

    var pendingPostLoginShizukuCheck by rememberSaveable { mutableStateOf(false) }
    var awaitingShizukuGrantDialog by rememberSaveable { mutableStateOf(false) }
    var lastHandledPermissionTrigger by rememberSaveable { mutableLongStateOf(0L) }

    val runPostLoginShizukuOrRootCheck: () -> Unit = {
        viewModel.refreshSystemStates()
        val curShizuku = viewModel.shizukuState.value
        val rootActive = viewModel.isRootModeActive.value
        if (!curShizuku.isAuthorized && !rootActive) {
            if (curShizuku is ShizukuConnectionState.PermissionRequired) {
                awaitingShizukuGrantDialog = true
                viewModel.connectShizuku()
            } else {
                viewModel.showRootUserPrompt()
            }
        }
    }

    val overlaySettingsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.refreshSystemStates()
        if (pendingPostLoginShizukuCheck) {
            pendingPostLoginShizukuCheck = false
            runPostLoginShizukuOrRootCheck()
        }
    }

    val requestOverlayPermissionAction = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:${context.packageName}")
            )
            try {
                overlaySettingsLauncher.launch(intent)
            } catch (_: Throwable) {
                overlaySettingsLauncher.launch(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION))
            }
        }
    }

    val userClickOverlayPermissionAction: () -> Unit = {
        viewModel.onFloatPermissionClicked()
        requestOverlayPermissionAction()
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        viewModel.onStartButtonClicked(onNeedsOverlayPermission = requestOverlayPermissionAction)
    }

    val startServiceAndOverlayAction: () -> Unit = {
        viewModel.onStartUnbanClicked()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                viewModel.onStartButtonClicked(onNeedsOverlayPermission = requestOverlayPermissionAction)
            }
        } else {
            viewModel.onStartButtonClicked(onNeedsOverlayPermission = requestOverlayPermissionAction)
        }
    }

    pendingConfirmation?.let { prompt ->
        ApexConfirmationDialog(
            prompt = prompt,
            onConfirm = { viewModel.confirmPendingDialog() },
            onDismiss = { viewModel.cancelPendingDialog() }
        )
    }

    if (shouldShowRootUserPrompt) {
        AlertDialog(
            onDismissRequest = { viewModel.dismissRootUserPrompt() },
            containerColor = Color(0xFFF6FFF8),
            titleContentColor = Color.Black,
            textContentColor = Color.Black,
            title = {
                Text(
                    text = "Root User Check",
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.Black
                )
            },
            text = {
                Text(
                    text = "Shizuku permission nahi mili. Kya aap Root user hain?\n\n• YES: Normal Root (su) mode se file paste aur delete hoga.\n• NO: Shizuku permission request karega.",
                    color = Color.Black
                )
            },
            confirmButton = {
                OutlinedButton(
                    onClick = { viewModel.setRootUserModeChoice(true) },
                    border = BorderStroke(1.4.dp, Color.Black),
                    modifier = Modifier.testTag("root_prompt_yes_button")
                ) {
                    Text("YES (Root User)", color = Color.Black, fontWeight = FontWeight.ExtraBold)
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { viewModel.setRootUserModeChoice(false) },
                    border = BorderStroke(1.2.dp, Color.Black),
                    modifier = Modifier.testTag("root_prompt_no_button")
                ) {
                    Text("NO (Use Shizuku)", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            },
            modifier = Modifier.testTag("root_user_prompt_dialog")
        )
    }

    if (isSetupGuideVisible) {
        ShizukuSetupReadmeSheet(
            onOpenShizukuApp = {
                val opened = viewModel.openShizukuApp()
                if (!opened) {
                    try {
                        context.startActivity(
                            Intent(
                                Intent.ACTION_VIEW,
                                Uri.parse("https://shizuku.rikka.app/download/")
                            )
                        )
                    } catch (_: Throwable) {
                    }
                }
            },
            onRequestShizukuAuth = { viewModel.connectShizuku() },
            onDismiss = { viewModel.setSetupGuideVisible(false) }
        )
    }

    val isLicenseMissing = activeLicenseRecord == null
    val isLicenseExpired = activeLicenseRecord != null && viewModel.coordinator.isLicenseExpiredOrRevoked()
    val isUpdateRequired = viewModel.coordinator.isUpdateRequired(globalAppConfig)
    val isDeviceLockedOrMaintenance =
        !isIntegrityVerified ||
            localManagedDevice?.isLocked == true ||
            globalAppConfig.maintenanceMode ||
            isUpdateRequired

    val isGlobalLocked = isAutoLockExpired || appControlState.isWipedAndLocked || globalAppConfig.isAppLocked

    val canPlayLoginSong = shouldPlayLoginSong &&
        !isGlobalLocked &&
        !isDeviceLockedOrMaintenance &&
        !isLicenseMissing &&
        !isLicenseExpired

    ApexLoginSongPlayer(
        shouldPlay = canPlayLoginSong,
        triggerCount = loginSongTriggerCount
    )

    // Post-Login Automatic Permission Chain:
    // 1. Automatically ask for Floating Overlay permission
    // 2. Then check/request Shizuku permission
    // 3. If Shizuku permission is not granted, prompt Root User YES/NO
    LaunchedEffect(
        postLoginPermissionTrigger,
        isGlobalLocked,
        isDeviceLockedOrMaintenance,
        isLicenseMissing,
        isLicenseExpired
    ) {
        if (postLoginPermissionTrigger > lastHandledPermissionTrigger &&
            !isGlobalLocked &&
            !isDeviceLockedOrMaintenance &&
            !isLicenseMissing &&
            !isLicenseExpired
        ) {
            lastHandledPermissionTrigger = postLoginPermissionTrigger
            viewModel.refreshSystemStates()
            if (!viewModel.coordinator.canDrawOverlays()) {
                pendingPostLoginShizukuCheck = true
                requestOverlayPermissionAction()
            } else {
                runPostLoginShizukuOrRootCheck()
            }
        }
    }

    LaunchedEffect(shizukuPermissionDeniedEvent) {
        if (shizukuPermissionDeniedEvent > 0L && awaitingShizukuGrantDialog) {
            awaitingShizukuGrantDialog = false
            viewModel.showRootUserPrompt()
        }
    }

    LaunchedEffect(shizukuState.isAuthorized) {
        if (shizukuState.isAuthorized) {
            awaitingShizukuGrantDialog = false
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        ApexBackgroundVideoLayer(
            videoUrl = globalAppConfig.backgroundVideoUrl,
            enabled = globalAppConfig.backgroundVideoEnabled,
            modifier = Modifier.fillMaxSize()
        )

        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing
        ) { innerPadding ->
            when {
                isGlobalLocked -> {
                    val resolvedUrl = globalAppConfig.updateLink.trim().takeIf {
                        !AdminConfig.isLegacyOrEmptyTelegramUrl(it)
                    } ?: appControlState.telegramUrl.trim().takeIf {
                        !AdminConfig.isLegacyOrEmptyTelegramUrl(it)
                    } ?: AdminConfig.DEFAULT_TELEGRAM_URL

                    val isPureAutoLock = isAutoLockExpired && !appControlState.isWipedAndLocked && !globalAppConfig.isAppLocked
                    val effectiveControlState = appControlState.copy(
                        isWipedAndLocked = true,
                        lockTitle = if (isPureAutoLock) {
                            AdminConfig.AUTO_LOCK_EXPIRED_TITLE
                        } else {
                            appControlState.lockTitle.ifBlank { AdminConfig.DEFAULT_LOCK_TITLE }
                        },
                        lockMessage = if (isPureAutoLock) {
                            AdminConfig.AUTO_LOCK_EXPIRED_MESSAGE
                        } else {
                            appControlState.lockMessage.ifBlank { AdminConfig.DEFAULT_LOCK_MESSAGE }
                        },
                        telegramUrl = resolvedUrl,
                        telegramButtonText = if (isPureAutoLock) {
                            AdminConfig.AUTO_LOCK_BUTTON_TEXT
                        } else {
                            appControlState.telegramButtonText.ifBlank { AdminConfig.DEFAULT_BUTTON_TEXT }
                        }
                    )
                    WipedTelegramLockScreen(
                        controlState = effectiveControlState,
                        wipedFilesCount = lastWipedFilesCount,
                        apkDownloadUrl = globalAppConfig.apkDownloadUrl,
                        installedVersionLabel = "v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                        modifier = Modifier.padding(innerPadding)
                    )
                }

                isDeviceLockedOrMaintenance -> {
                    DeviceRemoteLockedOrMaintenanceScreen(
                        isDeviceLocked = localManagedDevice?.isLocked == true || !isIntegrityVerified,
                        isMaintenanceMode = globalAppConfig.maintenanceMode,
                        isUpdateRequired = isUpdateRequired,
                        globalConfig = globalAppConfig,
                        onSecretAdminTap = openSecretAdminActivity,
                        modifier = Modifier.padding(innerPadding)
                    )
                }

                isLicenseMissing -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                        contentAlignment = Alignment.Center
                    ) {
                        ApexLicenseActivationScreen(
                            isCloudSyncActive = isCloudSyncActive,
                            localDeviceName = viewModel.coordinator.localDeviceName,
                            localDeviceId = viewModel.coordinator.localDeviceId,
                            isBusy = isOperationInProgress,
                            activationMessage = licenseActivationMessage,
                            activationIsError = licenseActivationIsError,
                            userAuthLockoutRemainingSec = userAuthLockoutRemainingSec,
                            onActivateKey = { enteredKey -> viewModel.activateUserLicenseKey(enteredKey) },
                            onSecretAdminTap = openSecretAdminActivity,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                isLicenseExpired -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        ApexLicenseExpiredScreen(
                            licenseRecord = activeLicenseRecord,
                            cleanupStatus = cleanupStatus,
                            cleanupError = cleanupLastError,
                            shizukuAuthorized = shizukuState.isAuthorized,
                            isBusy = isOperationInProgress,
                            onRemoveFileAndExit = { viewModel.removeFileAndExitOnExpiredScreen() },
                            onConnectShizuku = { viewModel.connectShizuku() },
                            onEnterNewKey = { viewModel.switchOrEnterNewLicenseKey() },
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        ApexAppFooter(versionName = BuildConfig.VERSION_NAME)
                    }
                }

                else -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        VipDashboardTab(
                            shizukuState = shizukuState,
                            isRootModeActive = isRootModeActive,
                            activeLicenseRecord = activeLicenseRecord,
                            autoLockRemainingSeconds = autoLockRemainingSeconds,
                            isAutoLockWarning = isAutoLockWarning,
                            isCloudSyncActive = isCloudSyncActive,
                            isOverlayPermissionGranted = isOverlayPermissionGranted,
                            isOverlayServiceRunning = isOverlayServiceRunning,
                            overlayDisplayMode = overlayDisplayMode,
                            isOverlaySwitchOn = isOverlaySwitchOn,
                            isBusy = isOperationInProgress,
                            enteredGameUid = enteredGameUid,
                            uidValidationError = uidValidationError,
                            uidSubmissionMessage = uidSubmissionMessage,
                            countdownSecondsRemaining = countdownSecondsRemaining,
                            uidRequests = uidRequestsForDevice,
                            globalConfig = globalAppConfig,
                            onUidInputChanged = { viewModel.updateGameUidInput(it) },
                            onSubmitUid = { viewModel.submitGameUid() },
                            onStartOverlayCommand = startServiceAndOverlayAction,
                            onStopOverlayCommand = { viewModel.onStopButtonClicked(confirmFirst = true) },
                            onAuthorizeShizuku = { viewModel.connectShizuku() },
                            onRefreshShizuku = { viewModel.refreshSystemStates() },
                            onOpenShizukuApp = {
                                if (!viewModel.openShizukuApp()) {
                                    viewModel.setSetupGuideVisible(true)
                                }
                            },
                            onOpenSetupGuide = { viewModel.setSetupGuideVisible(true) },
                            onSelectRootUserChoice = { isRoot -> viewModel.setRootUserModeChoice(isRoot) },
                            onRequestOverlayPermission = userClickOverlayPermissionAction,
                            onToggleOverlayService = { enable ->
                                if (enable && !viewModel.coordinator.canDrawOverlays()) {
                                    userClickOverlayPermissionAction()
                                } else {
                                    viewModel.toggleFloatingOverlayWindow(enable)
                                }
                            },
                            onChangeOverlayMode = { mode -> viewModel.setOverlayDisplayMode(mode) },
                            onLogoutSession = fullLogoutAction,
                            onSecretAdminTap = openSecretAdminActivity,
                            onUidBoxClicked = { viewModel.onUidInputBoxClicked() },
                            githubSyncStatus = githubSyncStatus,
                            modifier = Modifier
                                .widthIn(max = 720.dp)
                                .fillMaxSize()
                        )
                    }
                }
            }
        }
    }
}
