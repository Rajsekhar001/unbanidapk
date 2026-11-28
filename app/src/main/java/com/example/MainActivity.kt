package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.cloud.AdminConfig
import com.example.cloud.GoogleAuthHelper
import com.example.data.MainNavTab
import com.example.ui.ApexAppFooter
import com.example.ui.ApexBackgroundVideoLayer
import com.example.ui.ApexBottomNavigationBar
import com.example.ui.ApexConfirmationDialog
import com.example.ui.ApexFullScreenTerminalConsole
import com.example.ui.ApexLicenseActivationScreen
import com.example.ui.ApexLicenseExpiredScreen
import com.example.ui.ApexNavigationRail
import com.example.ui.ApexViewModel
import com.example.ui.DeviceRemoteLockedOrMaintenanceScreen
import com.example.ui.RequestsTab
import com.example.ui.SettingsTab
import com.example.ui.ShizukuSetupReadmeSheet
import com.example.ui.ShizukuTab
import com.example.ui.VipDashboardTab
import com.example.ui.WipedTelegramLockScreen
import com.example.ui.theme.ApexMainBg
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
    val authScope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    LaunchedEffect(Unit) {
        GoogleAuthHelper.attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = { viewModel.onAppForeground() },
            onUnauthenticated = {},
            scope = authScope
        )
    }

    val fullLogoutAction: () -> Unit = {
        GoogleAuthHelper.signOutGoogleAuth(
            credentialManager = credentialManager,
            scope = authScope
        )
        viewModel.logoutUserLicenseSession()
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
    val selectedMainTab by viewModel.selectedMainTab.collectAsStateWithLifecycle()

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
    val operationProgressText by viewModel.operationProgressText.collectAsStateWithLifecycle()
    val pendingConfirmation by viewModel.pendingConfirmation.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val isSetupGuideVisible by viewModel.isSetupGuideVisible.collectAsStateWithLifecycle()

    val appControlState by viewModel.appControlState.collectAsStateWithLifecycle()
    val isCloudSyncActive by viewModel.isCloudSyncActive.collectAsStateWithLifecycle()
    val lastWipedFilesCount by viewModel.lastWipedFilesCount.collectAsStateWithLifecycle()

    val enteredGameUid by viewModel.enteredGameUid.collectAsStateWithLifecycle()
    val validatedGameUid by viewModel.validatedGameUid.collectAsStateWithLifecycle()
    val uidValidationError by viewModel.uidValidationError.collectAsStateWithLifecycle()
    val uidSubmissionMessage by viewModel.uidSubmissionMessage.collectAsStateWithLifecycle()
    val uidRequestsForDevice by viewModel.uidRequestsForDevice.collectAsStateWithLifecycle()
    val countdownSecondsRemaining by viewModel.countdownSecondsRemaining.collectAsStateWithLifecycle()
    val processingSecondsRemaining by viewModel.processingSecondsRemaining.collectAsStateWithLifecycle()
    val redAlertSecondsRemaining by viewModel.redAlertSecondsRemaining.collectAsStateWithLifecycle()
    val generatedSimulationCode by viewModel.generatedSimulationCode.collectAsStateWithLifecycle()
    val terminalSessionStatus by viewModel.terminalSessionStatus.collectAsStateWithLifecycle()
    val terminalLogLines by viewModel.terminalLogLines.collectAsStateWithLifecycle()
    val selectedSourceFile by viewModel.selectedSourceFile.collectAsStateWithLifecycle()
    val destinationPath by viewModel.destinationPath.collectAsStateWithLifecycle()
    val validationState by viewModel.validationState.collectAsStateWithLifecycle()
    val encryptionStatus by viewModel.encryptionSecurityStatus.collectAsStateWithLifecycle()
    val managedDeployment by viewModel.managedDeployment.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val operationHistory by viewModel.operationHistory.collectAsStateWithLifecycle()
    val githubSyncStatus by viewModel.githubSyncStatus.collectAsStateWithLifecycle()

    val overlaySettingsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.refreshSystemStates()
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

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        viewModel.onStartButtonClicked(onNeedsOverlayPermission = requestOverlayPermissionAction)
    }

    val startServiceAndOverlayAction: () -> Unit = {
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
    val isDeviceLockedOrMaintenance =
        !isIntegrityVerified ||
            localManagedDevice?.isLocked == true ||
            globalAppConfig.maintenanceMode ||
            viewModel.coordinator.isUpdateRequired()

    val isGlobalLocked = isAutoLockExpired || appControlState.isWipedAndLocked || globalAppConfig.isAppLocked

    if (!isGlobalLocked && !isDeviceLockedOrMaintenance && !isLicenseMissing && !isLicenseExpired &&
        selectedMainTab != MainNavTab.DASHBOARD
    ) {
        BackHandler {
            viewModel.selectMainTab(MainNavTab.DASHBOARD)
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        ApexBackgroundVideoLayer(
            videoUrl = globalAppConfig.backgroundVideoUrl,
            enabled = globalAppConfig.backgroundVideoEnabled,
            modifier = Modifier.fillMaxSize()
        )

        val useNavigationRail = maxWidth >= 600.dp &&
            !isGlobalLocked &&
            !isDeviceLockedOrMaintenance &&
            !isLicenseMissing &&
            !isLicenseExpired

        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useNavigationRail &&
                    !isGlobalLocked &&
                    !isDeviceLockedOrMaintenance &&
                    !isLicenseMissing &&
                    !isLicenseExpired
                ) {
                    ApexBottomNavigationBar(
                        selectedTab = selectedMainTab,
                        onSelectTab = { viewModel.selectMainTab(it) }
                    )
                }
            }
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
                        isUpdateRequired = viewModel.coordinator.isUpdateRequired(),
                        globalConfig = globalAppConfig,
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
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        if (useNavigationRail) {
                            ApexNavigationRail(
                                selectedTab = selectedMainTab,
                                onSelectTab = { viewModel.selectMainTab(it) },
                                modifier = Modifier.fillMaxHeight()
                            )
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        ) {
                            when (selectedMainTab) {
                                MainNavTab.DASHBOARD -> {
                                    VipDashboardTab(
                                        shizukuState = shizukuState,
                                        activeLicenseRecord = activeLicenseRecord,
                                        autoLockRemainingSeconds = autoLockRemainingSeconds,
                                        isAutoLockWarning = isAutoLockWarning,
                                        isCloudSyncActive = isCloudSyncActive,
                                        isOverlayServiceRunning = isOverlayServiceRunning,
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
                                        onOpenTerminalTab = { viewModel.selectMainTab(MainNavTab.TERMINAL) },
                                        onStartOverlayCommand = startServiceAndOverlayAction,
                                        onStopOverlayCommand = { viewModel.onStopButtonClicked(confirmFirst = true) },
                                        onAuthorizeShizuku = { viewModel.connectShizuku() },
                                        onOpenSetupGuide = { viewModel.setSetupGuideVisible(true) },
                                        onLogoutSession = fullLogoutAction,
                                        githubSyncStatus = githubSyncStatus
                                    )
                                }

                                MainNavTab.TERMINAL -> {
                                    ApexFullScreenTerminalConsole(
                                        shizukuState = shizukuState,
                                        terminalSessionStatus = terminalSessionStatus,
                                        terminalLogLines = terminalLogLines,
                                        enteredGameUid = enteredGameUid,
                                        validatedGameUid = validatedGameUid,
                                        uidValidationError = uidValidationError,
                                        countdownSecondsRemaining = countdownSecondsRemaining,
                                        processingSecondsRemaining = processingSecondsRemaining,
                                        redAlertSecondsRemaining = redAlertSecondsRemaining,
                                        generatedSimulationCode = generatedSimulationCode,
                                        selectedSourceFile = selectedSourceFile,
                                        destinationPath = destinationPath,
                                        managedDeployment = managedDeployment,
                                        isOverlayServiceRunning = isOverlayServiceRunning,
                                        isOverlaySwitchOn = isOverlaySwitchOn,
                                        isBusy = isOperationInProgress,
                                        operationProgressText = operationProgressText,
                                        statusBanner = statusBanner,
                                        settings = settings,
                                        operationHistory = operationHistory,
                                        onUidInputChanged = { viewModel.updateGameUidInput(it) },
                                        onSubmitUid = { viewModel.submitGameUid() },
                                        onConnectShizuku = { viewModel.connectShizuku() },
                                        onOpenShizukuApp = {
                                            if (!viewModel.openShizukuApp()) {
                                                viewModel.setSetupGuideVisible(true)
                                            }
                                        },
                                        onRefreshShizuku = { viewModel.refreshSystemStates() },
                                        onOpenSetupGuide = { viewModel.setSetupGuideVisible(true) },
                                        onStartCommand = startServiceAndOverlayAction,
                                        onStopCommand = { viewModel.onStopButtonClicked(confirmFirst = true) },
                                        onToggleFloatingOverlay = { enable ->
                                            if (enable && !viewModel.coordinator.canDrawOverlays()) {
                                                requestOverlayPermissionAction()
                                            } else {
                                                viewModel.toggleFloatingOverlayWindow(enable)
                                            }
                                        },
                                        onClearTerminalLogs = { viewModel.clearTerminalLogs() },
                                        onUpdateSettings = { transform -> viewModel.updateSettings(transform) },
                                        onClearOperationHistory = { viewModel.clearOperationHistory() },
                                        onLogoutSession = fullLogoutAction,
                                        autoLockRemainingSeconds = autoLockRemainingSeconds,
                                        isAutoLockWarning = isAutoLockWarning,
                                        versionName = BuildConfig.VERSION_NAME
                                    )
                                }

                                MainNavTab.SHIZUKU -> {
                                    ShizukuTab(
                                        shizukuState = shizukuState,
                                        encryptionStatus = encryptionStatus,
                                        isOverlayPermissionGranted = viewModel.coordinator.canDrawOverlays(),
                                        isOverlayServiceRunning = isOverlayServiceRunning,
                                        overlayDisplayMode = overlayDisplayMode,
                                        isOverlaySwitchOn = isOverlaySwitchOn,
                                        isBusy = isOperationInProgress,
                                        destinationPath = destinationPath,
                                        validationState = validationState,
                                        selectedSourceFile = selectedSourceFile,
                                        managedDeployment = managedDeployment,
                                        onConnectShizuku = { viewModel.connectShizuku() },
                                        onRefreshShizuku = { viewModel.refreshSystemStates() },
                                        onOpenShizukuApp = {
                                            if (!viewModel.openShizukuApp()) {
                                                viewModel.setSetupGuideVisible(true)
                                            }
                                        },
                                        onOpenGuide = { viewModel.setSetupGuideVisible(true) },
                                        onRequestOverlayPermission = requestOverlayPermissionAction,
                                        onToggleOverlayService = { enable ->
                                            if (enable && !viewModel.coordinator.canDrawOverlays()) {
                                                requestOverlayPermissionAction()
                                            } else {
                                                viewModel.toggleFloatingOverlayWindow(enable)
                                            }
                                        },
                                        onChangeOverlayMode = { mode -> viewModel.setOverlayDisplayMode(mode) },
                                        onToggleDeploymentSwitch = { enable -> viewModel.setOverlaySwitchFromDashboard(enable) },
                                        onValidatePath = { viewModel.validateDestinationPath() }
                                    )
                                }

                                MainNavTab.REQUESTS -> {
                                    RequestsTab(
                                        uidRequests = uidRequestsForDevice,
                                        operationHistory = operationHistory,
                                        onClearHistory = { viewModel.clearOperationHistory() }
                                    )
                                }

                                MainNavTab.SETTINGS -> {
                                    SettingsTab(
                                        settings = settings,
                                        autoLockRemainingSeconds = autoLockRemainingSeconds,
                                        activeLicenseRecord = activeLicenseRecord,
                                        versionName = BuildConfig.VERSION_NAME,
                                        onUpdateSettings = { transform -> viewModel.updateSettings(transform) },
                                        onLogoutSession = fullLogoutAction,
                                        githubSyncStatus = githubSyncStatus
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
