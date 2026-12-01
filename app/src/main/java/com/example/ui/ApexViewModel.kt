package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.cloud.AdminConfig
import com.example.cloud.AdminDashboardStats
import com.example.cloud.AppControlState
import com.example.cloud.CloudDeploymentLog
import com.example.cloud.DevicePresenceSummary
import com.example.cloud.FirebaseDiagnosticsState
import com.example.cloud.FirebaseKeyVerificationResult
import com.example.cloud.GlobalAppConfig
import com.example.cloud.LicenseActivationResult
import com.example.cloud.LicenseKeyRecord
import com.example.cloud.ManagedDeviceRecord
import com.example.cloud.SecurityLogRecord
import com.example.cloud.UidRequestRecord
import com.example.cloud.UidRequestStatus
import com.example.data.AdminNavTab
import com.example.data.ApexSettings
import com.example.data.DestinationValidationState
import com.example.data.EncryptionSecurityStatus
import com.example.data.InstalledPackageItem
import com.example.data.MainNavTab
import com.example.data.ManagedDeploymentRecord
import com.example.data.OperationHistoryEntity
import com.example.data.PendingConfirmationPrompt
import com.example.data.SelectedSourceFile
import com.example.data.ShizukuConnectionState
import com.example.data.TerminalLogLine
import com.example.data.TerminalSessionStatus
import com.example.domain.ApexFileCoordinator
import com.example.domain.OverlayDisplayMode
import com.example.domain.StatusBannerMessage
import com.example.overlay.ApexOverlayService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ApexViewModel(application: Application) : AndroidViewModel(application) {

    val coordinator: ApexFileCoordinator = ApexFileCoordinator.getInstance(application)

    val shizukuState: StateFlow<ShizukuConnectionState> = coordinator.shizukuState
    val isRootModeActive: StateFlow<Boolean> = coordinator.isRootModeActive
    val shizukuPermissionDeniedEvent: StateFlow<Long> = coordinator.shizukuPermissionDeniedEvent
    val selectedSourceFile: StateFlow<SelectedSourceFile?> = coordinator.selectedSourceFile
    val destinationPath: StateFlow<String> = coordinator.destinationPath
    val validationState: StateFlow<DestinationValidationState> = coordinator.validationState
    val settings: StateFlow<ApexSettings> = coordinator.settings
    val managedDeployment: StateFlow<ManagedDeploymentRecord?> = coordinator.managedDeployment
    val isOverlayPermissionGranted: StateFlow<Boolean> = coordinator.isOverlayPermissionGranted
    val isOverlayServiceRunning: StateFlow<Boolean> = coordinator.isOverlayServiceRunning
    val overlayDisplayMode: StateFlow<OverlayDisplayMode> = coordinator.overlayDisplayMode
    val shouldExitApp: StateFlow<Boolean> = coordinator.shouldExitApp
    val isOverlaySwitchOn: StateFlow<Boolean> = coordinator.isOverlaySwitchOn
    val isOperationInProgress: StateFlow<Boolean> = coordinator.isOperationInProgress
    val operationProgressText: StateFlow<String?> = coordinator.operationProgressText
    val pendingConfirmation: StateFlow<PendingConfirmationPrompt?> = coordinator.pendingConfirmation
    val statusBanner: StateFlow<StatusBannerMessage?> = coordinator.statusBanner

    val appControlState: StateFlow<AppControlState> = coordinator.appControlState
    val globalAppConfig: StateFlow<GlobalAppConfig> = coordinator.globalAppConfig
    val activeLicenseRecord: StateFlow<LicenseKeyRecord?> = coordinator.activeLicenseRecord
    val remainingLicenseSeconds: StateFlow<Long> = coordinator.remainingLicenseSeconds
    val isAutoLockExpired: StateFlow<Boolean> = coordinator.isAutoLockExpired
    val isAutoLockWarning: StateFlow<Boolean> = coordinator.isAutoLockWarning
    val autoLockRemainingSeconds: StateFlow<Long> = coordinator.autoLockRemainingSeconds
    val newlyGeneratedPlaintextKeys: StateFlow<List<LicenseKeyRecord>> = coordinator.newlyGeneratedPlaintextKeys
    val allLicenseKeys: StateFlow<List<LicenseKeyRecord>> = coordinator.allLicenseKeys
    val allManagedDevices: StateFlow<List<ManagedDeviceRecord>> = coordinator.allManagedDevices
    val localManagedDevice: StateFlow<ManagedDeviceRecord?> = coordinator.localManagedDevice
    val cloudDeploymentLogs: StateFlow<StateFlow<List<CloudDeploymentLog>>> =
        MutableStateFlow(coordinator.cloudDeploymentLogs)
    val cloudLogs: StateFlow<List<CloudDeploymentLog>> = coordinator.cloudDeploymentLogs
    val uidRequestsForDevice: StateFlow<List<UidRequestRecord>> = coordinator.uidRequestsForDevice
    val allUidRequests: StateFlow<List<UidRequestRecord>> = coordinator.allUidRequests
    val securityLogs: StateFlow<List<SecurityLogRecord>> = coordinator.securityLogs
    val uidSubmissionMessage: StateFlow<String?> = coordinator.uidSubmissionMessage
    val userAuthLockoutRemainingSec: StateFlow<Long> = coordinator.userAuthLockoutRemainingSec
    val adminAuthLockoutRemainingSec: StateFlow<Long> = coordinator.adminAuthLockoutRemainingSec
    val adminSessionRemainingSec: StateFlow<Long> = coordinator.adminSessionRemainingSec
    val adminDashboardStats: StateFlow<AdminDashboardStats> = coordinator.adminDashboardStats
    val cleanupStatus: StateFlow<String> = coordinator.cleanupStatus
    val cleanupLastError: StateFlow<String?> = coordinator.cleanupLastError

    val isCloudSyncActive: StateFlow<Boolean> = coordinator.isCloudSyncActive
    val verifiedAdminKey: StateFlow<String?> = coordinator.verifiedAdminKey
    val shouldShowAdminEntryInUserUi: StateFlow<Boolean> = coordinator.shouldShowAdminEntryInUserUi
    val canAccessAdminPanel: StateFlow<Boolean> = coordinator.canAccessAdminPanel
    val isThisDeviceAuthorizedAdmin: StateFlow<Boolean> = coordinator.isThisDeviceAuthorizedAdmin
    val lastWipedFilesCount: StateFlow<Int> = coordinator.lastWipedFilesCount
    val devicePresenceSummary: StateFlow<DevicePresenceSummary> = coordinator.devicePresenceSummary
    val isIntegrityVerified: StateFlow<Boolean> = coordinator.isIntegrityVerified
    val securityWarningMessage: StateFlow<String?> = coordinator.securityWarningMessage
    val encryptionSecurityStatus: StateFlow<EncryptionSecurityStatus> = coordinator.encryptionSecurityStatus
    val firebaseDiagnostics: StateFlow<FirebaseDiagnosticsState> = coordinator.firebaseDiagnosticsState
    val githubSyncStatus: StateFlow<String> = coordinator.githubSyncStatus
    val shouldPlayLoginSong: StateFlow<Boolean> = coordinator.shouldPlayLoginSong
    val loginSongTriggerCount: StateFlow<Long> = coordinator.loginSongTriggerCount
    val postLoginPermissionTrigger: StateFlow<Long> = coordinator.postLoginPermissionTrigger
    val shouldShowRootUserPrompt: StateFlow<Boolean> = coordinator.shouldShowRootUserPrompt

    val enteredGameUid: StateFlow<String> = coordinator.enteredGameUid
    val validatedGameUid: StateFlow<String?> = coordinator.validatedGameUid
    val uidValidationError: StateFlow<String?> = coordinator.uidValidationError
    val countdownSecondsRemaining: StateFlow<Int?> = coordinator.countdownSecondsRemaining
    val processingSecondsRemaining: StateFlow<Int?> = coordinator.processingSecondsRemaining
    val redAlertSecondsRemaining: StateFlow<Int?> = coordinator.redAlertSecondsRemaining
    val generatedSimulationCode: StateFlow<String?> = coordinator.generatedSimulationCode
    val terminalSessionStatus: StateFlow<TerminalSessionStatus> = coordinator.terminalSessionStatus
    val terminalLogLines: StateFlow<List<TerminalLogLine>> = coordinator.terminalLogLines

    val operationHistory: StateFlow<List<OperationHistoryEntity>> =
        coordinator.operationHistory.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val _selectedMainTab = MutableStateFlow(MainNavTab.UNBAN)
    val selectedMainTab: StateFlow<MainNavTab> = _selectedMainTab.asStateFlow()

    private val _selectedAdminTab = MutableStateFlow(AdminNavTab.DASHBOARD)
    val selectedAdminTab: StateFlow<AdminNavTab> = _selectedAdminTab.asStateFlow()

    private val _licenseActivationMessage = MutableStateFlow<String?>(null)
    val licenseActivationMessage: StateFlow<String?> = _licenseActivationMessage.asStateFlow()

    private val _licenseActivationIsError = MutableStateFlow(false)
    val licenseActivationIsError: StateFlow<Boolean> = _licenseActivationIsError.asStateFlow()

    private val _installedPackages = MutableStateFlow<List<InstalledPackageItem>>(emptyList())
    val installedPackages: StateFlow<List<InstalledPackageItem>> = _installedPackages.asStateFlow()

    private val _isPackagePickerVisible = MutableStateFlow(false)
    val isPackagePickerVisible: StateFlow<Boolean> = _isPackagePickerVisible.asStateFlow()

    private val _isSetupGuideVisible = MutableStateFlow(false)
    val isSetupGuideVisible: StateFlow<Boolean> = _isSetupGuideVisible.asStateFlow()

    private val _isAdminConsoleVisible = MutableStateFlow(false)
    val isAdminConsoleVisible: StateFlow<Boolean> = _isAdminConsoleVisible.asStateFlow()

    private val _adminStatusMessage = MutableStateFlow<String?>(null)
    val adminStatusMessage: StateFlow<String?> = _adminStatusMessage.asStateFlow()

    private val _voiceCueEvent = MutableStateFlow<Pair<Long, ApexVoiceCue>?>(null)
    val voiceCueEvent: StateFlow<Pair<Long, ApexVoiceCue>?> = _voiceCueEvent.asStateFlow()

    init {
        refreshSystemStates()
        viewModelScope.launch {
            coordinator.canAccessAdminPanel.collect { canAccess ->
                if (!canAccess) {
                    _isAdminConsoleVisible.value = false
                    coordinator.setAdminConsoleActive(false)
                }
            }
        }
    }

    fun triggerVoiceCue(cue: ApexVoiceCue) {
        _voiceCueEvent.value = System.nanoTime() to cue
    }

    fun onFloatPermissionClicked() {
        triggerVoiceCue(ApexVoiceCue.FLOAT_PERMISSION)
    }

    fun onUidInputBoxClicked() {
        triggerVoiceCue(ApexVoiceCue.UID_SUBMIT_BOX)
    }

    fun onStartUnbanClicked() {
        coordinator.stopLoginSong()
        triggerVoiceCue(ApexVoiceCue.END_SMS)
    }

    fun selectMainTab(tab: MainNavTab) {
        _selectedMainTab.value = tab
    }

    fun selectAdminTab(tab: AdminNavTab) {
        _selectedAdminTab.value = tab
    }

    fun refreshSystemStates() {
        coordinator.refreshPermissionsAndShizuku()
    }

    fun onAppForeground() {
        coordinator.onAppForeground()
    }

    fun onAppBackground() {
        coordinator.onAppBackground()
    }

    fun activateUserLicenseKey(rawKey: String) {
        viewModelScope.launch {
            _licenseActivationMessage.value = "Authenticating..."
            _licenseActivationIsError.value = false
            when (val res = coordinator.activateUserLicenseKey(rawKey)) {
                is LicenseActivationResult.Activated -> {
                    _licenseActivationMessage.value = "ACCESS KEY AUTHENTICATED"
                    _licenseActivationIsError.value = false
                    triggerVoiceCue(ApexVoiceCue.WELCOME)
                }
                is LicenseActivationResult.InvalidOrNotFound -> {
                    _licenseActivationMessage.value = "INVALID ACCESS KEY"
                    _licenseActivationIsError.value = true
                    triggerVoiceCue(ApexVoiceCue.WRONG_KEY)
                }
                is LicenseActivationResult.Revoked -> {
                    _licenseActivationMessage.value = "DEVICE OR KEY REVOKED BY ADMIN"
                    _licenseActivationIsError.value = true
                    triggerVoiceCue(ApexVoiceCue.WRONG_KEY)
                }
                is LicenseActivationResult.Disabled -> {
                    _licenseActivationMessage.value = "ACCESS KEY DISABLED BY ADMIN"
                    _licenseActivationIsError.value = true
                    triggerVoiceCue(ApexVoiceCue.WRONG_KEY)
                }
                is LicenseActivationResult.Expired -> {
                    _licenseActivationMessage.value = "ACCESS KEY EXPIRED"
                    _licenseActivationIsError.value = true
                    triggerVoiceCue(ApexVoiceCue.WRONG_KEY)
                }
                is LicenseActivationResult.Error -> {
                    val msg = res.message.trim()
                    _licenseActivationMessage.value = msg.ifEmpty { "CONNECTION ERROR – TRY AGAIN" }
                    _licenseActivationIsError.value = true
                    triggerVoiceCue(ApexVoiceCue.WRONG_KEY)
                }
                else -> {
                    _licenseActivationMessage.value = "INVALID ACCESS KEY"
                    _licenseActivationIsError.value = true
                    triggerVoiceCue(ApexVoiceCue.WRONG_KEY)
                }
            }
        }
    }

    fun switchOrEnterNewLicenseKey() {
        _licenseActivationMessage.value = null
        _licenseActivationIsError.value = false
        coordinator.clearActiveLicenseForSwitchKey()
    }

    fun logoutUserLicenseSession() {
        _licenseActivationMessage.value = "Logged out of license session."
        _licenseActivationIsError.value = false
        coordinator.logoutCurrentLicenseSession()
    }

    fun stopLoginSong() {
        coordinator.stopLoginSong()
    }

    fun removeFileAndExitOnExpiredScreen() {
        viewModelScope.launch {
            val cleaned = coordinator.executeExpiredLicenseCleanup(triggeredAutomatically = false)
            if (cleaned) {
                coordinator.requestStopOverlayAndExitApp()
            }
        }
    }

    fun retryExpiredCleanupOnly() {
        viewModelScope.launch {
            coordinator.executeExpiredLicenseCleanup(triggeredAutomatically = false)
        }
    }

    fun regenerateLocalConfigNow() {
        viewModelScope.launch {
            coordinator.generateOrRefreshLocalConfigJson(
                config = coordinator.globalAppConfig.value,
                recordLog = true
            )
        }
    }

    fun verifyAdminKeyFromFirebase(enteredKey: String) {
        completeAdminGoogleSignIn()
    }

    fun completeAdminGoogleSignIn(onUnauthorized: () -> Unit = {}) {
        viewModelScope.launch {
            _adminStatusMessage.value = "Verifying Google Admin account (${AdminConfig.AUTHORIZED_ADMIN_EMAIL})..."
            when (val res = coordinator.verifyAdminGoogleSignIn()) {
                is FirebaseKeyVerificationResult.Verified -> {
                    _adminStatusMessage.value =
                        "VERIFIED: ${AdminConfig.AUTHORIZED_ADMIN_EMAIL} unlocked APEX CONTROL CENTER."
                }
                is FirebaseKeyVerificationResult.InvalidKey -> {
                    _isAdminConsoleVisible.value = false
                    _adminStatusMessage.value =
                        "ACCESS DENIED: Only ${AdminConfig.AUTHORIZED_ADMIN_EMAIL} is authorized."
                    onUnauthorized()
                }
                is FirebaseKeyVerificationResult.DeviceAlreadyBound -> {
                    _isAdminConsoleVisible.value = false
                    _adminStatusMessage.value =
                        "ACCESS DENIED: Admin session restricted."
                    onUnauthorized()
                }
                is FirebaseKeyVerificationResult.Error -> {
                    _isAdminConsoleVisible.value = false
                    _adminStatusMessage.value = res.message
                    if (res.message.contains("ACCESS DENIED", ignoreCase = true) ||
                        res.message.contains("Only ", ignoreCase = true)
                    ) {
                        onUnauthorized()
                    }
                }
            }
        }
    }

    fun syncAdminGoogleAuth() {
        coordinator.syncAdminGoogleAuthState()
    }

    fun onAdminSignInError(message: String) {
        _adminStatusMessage.value = message
    }

    fun generateAdminLicenseKeys(
        count: Int,
        durationSeconds: Long,
        durationLabel: String,
        licenseName: String = "",
        deviceLimit: Int,
        autoDeleteEnabled: Boolean
    ) {
        viewModelScope.launch {
            _adminStatusMessage.value = "Generating $count key(s) ($durationLabel) in Firebase..."
            val res = coordinator.generateAdminLicenseKeys(
                count = count,
                durationSeconds = durationSeconds,
                durationLabel = durationLabel,
                licenseName = licenseName,
                deviceLimit = deviceLimit,
                autoDeleteEnabled = autoDeleteEnabled
            )
            if (res.isSuccess) {
                val list = res.getOrNull().orEmpty()
                val firstPlain = list.firstOrNull()?.plaintextKeyIfKnown ?: ""
                val nameTag = if (licenseName.isNotBlank()) " [${licenseName.trim()}]" else ""
                _adminStatusMessage.value =
                    "GENERATED ${list.size} KEY(S)$nameTag: $firstPlain (${durationLabel}) saved to Firebase."
            } else {
                _adminStatusMessage.value =
                    "KEY GENERATION ERROR: ${res.exceptionOrNull()?.message ?: "Failed"}"
            }
        }
    }

    fun revokeAdminLicenseKey(keyId: String) {
        viewModelScope.launch {
            _adminStatusMessage.value = "Revoking key & generating new replacement key in Firebase..."
            val newKey = coordinator.revokeAdminLicenseKey(keyId)
            _adminStatusMessage.value = if (newKey != null && newKey.plaintextKeyIfKnown.isNotBlank()) {
                "KEY REVOKED & CHANGED IN FIREBASE! New Key: ${newKey.plaintextKeyIfKnown}"
            } else {
                "License key revoked in Firebase."
            }
        }
    }

    fun setAdminLicenseKeyDisabled(keyId: String, disabled: Boolean) {
        viewModelScope.launch {
            coordinator.setAdminLicenseKeyDisabled(keyId, disabled)
            _adminStatusMessage.value =
                if (disabled) "License key disabled." else "License key enabled."
        }
    }

    fun updateAdminLicenseDeviceLimit(keyId: String, deviceLimit: Int) {
        viewModelScope.launch {
            coordinator.updateAdminLicenseDeviceLimit(keyId, deviceLimit)
            _adminStatusMessage.value = "License device limit updated to $deviceLimit device(s)."
        }
    }

    fun deleteAdminLicenseKeyPermanently(keyId: String, maskedKey: String) {
        viewModelScope.launch {
            val ok = coordinator.deleteAdminLicenseKeyPermanently(keyId, maskedKey)
            _adminStatusMessage.value = if (ok) {
                "License $maskedKey permanently deleted and audit logged."
            } else {
                "Failed to delete license $maskedKey."
            }
        }
    }

    fun deleteMultipleAdminLicenseKeysPermanently(
        keys: List<LicenseKeyRecord>,
        onCompleted: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val count = coordinator.deleteMultipleAdminLicenseKeysPermanently(keys)
            _adminStatusMessage.value =
                "Permanently deleted $count selected license key(s) from database."
            onCompleted()
        }
    }

    fun deleteExpiredAdminLicenseKeysPermanently() {
        viewModelScope.launch {
            val count = coordinator.deleteExpiredAdminLicenseKeysPermanently()
            _adminStatusMessage.value =
                "Permanently deleted $count expired license key(s)."
        }
    }

    fun deleteRevokedAdminLicenseKeysPermanently() {
        viewModelScope.launch {
            val count = coordinator.deleteRevokedAdminLicenseKeysPermanently()
            _adminStatusMessage.value =
                "Permanently deleted $count revoked license key(s)."
        }
    }

    fun extendAdminLicenseKey(keyId: String, extraSeconds: Long) {
        viewModelScope.launch {
            coordinator.extendAdminLicenseKey(keyId, extraSeconds)
            _adminStatusMessage.value = "License duration extended in Firebase."
        }
    }

    fun reactivateAdminLicenseKey(keyId: String) {
        viewModelScope.launch {
            coordinator.reactivateAdminLicenseKey(keyId)
            _adminStatusMessage.value = "License key reactivated in Firebase."
        }
    }

    fun unbindAdminLicenseKey(keyId: String) {
        viewModelScope.launch {
            coordinator.unbindAdminLicenseKey(keyId)
            _adminStatusMessage.value = "All device bindings reset for license key."
        }
    }

    fun removeAdminDeviceBinding(deviceId: String, licenseId: String = "") {
        viewModelScope.launch {
            coordinator.removeAdminDeviceBinding(deviceId, licenseId)
            _adminStatusMessage.value = "Device binding removed for ${deviceId.take(12)}."
        }
    }

    fun refreshFirebaseConnectionStatus() {
        viewModelScope.launch {
            coordinator.onAppForeground()
            coordinator.refreshPermissionsAndShizuku()
            _adminStatusMessage.value = "Firebase connection & telemetry synchronized."
        }
    }

    fun saveAdminGlobalAppConfig(
        serverUrl: String,
        configContent: String,
        destinationPath: String,
        configVersion: Long,
        deploymentEnabled: Boolean,
        overlayEnabled: Boolean,
        autoDeleteEnabled: Boolean,
        minimumAppVersion: Int,
        latestAppVersion: Int,
        updateDescription: String,
        maintenanceMode: Boolean,
        updateLink: String = "",
        appVersionName: String = coordinator.globalAppConfig.value.appVersionName
    ) {
        viewModelScope.launch {
            _adminStatusMessage.value = "Saving app version v$appVersionName & channel update link..."
            val res = coordinator.saveAdminGlobalAppConfig(
                serverUrl = serverUrl,
                configContent = configContent,
                destinationPath = destinationPath,
                configVersion = configVersion,
                deploymentEnabled = deploymentEnabled,
                overlayEnabled = overlayEnabled,
                autoDeleteEnabled = autoDeleteEnabled,
                minimumAppVersion = minimumAppVersion,
                latestAppVersion = latestAppVersion,
                updateDescription = updateDescription,
                maintenanceMode = maintenanceMode,
                updateLink = updateLink,
                appVersionName = appVersionName
            )
            if (res.isSuccess) {
                _adminStatusMessage.value =
                    "SAVED: App Version v$appVersionName & Channel Update Link synchronized."
            } else {
                _adminStatusMessage.value =
                    "ERROR: ${res.exceptionOrNull()?.message ?: "Failed to save global config"}"
            }
        }
    }

    fun updateLocalVersionAndChannelLinkForGitHub(
        appVersionName: String,
        updateLink: String
    ) {
        coordinator.updateLocalVersionAndChannelLinkForGitHub(appVersionName, updateLink)
        _adminStatusMessage.value =
            "Set GitHub JSON version to v${appVersionName.trim().ifEmpty { "1.0" }} with channel link ${updateLink.trim().ifEmpty { AdminConfig.DEFAULT_TELEGRAM_URL }}."
    }

    fun updateAdminDestinationPath(newPath: String, exactFilePathMode: Boolean = false) {
        viewModelScope.launch {
            _adminStatusMessage.value = "Syncing target file path to Firebase..."
            val res = coordinator.updateAdminDestinationPath(
                newPath = newPath,
                exactFilePathMode = exactFilePathMode
            )
            _adminStatusMessage.value = if (res.isSuccess) {
                "FILE PATH UPDATED IN FIREBASE: ${res.getOrNull()} — all users will deploy to this path."
            } else {
                "PATH UPDATE ERROR: ${res.exceptionOrNull()?.message ?: "Failed to update file path"}"
            }
        }
    }

    fun saveAndSyncGitHubServerUrl(rawUrl: String) {
        viewModelScope.launch {
            _adminStatusMessage.value = "Saving & syncing GitHub Server URL..."
            val res = coordinator.saveAndSyncGitHubServerUrl(rawUrl)
            _adminStatusMessage.value = if (res.isSuccess) {
                res.getOrNull() ?: "GitHub Server URL saved."
            } else {
                "GITHUB SERVER ERROR: ${res.exceptionOrNull()?.message ?: "Failed to sync GitHub server"}"
            }
        }
    }

    fun syncGitHubServerNow() {
        viewModelScope.launch {
            _adminStatusMessage.value = "Fetching remote configuration from GitHub server..."
            val res = coordinator.syncFromGitHubServer()
            _adminStatusMessage.value = if (res.isSuccess) {
                "GITHUB SERVER SYNCED: ${res.getOrNull()?.sourceUrl}"
            } else {
                "GITHUB SYNC ERROR: ${res.exceptionOrNull()?.message ?: "Unable to fetch GitHub config"}"
            }
        }
    }

    fun pushConfigToGitHubRepo(
        repoInput: String,
        branch: String,
        filePath: String,
        githubPatToken: String
    ) {
        viewModelScope.launch {
            _adminStatusMessage.value = "Pushing 99% remote config JSON to GitHub..."
            val res = coordinator.pushConfigToGitHubRepo(
                repoInput = repoInput,
                branch = branch,
                filePath = filePath,
                githubPatToken = githubPatToken
            )
            _adminStatusMessage.value = if (res.isSuccess) {
                "99% CONFIG PUSHED TO GITHUB: ${res.getOrNull()}"
            } else {
                "GITHUB PUSH ERROR: ${res.exceptionOrNull()?.message ?: "Failed to push config to GitHub"}"
            }
        }
    }

    fun pushBackgroundVideoToGitHubRepo(
        repoInput: String,
        branch: String,
        videoFilePath: String,
        configFilePath: String,
        githubPatToken: String
    ) {
        viewModelScope.launch {
            _adminStatusMessage.value = "Uploading background MP4 to GitHub..."
            val res = coordinator.pushBackgroundVideoToGitHubRepo(
                repoInput = repoInput,
                branch = branch,
                videoFilePath = videoFilePath,
                configFilePath = configFilePath,
                githubPatToken = githubPatToken
            )
            _adminStatusMessage.value = if (res.isSuccess) {
                "BACKGROUND VIDEO LIVE ON GITHUB: ${res.getOrNull()}"
            } else {
                "GITHUB VIDEO UPLOAD ERROR: ${res.exceptionOrNull()?.message ?: "Failed to upload video"}"
            }
        }
    }

    fun updateBackgroundVideoConfig(videoUrl: String, enabled: Boolean) {
        viewModelScope.launch {
            coordinator.updateBackgroundVideoConfig(videoUrl, enabled)
            _adminStatusMessage.value = if (enabled) {
                "Background video active. Push 99% config to GitHub to broadcast to all users."
            } else {
                "Background video paused locally. Push 99% config to broadcast."
            }
        }
    }

    fun configureAdminAutoLock(enabled: Boolean, durationHours: Int = AdminConfig.DEFAULT_AUTO_LOCK_DURATION_HOURS) {
        viewModelScope.launch {
            _adminStatusMessage.value = if (enabled) {
                "Setting $durationHours-hour per-device update timer..."
            } else {
                "Disabling $durationHours-hour auto-lock & unlocking app..."
            }
            val res = coordinator.configureAdminAutoLock(enabled, durationHours)
            _adminStatusMessage.value = if (res.isSuccess) {
                if (enabled) {
                    "3-DAY (72H) TIMER ACTIVE: Each device runs an independent $durationHours-hour window before requiring a new APK."
                } else {
                    "AUTO-LOCK DISABLED: App is unlocked."
                }
            } else {
                "AUTO-LOCK ERROR: ${res.exceptionOrNull()?.message ?: "Failed to update auto-lock setting"}"
            }
        }
    }

    fun setAdminDeviceRemoteLock(deviceId: String, locked: Boolean) {
        viewModelScope.launch {
            coordinator.setAdminDeviceRemoteLock(deviceId, locked)
            _adminStatusMessage.value =
                if (locked) "Device ${deviceId.take(12)} remotely LOCKED."
                else "Device ${deviceId.take(12)} UNLOCKED."
        }
    }

    fun setAdminDeviceDeploymentAllowed(deviceId: String, enabled: Boolean) {
        viewModelScope.launch {
            coordinator.setAdminDeviceDeploymentAllowed(deviceId, enabled)
            _adminStatusMessage.value =
                if (enabled) "Deployment enabled for ${deviceId.take(12)}."
                else "Deployment disabled for ${deviceId.take(12)}."
        }
    }

    fun lockAdminPanelSession() {
        _isAdminConsoleVisible.value = false
        coordinator.lockAdminPanelSession()
    }

    fun triggerAdminGlobalWipe(
        lockTitle: String,
        lockMessage: String,
        telegramUrl: String,
        telegramButtonText: String
    ) {
        viewModelScope.launch {
            _adminStatusMessage.value = "Sending Global Wipe command to Firebase..."
            val res = coordinator.triggerAdminGlobalWipe(
                lockTitle = lockTitle,
                lockMessage = lockMessage,
                telegramUrl = telegramUrl,
                telegramButtonText = telegramButtonText
            )
            if (res.isSuccess) {
                _adminStatusMessage.value =
                    "SUCCESS: Global wipe & lock activated across all connected devices."
            } else {
                _adminStatusMessage.value =
                    "ERROR: ${res.exceptionOrNull()?.message ?: "Failed to trigger remote wipe."}"
            }
        }
    }

    fun triggerAdminUnlockApp(
        telegramUrl: String,
        lockTitle: String,
        lockMessage: String,
        telegramButtonText: String
    ) {
        viewModelScope.launch {
            _adminStatusMessage.value = "Unlocking app in Firebase..."
            val res = coordinator.triggerAdminUnlockApp(
                telegramUrl = telegramUrl,
                lockTitle = lockTitle,
                lockMessage = lockMessage,
                telegramButtonText = telegramButtonText
            )
            if (res.isSuccess) {
                _adminStatusMessage.value = "SUCCESS: App unlocked and restored for all users."
            } else {
                _adminStatusMessage.value =
                    "ERROR: ${res.exceptionOrNull()?.message ?: "Failed to unlock app."}"
            }
        }
    }

    fun setAdminConsoleVisible(visible: Boolean) {
        if (visible && !coordinator.canAccessAdminPanel.value) {
            _isAdminConsoleVisible.value = false
            coordinator.setAdminConsoleActive(false)
            return
        }
        _isAdminConsoleVisible.value = visible
        coordinator.setAdminConsoleActive(visible)
    }

    fun onFilePicked(uri: Uri?) {
        if (uri != null) {
            coordinator.onFileSelectedFromSaf(uri)
        }
    }

    fun onDestinationPathChanged(newPath: String) {
        coordinator.updateDestinationPath(newPath)
    }

    fun validateDestinationPath() {
        coordinator.triggerValidateDestinationFromUi()
    }

    fun connectShizuku() {
        coordinator.connectShizuku()
    }

    fun setRootUserModeChoice(isRootUser: Boolean) {
        coordinator.setRootUserModeChoice(isRootUser)
    }

    fun showRootUserPrompt() {
        coordinator.showRootUserPromptDialog()
    }

    fun dismissRootUserPrompt() {
        coordinator.dismissRootUserPromptDialog()
    }

    fun openShizukuApp(): Boolean {
        return coordinator.shizukuController.openShizukuManagerApp()
    }

    fun setConfigFileNow() {
        coordinator.setConfigFileNow()
    }

    fun pasteConfigFileNow() {
        coordinator.copyNowFromDashboard()
    }

    fun deleteConfigFileNow() {
        coordinator.stopServiceFromUserPanel()
        coordinator.deleteDestinationFileNow()
    }

    fun copyNow() {
        coordinator.copyNowFromDashboard()
    }

    fun onStartButtonClicked(onNeedsOverlayPermission: () -> Unit) {
        coordinator.startAuthorizedServiceAndOpenOverlay(onNeedsOverlayPermission)
    }

    fun onStopButtonClicked(confirmFirst: Boolean = false) {
        coordinator.stopServiceFromUserPanel(confirmFirst = confirmFirst)
    }

    fun updateGameUidInput(raw: String) {
        coordinator.updateGameUidInput(raw)
    }

    fun submitGameUid(rawUid: String = coordinator.enteredGameUid.value) {
        coordinator.submitGameUid(rawUid)
    }

    fun clearTerminalLogs() {
        coordinator.clearTerminalLogs()
    }

    fun setOverlaySwitchFromDashboard(turnOn: Boolean) {
        coordinator.setOverlaySwitch(turnOn = turnOn, triggeredFromOverlay = false)
    }

    fun toggleFloatingOverlayWindow(enable: Boolean) {
        val context = getApplication<Application>()
        if (enable) {
            if (coordinator.canDrawOverlays()) {
                coordinator.setOverlayDisplayMode(OverlayDisplayMode.EXPANDED)
                ApexOverlayService.startOverlay(context)
            }
        } else {
            ApexOverlayService.stopOverlay(context)
        }
    }

    fun setOverlayDisplayMode(mode: OverlayDisplayMode) {
        coordinator.setOverlayDisplayMode(mode)
    }

    fun clearExitAppSignal() {
        coordinator.clearExitAppSignal()
    }

    fun updateSettings(transform: (ApexSettings) -> ApexSettings) {
        coordinator.updateSettings(transform)
    }

    fun confirmPendingDialog() {
        coordinator.confirmPendingAction()
    }

    fun cancelPendingDialog() {
        coordinator.cancelPendingAction()
    }

    fun requestManualDeleteManagedCopy() {
        coordinator.requestManualDeleteOfManagedFile()
    }

    fun clearOperationHistory() {
        coordinator.clearHistoryLog()
    }

    fun openPackagePicker() {
        _isPackagePickerVisible.value = true
        viewModelScope.launch {
            _installedPackages.value = coordinator.loadInstalledPackages()
        }
    }

    fun closePackagePicker() {
        _isPackagePickerVisible.value = false
    }

    fun selectPackagePath(path: String) {
        coordinator.updateDestinationPath(path)
        _isPackagePickerVisible.value = false
        coordinator.triggerValidateDestinationFromUi()
    }

    fun setSetupGuideVisible(visible: Boolean) {
        _isSetupGuideVisible.value = visible
    }

    fun runFirebaseDiagnostics() {
        coordinator.runFirebaseDiagnostics()
    }

    fun refreshAuthToken() {
        viewModelScope.launch {
            coordinator.remoteControlRepository?.refreshAuthToken()
            coordinator.runFirebaseDiagnostics()
        }
    }

    fun signOutAuth() {
        coordinator.remoteControlRepository?.signOutAuth()
        coordinator.runFirebaseDiagnostics()
    }

    fun setRemoteAppLock(isLocked: Boolean, message: String = "App is locked by Administrator.") {
        viewModelScope.launch {
            val ok = coordinator.setRemoteAppLock(isLocked, message)
            _adminStatusMessage.value = if (ok) {
                if (isLocked) "Application locked remotely." else "Application unlocked remotely."
            } else {
                "Failed to update application lock state in Firebase."
            }
        }
    }

    fun updateCommonAccessKey(newKey: String) {
        viewModelScope.launch {
            val ok = coordinator.updateCommonAccessKey(newKey)
            _adminStatusMessage.value = if (ok) {
                "Common access key updated successfully."
            } else {
                "Failed to update common access key."
            }
        }
    }

    fun setDeviceLockStatus(deviceId: String, isLocked: Boolean) {
        viewModelScope.launch {
            val ok = coordinator.setDeviceLockStatus(deviceId, isLocked)
            _adminStatusMessage.value = if (ok) {
                if (isLocked) "Device access revoked." else "Device access authorized."
            } else {
                "Failed to update device status."
            }
        }
    }

    fun refreshFirebaseUsageStats() {
        coordinator.refreshFirebaseUsageStats()
    }

    fun refreshManagedDevicesList() {
        coordinator.refreshManagedDevicesList()
    }

    fun updateAdminUidRequestStatus(
        requestId: String,
        status: UidRequestStatus,
        note: String = ""
    ) {
        viewModelScope.launch {
            _adminStatusMessage.value = "Updating UID request ${requestId.take(10)} to ${status.label}..."
            val res = coordinator.updateAdminUidRequestStatus(requestId, status, note)
            _adminStatusMessage.value = if (res.isSuccess) {
                "UID Request updated to ${status.label}."
            } else {
                "UID UPDATE ERROR: ${res.exceptionOrNull()?.message ?: "Failed to update UID request"}"
            }
        }
    }

    fun reactivate90HourSession() {
        viewModelScope.launch {
            _adminStatusMessage.value = "Resetting 3-day (72-hour) per-device update window..."
            val res = coordinator.reactivate90HourSession()
            _adminStatusMessage.value = if (res.isSuccess) {
                "3-DAY (72H) SESSION REACTIVATED: App unlocked and 72h device countdown reset."
            } else {
                "REACTIVATION ERROR: ${res.exceptionOrNull()?.message ?: "Failed to reactivate 3-day session"}"
            }
        }
    }
}

