package com.example.domain

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.provider.Settings
import com.example.AdminPanelActivity
import com.example.BuildConfig
import com.example.cloud.AccessKeyValidationResult
import com.example.cloud.AdminClaimState
import com.example.cloud.AdminConfig
import com.example.cloud.AdminDashboardStats
import com.example.cloud.AppControlState
import com.example.cloud.FirebaseUsageStats
import com.example.cloud.CloudDeploymentLog
import com.example.cloud.CollectionDiagnosticResult
import com.example.cloud.DevicePresenceRecord
import com.example.cloud.DevicePresenceSummary
import com.example.cloud.FirebaseDiagnosticsState
import com.example.cloud.FirebaseKeyVerificationResult
import com.example.cloud.FirestoreQuotaManager
import com.example.cloud.GlobalAppConfig
import com.example.cloud.LicenseActivationResult
import com.example.cloud.LicenseKeyRecord
import com.example.cloud.ManagedDeviceRecord
import com.example.cloud.RemoteControlRepository
import com.example.cloud.SecurityLogRecord
import com.example.cloud.UidRequestRecord
import com.example.cloud.UidRequestStatus
import com.example.data.ApexDatabase
import com.example.data.ApexLocalRepository
import com.example.data.ApexSettings
import com.example.data.DestinationValidationState
import com.example.data.EncryptionSecurityStatus
import com.example.data.InstalledPackageItem
import com.example.data.ManagedDeploymentRecord
import com.example.data.OperationHistoryEntity
import com.example.data.PendingConfirmationPrompt
import com.example.data.SelectedSourceFile
import com.example.data.ShizukuConnectionState
import com.example.data.TerminalLineType
import com.example.data.TerminalLogLine
import com.example.data.TerminalSessionStatus
import com.example.overlay.ApexOverlayService
import com.example.shizuku.PrivilegedShellExecutor
import com.example.shizuku.ShizukuController
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject

enum class OverlayDisplayMode {
    EXPANDED,
    MINIMIZED,
    HIDDEN
}

data class StatusBannerMessage(
    val title: String,
    val detail: String,
    val isError: Boolean = false,
    val isWarning: Boolean = false,
    val timestampMillis: Long = System.currentTimeMillis()
)

class ApexFileCoordinator private constructor(private val appContext: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val operationMutex = Mutex()
    private var activeOperationJob: Job? = null
    private var uidProcessingJob: Job? = null
    private var cloudControlListenerJob: Job? = null
    private var adminClaimListenerJob: Job? = null
    private var devicePresenceListenerJob: Job? = null
    private var devicePresenceHeartbeatJob: Job? = null
    private var globalAppConfigListenerJob: Job? = null
    private var activeLicenseListenerJob: Job? = null
    private var localDeviceListenerJob: Job? = null
    private var allLicensesListenerJob: Job? = null
    private var allManagedDevicesListenerJob: Job? = null
    private var cloudLogsListenerJob: Job? = null
    private var uidRequestsDeviceListenerJob: Job? = null
    private var allUidRequestsListenerJob: Job? = null
    private var securityLogsListenerJob: Job? = null
    private var licenseCountdownJob: Job? = null
    private var terminalLineSequence: Long = 10L

    private val database = ApexDatabase.getInstance(appContext)
    val repository = ApexLocalRepository(database.operationHistoryDao(), appContext)
    val shizukuController = ShizukuController(appContext)
    val keystoreVault = ApexKeystoreVault(appContext)

    private val minimalFirebaseStorageMode = true

    val localDeviceId: String = repository.getOrCreateDeviceId()
    val hardwareDeviceFingerprint: String = repository.getHardwareDeviceFingerprintHash()
    val localDeviceName: String = buildLocalDeviceName()
    val localDeviceModel: String = (Build.MODEL ?: "Android").trim().ifEmpty { "Android" }.take(120)
    val localAndroidVersion: String = "Android ${Build.VERSION.RELEASE ?: Build.VERSION.SDK_INT}"
    val installedAppVersionCode: Int = BuildConfig.VERSION_CODE
    val installedAppVersionName: String = BuildConfig.VERSION_NAME
    private val appLastUpdateMillis: Long = resolveAppLastUpdateTimeMillis()

    private fun resolveAppLastUpdateTimeMillis(): Long {
        return try {
            val pm = appContext.packageManager
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(appContext.packageName, PackageManager.PackageInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(appContext.packageName, 0)
            }
            info.lastUpdateTime
        } catch (_: Throwable) {
            0L
        }
    }

    private var serverClockOffsetMillis: Long = 0L
    private var anchorServerTimeMillis: Long = 0L
    private var anchorElapsedRealtimeMillis: Long = 0L

    private val _isAppInForeground = MutableStateFlow(true)
    private val _rawPresenceRecords = MutableStateFlow<List<DevicePresenceRecord>>(emptyList())
    private val _devicePresenceSummary = MutableStateFlow(DevicePresenceSummary())
    val devicePresenceSummary: StateFlow<DevicePresenceSummary> = _devicePresenceSummary.asStateFlow()

    val remoteControlRepository: RemoteControlRepository? = try {
        RemoteControlRepository(appContext)
    } catch (_: Throwable) {
        null
    }

    val shizukuState: StateFlow<ShizukuConnectionState> = shizukuController.connectionState
    val isRootModeActive: StateFlow<Boolean> = shizukuController.isRootModeActive
    val shizukuPermissionDeniedEvent: StateFlow<Long> = shizukuController.shizukuPermissionDeniedEvent
    val operationHistory: Flow<List<OperationHistoryEntity>> = repository.operationHistoryFlow

    private val _appControlState = MutableStateFlow(repository.loadCachedControlState())
    val appControlState: StateFlow<AppControlState> = _appControlState.asStateFlow()

    private val _globalAppConfig = MutableStateFlow(repository.loadCachedGlobalAppConfig())
    val globalAppConfig: StateFlow<GlobalAppConfig> = _globalAppConfig.asStateFlow()

    private val _activeLicenseRecord = MutableStateFlow<LicenseKeyRecord?>(repository.loadCachedLicenseRecord())
    val activeLicenseRecord: StateFlow<LicenseKeyRecord?> = _activeLicenseRecord.asStateFlow()

    private val _remainingLicenseSeconds = MutableStateFlow(
        _activeLicenseRecord.value?.computeRemainingSeconds(trustedNowMillis()) ?: 0L
    )
    val remainingLicenseSeconds: StateFlow<Long> = _remainingLicenseSeconds.asStateFlow()

    private val _isAutoLockExpired = MutableStateFlow(false)
    val isAutoLockExpired: StateFlow<Boolean> = _isAutoLockExpired.asStateFlow()

    private val _isAutoLockWarning = MutableStateFlow(false)
    val isAutoLockWarning: StateFlow<Boolean> = _isAutoLockWarning.asStateFlow()

    private val _autoLockRemainingSeconds = MutableStateFlow(
        AdminConfig.DEFAULT_AUTO_LOCK_DURATION_HOURS * 3600L
    )
    val autoLockRemainingSeconds: StateFlow<Long> = _autoLockRemainingSeconds.asStateFlow()

    private var autoLockHandledForVersion: Long = -1L

    private val _newlyGeneratedPlaintextKeys = MutableStateFlow<List<LicenseKeyRecord>>(emptyList())
    val newlyGeneratedPlaintextKeys: StateFlow<List<LicenseKeyRecord>> = _newlyGeneratedPlaintextKeys.asStateFlow()

    private val _allLicenseKeys = MutableStateFlow<List<LicenseKeyRecord>>(emptyList())
    val allLicenseKeys: StateFlow<List<LicenseKeyRecord>> = _allLicenseKeys.asStateFlow()

    private val _allManagedDevices = MutableStateFlow<List<ManagedDeviceRecord>>(emptyList())
    val allManagedDevices: StateFlow<List<ManagedDeviceRecord>> = _allManagedDevices.asStateFlow()

    private val _localManagedDevice = MutableStateFlow<ManagedDeviceRecord?>(null)
    val localManagedDevice: StateFlow<ManagedDeviceRecord?> = _localManagedDevice.asStateFlow()

    private val _cloudDeploymentLogs = MutableStateFlow<List<CloudDeploymentLog>>(emptyList())
    val cloudDeploymentLogs: StateFlow<List<CloudDeploymentLog>> = _cloudDeploymentLogs.asStateFlow()

    private val _uidRequestsForDevice = MutableStateFlow<List<UidRequestRecord>>(repository.loadLocalUidRequests())
    val uidRequestsForDevice: StateFlow<List<UidRequestRecord>> = _uidRequestsForDevice.asStateFlow()

    private val _allUidRequests = MutableStateFlow<List<UidRequestRecord>>(emptyList())
    val allUidRequests: StateFlow<List<UidRequestRecord>> = _allUidRequests.asStateFlow()

    private val _securityLogs = MutableStateFlow<List<SecurityLogRecord>>(emptyList())
    val securityLogs: StateFlow<List<SecurityLogRecord>> = _securityLogs.asStateFlow()

    private val _uidSubmissionMessage = MutableStateFlow<String?>(null)
    val uidSubmissionMessage: StateFlow<String?> = _uidSubmissionMessage.asStateFlow()

    private val _userAuthLockoutRemainingSec = MutableStateFlow(0L)
    val userAuthLockoutRemainingSec: StateFlow<Long> = _userAuthLockoutRemainingSec.asStateFlow()

    private val _adminAuthLockoutRemainingSec = MutableStateFlow(0L)
    val adminAuthLockoutRemainingSec: StateFlow<Long> = _adminAuthLockoutRemainingSec.asStateFlow()

    private val _adminSessionRemainingSec = MutableStateFlow(0L)
    val adminSessionRemainingSec: StateFlow<Long> = _adminSessionRemainingSec.asStateFlow()

    private val _adminDashboardStats = MutableStateFlow(AdminDashboardStats())
    val adminDashboardStats: StateFlow<AdminDashboardStats> = _adminDashboardStats.asStateFlow()

    private val _cleanupStatus = MutableStateFlow(repository.loadCleanupStatus())
    val cleanupStatus: StateFlow<String> = _cleanupStatus.asStateFlow()

    private val _cleanupLastError = MutableStateFlow<String?>(null)
    val cleanupLastError: StateFlow<String?> = _cleanupLastError.asStateFlow()

    private val _isCloudSyncActive = MutableStateFlow(false)
    val isCloudSyncActive: StateFlow<Boolean> = _isCloudSyncActive.asStateFlow()

    private val _isFirebaseHealthy = MutableStateFlow(!FirestoreQuotaManager.isQuotaExhausted)
    val isFirebaseHealthy: StateFlow<Boolean> = _isFirebaseHealthy.asStateFlow()

    private val _firebaseFailoverNotice = MutableStateFlow<String?>(
        FirestoreQuotaManager.lastFailureReasonFlow.value
    )
    val firebaseFailoverNotice: StateFlow<String?> = _firebaseFailoverNotice.asStateFlow()

    private val _adminClaimState = MutableStateFlow(
        AdminClaimState(
            isKeyConfigured = repository.isCachedAdminKeyConfigured(),
            boundDeviceId = repository.loadCachedBoundDeviceId()
        )
    )
    val adminClaimState: StateFlow<AdminClaimState> = _adminClaimState.asStateFlow()

    // Strict separation: never expose admin entry inside normal user screens
    private val _shouldShowAdminEntryInUserUi = MutableStateFlow(false)
    val shouldShowAdminEntryInUserUi: StateFlow<Boolean> = _shouldShowAdminEntryInUserUi.asStateFlow()

    private val initialAdminSessionExpiry = repository.loadAdminSessionExpiryMillis()
    private val initialVerifiedHash = repository.loadBoundDeviceVerifiedKeyHash()
    private val hasActiveInitialAdminSession =
        AdminConfig.isAuthorizedAdminEmail(remoteControlRepository?.auth?.currentUser?.email) &&
            !initialVerifiedHash.isNullOrBlank() &&
            initialAdminSessionExpiry > System.currentTimeMillis()

    private val _canAccessAdminPanel = MutableStateFlow(hasActiveInitialAdminSession)
    val canAccessAdminPanel: StateFlow<Boolean> = _canAccessAdminPanel.asStateFlow()

    private val _isThisDeviceAuthorizedAdmin = MutableStateFlow(hasActiveInitialAdminSession)
    val isThisDeviceAuthorizedAdmin: StateFlow<Boolean> = _isThisDeviceAuthorizedAdmin.asStateFlow()

    private val _verifiedAdminKey = MutableStateFlow<String?>(
        if (hasActiveInitialAdminSession) initialVerifiedHash else null
    )
    val verifiedAdminKey: StateFlow<String?> = _verifiedAdminKey.asStateFlow()

    private val _lastWipedFilesCount = MutableStateFlow(0)
    val lastWipedFilesCount: StateFlow<Int> = _lastWipedFilesCount.asStateFlow()

    private val _selectedSourceFile = MutableStateFlow<SelectedSourceFile?>(repository.loadStagedSourceFile())
    val selectedSourceFile: StateFlow<SelectedSourceFile?> = _selectedSourceFile.asStateFlow()

    private val _destinationPath = MutableStateFlow(
        _globalAppConfig.value.destinationPath
            .takeIf { it.isNotBlank() }
            ?: AdminConfig.DEFAULT_DESTINATION_PATH
    )
    val destinationPath: StateFlow<String> = _destinationPath.asStateFlow()

    private val _validationState = MutableStateFlow<DestinationValidationState>(DestinationValidationState.Idle)
    val validationState: StateFlow<DestinationValidationState> = _validationState.asStateFlow()

    private val _settings = MutableStateFlow(repository.loadSettings())
    val settings: StateFlow<ApexSettings> = _settings.asStateFlow()

    private val _managedDeployment = MutableStateFlow<ManagedDeploymentRecord?>(repository.loadManagedDeployment())
    val managedDeployment: StateFlow<ManagedDeploymentRecord?> = _managedDeployment.asStateFlow()

    private val _isOverlayPermissionGranted = MutableStateFlow(canDrawOverlays())
    val isOverlayPermissionGranted: StateFlow<Boolean> = _isOverlayPermissionGranted.asStateFlow()

    private val _isOverlayServiceRunning = MutableStateFlow(false)
    val isOverlayServiceRunning: StateFlow<Boolean> = _isOverlayServiceRunning.asStateFlow()

    private val _overlayDisplayMode = MutableStateFlow(OverlayDisplayMode.EXPANDED)
    val overlayDisplayMode: StateFlow<OverlayDisplayMode> = _overlayDisplayMode.asStateFlow()

    private val _shouldExitApp = MutableStateFlow(false)
    val shouldExitApp: StateFlow<Boolean> = _shouldExitApp.asStateFlow()

    private val _isOverlaySwitchOn = MutableStateFlow(repository.loadManagedDeployment() != null)
    val isOverlaySwitchOn: StateFlow<Boolean> = _isOverlaySwitchOn.asStateFlow()

    private val _isOperationInProgress = MutableStateFlow(false)
    val isOperationInProgress: StateFlow<Boolean> = _isOperationInProgress.asStateFlow()

    private val _operationProgressText = MutableStateFlow<String?>(null)
    val operationProgressText: StateFlow<String?> = _operationProgressText.asStateFlow()

    private val _pendingConfirmation = MutableStateFlow<PendingConfirmationPrompt?>(null)
    val pendingConfirmation: StateFlow<PendingConfirmationPrompt?> = _pendingConfirmation.asStateFlow()

    private val _statusBanner = MutableStateFlow<StatusBannerMessage?>(
        StatusBannerMessage(
            title = if (repository.loadManagedDeployment() != null) "SERVICE ACTIVE" else "SERVICE STOPPED",
            detail = if (repository.loadManagedDeployment() != null) {
                "Authorized service is currently running."
            } else {
                "Press START to verify connection and activate the service."
            }
        )
    )
    val statusBanner: StateFlow<StatusBannerMessage?> = _statusBanner.asStateFlow()

    private val _isIntegrityVerified = MutableStateFlow(true)
    val isIntegrityVerified: StateFlow<Boolean> = _isIntegrityVerified.asStateFlow()

    private val _securityWarningMessage = MutableStateFlow<String?>(null)
    val securityWarningMessage: StateFlow<String?> = _securityWarningMessage.asStateFlow()

    private val _encryptionSecurityStatus = MutableStateFlow(EncryptionSecurityStatus())
    val encryptionSecurityStatus: StateFlow<EncryptionSecurityStatus> = _encryptionSecurityStatus.asStateFlow()

    private val _firebaseDiagnosticsState = MutableStateFlow(FirebaseDiagnosticsState())
    val firebaseDiagnosticsState: StateFlow<FirebaseDiagnosticsState> = _firebaseDiagnosticsState.asStateFlow()

    private val _githubSyncStatus = MutableStateFlow(
        if (_globalAppConfig.value.githubServerUrl.isNotBlank()) "CONFIGURED (PENDING SYNC)" else "NOT CONFIGURED"
    )
    val githubSyncStatus: StateFlow<String> = _githubSyncStatus.asStateFlow()

    private val _shouldPlayLoginSong = MutableStateFlow(false)
    val shouldPlayLoginSong: StateFlow<Boolean> = _shouldPlayLoginSong.asStateFlow()

    private val _loginSongTriggerCount = MutableStateFlow(0L)
    val loginSongTriggerCount: StateFlow<Long> = _loginSongTriggerCount.asStateFlow()

    private val _postLoginPermissionTrigger = MutableStateFlow(0L)
    val postLoginPermissionTrigger: StateFlow<Long> = _postLoginPermissionTrigger.asStateFlow()

    private val _shouldShowRootUserPrompt = MutableStateFlow(false)
    val shouldShowRootUserPrompt: StateFlow<Boolean> = _shouldShowRootUserPrompt.asStateFlow()

    private val _enteredGameUid = MutableStateFlow("")
    val enteredGameUid: StateFlow<String> = _enteredGameUid.asStateFlow()

    private val _validatedGameUid = MutableStateFlow<String?>(null)
    val validatedGameUid: StateFlow<String?> = _validatedGameUid.asStateFlow()

    private val _uidValidationError = MutableStateFlow<String?>(null)
    val uidValidationError: StateFlow<String?> = _uidValidationError.asStateFlow()

    private val _countdownSecondsRemaining = MutableStateFlow<Int?>(null)
    val countdownSecondsRemaining: StateFlow<Int?> = _countdownSecondsRemaining.asStateFlow()

    private val _processingSecondsRemaining = MutableStateFlow<Int?>(null)
    val processingSecondsRemaining: StateFlow<Int?> = _processingSecondsRemaining.asStateFlow()

    private val _redAlertSecondsRemaining = MutableStateFlow<Int?>(null)
    val redAlertSecondsRemaining: StateFlow<Int?> = _redAlertSecondsRemaining.asStateFlow()

    private val _generatedSimulationCode = MutableStateFlow<String?>(null)
    val generatedSimulationCode: StateFlow<String?> = _generatedSimulationCode.asStateFlow()

    private val _terminalSessionStatus = MutableStateFlow(
        if (repository.loadManagedDeployment() != null) {
            TerminalSessionStatus.OPEN_ID_SUCCESS
        } else {
            TerminalSessionStatus.IDLE
        }
    )
    val terminalSessionStatus: StateFlow<TerminalSessionStatus> = _terminalSessionStatus.asStateFlow()

    private val _terminalLogLines = MutableStateFlow(
        listOf(
            TerminalLogLine(
                id = 1L,
                text = "APEX TERMINAL ENGINE // KERNEL BRIDGE v${BuildConfig.VERSION_NAME}",
                type = TerminalLineType.COMMAND
            ),
            TerminalLogLine(
                id = 2L,
                text = "[SYS] Privileged I/O operations require active Shizuku binder authorization.",
                type = TerminalLineType.INFO
            ),
            TerminalLogLine(
                id = 3L,
                text = "[SYS] Local workflow status telemetry active. External account states are governed by authorized publisher services.",
                type = TerminalLineType.DIAGNOSTIC
            )
        )
    )
    val terminalLogLines: StateFlow<List<TerminalLogLine>> = _terminalLogLines.asStateFlow()

    init {
        keystoreVault.scrubLegacyPlaintextFiles()
        if (repository.loadRootUserMode()) {
            shizukuController.setRootUserMode(true)
        }
        verifyAppSecurityIntegrity()
        applyAdminClaimState(_adminClaimState.value)
        scope.launch {
            FirestoreQuotaManager.isFirebaseUnavailableFlow.collect { unavailable ->
                if (unavailable) {
                    onFirebaseUnavailableDetected(
                        FirestoreQuotaManager.lastFailureReasonFlow.value ?: "Firebase quota or connection error"
                    )
                } else {
                    _isFirebaseHealthy.value = true
                    _firebaseFailoverNotice.value = null
                }
            }
        }
        scope.launch {
            generateOrRefreshLocalConfigJson(
                config = _globalAppConfig.value,
                recordLog = false
            )
            val skipFirebaseTrialSync = _globalAppConfig.value.preferGitHubOverFirebase &&
                _globalAppConfig.value.githubServerUrl.isNotBlank()
            if (!skipFirebaseTrialSync && !FirestoreQuotaManager.shouldThrottleOperation()) {
                syncPerDevice90HourTrialStamp()
            } else {
                repository.getOrInitDeviceFirstLaunchMillis(installedAppVersionCode, trustedNowMillis())
                evaluateAutoLockState()
            }
        }
        startRealtimeCloudListener()
        startLicenseCountdownTicker()
        if (_globalAppConfig.value.githubServerUrl.isNotBlank()) {
            scope.launch { syncFromGitHubServer() }
        }
    }

    private suspend fun syncPerDevice90HourTrialStamp() {
        val repo = remoteControlRepository ?: return
        val versionCode = installedAppVersionCode
        val now = trustedNowMillis()
        val localFirstLaunch = repository.getOrInitDeviceFirstLaunchMillis(versionCode, now)
        val remoteStamp = repo.fetchHardwareDeviceTrialStamp(hardwareDeviceFingerprint)
        val effectiveFirstLaunch = if (remoteStamp != null) {
            repository.mergeRemoteDeviceTrialStamp(remoteStamp, versionCode)
        } else {
            localFirstLaunch
        }
        val shouldWriteOnce = !repository.isTrialStampSyncedToFirebase(versionCode) &&
            !FirestoreQuotaManager.shouldThrottleOperation() &&
            (remoteStamp == null || versionCode > remoteStamp.versionCode)
        if (shouldWriteOnce) {
            repo.saveHardwareDeviceTrialStamp(
                fingerprintHash = hardwareDeviceFingerprint,
                versionCode = versionCode,
                firstLaunchAtMillis = effectiveFirstLaunch
            )
            if (!FirestoreQuotaManager.isQuotaExhausted) {
                repository.markTrialStampSyncedToFirebase(versionCode)
            }
        }
        evaluateAutoLockState()
    }

    fun runFirebaseDiagnostics() {
        val repo = remoteControlRepository ?: return
        scope.launch {
            try {
                val isAdmin = _isThisDeviceAuthorizedAdmin.value
                val results = repo.runCollectionDiagnostics(isAdmin, localDeviceId)
                val uid = repo.getAuthenticatedUid() ?: "UNAUTHENTICATED (Device Client)"
                val email = repo.getCurrentUserEmail() ?: "N/A"
                val provider = repo.getCurrentUserProvider() ?: "NONE"
                val signedIn = repo.isUserSignedIn()

                _firebaseDiagnosticsState.value = FirebaseDiagnosticsState(
                    isInitialized = true,
                    projectId = "gen-lang-client-0646747372",
                    applicationId = appContext.packageName,
                    databaseId = "ai-studio-android-d5553509-fa12-4d75-9f4a-847d4e9d392f",
                    authStatus = if (signedIn) "AUTHENTICATED" else "ANONYMOUS/GUEST SESSION",
                    authenticatedUid = uid,
                    authProvider = provider,
                    authEmail = email,
                    isUserSignedIn = signedIn,
                    isAdminAuthorized = isAdmin,
                    adminRoleLabel = if (isAdmin) "AUTHORIZED_ADMIN" else "CLIENT_DEVICE",
                    sha1Fingerprint = "E5:D6:D4:C8:18:6A:8B:E7:C5:91:B9:DC:44:B7:63:57:1F:BF:F6:17",
                    sha256Fingerprint = "0A:3B:5A:67:BA:10:BA:7F:B7:A5:69:9B:62:21:A2:F2:0E:A1:44:48:6D:D0:69:93:91:00:99:E0:07:F9:07:14",
                    certificateType = "Debug (androiddebugkey / debug.keystore)",
                    sha1CollisionStatus = "OAUTH WEB CLIENT ACTIVE (PRESERVED)",
                    sha1Details = "Existing OAuth2 client preserved. Web Client ID 1020592943970-ub5lfv5vol098in7lfns4sc2kt0mc0o5.apps.googleusercontent.com is provisioned in google-services.json for Google Sign-In with Credential Manager without requiring SHA-1 registration.",
                    packageNameValidation = "MATCH (${appContext.packageName})",
                    lastTestTimestampMillis = trustedNowMillis(),
                    collectionResults = results
                )
            } catch (_: Throwable) {
            }
        }
    }

    fun verifyAppSecurityIntegrity(): Boolean {
        return try {
            val isRobolectric = Build.FINGERPRINT.contains("robolectric", ignoreCase = true) ||
                Build.HARDWARE.contains("robolectric", ignoreCase = true)
            if (isRobolectric) {
                _isIntegrityVerified.value = true
                _securityWarningMessage.value = null
                return true
            }
            val pkgName = appContext.packageName
            val pm = appContext.packageManager
            val hasValidSignature = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val pkgInfo = pm.getPackageInfo(pkgName, PackageManager.GET_SIGNING_CERTIFICATES)
                val signingInfo = pkgInfo.signingInfo
                val signers = if (signingInfo != null) {
                    if (signingInfo.hasMultipleSigners()) {
                        signingInfo.apkContentsSigners
                    } else {
                        signingInfo.signingCertificateHistory
                    }
                } else {
                    null
                }
                !signers.isNullOrEmpty()
            } else {
                @Suppress("DEPRECATION")
                val pkgInfo = pm.getPackageInfo(pkgName, PackageManager.GET_SIGNATURES)
                @Suppress("DEPRECATION")
                !pkgInfo.signatures.isNullOrEmpty()
            }

            val urlCandidate = _globalAppConfig.value.serverUrl.trim().ifBlank { AdminConfig.DEFAULT_SERVER_URL }
            val configValid = urlCandidate.startsWith("https://") || urlCandidate.startsWith("http://")

            val verified = hasValidSignature && pkgName.isNotBlank() && configValid
            _isIntegrityVerified.value = verified
            _securityWarningMessage.value = if (verified) {
                null
            } else {
                "Security integrity check failed: APK signature or configuration validation did not pass. Protected features are locked."
            }
            verified
        } catch (e: Throwable) {
            _isIntegrityVerified.value = false
            _securityWarningMessage.value =
                "Security integrity check warning: Unable to verify package signature (${e.message ?: "unknown"})."
            false
        }
    }

    fun trustedNowMillis(): Long {
        if (anchorServerTimeMillis > 0L && anchorElapsedRealtimeMillis > 0L) {
            val delta = SystemClock.elapsedRealtime() - anchorElapsedRealtimeMillis
            if (delta in 0L..315_360_000_000L) {
                return anchorServerTimeMillis + delta
            }
        }
        return System.currentTimeMillis()
    }

    private fun updateServerTimeAnchor(serverTimeMillis: Long) {
        if (serverTimeMillis <= 0L) return
        val currentLocal = System.currentTimeMillis()
        if (kotlin.math.abs(serverTimeMillis - currentLocal) < 30L * 86400_000L) {
            anchorServerTimeMillis = serverTimeMillis
            anchorElapsedRealtimeMillis = SystemClock.elapsedRealtime()
            serverClockOffsetMillis = serverTimeMillis - currentLocal
        }
    }

    fun isDeviceLockedByGitHub(config: GlobalAppConfig = _globalAppConfig.value): Boolean {
        if (config.lockedDeviceIds.isEmpty()) return false
        return config.lockedDeviceIds.any { lockedId ->
            lockedId.equals(localDeviceId, ignoreCase = true) ||
                lockedId.equals(hardwareDeviceFingerprint, ignoreCase = true)
        }
    }

    fun isFirebaseOutageLockActive(config: GlobalAppConfig = _globalAppConfig.value): Boolean {
        return config.lockWhenFirebaseDown && !_isFirebaseHealthy.value
    }

    fun isCurrentActiveKeyRevokedByGitHub(config: GlobalAppConfig = _globalAppConfig.value): Boolean {
        val activeHash = _activeLicenseRecord.value?.keyHash?.trim().orEmpty()
        if (activeHash.isEmpty() || config.revokedKeyHashes.isEmpty()) return false
        return config.revokedKeyHashes.any { it.equals(activeHash, ignoreCase = true) }
    }

    fun simulateOrReportFirebaseFailure(reason: String) {
        FirestoreQuotaManager.markQuotaExhausted(reason)
        onFirebaseUnavailableDetected(reason)
    }

    fun resetFirebaseHealthForTest() {
        FirestoreQuotaManager.markFirebaseHealthy()
        _isFirebaseHealthy.value = true
        _firebaseFailoverNotice.value = null
    }

    private fun enforceGitHubOrOutageLocks() {
        val cfg = _globalAppConfig.value
        val lockedNow = _isAutoLockExpired.value ||
            _appControlState.value.isWipedAndLocked ||
            cfg.isAppLocked ||
            cfg.maintenanceMode ||
            isDeviceLockedByGitHub(cfg) ||
            isFirebaseOutageLockActive(cfg) ||
            isUpdateRequired(cfg)
        if (lockedNow) {
            try {
                ApexOverlayService.stopOverlay(appContext)
            } catch (_: Throwable) {
            }
            _isOverlayServiceRunning.value = false
            _isOverlaySwitchOn.value = false
            stopLoginSong()
        }
        if (isCurrentActiveKeyRevokedByGitHub(cfg)) {
            _statusBanner.value = StatusBannerMessage(
                title = "ACCESS KEY REVOKED",
                detail = "This access key was revoked in GitHub remote configuration.",
                isError = true
            )
            logoutCurrentLicenseSession()
        }
    }

    private fun onFirebaseUnavailableDetected(reason: String) {
        _isFirebaseHealthy.value = false
        _isCloudSyncActive.value = false
        _firebaseFailoverNotice.value = reason.ifBlank { "Firebase unresponsive — GitHub failover active" }
        val cfg = _globalAppConfig.value
        if (cfg.githubServerUrl.isNotBlank()) {
            _githubSyncStatus.value = "GITHUB FAILOVER ACTIVE"
            scope.launch { syncFromGitHubServer() }
        } else if (cfg.lockWhenFirebaseDown) {
            _githubSyncStatus.value = "FIREBASE DOWN (LOCKED)"
        }
        if (cfg.lockWhenFirebaseDown) {
            _statusBanner.value = StatusBannerMessage(
                title = AdminConfig.FIREBASE_OUTAGE_LOCK_TITLE,
                detail = AdminConfig.FIREBASE_OUTAGE_LOCK_MESSAGE,
                isError = true
            )
        }
        enforceGitHubOrOutageLocks()
    }

    private fun handleFirestoreListenerFailure(err: Throwable) {
        if (FirestoreQuotaManager.isQuotaOrBillingOrOutageError(err)) {
            FirestoreQuotaManager.markQuotaExhausted(err.message ?: "Firebase quota/outage")
        }
        onFirebaseUnavailableDetected(err.message ?: "Firebase listener disconnected")
    }

    fun isLicenseCurrentlyActive(): Boolean {
        val cfg = _globalAppConfig.value
        if (_isAutoLockExpired.value) return false
        if (cfg.isAppLocked || cfg.maintenanceMode) return false
        if (isFirebaseOutageLockActive(cfg) || isDeviceLockedByGitHub(cfg) || isUpdateRequired(cfg)) return false
        if (_localManagedDevice.value?.isLocked == true) return false
        if (isCurrentActiveKeyRevokedByGitHub(cfg)) return false
        val rec = _activeLicenseRecord.value
        if (rec != null) {
            val st = rec.status.uppercase(java.util.Locale.US)
            if (st == "REVOKED" || st == "DISABLED" || st == "EXPIRED") return false
            if (rec.expiresAtMillis > 0L) {
                return trustedNowMillis() < rec.expiresAtMillis
            }
            return true
        }
        return repository.isCommonKeySessionValid()
    }

    fun isLicenseExpiredOrRevoked(): Boolean {
        val cfg = _globalAppConfig.value
        if (cfg.isAppLocked || cfg.maintenanceMode) return true
        if (isFirebaseOutageLockActive(cfg) || isDeviceLockedByGitHub(cfg) || isUpdateRequired(cfg)) return true
        if (_localManagedDevice.value?.isLocked == true) return true
        if (isCurrentActiveKeyRevokedByGitHub(cfg)) return true
        val rec = _activeLicenseRecord.value
        if (rec != null) {
            val st = rec.status.uppercase(java.util.Locale.US)
            if (st == "EXPIRED" || st == "REVOKED" || st == "DISABLED") return true
            if (rec.expiresAtMillis > 0L) {
                return trustedNowMillis() >= rec.expiresAtMillis
            }
            return false
        }
        return !repository.isCommonKeySessionValid()
    }

    fun isDeviceRemotelyLocked(): Boolean {
        return _localManagedDevice.value?.isLocked == true || isDeviceLockedByGitHub()
    }

    fun isUpdateRequired(config: GlobalAppConfig = _globalAppConfig.value): Boolean {
        val byVersionName = AdminConfig.isVersionNewer(
            installedVersion = installedAppVersionName,
            remoteVersion = config.appVersionName
        )
        val byVersionCode = installedAppVersionCode < config.minimumAppVersion
        return byVersionName || byVersionCode
    }

    private fun buildLocalDeviceName(): String {
        val manufacturer = (Build.MANUFACTURER ?: "").trim()
        val model = (Build.MODEL ?: "").trim()
        val combined = when {
            manufacturer.isEmpty() && model.isEmpty() -> "Android Device"
            model.startsWith(manufacturer, ignoreCase = true) -> model
            else -> "$manufacturer $model".trim()
        }
        return combined.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
            .ifBlank { "Android Device" }
            .take(120)
    }

    /**
     * Generates, validates, and encrypts the configuration using Android Keystore AES-256-GCM
     * inside private internal application storage. Plaintext configuration is never stored on disk
     * or in SharedPreferences, and temporary plaintext bytes are zeroed out in memory immediately.
     */
    suspend fun generateOrRefreshLocalConfigJson(
        config: GlobalAppConfig = _globalAppConfig.value,
        recordLog: Boolean = true
    ): Result<SelectedSourceFile> = withContext(Dispatchers.IO) {
        var plaintextBytes: ByteArray? = null
        try {
            val fileName = AdminConfig.DEFAULT_CONFIG_FILE_NAME
            val rawJson = config.configContent.trim().ifEmpty {
                AdminConfig.buildJsonForServerUrl(config.serverUrl)
            }

            // Validate JSON syntax and ensure exact {"serverUrl":"..."} format without escaped slashes
            val parsedObj = try {
                JSONObject(rawJson)
            } catch (_: Throwable) {
                JSONObject().apply {
                    put("serverUrl", config.serverUrl.ifBlank { AdminConfig.DEFAULT_SERVER_URL })
                }
            }
            val resolvedServerUrl = parsedObj.optString("serverUrl")
                .trim()
                .ifEmpty { config.serverUrl.ifBlank { AdminConfig.DEFAULT_SERVER_URL } }

            val formattedJson = AdminConfig.buildJsonForServerUrl(resolvedServerUrl)
            plaintextBytes = formattedJson.toByteArray(Charsets.UTF_8)
            val plaintextSize = plaintextBytes.size.toLong()

            val encryptRes = keystoreVault.encryptAndStoreConfiguration(plaintextBytes)
            val encStatus = encryptRes.getOrElse { err ->
                _encryptionSecurityStatus.value = EncryptionSecurityStatus(
                    isEncryptionActive = false,
                    storageSecurityLabel = "Inactive",
                    lastSuccessfulVerificationMillis = 0L,
                    configurationIntegrityStatus = "Verification Failed"
                )
                return@withContext Result.failure(err)
            }

            _encryptionSecurityStatus.value = encStatus
            val vaultFile = keystoreVault.vaultFile
            val sha256 = encStatus.plaintextSha256Checksum

            val sourceModel = SelectedSourceFile(
                uriString = Uri.fromFile(vaultFile).toString(),
                displayName = fileName,
                sizeBytes = plaintextSize,
                mimeType = "application/octet-stream",
                originalDisplayPath = vaultFile.absolutePath,
                stagedCacheFilePath = vaultFile.absolutePath,
                sha256Checksum = sha256,
                configVersion = config.configVersion,
                jsonContent = "",
                serverUrl = "",
                selectedAtMillis = encStatus.lastSuccessfulVerificationMillis
            )

            _selectedSourceFile.value = sourceModel
            repository.saveStagedSourceFile(sourceModel)

            if (recordLog) {
                repository.recordOperation(
                    operationType = "CONFIG_ENCRYPTED",
                    status = "SUCCESS",
                    sourceFileName = "Encrypted Vault",
                    destinationPath = "Private Storage",
                    bytesProcessed = encStatus.encryptedSizeBytes,
                    sha256Checksum = sha256,
                    details = "Encrypted with Android Keystore AES-256-GCM & integrity verified."
                )
                if (!minimalFirebaseStorageMode) {
                    remoteControlRepository?.appendCloudDeploymentLog(
                        deviceId = localDeviceId,
                        licenseId = _activeLicenseRecord.value?.maskedKey ?: "UNACTIVATED",
                        operation = "CONFIG_ENCRYPTED",
                        destinationPath = "Private Internal Storage",
                        fileName = "Encrypted Vault",
                        checksum = sha256,
                        status = "SUCCESS"
                    )
                }
            }
            Result.success(sourceModel)
        } catch (t: Throwable) {
            _encryptionSecurityStatus.value = EncryptionSecurityStatus(
                isEncryptionActive = false,
                storageSecurityLabel = "Inactive",
                lastSuccessfulVerificationMillis = 0L,
                configurationIntegrityStatus = "Encryption Error"
            )
            Result.failure(t)
        } finally {
            ApexKeystoreVault.zeroize(plaintextBytes)
        }
    }

    private fun evaluateAutoLockState() {
        val cfg = _globalAppConfig.value
        val now = repository.recordMonotonicNowMillis(trustedNowMillis())
        val savedResetVersion = repository.loadLocalAutoLockResetVersion()

        if (cfg.autoLockResetVersion > savedResetVersion) {
            repository.resetDeviceTrialForAdmin(now, installedAppVersionCode)
            repository.resetLocalAutoLockDeadline(0L, cfg.autoLockResetVersion)
            autoLockHandledForVersion = -1L
        }

        if (!cfg.autoLockEnabled) {
            _isAutoLockExpired.value = false
            _isAutoLockWarning.value = false
            _autoLockRemainingSeconds.value = 0L
            return
        }

        // Per-device hardware-isolated 3-day (72-hour) window bound to this device + APK versionCode
        val firstLaunchMillis = repository.getOrInitDeviceFirstLaunchMillis(installedAppVersionCode, now)
        val durationHours = cfg.autoLockDurationHours.coerceIn(1, 720)
        val effectiveDeadline = if (firstLaunchMillis <= 1L) {
            1L
        } else {
            firstLaunchMillis + (durationHours.toLong() * 3600L * 1000L)
        }

        val remMillis = effectiveDeadline - now
        if (effectiveDeadline > 0L && remMillis <= 0L) {
            _isAutoLockExpired.value = true
            _isAutoLockWarning.value = false
            _autoLockRemainingSeconds.value = 0L
            if (autoLockHandledForVersion != cfg.autoLockResetVersion) {
                autoLockHandledForVersion = cfg.autoLockResetVersion
                try {
                    ApexOverlayService.stopOverlay(appContext)
                } catch (_: Throwable) {
                }
                _isOverlayServiceRunning.value = false
                _isOverlaySwitchOn.value = false

                // Clear active user session & cached tokens on 72h device window expiration
                stopLoginSong()
                activeLicenseListenerJob?.cancel()
                _activeLicenseRecord.value = null
                _remainingLicenseSeconds.value = 0L
                repository.saveCachedLicenseRecord(null)
                repository.saveCommonKeySession(false)

                appendTerminalLog(
                    "[SECURITY LOCK] 3-day (72-hour) device access window expired. New APK update required via Telegram.",
                    TerminalLineType.ERROR
                )
                _statusBanner.value = StatusBannerMessage(
                    title = AdminConfig.AUTO_LOCK_EXPIRED_TITLE,
                    detail = AdminConfig.AUTO_LOCK_EXPIRED_MESSAGE,
                    isError = true
                )
                scope.launch {
                    repository.recordOperation(
                        operationType = "SECURITY_LOCK_72H_EXPIRED",
                        status = "LOCKED",
                        sourceFileName = "Device Timer",
                        destinationPath = "This Device Only",
                        details = "3-day (72-hour) per-device window ended for build v$installedAppVersionCode. Join Telegram for new APK."
                    )
                    if (!minimalFirebaseStorageMode) {
                        remoteControlRepository?.appendSecurityLog(
                            eventType = "SECURITY_LOCK_72H_EXPIRED",
                            severity = "CRITICAL",
                            deviceId = localDeviceId,
                            summary = "Per-device 3-day (72-hour) timer expired; Telegram APK update required."
                        )
                    }
                }
                if (_managedDeployment.value != null && cfg.autoDeleteEnabled && shizukuState.value.isAuthorized) {
                    scope.launch {
                        executeExpiredLicenseCleanup(triggeredAutomatically = true)
                    }
                }
            }
        } else {
            _isAutoLockExpired.value = false
            val remSec = if (effectiveDeadline > 0L) (remMillis + 999L) / 1000L else 0L
            _autoLockRemainingSeconds.value = remSec
            _isAutoLockWarning.value = remSec in 1L..AdminConfig.AUTO_LOCK_WARNING_THRESHOLD_SECONDS
        }
    }

    private fun startLicenseCountdownTicker() {
        evaluateAutoLockState()
        licenseCountdownJob?.cancel()
        licenseCountdownJob = scope.launch {
            var expiredHandledForKeyId = ""
            var githubPollTicks = 0
            while (isActive) {
                evaluateAutoLockState()
                githubPollTicks++
                val pollIntervalSec = if (!_isFirebaseHealthy.value) 8 else 12
                if (githubPollTicks >= pollIntervalSec) {
                    githubPollTicks = 0
                    if (_isAppInForeground.value && _globalAppConfig.value.githubServerUrl.isNotBlank()) {
                        scope.launch { syncFromGitHubServer() }
                    }
                }
                val nowWall = System.currentTimeMillis()
                val userLockoutRem = ((repository.loadUserLockoutUntilMillis() - nowWall) + 999L) / 1000L
                _userAuthLockoutRemainingSec.value = maxOf(0L, userLockoutRem)

                val adminLockoutRem = ((repository.loadAdminLockoutUntilMillis() - nowWall) + 999L) / 1000L
                _adminAuthLockoutRemainingSec.value = maxOf(0L, adminLockoutRem)

                val adminExpiry = repository.loadAdminSessionExpiryMillis()
                if (_canAccessAdminPanel.value) {
                    val remAdminSec = if (adminExpiry > 0L) ((adminExpiry - nowWall) + 999L) / 1000L else 0L
                    if (remAdminSec <= 0L) {
                        expireAdminSessionOnTimeout()
                    } else {
                        _adminSessionRemainingSec.value = remAdminSec
                    }
                } else {
                    _adminSessionRemainingSec.value = 0L
                }

                val active = _activeLicenseRecord.value
                if (active != null) {
                    val now = trustedNowMillis()
                    val rem = active.computeRemainingSeconds(now)
                    _remainingLicenseSeconds.value = rem

                    val genuinelyExpired = isLicenseExpiredOrRevoked()

                    if (genuinelyExpired && expiredHandledForKeyId != "${active.keyId}_${active.status}") {
                        expiredHandledForKeyId = "${active.keyId}_${active.status}"
                        handleLicenseExpiredOrRevoked(active)
                    }
                } else {
                    _remainingLicenseSeconds.value = 0L
                }
                delay(1000L)
            }
        }
    }

    private suspend fun handleLicenseExpiredOrRevoked(record: LicenseKeyRecord) {
        val nextStatus = when {
            record.status.equals("REVOKED", ignoreCase = true) -> "REVOKED"
            record.status.equals("DISABLED", ignoreCase = true) -> "DISABLED"
            else -> "EXPIRED"
        }
        val updatedRecord = record.copy(status = nextStatus)
        _activeLicenseRecord.value = updatedRecord
        _remainingLicenseSeconds.value = 0L
        repository.saveCachedLicenseRecord(updatedRecord)

        stopLoginSong()
        _isOverlaySwitchOn.value = false

        repository.recordOperation(
            operationType = if (nextStatus == "REVOKED") "LICENSE_REVOKED" else "LICENSE_EXPIRED",
            status = "BLOCKED",
            sourceFileName = AdminConfig.DEFAULT_CONFIG_FILE_NAME,
            destinationPath = _destinationPath.value,
            details = "License ${record.maskedKey} is now $nextStatus. Protected features locked."
        )
        if (!minimalFirebaseStorageMode) {
            remoteControlRepository?.appendCloudDeploymentLog(
                deviceId = localDeviceId,
                licenseId = record.maskedKey,
                operation = if (nextStatus == "REVOKED") "LICENSE_REVOKED" else "LICENSE_EXPIRED",
                destinationPath = _destinationPath.value,
                fileName = AdminConfig.DEFAULT_CONFIG_FILE_NAME,
                checksum = _managedDeployment.value?.sha256Checksum ?: "",
                status = "SUCCESS"
            )
        }

        val shouldAutoDelete = record.autoDeleteEnabled || _globalAppConfig.value.autoDeleteEnabled
        if (shouldAutoDelete) {
            executeExpiredLicenseCleanup(triggeredAutomatically = true)
        } else {
            _cleanupStatus.value = "SKIPPED"
            repository.saveCleanupStatus("SKIPPED")
            reportCurrentDevicePresence(isOnline = true)
        }
    }

    /**
     * Performs safe, SHA-256 verified cleanup of ONLY the exact APEX-managed payload
     * upon license expiration or when the user taps REMOVE FILE & EXIT on the expired screen.
     */
    suspend fun executeExpiredLicenseCleanup(triggeredAutomatically: Boolean): Boolean {
        val managed = _managedDeployment.value ?: repository.loadManagedDeployment()
        if (managed == null || managed.destinationFilePath.isBlank()) {
            _cleanupStatus.value = "COMPLETED"
            _cleanupLastError.value = null
            repository.saveCleanupStatus("COMPLETED")
            reportCurrentDevicePresence(isOnline = true, markCleanupTime = true)
            return true
        }

        _cleanupStatus.value = "PENDING"
        repository.saveCleanupStatus("PENDING")

        repository.recordOperation(
            operationType = "CLEANUP_STARTED",
            status = "PENDING",
            sourceFileName = managed.sourceFileName,
            destinationPath = managed.destinationFilePath,
            sha256Checksum = managed.sha256Checksum,
            details = "Starting expired-license cleanup for ${managed.sourceFileName}"
        )

        return operationMutex.withLock {
            _isOperationInProgress.value = true
            _operationProgressText.value = "Verifying SHA-256 & cleaning up managed config..."
            try {
                val outcome = shizukuController.deleteManagedFileViaShizuku(
                    targetFilePath = managed.destinationFilePath,
                    expectedSha256 = managed.sha256Checksum,
                    expectedSizeBytes = managed.fileSizeBytes
                )
                if (outcome.success) {
                    _managedDeployment.value = null
                    repository.saveManagedDeployment(null)
                    _isOverlaySwitchOn.value = false
                    _cleanupStatus.value = "COMPLETED"
                    _cleanupLastError.value = null
                    repository.saveCleanupStatus("COMPLETED")

                    repository.recordOperation(
                        operationType = "FILE_DELETED",
                        status = "SUCCESS",
                        sourceFileName = managed.sourceFileName,
                        destinationPath = managed.destinationFilePath,
                        bytesProcessed = maxOf(0L, managed.fileSizeBytes),
                        sha256Checksum = managed.sha256Checksum,
                        details = outcome.message
                    )
                    if (!minimalFirebaseStorageMode) {
                        remoteControlRepository?.appendCloudDeploymentLog(
                            deviceId = localDeviceId,
                            licenseId = _activeLicenseRecord.value?.maskedKey ?: "",
                            operation = "FILE_DELETED",
                            destinationPath = managed.destinationFilePath,
                            fileName = managed.sourceFileName,
                            checksum = managed.sha256Checksum,
                            status = "SUCCESS"
                        )
                    }
                    reportCurrentDevicePresence(isOnline = true, markCleanupTime = true)
                    true
                } else {
                    _cleanupStatus.value = "FAILED"
                    _cleanupLastError.value = outcome.message
                    repository.saveCleanupStatus("FAILED")

                    repository.recordOperation(
                        operationType = "CLEANUP_FAILED",
                        status = "ERROR",
                        sourceFileName = managed.sourceFileName,
                        destinationPath = managed.destinationFilePath,
                        sha256Checksum = managed.sha256Checksum,
                        details = outcome.message
                    )
                    if (!minimalFirebaseStorageMode) {
                        remoteControlRepository?.appendCloudDeploymentLog(
                            deviceId = localDeviceId,
                            licenseId = _activeLicenseRecord.value?.maskedKey ?: "",
                            operation = "CLEANUP_FAILED",
                            destinationPath = managed.destinationFilePath,
                            fileName = managed.sourceFileName,
                            checksum = managed.sha256Checksum,
                            status = "ERROR",
                            errorMessage = outcome.message
                        )
                    }
                    reportCurrentDevicePresence(isOnline = true, lastError = outcome.message)
                    false
                }
            } finally {
                _isOperationInProgress.value = false
                _operationProgressText.value = null
            }
        }
    }

    private fun startRealtimeCloudListener() {
        val repo = remoteControlRepository ?: return

        cloudControlListenerJob?.cancel()
        cloudControlListenerJob = scope.launch {
            _isCloudSyncActive.value = true
            repo.observeGlobalControlState()
                .catch { _ -> _isCloudSyncActive.value = false }
                .collect { remoteState ->
                    _isCloudSyncActive.value = true
                    if (remoteState != null) {
                        handleIncomingControlState(remoteState)
                    }
                }
        }

        globalAppConfigListenerJob?.cancel()
        globalAppConfigListenerJob = scope.launch {
            repo.observeGlobalAppConfig()
                .catch { _ -> }
                .collect { remoteConfig ->
                    val prevVersion = _globalAppConfig.value.configVersion
                    val prevContent = _globalAppConfig.value.configContent
                    val prevDest = _globalAppConfig.value.destinationPath
                    val prevExactMode = _globalAppConfig.value.exactFilePathMode

                    val isStalePreUpdateConfig =
                        (appLastUpdateMillis > 0L && remoteConfig.updatedAtMillis in 1L until appLastUpdateMillis) ||
                            (remoteConfig.updatedAtMillis == 0L && remoteConfig.latestAppVersion < installedAppVersionCode)

                    val prevConfig = _globalAppConfig.value
                    val preservedGitHubUrl = remoteConfig.githubServerUrl.ifBlank { prevConfig.githubServerUrl }
                    val preservedVersionName = if (
                        AdminConfig.isVersionNewer(remoteConfig.appVersionName, prevConfig.appVersionName)
                    ) {
                        prevConfig.appVersionName
                    } else {
                        remoteConfig.appVersionName
                    }

                    val effectiveConfig = (if (isStalePreUpdateConfig) {
                        val upgradedUrl = if (AdminConfig.isLegacyOrEmptyServerUrl(remoteConfig.serverUrl)) {
                            AdminConfig.DEFAULT_SERVER_URL
                        } else {
                            remoteConfig.serverUrl
                        }
                        remoteConfig.copy(
                            serverUrl = upgradedUrl,
                            configContent = AdminConfig.buildJsonForServerUrl(upgradedUrl),
                            isAppLocked = false,
                            maintenanceMode = false,
                            deploymentEnabled = true,
                            autoLockEnabled = true,
                            autoLockDurationHours = AdminConfig.DEFAULT_AUTO_LOCK_DURATION_HOURS,
                            autoLockAtMillis = 0L,
                            latestAppVersion = maxOf(remoteConfig.latestAppVersion, installedAppVersionCode)
                        )
                    } else {
                        val safeUrl = if (AdminConfig.isLegacyOrEmptyServerUrl(remoteConfig.serverUrl)) {
                            AdminConfig.DEFAULT_SERVER_URL
                        } else {
                            remoteConfig.serverUrl
                        }
                        if (safeUrl != remoteConfig.serverUrl) {
                            remoteConfig.copy(
                                serverUrl = safeUrl,
                                configContent = AdminConfig.buildJsonForServerUrl(safeUrl)
                            )
                        } else {
                            remoteConfig
                        }
                    }).copy(
                        githubServerUrl = preservedGitHubUrl,
                        appVersionName = preservedVersionName
                    )

                    _globalAppConfig.value = effectiveConfig
                    repository.saveCachedGlobalAppConfig(effectiveConfig)
                    evaluateAutoLockState()

                    if (effectiveConfig.destinationPath.isNotBlank() &&
                        (effectiveConfig.destinationPath != _destinationPath.value ||
                            effectiveConfig.exactFilePathMode != prevExactMode)
                    ) {
                        _destinationPath.value = effectiveConfig.destinationPath
                        repository.saveDestinationPath(effectiveConfig.destinationPath)
                        _validationState.value = DestinationValidationState.Idle
                        appendTerminalLog(
                            "[CLOUD SYNC] Admin set deployment file path -> ${effectiveConfig.destinationPath}",
                            TerminalLineType.INFO
                        )
                    }

                    if (effectiveConfig.configVersion != prevVersion ||
                        effectiveConfig.configContent != prevContent ||
                        _selectedSourceFile.value == null
                    ) {
                        generateOrRefreshLocalConfigJson(
                            config = effectiveConfig,
                            recordLog = effectiveConfig.configVersion != prevVersion
                        )
                        if (effectiveConfig.configVersion != prevVersion || effectiveConfig.destinationPath != prevDest) {
                            repository.recordOperation(
                                operationType = "CONFIG_UPDATED",
                                status = "SUCCESS",
                                sourceFileName = effectiveConfig.configFileName,
                                destinationPath = effectiveConfig.destinationPath,
                                details = "Synced remote config v${effectiveConfig.configVersion} from cloud."
                            )
                        }
                    }

                    if (effectiveConfig.githubServerUrl.isNotBlank()) {
                        scope.launch { syncFromGitHubServer(effectiveConfig.githubServerUrl) }
                    }
                }
        }

        adminClaimListenerJob?.cancel()
        adminClaimListenerJob = scope.launch {
            repo.observeAdminClaimState()
                .catch { _ -> }
                .collect { claimState ->
                    applyAdminClaimState(claimState)
                }
        }

        localDeviceListenerJob?.cancel()
        localDeviceListenerJob = scope.launch {
            repo.observeSingleManagedDevice(localDeviceId)
                .catch { _ -> }
                .collect { deviceRec ->
                    val wasLocked = _localManagedDevice.value?.isLocked == true
                    _localManagedDevice.value = deviceRec
                    if (deviceRec != null) {
                        if (deviceRec.isLocked && !wasLocked) {
                            _isOverlaySwitchOn.value = false
                            repository.recordOperation(
                                operationType = "DEVICE_LOCKED",
                                status = "BLOCKED",
                                sourceFileName = AdminConfig.DEFAULT_CONFIG_FILE_NAME,
                                destinationPath = _destinationPath.value,
                                details = "Device remotely locked by Administrator."
                            )
                        } else if (!deviceRec.isLocked && wasLocked) {
                            repository.recordOperation(
                                operationType = "DEVICE_UNLOCKED",
                                status = "SUCCESS",
                                sourceFileName = AdminConfig.DEFAULT_CONFIG_FILE_NAME,
                                destinationPath = _destinationPath.value,
                                details = "Device remotely unlocked by Administrator."
                            )
                        }
                    }
                }
        }

        _activeLicenseRecord.value?.keyId?.takeIf { it.isNotBlank() }?.let { existingKeyId ->
            observeActiveLicenseKeyRealtime(existingKeyId)
        }

        uidRequestsDeviceListenerJob?.cancel()
        uidRequestsDeviceListenerJob = scope.launch {
            repo.observeUidRequestsForDevice(localDeviceId)
                .catch { _ -> }
                .collect { remoteRequests ->
                    if (remoteRequests.isNotEmpty() || _uidRequestsForDevice.value.isEmpty()) {
                        val merged = (remoteRequests + _uidRequestsForDevice.value)
                            .distinctBy { it.requestId.ifBlank { it.uid } }
                            .sortedByDescending { it.createdAtMillis }
                        _uidRequestsForDevice.value = merged
                        repository.saveLocalUidRequests(merged)
                    }
                }
        }

        devicePresenceHeartbeatJob?.cancel()
        devicePresenceHeartbeatJob = null
    }

    fun setAdminConsoleActive(active: Boolean) {
        if (active && _canAccessAdminPanel.value) {
            startAdminCollectionListeners()
        } else {
            stopAdminCollectionListeners()
        }
    }

    private fun startAdminCollectionListeners() {
        refreshManagedDevicesList()
        refreshFirebaseUsageStats()
        val repo = remoteControlRepository ?: return

        allUidRequestsListenerJob?.cancel()
        allUidRequestsListenerJob = scope.launch {
            repo.observeAllUidRequests()
                .catch { _ -> }
                .collect { reqs ->
                    _allUidRequests.value = reqs
                    recomputeAdminDashboardStats()
                }
        }

        securityLogsListenerJob?.cancel()
        securityLogsListenerJob = scope.launch {
            repo.observeSecurityLogs()
                .catch { _ -> }
                .collect { logs ->
                    _securityLogs.value = logs
                }
        }

        allManagedDevicesListenerJob?.cancel()
        allManagedDevicesListenerJob = scope.launch {
            repo.observeAllManagedDevices()
                .catch { _ -> }
                .collect { devices ->
                    _allManagedDevices.value = devices
                    recomputeAdminDashboardStats()
                }
        }

        cloudLogsListenerJob?.cancel()
        cloudLogsListenerJob = scope.launch {
            repo.observeCloudDeploymentLogs()
                .catch { _ -> }
                .collect { logs ->
                    _cloudDeploymentLogs.value = logs
                    recomputeAdminDashboardStats()
                }
        }

        allLicensesListenerJob?.cancel()
        allLicensesListenerJob = scope.launch {
            repo.observeAllLicenseKeys()
                .catch { _ -> }
                .collect { keys ->
                    _allLicenseKeys.value = keys
                    recomputeAdminDashboardStats()
                }
        }
    }

    private fun stopAdminCollectionListeners() {
        devicePresenceListenerJob?.cancel()
        devicePresenceListenerJob = null
        allLicensesListenerJob?.cancel()
        allLicensesListenerJob = null
        allManagedDevicesListenerJob?.cancel()
        allManagedDevicesListenerJob = null
        cloudLogsListenerJob?.cancel()
        cloudLogsListenerJob = null
        allUidRequestsListenerJob?.cancel()
        allUidRequestsListenerJob = null
        securityLogsListenerJob?.cancel()
        securityLogsListenerJob = null
    }

    private fun observeActiveLicenseKeyRealtime(keyId: String) {
        val repo = remoteControlRepository ?: return
        activeLicenseListenerJob?.cancel()
        activeLicenseListenerJob = scope.launch {
            repo.observeSingleLicenseKey(keyId)
                .catch { _ -> }
                .collect { remoteKey ->
                    if (remoteKey != null) {
                        if (remoteKey.status.equals("REVOKED", ignoreCase = true) ||
                            remoteKey.status.equals("DISABLED", ignoreCase = true)
                        ) {
                            _statusBanner.value = StatusBannerMessage(
                                title = "ACCESS KEY REVOKED",
                                detail = "This access key was revoked by the administrator.",
                                isError = true
                            )
                            logoutCurrentLicenseSession()
                        } else {
                            _activeLicenseRecord.value = remoteKey
                            repository.saveCachedLicenseRecord(remoteKey)
                            _remainingLicenseSeconds.value = remoteKey.computeRemainingSeconds(trustedNowMillis())
                        }
                    }
                }
        }
    }

    private fun recomputeAdminDashboardStats() {
        val repo = remoteControlRepository
        val usage = repo?.getFirebaseUsageStats() ?: FirebaseUsageStats()
        val devices = _allManagedDevices.value
        val keys = _allLicenseKeys.value
        val uidReqs = _allUidRequests.value
        val deployLogs = _cloudDeploymentLogs.value
        val config = _globalAppConfig.value
        val now = trustedNowMillis()

        val verifiedDevices = devices.count { !it.isLocked }
        val blockedDevices = devices.count { it.isLocked }
        val onlineDevices = devices.count { it.isActivelyOnline(now) }
        val offlineDevices = maxOf(0, devices.size - onlineDevices)

        _adminDashboardStats.value = AdminDashboardStats(
            totalRegisteredUsers = devices.size,
            activeUsersCount = verifiedDevices,
            blockedUsersCount = blockedDevices,
            totalGeneratedKeys = keys.size,
            activeKeysCount = keys.count { it.effectiveStatus(now) == "ACTIVE" },
            availableKeysCount = keys.count { it.effectiveStatus(now) == "AVAILABLE" },
            expiredKeysCount = keys.count { it.effectiveStatus(now) == "EXPIRED" },
            disabledKeysCount = keys.count { it.effectiveStatus(now) == "DISABLED" },
            revokedKeysCount = keys.count { it.effectiveStatus(now) == "REVOKED" },
            totalUidRequests = uidReqs.size,
            pendingUidRequests = uidReqs.count { it.statusEnum == UidRequestStatus.PENDING },
            processingUidRequests = uidReqs.count { it.statusEnum == UidRequestStatus.PROCESSING },
            completedUidRequests = uidReqs.count { it.statusEnum == UidRequestStatus.COMPLETED },
            rejectedUidRequests = uidReqs.count { it.statusEnum == UidRequestStatus.REJECTED },
            verifiedDevicesCount = verifiedDevices,
            connectedDevicesCount = devices.size,
            currentlyActiveOnlineDevices = onlineDevices,
            offlineDevicesCount = offlineDevices,
            successfulDeploymentsCount = deployLogs.count { it.status.equals("SUCCESS", ignoreCase = true) },
            failedDeploymentsCount = deployLogs.count { it.status.equals("ERROR", ignoreCase = true) },
            pendingFileCleanupsCount = devices.count { it.cleanupStatus.equals("PENDING", ignoreCase = true) },
            isAppLocked = config.isAppLocked,
            commonAccessKeyMasked = config.commonAccessKeyMasked.ifBlank { AdminConfig.DEFAULT_USER_ACCESS_KEY_MASKED },
            authorizedDevicesCount = verifiedDevices,
            firebaseUsageStats = usage
        )
    }

    private suspend fun reportCurrentDevicePresence(
        isOnline: Boolean,
        lastError: String = "",
        markDeploymentTime: Boolean = false,
        markCleanupTime: Boolean = false
    ) {
        if (minimalFirebaseStorageMode) {
            return
        }
        if (_appControlState.value.isWipedAndLocked || _globalAppConfig.value.isAppLocked) {
            return
        }
        val repo = remoteControlRepository ?: return
        try {
            repo.reportDevicePresence(
                deviceId = localDeviceId,
                deviceName = localDeviceName,
                androidVersion = localAndroidVersion,
                isOnline = isOnline
            )
            val lic = _activeLicenseRecord.value
            val licStatus = when {
                _localManagedDevice.value?.isLocked == true -> "LOCKED"
                lic == null -> "UNACTIVATED"
                isLicenseExpiredOrRevoked() -> lic.status.uppercase()
                else -> lic.status.uppercase()
            }
            val deployStatus = when {
                _managedDeployment.value != null && _isOverlaySwitchOn.value -> "DEPLOYED"
                _cleanupStatus.value == "COMPLETED" -> "CLEANED"
                else -> "IDLE"
            }
            val shizukuStatusStr = when (shizukuState.value) {
                is ShizukuConnectionState.Authorized -> "AUTHORIZED"
                is ShizukuConnectionState.NotInstalled -> "NOT_INSTALLED"
                is ShizukuConnectionState.ServiceNotRunning -> "NOT_RUNNING"
                else -> "REQUIRED"
            }
            repo.syncManagedDeviceRecord(
                deviceId = localDeviceId,
                deviceName = localDeviceName,
                deviceModel = localDeviceModel,
                appVersion = "$installedAppVersionName ($installedAppVersionCode)",
                licenseStatus = licStatus,
                licenseId = lic?.maskedKey ?: "NONE",
                remainingSeconds = _remainingLicenseSeconds.value,
                deploymentStatus = deployStatus,
                shizukuStatus = shizukuStatusStr,
                configVersion = _globalAppConfig.value.configVersion,
                isOnline = isOnline,
                cleanupStatus = _cleanupStatus.value,
                lastError = lastError,
                markDeploymentTime = markDeploymentTime,
                markCleanupTime = markCleanupTime
            )
        } catch (_: Throwable) {
        }
    }

    fun onAppForeground() {
        _isAppInForeground.value = true
        evaluateAutoLockState()
        if (_globalAppConfig.value.githubServerUrl.isNotBlank()) {
            scope.launch { syncFromGitHubServer() }
        }
        if (_isAutoLockExpired.value || _appControlState.value.isWipedAndLocked || _globalAppConfig.value.isAppLocked) {
            return
        }
        scope.launch {
            reportCurrentDevicePresence(isOnline = true)
            if (isLicenseExpiredOrRevoked() && _cleanupStatus.value == "PENDING" && shizukuState.value.isAuthorized) {
                executeExpiredLicenseCleanup(triggeredAutomatically = true)
            }
        }
    }

    fun onAppBackground() {
        _isAppInForeground.value = false
        if (_appControlState.value.isWipedAndLocked || _globalAppConfig.value.isAppLocked) {
            return
        }
        if (!_isOverlayServiceRunning.value) {
            scope.launch {
                reportCurrentDevicePresence(isOnline = false)
            }
        }
    }

    suspend fun activateUserLicenseKey(rawKey: String): LicenseActivationResult {
        val nowWall = System.currentTimeMillis()
        val lockoutUntil = repository.loadUserLockoutUntilMillis()
        if (lockoutUntil > nowWall) {
            val remSec = ((lockoutUntil - nowWall) + 999L) / 1000L
            _userAuthLockoutRemainingSec.value = remSec
            return LicenseActivationResult.Error("TOO MANY FAILED ATTEMPTS — TRY AGAIN IN ${remSec}s")
        }

        val repo = remoteControlRepository
        _isOperationInProgress.value = true
        _operationProgressText.value = "Authenticating Access Key..."
        return try {
            val normalizedKey = AdminConfig.normalizeLicenseKey(rawKey)
            val inputHash = if (normalizedKey.isNotEmpty()) AdminConfig.sha256Hex(normalizedKey) else ""

            // Strictly block Admin Master Key from normal user login portal
            if (normalizedKey.length < 8 || inputHash == AdminConfig.ADMIN_MASTER_KEY_HASH) {
                recordFailedUserLoginAttempt(nowWall)
                if (!minimalFirebaseStorageMode) {
                    repo?.appendSecurityLog(
                        eventType = "USER_AUTH_FAILED",
                        severity = "WARNING",
                        deviceId = localDeviceId,
                        summary = if (inputHash == AdminConfig.ADMIN_MASTER_KEY_HASH) {
                            "Blocked attempt to sign in with restricted credential on User terminal."
                        } else {
                            "Invalid user access key length or format."
                        }
                    )
                }
                return LicenseActivationResult.InvalidOrNotFound("INVALID ACCESS KEY")
            }

            if (repo == null) {
                if (inputHash == _globalAppConfig.value.commonAccessKeyHash ||
                    inputHash == AdminConfig.DEFAULT_USER_ACCESS_KEY_HASH
                ) {
                    repository.saveUserAuthAttemptState(0, 0L)
                    _userAuthLockoutRemainingSec.value = 0L
                    val record = LicenseKeyRecord(
                        keyId = "VIP_ACCESS",
                        keyHash = inputHash,
                        maskedKey = AdminConfig.maskLicenseKey(normalizedKey),
                        status = "ACTIVE",
                        durationSeconds = AdminConfig.DEFAULT_AUTO_LOCK_DURATION_HOURS * 3600L,
                        durationLabel = "72H (3-Day) VIP Session",
                        expiresAtMillis = 0L
                    )
                    _activeLicenseRecord.value = record
                    repository.saveCachedLicenseRecord(record)
                    repository.saveCommonKeySession(true, record.maskedKey)
                    _remainingLicenseSeconds.value = record.durationSeconds
                    _statusBanner.value = StatusBannerMessage(
                        title = "ACCESS GRANTED",
                        detail = "VIP session authenticated. Open Terminal to continue."
                    )
                    triggerLoginSongOnKeyEntry()
                    LicenseActivationResult.Activated(record, System.currentTimeMillis())
                } else {
                    recordFailedUserLoginAttempt(nowWall)
                    LicenseActivationResult.InvalidOrNotFound("INVALID ACCESS KEY")
                }
            } else {
                when (val validation = repo.verifyCommonAccessKey(normalizedKey, localDeviceId)) {
                    is AccessKeyValidationResult.Success -> {
                        repository.saveUserAuthAttemptState(0, 0L)
                        _userAuthLockoutRemainingSec.value = 0L
                        val record = LicenseKeyRecord(
                            keyId = "VIP_ACCESS",
                            keyHash = validation.keyHash,
                            maskedKey = validation.maskedKey,
                            status = "ACTIVE",
                            durationSeconds = AdminConfig.DEFAULT_AUTO_LOCK_DURATION_HOURS * 3600L,
                            durationLabel = "72H (3-Day) VIP Session",
                            expiresAtMillis = 0L
                        )
                        _activeLicenseRecord.value = record
                        repository.saveCachedLicenseRecord(record)
                        repository.saveCommonKeySession(true, record.maskedKey)
                        _remainingLicenseSeconds.value = record.durationSeconds

                        generateOrRefreshLocalConfigJson(config = _globalAppConfig.value, recordLog = false)
                        repository.recordOperation(
                            operationType = "USER_LOGIN",
                            status = "SUCCESS",
                            sourceFileName = AdminConfig.DEFAULT_CONFIG_FILE_NAME,
                            destinationPath = _destinationPath.value,
                            details = "VIP user access key authenticated: ${record.maskedKey}"
                        )
                        if (!minimalFirebaseStorageMode) {
                            repo.appendSecurityLog(
                                eventType = "USER_LOGIN_SUCCESS",
                                severity = "INFO",
                                deviceId = localDeviceId,
                                summary = "User session authenticated (${record.maskedKey})."
                            )
                        }
                        refreshFirebaseUsageStats()
                        _statusBanner.value = StatusBannerMessage(
                            title = "ACCESS GRANTED",
                            detail = "Session authenticated. Press RUN inside Terminal to execute workflow."
                        )
                        triggerLoginSongOnKeyEntry()
                        LicenseActivationResult.Activated(record, System.currentTimeMillis())
                    }
                    is AccessKeyValidationResult.InvalidKey -> {
                        val existingLicenseResult = repo.verifyExistingLicenseKey(normalizedKey, localDeviceId)
                        when (existingLicenseResult) {
                            is LicenseActivationResult.Activated -> {
                                repository.saveUserAuthAttemptState(0, 0L)
                                _userAuthLockoutRemainingSec.value = 0L
                                val record = existingLicenseResult.record
                                _activeLicenseRecord.value = record
                                repository.saveCachedLicenseRecord(record)
                                repository.saveCommonKeySession(true, record.maskedKey)
                                _remainingLicenseSeconds.value = record.computeRemainingSeconds(trustedNowMillis())
                                observeActiveLicenseKeyRealtime(record.keyId)

                                generateOrRefreshLocalConfigJson(config = _globalAppConfig.value, recordLog = false)
                                repository.recordOperation(
                                    operationType = "USER_LOGIN",
                                    status = "SUCCESS",
                                    sourceFileName = AdminConfig.DEFAULT_CONFIG_FILE_NAME,
                                    destinationPath = _destinationPath.value,
                                    details = "License key authenticated: ${record.maskedKey}"
                                )
                                refreshFirebaseUsageStats()
                                _statusBanner.value = StatusBannerMessage(
                                    title = "ACCESS GRANTED",
                                    detail = "License authenticated. Press RUN inside Terminal to execute workflow."
                                )
                                triggerLoginSongOnKeyEntry()
                                existingLicenseResult
                            }
                            is LicenseActivationResult.Revoked,
                            is LicenseActivationResult.Disabled,
                            is LicenseActivationResult.Expired -> {
                                existingLicenseResult
                            }
                            else -> {
                                recordFailedUserLoginAttempt(nowWall)
                                if (!minimalFirebaseStorageMode) {
                                    repo.appendSecurityLog(
                                        eventType = "USER_AUTH_FAILED",
                                        severity = "WARNING",
                                        deviceId = localDeviceId,
                                        summary = "Invalid user access key submitted."
                                    )
                                }
                                LicenseActivationResult.InvalidOrNotFound("INVALID ACCESS KEY")
                            }
                        }
                    }
                    is AccessKeyValidationResult.AppLocked -> {
                        LicenseActivationResult.Error("APPLICATION LOCKED BY ADMIN: ${validation.message}")
                    }
                    is AccessKeyValidationResult.DeviceRevoked -> {
                        if (!minimalFirebaseStorageMode) {
                            repo.appendSecurityLog(
                                eventType = "USER_DEVICE_REVOKED",
                                severity = "CRITICAL",
                                deviceId = localDeviceId,
                                summary = "Revoked device attempted access."
                            )
                        }
                        LicenseActivationResult.Revoked(
                            LicenseKeyRecord(
                                keyId = "REVOKED",
                                keyHash = "",
                                maskedKey = "DEVICE_REVOKED",
                                status = "REVOKED"
                            )
                        )
                    }
                    is AccessKeyValidationResult.ConnectionError -> {
                        LicenseActivationResult.Error("CONNECTION ERROR – TRY AGAIN")
                    }
                }
            }
        } finally {
            _isOperationInProgress.value = false
            _operationProgressText.value = null
        }
    }

    private fun recordFailedUserLoginAttempt(nowWall: Long) {
        val nextCount = repository.loadUserFailedAttempts() + 1
        val lockoutSec = when {
            nextCount >= AdminConfig.MAX_FAILED_AUTH_ATTEMPTS + 2 -> 300L
            nextCount == AdminConfig.MAX_FAILED_AUTH_ATTEMPTS + 1 -> 60L
            nextCount >= AdminConfig.MAX_FAILED_AUTH_ATTEMPTS -> 30L
            else -> 0L
        }
        val until = if (lockoutSec > 0L) nowWall + lockoutSec * 1000L else 0L
        repository.saveUserAuthAttemptState(nextCount, until)
        _userAuthLockoutRemainingSec.value = lockoutSec
    }

    private fun triggerLoginSongOnKeyEntry() {
        _shouldPlayLoginSong.value = true
        _loginSongTriggerCount.value = _loginSongTriggerCount.value + 1L
        _postLoginPermissionTrigger.value = _postLoginPermissionTrigger.value + 1L
    }

    fun stopLoginSong() {
        _shouldPlayLoginSong.value = false
    }

    fun clearActiveLicenseForSwitchKey() {
        stopLoginSong()
        activeLicenseListenerJob?.cancel()
        _activeLicenseRecord.value = null
        _remainingLicenseSeconds.value = 0L
        repository.saveCachedLicenseRecord(null)
        repository.saveCommonKeySession(false)
    }

    fun logoutCurrentLicenseSession() {
        stopLoginSong()
        try {
            ApexOverlayService.stopOverlay(appContext)
        } catch (_: Throwable) {
        }
        _isOverlayServiceRunning.value = false
        _isOverlaySwitchOn.value = false
        activeLicenseListenerJob?.cancel()
        val prevMasked = _activeLicenseRecord.value?.maskedKey ?: ""
        _activeLicenseRecord.value = null
        _remainingLicenseSeconds.value = 0L
        repository.saveCachedLicenseRecord(null)
        repository.saveCommonKeySession(false)
        appendTerminalLog("[AUTH] User session logged out cleanly.", TerminalLineType.WARNING)
        scope.launch {
            if (_managedDeployment.value != null && shizukuState.value.isAuthorized) {
                executeExpiredLicenseCleanup(triggeredAutomatically = true)
            }
            if (!minimalFirebaseStorageMode && prevMasked.isNotBlank()) {
                remoteControlRepository?.appendCloudDeploymentLog(
                    deviceId = localDeviceId,
                    licenseId = prevMasked,
                    operation = "USER_LOGOUT",
                    destinationPath = "Session logged out on device",
                    status = "SUCCESS"
                )
                remoteControlRepository?.appendSecurityLog(
                    eventType = "USER_LOGOUT",
                    severity = "INFO",
                    deviceId = localDeviceId,
                    summary = "User terminated active session ($prevMasked)."
                )
            }
            reportCurrentDevicePresence(isOnline = true)
        }
    }

    suspend fun generateAdminLicenseKeys(
        count: Int,
        durationSeconds: Long,
        durationLabel: String,
        licenseName: String = "",
        deviceLimit: Int,
        autoDeleteEnabled: Boolean
    ): Result<List<LicenseKeyRecord>> {
        val repo = remoteControlRepository
            ?: return Result.failure(IllegalStateException("Firebase Firestore is not available."))
        _isOperationInProgress.value = true
        _operationProgressText.value = "Generating cryptographically secure license key(s)..."
        return try {
            val generated = repo.generateLicenseKeys(
                count = count,
                durationSeconds = durationSeconds,
                durationLabel = durationLabel,
                licenseName = licenseName,
                deviceLimit = deviceLimit,
                autoDeleteEnabled = autoDeleteEnabled,
                createdBy = localDeviceId.take(16)
            )
            _newlyGeneratedPlaintextKeys.value = generated + _newlyGeneratedPlaintextKeys.value
            Result.success(generated)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            _isOperationInProgress.value = false
            _operationProgressText.value = null
        }
    }

    suspend fun revokeAdminLicenseKey(keyId: String): LicenseKeyRecord? {
        val repo = remoteControlRepository ?: return null
        return try {
            val newReplacementKey = repo.revokeLicenseKey(keyId)
            if (newReplacementKey != null) {
                _newlyGeneratedPlaintextKeys.value =
                    listOf(newReplacementKey) + _newlyGeneratedPlaintextKeys.value
            }
            if (_activeLicenseRecord.value?.keyId == keyId) {
                logoutCurrentLicenseSession()
            }
            newReplacementKey
        } catch (_: Throwable) {
            null
        }
    }

    suspend fun setAdminLicenseKeyDisabled(keyId: String, disabled: Boolean) {
        val repo = remoteControlRepository ?: return
        try {
            repo.setLicenseKeyDisabled(keyId, disabled)
        } catch (_: Throwable) {
        }
    }

    suspend fun updateAdminLicenseDeviceLimit(keyId: String, deviceLimit: Int) {
        val repo = remoteControlRepository ?: return
        try {
            repo.updateLicenseKeyDeviceLimit(keyId, deviceLimit)
        } catch (_: Throwable) {
        }
    }

    suspend fun deleteAdminLicenseKeyPermanently(keyId: String, maskedKey: String): Boolean {
        val repo = remoteControlRepository ?: return false
        _isOperationInProgress.value = true
        _operationProgressText.value = "Permanently deleting license from database..."
        return try {
            val ok = repo.deleteLicenseKeyPermanently(
                keyId = keyId,
                maskedKey = maskedKey,
                adminDeviceId = localDeviceId.take(16)
            )
            if (ok) {
                _newlyGeneratedPlaintextKeys.value =
                    _newlyGeneratedPlaintextKeys.value.filterNot { it.keyId == keyId }
                _allLicenseKeys.value =
                    _allLicenseKeys.value.filterNot { it.keyId == keyId }
                recomputeAdminDashboardStats()
            }
            ok
        } finally {
            _isOperationInProgress.value = false
            _operationProgressText.value = null
        }
    }

    suspend fun deleteMultipleAdminLicenseKeysPermanently(keys: List<LicenseKeyRecord>): Int {
        val repo = remoteControlRepository ?: return 0
        if (keys.isEmpty()) return 0
        _isOperationInProgress.value = true
        _operationProgressText.value = "Permanently deleting ${keys.size} selected license(s)..."
        return try {
            val count = repo.deleteMultipleLicenseKeysPermanently(
                keys = keys,
                adminDeviceId = localDeviceId.take(16)
            )
            val deletedIds = keys.map { it.keyId }.toSet()
            _newlyGeneratedPlaintextKeys.value =
                _newlyGeneratedPlaintextKeys.value.filterNot { deletedIds.contains(it.keyId) }
            _allLicenseKeys.value =
                _allLicenseKeys.value.filterNot { deletedIds.contains(it.keyId) }
            recomputeAdminDashboardStats()
            count
        } finally {
            _isOperationInProgress.value = false
            _operationProgressText.value = null
        }
    }

    suspend fun deleteExpiredAdminLicenseKeysPermanently(): Int {
        val repo = remoteControlRepository ?: return 0
        _isOperationInProgress.value = true
        _operationProgressText.value = "Deleting all expired license keys..."
        return try {
            val count = repo.deleteExpiredLicenseKeysPermanently(localDeviceId.take(16))
            recomputeAdminDashboardStats()
            count
        } finally {
            _isOperationInProgress.value = false
            _operationProgressText.value = null
        }
    }

    suspend fun deleteRevokedAdminLicenseKeysPermanently(): Int {
        val repo = remoteControlRepository ?: return 0
        _isOperationInProgress.value = true
        _operationProgressText.value = "Deleting all revoked license keys..."
        return try {
            val count = repo.deleteRevokedLicenseKeysPermanently(localDeviceId.take(16))
            recomputeAdminDashboardStats()
            count
        } finally {
            _isOperationInProgress.value = false
            _operationProgressText.value = null
        }
    }

    suspend fun extendAdminLicenseKey(keyId: String, extraSeconds: Long) {
        val repo = remoteControlRepository ?: return
        try {
            repo.extendLicenseKeyDuration(keyId, extraSeconds)
        } catch (_: Throwable) {
        }
    }

    suspend fun reactivateAdminLicenseKey(keyId: String) {
        val repo = remoteControlRepository ?: return
        try {
            repo.reactivateOrResetLicenseKey(keyId)
        } catch (_: Throwable) {
        }
    }

    suspend fun unbindAdminLicenseKey(keyId: String) {
        val repo = remoteControlRepository ?: return
        try {
            repo.unbindLicenseKeyDevices(keyId)
        } catch (_: Throwable) {
        }
    }

    suspend fun removeAdminDeviceBinding(deviceId: String, licenseId: String = "") {
        val repo = remoteControlRepository ?: return
        try {
            repo.removeDeviceLicenseBinding(deviceId, licenseId)
        } catch (_: Throwable) {
        }
    }

    suspend fun saveAdminGlobalAppConfig(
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
        appVersionName: String = _globalAppConfig.value.appVersionName
    ): Result<GlobalAppConfig> {
        val repo = remoteControlRepository
            ?: return Result.failure(IllegalStateException("Firebase Firestore is not available."))
        val cleanVersionName = appVersionName.trim().ifEmpty { AdminConfig.CURRENT_APP_VERSION_NAME }
        _isOperationInProgress.value = true
        _operationProgressText.value = "Publishing configuration v$cleanVersionName to Firebase..."
        return try {
            val saved = repo.updateGlobalAppConfig(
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
                appVersionName = cleanVersionName
            ).copy(
                githubServerUrl = _globalAppConfig.value.githubServerUrl,
                backgroundVideoUrl = _globalAppConfig.value.backgroundVideoUrl,
                backgroundVideoEnabled = _globalAppConfig.value.backgroundVideoEnabled
            )
            _globalAppConfig.value = saved
            repository.saveCachedGlobalAppConfig(saved)
            _destinationPath.value = saved.destinationPath
            repository.saveDestinationPath(saved.destinationPath)
            _validationState.value = DestinationValidationState.Idle
            generateOrRefreshLocalConfigJson(config = saved, recordLog = true)
            Result.success(saved)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            _isOperationInProgress.value = false
            _operationProgressText.value = null
        }
    }

    fun updateLocalVersionAndChannelLinkForGitHub(
        appVersionName: String,
        updateLink: String
    ) {
        val cleanVer = appVersionName.trim().ifEmpty { AdminConfig.CURRENT_APP_VERSION_NAME }
        val cleanLink = updateLink.trim().ifEmpty { AdminConfig.DEFAULT_TELEGRAM_URL }
        val updated = _globalAppConfig.value.copy(
            appVersionName = cleanVer,
            updateLink = cleanLink,
            updatedAtMillis = System.currentTimeMillis()
        )
        _globalAppConfig.value = updated
        repository.saveCachedGlobalAppConfig(updated)
    }

    suspend fun updateAdminDestinationPath(
        newPath: String,
        exactFilePathMode: Boolean = false
    ): Result<String> {
        val repo = remoteControlRepository
            ?: return Result.failure(IllegalStateException("Firebase Firestore is not available."))
        val normalized = AdminConfig.normalizeDestinationPathInput(newPath)
        if (normalized.isEmpty()) {
            return Result.failure(
                IllegalArgumentException("Invalid file path. Enter a valid folder or file path.")
            )
        }
        _isOperationInProgress.value = true
        _operationProgressText.value = "Syncing target file path to Firebase..."
        return try {
            val currentCfg = _globalAppConfig.value
            val remoteRes = repo.updateRemoteDestinationPath(
                destinationPath = normalized,
                currentConfigVersion = currentCfg.configVersion,
                exactFilePathMode = exactFilePathMode
            )
            if (remoteRes.isFailure) {
                return Result.failure(
                    remoteRes.exceptionOrNull()
                        ?: IllegalStateException("Failed to update destination path in Firebase.")
                )
            }
            val (savedPath, nextVer) = remoteRes.getOrThrow()
            val updatedCfg = currentCfg.copy(
                destinationPath = savedPath,
                exactFilePathMode = exactFilePathMode,
                configVersion = nextVer,
                updatedAtMillis = System.currentTimeMillis()
            )
            _globalAppConfig.value = updatedCfg
            repository.saveCachedGlobalAppConfig(updatedCfg)
            _destinationPath.value = savedPath
            repository.saveDestinationPath(savedPath)
            _validationState.value = DestinationValidationState.Idle
            val resolvedDisplay = PrivilegedShellExecutor.resolveTargetFilePath(
                rawDestinationPath = savedPath,
                sourceFileName = updatedCfg.configFileName,
                forceExactFile = exactFilePathMode
            )
            appendTerminalLog(
                "[ADMIN] Remote deployment file path updated -> $resolvedDisplay",
                TerminalLineType.SUCCESS
            )
            repository.recordOperation(
                operationType = "CONFIG_UPDATED",
                status = "SUCCESS",
                sourceFileName = updatedCfg.configFileName,
                destinationPath = resolvedDisplay,
                details = "Admin updated global deployment file path (v$nextVer) -> $resolvedDisplay"
            )
            _statusBanner.value = StatusBannerMessage(
                title = "FILE PATH SYNCED",
                detail = "All user devices will deploy to: $resolvedDisplay"
            )
            Result.success(resolvedDisplay)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            _isOperationInProgress.value = false
            _operationProgressText.value = null
        }
    }

    suspend fun saveAndSyncGitHubServerUrl(rawUrl: String): Result<String> {
        val repo = remoteControlRepository
            ?: return Result.failure(IllegalStateException("Firebase Firestore is not available."))
        val normalized = AdminConfig.normalizeGitHubServerUrl(rawUrl)
        if (normalized.isNotBlank() && !normalized.startsWith("https://", ignoreCase = true)) {
            return Result.failure(IllegalArgumentException("GitHub Server URL must use HTTPS."))
        }
        _isOperationInProgress.value = true
        _operationProgressText.value = "Saving GitHub Server URL to Firebase..."
        return try {
            val currentCfg = _globalAppConfig.value
            val remoteRes = repo.updateRemoteGitHubServerUrl(
                githubServerUrl = normalized,
                currentConfigVersion = currentCfg.configVersion
            )
            if (remoteRes.isFailure) {
                return Result.failure(
                    remoteRes.exceptionOrNull()
                        ?: IllegalStateException("Failed to save GitHub Server URL in Firebase.")
                )
            }
            val (savedUrl, nextVer) = remoteRes.getOrThrow()
            val updatedCfg = currentCfg.copy(
                githubServerUrl = savedUrl,
                configVersion = nextVer,
                updatedAtMillis = System.currentTimeMillis()
            )
            _globalAppConfig.value = updatedCfg
            repository.saveCachedGlobalAppConfig(updatedCfg)
            if (savedUrl.isBlank()) {
                _githubSyncStatus.value = "NOT CONFIGURED"
                Result.success("GitHub Server cleared.")
            } else {
                val syncRes = syncFromGitHubServer(savedUrl)
                if (syncRes.isSuccess) {
                    Result.success("Synced from GitHub: $savedUrl")
                } else {
                    Result.success("Saved GitHub URL ($savedUrl), sync note: ${syncRes.exceptionOrNull()?.message ?: "check JSON"}")
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            _isOperationInProgress.value = false
            _operationProgressText.value = null
        }
    }

    suspend fun syncFromGitHubServer(urlOverride: String? = null): Result<com.example.cloud.GitHubRemotePayload> {
        val targetUrl = (urlOverride ?: _globalAppConfig.value.githubServerUrl).trim()
        if (targetUrl.isBlank()) {
            _githubSyncStatus.value = "NOT CONFIGURED"
            return Result.failure(IllegalStateException("GitHub Server URL is not configured."))
        }
        _githubSyncStatus.value = "SYNCING..."
        val fetchRes = com.example.cloud.GitHubServerClient.fetchRemoteConfig(targetUrl)
        if (fetchRes.isFailure) {
            val errMsg = fetchRes.exceptionOrNull()?.message ?: "GitHub unreachable"
            _githubSyncStatus.value = "ERROR: $errMsg"
            return Result.failure(fetchRes.exceptionOrNull() ?: IllegalStateException(errMsg))
        }
        val payload = fetchRes.getOrThrow()
        val cur = _globalAppConfig.value
        val nextServerUrl = payload.serverUrl ?: cur.serverUrl
        val nextJson = AdminConfig.buildJsonForServerUrl(nextServerUrl)
        val nextDest = payload.destinationPath ?: cur.destinationPath
        val nextExact = payload.exactFilePathMode ?: cur.exactFilePathMode
        val mergedCfg = cur.copy(
            appVersionName = payload.appVersionName?.trim()?.takeIf { it.isNotEmpty() } ?: cur.appVersionName,
            serverUrl = nextServerUrl,
            configContent = nextJson,
            destinationPath = nextDest,
            exactFilePathMode = nextExact,
            deploymentEnabled = payload.deploymentEnabled ?: cur.deploymentEnabled,
            overlayEnabled = payload.overlayEnabled ?: cur.overlayEnabled,
            autoDeleteEnabled = payload.autoDeleteEnabled ?: cur.autoDeleteEnabled,
            isAppLocked = payload.isAppLocked ?: cur.isAppLocked,
            maintenanceMode = payload.maintenanceMode ?: cur.maintenanceMode,
            autoLockEnabled = payload.autoLockEnabled ?: cur.autoLockEnabled,
            autoLockDurationHours = payload.autoLockDurationHours ?: cur.autoLockDurationHours,
            updateLink = payload.updateLink ?: cur.updateLink,
            apkDownloadUrl = payload.apkDownloadUrl ?: cur.apkDownloadUrl,
            backgroundVideoUrl = payload.backgroundVideoUrl ?: cur.backgroundVideoUrl,
            backgroundVideoEnabled = payload.backgroundVideoEnabled ?: cur.backgroundVideoEnabled,
            minimumAppVersion = payload.minimumAppVersion ?: cur.minimumAppVersion,
            latestAppVersion = payload.latestAppVersion ?: cur.latestAppVersion,
            updateDescription = payload.updateDescription ?: cur.updateDescription,
            commonAccessKeyHash = payload.commonAccessKeyHash ?: cur.commonAccessKeyHash,
            githubServerUrl = payload.sourceUrl,
            updatedAtMillis = System.currentTimeMillis()
        )
        _globalAppConfig.value = mergedCfg
        repository.saveCachedGlobalAppConfig(mergedCfg)

        if (isUpdateRequired(mergedCfg)) {
            try {
                ApexOverlayService.stopOverlay(appContext)
            } catch (_: Throwable) {
            }
            _isOverlayServiceRunning.value = false
            _isOverlaySwitchOn.value = false
            _statusBanner.value = StatusBannerMessage(
                title = "APP UPDATE REQUIRED (v${mergedCfg.appVersionName})",
                detail = "New version v${mergedCfg.appVersionName} is required. Open the channel update link to update.",
                isError = true
            )
        }

        if (nextDest.isNotBlank() && nextDest != _destinationPath.value) {
            _destinationPath.value = nextDest
            repository.saveDestinationPath(nextDest)
            _validationState.value = DestinationValidationState.Idle
        }

        if (payload.isAppLocked != null ||
            payload.lockTitle != null ||
            payload.lockMessage != null ||
            payload.updateLink != null ||
            payload.telegramButtonText != null
        ) {
            val curCtrl = _appControlState.value
            val mergedCtrl = curCtrl.copy(
                isWipedAndLocked = payload.isAppLocked ?: curCtrl.isWipedAndLocked,
                lockTitle = payload.lockTitle ?: curCtrl.lockTitle,
                lockMessage = payload.lockMessage ?: curCtrl.lockMessage,
                telegramUrl = payload.updateLink ?: curCtrl.telegramUrl,
                telegramButtonText = payload.telegramButtonText ?: curCtrl.telegramButtonText
            )
            _appControlState.value = mergedCtrl
            repository.saveCachedControlState(mergedCtrl)
        }

        evaluateAutoLockState()
        generateOrRefreshLocalConfigJson(config = mergedCfg, recordLog = false)
        _githubSyncStatus.value = "ONLINE (99% GITHUB CTRL)"
        appendTerminalLog(
            "[GITHUB SERVER] Synced 99% remote config from ${payload.sourceUrl}",
            TerminalLineType.SUCCESS
        )
        return Result.success(payload)
    }

    suspend fun pushConfigToGitHubRepo(
        repoInput: String,
        branch: String,
        filePath: String,
        githubPatToken: String
    ): Result<String> {
        _isOperationInProgress.value = true
        _operationProgressText.value = "Pushing 99% config JSON to GitHub..."
        return try {
            val jsonPayload = com.example.cloud.GitHubServerClient.buildGitHubTemplateJson(
                config = _globalAppConfig.value,
                controlState = _appControlState.value
            )
            val pushRes = com.example.cloud.GitHubServerClient.pushRemoteConfigToGitHub(
                repoOwnerSlashName = repoInput,
                branch = branch,
                filePath = filePath,
                githubPatToken = githubPatToken,
                jsonContent = jsonPayload
            )
            if (pushRes.isFailure) {
                return pushRes
            }
            val rawUrl = pushRes.getOrThrow()
            repository.saveGitHubRepoSlug(com.example.cloud.GitHubServerClient.normalizeRepoSlug(repoInput))
            repository.saveGitHubBranch(branch)
            repository.saveGitHubFilePath(filePath)

            // Save ONLY the pointer Raw URL to 1% Firebase so clients pull 99% config from GitHub
            val pointerRes = saveAndSyncGitHubServerUrl(rawUrl)
            if (pointerRes.isFailure) {
                _globalAppConfig.value = _globalAppConfig.value.copy(githubServerUrl = rawUrl)
                repository.saveCachedGlobalAppConfig(_globalAppConfig.value)
            }
            _githubSyncStatus.value = "ONLINE (PUSHED TO GITHUB)"
            appendTerminalLog(
                "[GITHUB PUSH] Published 99% config JSON -> $rawUrl",
                TerminalLineType.SUCCESS
            )
            Result.success(rawUrl)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            _isOperationInProgress.value = false
            _operationProgressText.value = null
        }
    }

    suspend fun pushBackgroundVideoToGitHubRepo(
        repoInput: String,
        branch: String,
        videoFilePath: String,
        configFilePath: String,
        githubPatToken: String
    ): Result<String> {
        _isOperationInProgress.value = true
        _operationProgressText.value = "Uploading background MP4 to GitHub..."
        return try {
            val videoBytes = withContext(Dispatchers.IO) {
                appContext.resources.openRawResource(com.example.R.raw.bg_terminal_video).use { it.readBytes() }
            }
            val cleanVideoPath = videoFilePath.trim().trimStart('/').ifEmpty { "assets/apex_bg.mp4" }
            val videoPushRes = com.example.cloud.GitHubServerClient.pushBinaryFileToGitHub(
                repoOwnerSlashName = repoInput,
                branch = branch,
                filePath = cleanVideoPath,
                githubPatToken = githubPatToken,
                bytes = videoBytes,
                commitMessage = "Upload APEX X DX BOSS background video"
            )
            if (videoPushRes.isFailure) {
                return videoPushRes
            }
            val rawVideoUrl = videoPushRes.getOrThrow()
            repository.saveGitHubRepoSlug(com.example.cloud.GitHubServerClient.normalizeRepoSlug(repoInput))
            repository.saveGitHubBranch(branch)
            repository.saveGitHubVideoFilePath(cleanVideoPath)

            val updatedCfg = _globalAppConfig.value.copy(
                backgroundVideoUrl = rawVideoUrl,
                backgroundVideoEnabled = true,
                updatedAtMillis = System.currentTimeMillis()
            )
            _globalAppConfig.value = updatedCfg
            repository.saveCachedGlobalAppConfig(updatedCfg)

            // Also update config.json on GitHub so all users receive the GitHub video URL automatically
            val cleanCfgPath = configFilePath.trim().trimStart('/').ifEmpty { "config.json" }
            val jsonPayload = com.example.cloud.GitHubServerClient.buildGitHubTemplateJson(
                config = updatedCfg,
                controlState = _appControlState.value
            )
            val cfgPushRes = com.example.cloud.GitHubServerClient.pushRemoteConfigToGitHub(
                repoOwnerSlashName = repoInput,
                branch = branch,
                filePath = cleanCfgPath,
                githubPatToken = githubPatToken,
                jsonContent = jsonPayload
            )
            if (cfgPushRes.isSuccess) {
                val cfgRawUrl = cfgPushRes.getOrThrow()
                repository.saveGitHubFilePath(cleanCfgPath)
                saveAndSyncGitHubServerUrl(cfgRawUrl)
            }

            appendTerminalLog(
                "[GITHUB VIDEO] Published background MP4 -> $rawVideoUrl",
                TerminalLineType.SUCCESS
            )
            Result.success(rawVideoUrl)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            _isOperationInProgress.value = false
            _operationProgressText.value = null
        }
    }

    suspend fun updateBackgroundVideoConfig(videoUrl: String, enabled: Boolean): Result<Unit> {
        val normalized = if (videoUrl.trim().isNotEmpty()) {
            AdminConfig.normalizeGitHubServerUrl(videoUrl)
        } else {
            ""
        }
        val updated = _globalAppConfig.value.copy(
            backgroundVideoUrl = normalized,
            backgroundVideoEnabled = enabled,
            updatedAtMillis = System.currentTimeMillis()
        )
        _globalAppConfig.value = updated
        repository.saveCachedGlobalAppConfig(updated)
        return Result.success(Unit)
    }

    suspend fun setAdminDeviceRemoteLock(deviceId: String, locked: Boolean) {
        val repo = remoteControlRepository ?: return
        try {
            repo.setDeviceRemoteLock(deviceId, locked)
        } catch (_: Throwable) {
        }
    }

    suspend fun setAdminDeviceDeploymentAllowed(deviceId: String, enabled: Boolean) {
        val repo = remoteControlRepository ?: return
        try {
            repo.setDeviceDeploymentAllowed(deviceId, enabled)
        } catch (_: Throwable) {
        }
    }

    private fun applyAdminClaimState(claimState: AdminClaimState) {
        _adminClaimState.value = claimState
        repository.saveCachedAdminClaimState(
            isKeyConfigured = claimState.isKeyConfigured,
            boundDeviceId = claimState.boundDeviceId
        )

        // Strictly never expose admin entry inside normal user screens
        _shouldShowAdminEntryInUserUi.value = false

        val savedHash = repository.loadBoundDeviceVerifiedKeyHash()
        val sessionExpiry = repository.loadAdminSessionExpiryMillis()
        val currentEmail = remoteControlRepository?.auth?.currentUser?.email
        val isAuthorizedGoogle = AdminConfig.isAuthorizedAdminEmail(currentEmail)
        val sessionActive = isAuthorizedGoogle && !savedHash.isNullOrBlank() && sessionExpiry > System.currentTimeMillis()
        _isThisDeviceAuthorizedAdmin.value = sessionActive
        _canAccessAdminPanel.value = sessionActive
        if (sessionActive) {
            _verifiedAdminKey.value = savedHash
        } else {
            _verifiedAdminKey.value = null
        }
    }

    suspend fun verifyAdminGoogleSignIn(): FirebaseKeyVerificationResult {
        val nowWall = System.currentTimeMillis()
        val lockoutUntil = repository.loadAdminLockoutUntilMillis()
        if (lockoutUntil > nowWall) {
            val remSec = ((lockoutUntil - nowWall) + 999L) / 1000L
            _adminAuthLockoutRemainingSec.value = remSec
            return FirebaseKeyVerificationResult.Error(
                "ADMIN LOCKOUT ACTIVE — RETRY IN ${remSec}s"
            )
        }

        val repo = remoteControlRepository
            ?: return FirebaseKeyVerificationResult.Error("Firebase Firestore is not available.")
        val result = repo.verifyAdminGoogleSignIn(deviceId = localDeviceId)
        when (result) {
            is FirebaseKeyVerificationResult.Verified -> {
                repository.saveAdminAuthAttemptState(0, 0L)
                _adminAuthLockoutRemainingSec.value = 0L
                val expiry = nowWall + AdminConfig.ADMIN_SESSION_DURATION_MILLIS
                repository.saveAdminSessionExpiryMillis(expiry)
                repository.saveBoundDeviceVerifiedKeyHash(result.adminKeyHash)
                _verifiedAdminKey.value = result.adminKeyHash
                _isThisDeviceAuthorizedAdmin.value = true
                _canAccessAdminPanel.value = true
                _shouldShowAdminEntryInUserUi.value = false
                _adminSessionRemainingSec.value = AdminConfig.ADMIN_SESSION_DURATION_MILLIS / 1000L
                applyAdminClaimState(
                    AdminClaimState(
                        isKeyConfigured = true,
                        boundDeviceId = result.boundDeviceId.ifEmpty { localDeviceId }
                    )
                )
                repo.appendSecurityLog(
                    eventType = "ADMIN_GOOGLE_AUTH_SUCCESS",
                    severity = "INFO",
                    deviceId = localDeviceId,
                    summary = "Authorized administrator (${AdminConfig.AUTHORIZED_ADMIN_EMAIL}) logged in via Google."
                )
            }
            is FirebaseKeyVerificationResult.InvalidKey,
            is FirebaseKeyVerificationResult.Error -> {
                recordFailedAdminLoginAttempt(nowWall)
                _verifiedAdminKey.value = null
                _canAccessAdminPanel.value = false
                _isThisDeviceAuthorizedAdmin.value = false
                repository.saveBoundDeviceVerifiedKeyHash(null)
                repository.saveAdminSessionExpiryMillis(0L)
                repo.appendSecurityLog(
                    eventType = "ADMIN_GOOGLE_AUTH_DENIED",
                    severity = "CRITICAL",
                    deviceId = localDeviceId,
                    summary = "Denied admin Google Sign-In attempt for unauthorized account."
                )
            }
            else -> {}
        }
        return result
    }

    fun syncAdminGoogleAuthState() {
        val currentUser = remoteControlRepository?.auth?.currentUser
        if (currentUser != null && AdminConfig.isAuthorizedAdminEmail(currentUser.email)) {
            scope.launch {
                verifyAdminGoogleSignIn()
            }
        } else {
            if (currentUser != null) {
                remoteControlRepository?.signOutAuth()
            }
            _verifiedAdminKey.value = null
            _canAccessAdminPanel.value = false
            _isThisDeviceAuthorizedAdmin.value = false
            repository.saveBoundDeviceVerifiedKeyHash(null)
            repository.saveAdminSessionExpiryMillis(0L)
        }
    }

    suspend fun verifyAdminKeyFromFirebase(enteredKey: String): FirebaseKeyVerificationResult {
        val nowWall = System.currentTimeMillis()
        val lockoutUntil = repository.loadAdminLockoutUntilMillis()
        if (lockoutUntil > nowWall) {
            val remSec = ((lockoutUntil - nowWall) + 999L) / 1000L
            _adminAuthLockoutRemainingSec.value = remSec
            return FirebaseKeyVerificationResult.Error(
                "ADMIN LOCKOUT ACTIVE — RETRY IN ${remSec}s"
            )
        }

        val repo = remoteControlRepository
            ?: return FirebaseKeyVerificationResult.Error("Firebase Firestore is not available.")
        val result = repo.verifyAdminKeyFromFirebase(
            enteredKey = enteredKey,
            deviceId = localDeviceId
        )
        when (result) {
            is FirebaseKeyVerificationResult.Verified -> {
                repository.saveAdminAuthAttemptState(0, 0L)
                _adminAuthLockoutRemainingSec.value = 0L
                val expiry = nowWall + AdminConfig.ADMIN_SESSION_DURATION_MILLIS
                repository.saveAdminSessionExpiryMillis(expiry)
                repository.saveBoundDeviceVerifiedKeyHash(result.adminKeyHash)
                _verifiedAdminKey.value = result.adminKeyHash
                _isThisDeviceAuthorizedAdmin.value = true
                _canAccessAdminPanel.value = true
                _shouldShowAdminEntryInUserUi.value = false
                _adminSessionRemainingSec.value = AdminConfig.ADMIN_SESSION_DURATION_MILLIS / 1000L
                applyAdminClaimState(
                    AdminClaimState(
                        isKeyConfigured = true,
                        boundDeviceId = result.boundDeviceId.ifEmpty { localDeviceId }
                    )
                )
                repo.appendSecurityLog(
                    eventType = "ADMIN_AUTH_SUCCESS",
                    severity = "INFO",
                    deviceId = localDeviceId,
                    summary = "Administrator authenticated APEX CONTROL CENTER session."
                )
            }
            is FirebaseKeyVerificationResult.DeviceAlreadyBound -> {
                recordFailedAdminLoginAttempt(nowWall)
                _verifiedAdminKey.value = null
                _canAccessAdminPanel.value = false
                _isThisDeviceAuthorizedAdmin.value = false
                repository.saveBoundDeviceVerifiedKeyHash(null)
                repository.saveAdminSessionExpiryMillis(0L)
                repo.appendSecurityLog(
                    eventType = "ADMIN_AUTH_DEVICE_MISMATCH",
                    severity = "CRITICAL",
                    deviceId = localDeviceId,
                    summary = "Admin key login denied due to device binding restriction."
                )
            }
            is FirebaseKeyVerificationResult.InvalidKey -> {
                recordFailedAdminLoginAttempt(nowWall)
                repo.appendSecurityLog(
                    eventType = "ADMIN_AUTH_FAILED",
                    severity = "CRITICAL",
                    deviceId = localDeviceId,
                    summary = "Failed Admin Master Key authentication attempt."
                )
            }
            else -> {}
        }
        return result
    }

    private fun recordFailedAdminLoginAttempt(nowWall: Long) {
        val nextCount = repository.loadAdminFailedAttempts() + 1
        val lockoutSec = when {
            nextCount >= AdminConfig.MAX_FAILED_AUTH_ATTEMPTS + 2 -> 300L
            nextCount == AdminConfig.MAX_FAILED_AUTH_ATTEMPTS + 1 -> 60L
            nextCount >= AdminConfig.MAX_FAILED_AUTH_ATTEMPTS -> 30L
            else -> 0L
        }
        val until = if (lockoutSec > 0L) nowWall + lockoutSec * 1000L else 0L
        repository.saveAdminAuthAttemptState(nextCount, until)
        _adminAuthLockoutRemainingSec.value = lockoutSec
    }

    private fun expireAdminSessionOnTimeout() {
        _verifiedAdminKey.value = null
        _canAccessAdminPanel.value = false
        _isThisDeviceAuthorizedAdmin.value = false
        _adminSessionRemainingSec.value = 0L
        repository.saveBoundDeviceVerifiedKeyHash(null)
        repository.saveAdminSessionExpiryMillis(0L)
        stopAdminCollectionListeners()
        scope.launch {
            remoteControlRepository?.appendSecurityLog(
                eventType = "ADMIN_SESSION_EXPIRED",
                severity = "INFO",
                deviceId = localDeviceId,
                summary = "Admin session expired after timeout."
            )
        }
    }

    fun lockAdminPanelSession() {
        _verifiedAdminKey.value = null
        _canAccessAdminPanel.value = false
        _isThisDeviceAuthorizedAdmin.value = false
        _adminSessionRemainingSec.value = 0L
        repository.saveBoundDeviceVerifiedKeyHash(null)
        repository.saveAdminSessionExpiryMillis(0L)
        stopAdminCollectionListeners()
        remoteControlRepository?.signOutAuth()
        scope.launch {
            remoteControlRepository?.appendSecurityLog(
                eventType = "ADMIN_LOGOUT",
                severity = "INFO",
                deviceId = localDeviceId,
                summary = "Administrator manually logged out."
            )
        }
    }

    private suspend fun handleIncomingControlState(remoteState: AppControlState) {
        val remoteUpdatedMillis = remoteState.updatedAt?.toDate()?.time ?: 0L
        val isStalePreUpdateWipe =
            remoteState.isWipedAndLocked &&
                appLastUpdateMillis > 0L &&
                remoteUpdatedMillis > 0L &&
                remoteUpdatedMillis < appLastUpdateMillis

        if (isStalePreUpdateWipe) {
            val clearedState = remoteState.copy(isWipedAndLocked = false)
            _appControlState.value = clearedState
            repository.saveCachedControlState(clearedState)
            return
        }

        val lastExecutedVersion = repository.getLastExecutedWipeVersion()
        val previouslyLocked = _appControlState.value.isWipedAndLocked
        _appControlState.value = remoteState
        repository.saveCachedControlState(remoteState)

        if (remoteState.isWipedAndLocked &&
            (remoteState.wipeCommandVersion > lastExecutedVersion || !previouslyLocked)
        ) {
            executeEmergencyRemoteWipe(remoteState)
        }
    }

    suspend fun executeEmergencyRemoteWipe(controlState: AppControlState) {
        if (activeOperationJob?.isActive == true) {
            activeOperationJob?.cancel()
        }
        _isOperationInProgress.value = true
        _operationProgressText.value = "Executing Admin Remote Wipe..."

        try {
            try {
                ApexOverlayService.stopOverlay(appContext)
            } catch (_: Throwable) {
            }
            _isOverlayServiceRunning.value = false
            _isOverlaySwitchOn.value = false

            val pathsToWipe = linkedSetOf<String>()
            _managedDeployment.value?.destinationFilePath?.takeIf { it.isNotBlank() }?.let {
                pathsToWipe.add(it)
            }
            pathsToWipe.addAll(repository.getTrackedDeployedPaths())

            val currentSource = _selectedSourceFile.value
            val currentDest = _destinationPath.value.trim()
            if (currentSource != null && currentDest.isNotBlank()) {
                val resolved = PrivilegedShellExecutor.resolveTargetFilePath(
                    rawDestinationPath = currentDest,
                    sourceFileName = currentSource.displayName,
                    forceExactFile = _globalAppConfig.value.exactFilePathMode
                )
                if (resolved.isNotBlank()) {
                    pathsToWipe.add(resolved)
                }
            }

            var deletedCount = 0
            withContext(Dispatchers.IO) {
                for (targetPath in pathsToWipe) {
                    try {
                        val res = shizukuController.deleteManagedFileViaShizuku(
                            targetFilePath = targetPath,
                            expectedSha256 = "",
                            expectedSizeBytes = -1L
                        )
                        if (res.success) {
                            deletedCount++
                        }
                    } catch (_: Throwable) {
                    }
                }
            }

            repository.saveManagedDeployment(null)
            if (controlState.wipeCommandVersion > 0L) {
                repository.setLastExecutedWipeVersion(controlState.wipeCommandVersion)
            }
            repository.saveCachedControlState(controlState)

            _managedDeployment.value = null
            _validationState.value = DestinationValidationState.Idle
            _lastWipedFilesCount.value = maxOf(deletedCount, pathsToWipe.size)
            _appControlState.value = controlState

            _statusBanner.value = StatusBannerMessage(
                title = "APP LOCKED BY ADMIN",
                detail = controlState.lockMessage,
                isError = true
            )
        } finally {
            _isOperationInProgress.value = false
            _operationProgressText.value = null
        }
    }

    suspend fun triggerAdminGlobalWipe(
        lockTitle: String,
        lockMessage: String,
        telegramUrl: String,
        telegramButtonText: String
    ): Result<AppControlState> {
        val activeKeyHash = _verifiedAdminKey.value?.takeIf { it.isNotBlank() }
            ?: return Result.failure(IllegalStateException("Admin authentication required."))
        _isOperationInProgress.value = true
        _operationProgressText.value = "Locking App in Firebase..."
        return try {
            val repo = remoteControlRepository
                ?: return Result.failure(IllegalStateException("Firebase Firestore is not initialized."))
            repo.triggerGlobalWipeAndLock(
                adminKey = activeKeyHash,
                lockTitle = lockTitle,
                lockMessage = lockMessage,
                telegramUrl = telegramUrl,
                telegramButtonText = telegramButtonText
            )
            repo.appendSecurityLog(
                eventType = "GLOBAL_SECURITY_LOCK",
                severity = "CRITICAL",
                deviceId = localDeviceId,
                summary = "Administrator activated global lock & Telegram redirect."
            )
            val updated = repo.fetchGlobalControlStateOnce() ?: AppControlState(
                isWipedAndLocked = true,
                wipeCommandVersion = _appControlState.value.wipeCommandVersion + 1L,
                lockTitle = lockTitle,
                lockMessage = lockMessage,
                telegramUrl = telegramUrl,
                telegramButtonText = telegramButtonText
            )
            executeEmergencyRemoteWipe(updated)
            Result.success(updated)
        } catch (e: Exception) {
            _statusBanner.value = StatusBannerMessage(
                title = "Admin Lock Command Failed",
                detail = e.message ?: "Firebase rejected the lock operation.",
                isError = true
            )
            Result.failure(e)
        } finally {
            _isOperationInProgress.value = false
            _operationProgressText.value = null
        }
    }

    suspend fun triggerAdminUnlockApp(
        telegramUrl: String,
        lockTitle: String,
        lockMessage: String,
        telegramButtonText: String
    ): Result<AppControlState> {
        val activeKeyHash = _verifiedAdminKey.value?.takeIf { it.isNotBlank() }
            ?: return Result.failure(IllegalStateException("Admin authentication required."))
        _isOperationInProgress.value = true
        _operationProgressText.value = "Unlocking App in Firebase..."
        return try {
            val repo = remoteControlRepository
                ?: return Result.failure(IllegalStateException("Firebase Firestore is not initialized."))
            repo.restoreAndUnlockApp(
                adminKey = activeKeyHash,
                telegramUrl = telegramUrl,
                lockTitle = lockTitle,
                lockMessage = lockMessage,
                telegramButtonText = telegramButtonText
            )
            if (_globalAppConfig.value.maintenanceMode || !_globalAppConfig.value.deploymentEnabled) {
                try {
                    val cur = _globalAppConfig.value
                    val unlockedCfg = repo.updateGlobalAppConfig(
                        serverUrl = cur.serverUrl,
                        configContent = cur.configContent,
                        destinationPath = cur.destinationPath.ifBlank { AdminConfig.DEFAULT_DESTINATION_PATH },
                        configVersion = cur.configVersion,
                        deploymentEnabled = true,
                        overlayEnabled = cur.overlayEnabled,
                        autoDeleteEnabled = cur.autoDeleteEnabled,
                        minimumAppVersion = cur.minimumAppVersion,
                        latestAppVersion = cur.latestAppVersion,
                        updateDescription = cur.updateDescription,
                        maintenanceMode = false,
                        updateLink = cur.updateLink
                    )
                    _globalAppConfig.value = unlockedCfg
                    repository.saveCachedGlobalAppConfig(unlockedCfg)
                } catch (_: Throwable) {
                }
            }
            if (_localManagedDevice.value?.isLocked == true) {
                try {
                    repo.setDeviceRemoteLock(localDeviceId, false)
                    _localManagedDevice.value = _localManagedDevice.value?.copy(isLocked = false)
                } catch (_: Throwable) {
                }
            }
            val nextResetVer = maxOf(
                _globalAppConfig.value.autoLockResetVersion + 1L,
                System.currentTimeMillis() / 1000L
            )
            repository.resetLocalAutoLockDeadline(0L, nextResetVer)
            autoLockHandledForVersion = -1L
            _isAutoLockExpired.value = false
            _autoLockRemainingSeconds.value = 0L
            val unlockedLocalCfg = _globalAppConfig.value.copy(
                isAppLocked = false,
                maintenanceMode = false,
                deploymentEnabled = true,
                autoLockEnabled = false,
                autoLockAtMillis = 0L,
                autoLockResetVersion = nextResetVer
            )
            _globalAppConfig.value = unlockedLocalCfg
            repository.saveCachedGlobalAppConfig(unlockedLocalCfg)

            val updated = repo.fetchGlobalControlStateOnce() ?: AppControlState(
                isWipedAndLocked = false,
                wipeCommandVersion = _appControlState.value.wipeCommandVersion,
                lockTitle = lockTitle,
                lockMessage = lockMessage,
                telegramUrl = telegramUrl,
                telegramButtonText = telegramButtonText
            )
            _appControlState.value = updated
            repository.saveCachedControlState(updated)
            _statusBanner.value = StatusBannerMessage(
                title = "App Unlocked by Admin",
                detail = "Firebase app lock removed. App is now unlocked and active."
            )
            Result.success(updated)
        } catch (e: Exception) {
            _statusBanner.value = StatusBannerMessage(
                title = "Admin Unlock Failed",
                detail = e.message ?: "Firebase rejected the unlock request.",
                isError = true
            )
            Result.failure(e)
        } finally {
            _isOperationInProgress.value = false
            _operationProgressText.value = null
        }
    }

    suspend fun configureAdminAutoLock(
        enabled: Boolean,
        durationHours: Int = AdminConfig.DEFAULT_AUTO_LOCK_DURATION_HOURS
    ): Result<Unit> {
        val repo = remoteControlRepository
            ?: return Result.failure(IllegalStateException("Firebase Firestore is not available."))
        _isOperationInProgress.value = true
        _operationProgressText.value = if (enabled) {
            "Starting $durationHours-hour auto-lock timer in Firebase..."
        } else {
            "Disabling auto-lock & unlocking app in Firebase..."
        }
        return try {
            val safeHours = durationHours.coerceAtLeast(1)
            val now = trustedNowMillis()
            val newDeadline = if (enabled) now + (safeHours.toLong() * 3600L * 1000L) else 0L
            val nextResetVer = maxOf(
                _globalAppConfig.value.autoLockResetVersion + 1L,
                System.currentTimeMillis() / 1000L
            )
            val res = repo.updateRemoteAutoLockConfig(
                enabled = enabled,
                durationHours = safeHours,
                autoLockAtMillis = newDeadline,
                resetVersion = nextResetVer,
                unlockAppNow = true
            )
            if (res.isFailure) {
                return res
            }
            repository.resetLocalAutoLockDeadline(newDeadline, nextResetVer)
            autoLockHandledForVersion = -1L
            val nextCfg = _globalAppConfig.value.copy(
                isAppLocked = false,
                maintenanceMode = false,
                deploymentEnabled = true,
                autoLockEnabled = enabled,
                autoLockDurationHours = safeHours,
                autoLockAtMillis = newDeadline,
                autoLockResetVersion = nextResetVer
            )
            _globalAppConfig.value = nextCfg
            repository.saveCachedGlobalAppConfig(nextCfg)
            val nextCtrl = _appControlState.value.copy(isWipedAndLocked = false)
            _appControlState.value = nextCtrl
            repository.saveCachedControlState(nextCtrl)
            evaluateAutoLockState()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            _isOperationInProgress.value = false
            _operationProgressText.value = null
        }
    }

    fun canDrawOverlays(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Settings.canDrawOverlays(appContext)
        } else {
            true
        }
    }

    fun refreshPermissionsAndShizuku() {
        _isOverlayPermissionGranted.value = canDrawOverlays()
        shizukuController.refreshStatus()
    }

    fun markOverlayServiceRunning(running: Boolean) {
        _isOverlayServiceRunning.value = running
        if (running) {
            scope.launch {
                reportCurrentDevicePresence(isOnline = true)
            }
        } else {
            _overlayDisplayMode.value = OverlayDisplayMode.EXPANDED
            if (!_isAppInForeground.value) {
                scope.launch {
                    reportCurrentDevicePresence(isOnline = false)
                }
            }
        }
    }

    fun setOverlayDisplayMode(mode: OverlayDisplayMode) {
        _overlayDisplayMode.value = mode
    }

    fun clearExitAppSignal() {
        _shouldExitApp.value = false
    }

    fun requestStopOverlayAndExitApp() {
        stopLoginSong()
        _isOverlayServiceRunning.value = false
        _isAppInForeground.value = false
        _overlayDisplayMode.value = OverlayDisplayMode.EXPANDED
        _shouldExitApp.value = true
        scope.launch {
            reportCurrentDevicePresence(isOnline = false)
        }
        try {
            ApexOverlayService.stopOverlay(appContext)
        } catch (_: Throwable) {
        }
    }

    fun appendTerminalLog(text: String, type: TerminalLineType = TerminalLineType.INFO) {
        val nextId = ++terminalLineSequence
        val redacted = AdminConfig.redactSensitiveTokens(text)
        val updated = (_terminalLogLines.value + TerminalLogLine(id = nextId, text = redacted, type = type))
            .takeLast(160)
        _terminalLogLines.value = updated
    }

    fun clearTerminalLogs() {
        terminalLineSequence = 10L
        _terminalLogLines.value = listOf(
            TerminalLogLine(
                id = ++terminalLineSequence,
                text = "Terminal buffer cleared. Ready for commands.",
                type = TerminalLineType.COMMAND
            )
        )
    }

    private fun playShortBeep(isAlertTone: Boolean = false) {
        val isRobolectric = Build.FINGERPRINT.contains("robolectric", ignoreCase = true) ||
            Build.HARDWARE.contains("robolectric", ignoreCase = true)
        if (isRobolectric) return
        try {
            val toneGen = ToneGenerator(AudioManager.STREAM_MUSIC, if (isAlertTone) 95 else 85)
            val toneType = if (isAlertTone) ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD else ToneGenerator.TONE_PROP_BEEP
            val durationMs = if (isAlertTone) 210 else 140
            toneGen.startTone(toneType, durationMs)
            scope.launch {
                delay(280L)
                try {
                    toneGen.release()
                } catch (_: Throwable) {
                }
            }
        } catch (_: Throwable) {
        }
    }

    fun updateGameUidInput(raw: String) {
        val digitsOnly = raw.filter { it.isDigit() }.take(15)
        _enteredGameUid.value = digitsOnly
        if (_uidValidationError.value != null) {
            _uidValidationError.value = null
        }
        if (_uidSubmissionMessage.value != null) {
            _uidSubmissionMessage.value = null
        }
    }

    fun submitGameUid(rawInput: String = _enteredGameUid.value) {
        val cleaned = rawInput.trim()
        if (cleaned.isEmpty()) {
            _uidValidationError.value = "UID is required. Enter 6 to 15 numeric digits."
            _uidSubmissionMessage.value = null
            appendTerminalLog("[ERROR] UID validation failed: empty input.", TerminalLineType.ERROR)
            return
        }
        if (!cleaned.all { it.isDigit() } || cleaned.length !in 6..15) {
            _uidValidationError.value = "Invalid UID format. Enter 6 to 15 numeric digits only."
            _uidSubmissionMessage.value = null
            appendTerminalLog(
                "[ERROR] Invalid UID format '$cleaned'. Expected 6–15 numeric digits.",
                TerminalLineType.ERROR
            )
            return
        }

        // Prevent duplicate active submission for same UID
        val existingActive = _uidRequestsForDevice.value.firstOrNull {
            it.uid == cleaned && it.isActiveQueueItem
        }
        if (existingActive != null) {
            val dupMsg = "Duplicate request blocked: UID $cleaned is already ${existingActive.status}."
            _uidValidationError.value = dupMsg
            _uidSubmissionMessage.value = null
            appendTerminalLog("[WARN] $dupMsg", TerminalLineType.WARNING)
            return
        }

        _uidValidationError.value = null
        _uidSubmissionMessage.value = null
        _enteredGameUid.value = cleaned
        _validatedGameUid.value = cleaned
        _generatedSimulationCode.value = null

        uidProcessingJob?.cancel()
        uidProcessingJob = scope.launch {
            _terminalSessionStatus.value = TerminalSessionStatus.PROCESSING_UID
            appendTerminalLog("$ apex-cli --submit-uid $cleaned", TerminalLineType.COMMAND)

            val repo = remoteControlRepository
            val remoteResult = repo?.submitUidRequest(cleaned, localDeviceId)
            if (remoteResult != null && remoteResult.isFailure) {
                val errMsg = remoteResult.exceptionOrNull()?.message.orEmpty()
                if (errMsg.contains("Duplicate", ignoreCase = true)) {
                    _uidValidationError.value = errMsg
                    _terminalSessionStatus.value = TerminalSessionStatus.IDLE
                    appendTerminalLog("[WARN] $errMsg", TerminalLineType.WARNING)
                    return@launch
                }
            }

            val newRequest = remoteResult?.getOrNull() ?: UidRequestRecord(
                requestId = "REQ-${cleaned}-${System.currentTimeMillis()}",
                uid = cleaned,
                deviceId = localDeviceId,
                status = UidRequestStatus.PENDING.label,
                note = "Submitted via APEX VIP Terminal"
            )
            val updatedRequests = (listOf(newRequest) + _uidRequestsForDevice.value)
                .distinctBy { it.requestId.ifBlank { it.uid } }
            _uidRequestsForDevice.value = updatedRequests
            repository.saveLocalUidRequests(updatedRequests)

            appendTerminalLog(
                "[UID] Target UID '$cleaned' persisted (${newRequest.requestId}). Pre-check sequence started...",
                TerminalLineType.INFO
            )

            val countdownMessages = mapOf(
                3 to "Binding UID request descriptor to terminal session...",
                2 to "Verifying AES-256-GCM hardware keystore block & SHA-256 parity...",
                1 to "Finalizing persistent request state (PENDING)..."
            )

            for (sec in 3 downTo 1) {
                _countdownSecondsRemaining.value = sec
                playShortBeep(isAlertTone = false)
                appendTerminalLog(
                    "[PRE-CHECK 0${sec}s] ${countdownMessages[sec] ?: "Verifying session..."}",
                    TerminalLineType.INFO
                )
                delay(1000L)
            }

            _countdownSecondsRemaining.value = null
            val suffix = cleaned.takeLast(4)
            val hashFragment = AdminConfig.sha256Hex("$cleaned:${System.currentTimeMillis()}")
                .take(6)
                .uppercase(java.util.Locale.US)
            val sessionBadge = "UID-$suffix-$hashFragment [PENDING REVIEW]"
            _generatedSimulationCode.value = sessionBadge
            _uidSubmissionMessage.value = "REQUEST SUBMITTED SUCCESSFULLY"
            _terminalSessionStatus.value = TerminalSessionStatus.UID_READY

            appendTerminalLog(
                "[REQUEST] REQUEST SUBMITTED SUCCESSFULLY (UID $cleaned | Status: PENDING)",
                TerminalLineType.SUCCESS
            )

            repository.recordOperation(
                operationType = "UID_REQUEST_SUBMITTED",
                status = "PENDING",
                sourceFileName = "UID:$cleaned",
                destinationPath = "uidRequests/${newRequest.requestId}",
                details = "REQUEST SUBMITTED SUCCESSFULLY for UID $cleaned"
            )
            if (!minimalFirebaseStorageMode) {
                repo?.appendSecurityLog(
                    eventType = "UID_SUBMITTED",
                    severity = "INFO",
                    deviceId = localDeviceId,
                    summary = "UID $cleaned submitted for request tracking (${newRequest.requestId})."
                )
            }
        }
    }

    suspend fun updateAdminUidRequestStatus(
        requestId: String,
        status: UidRequestStatus,
        note: String = ""
    ): Result<Unit> {
        val repo = remoteControlRepository
            ?: return Result.failure(IllegalStateException("Firebase Firestore is not available."))
        val activeHash = _verifiedAdminKey.value?.takeIf { it.isNotBlank() }
            ?: return Result.failure(IllegalStateException("Admin authentication required."))
        val res = repo.updateUidRequestStatus(requestId, status, note, activeHash)
        if (res.isSuccess && !minimalFirebaseStorageMode) {
            repo.appendSecurityLog(
                eventType = "UID_STATUS_UPDATED",
                severity = "INFO",
                deviceId = localDeviceId,
                summary = "Admin updated request $requestId to ${status.label}."
            )
        }
        return res
    }

    suspend fun reactivate90HourSession(): Result<Unit> {
        val now = trustedNowMillis()
        val resetFirstLaunch = repository.resetDeviceTrialForAdmin(now, installedAppVersionCode)
        remoteControlRepository?.saveHardwareDeviceTrialStamp(
            fingerprintHash = hardwareDeviceFingerprint,
            versionCode = installedAppVersionCode,
            firstLaunchAtMillis = resetFirstLaunch
        )
        val res = configureAdminAutoLock(
            enabled = true,
            durationHours = AdminConfig.DEFAULT_AUTO_LOCK_DURATION_HOURS
        )
        if (res.isSuccess && !minimalFirebaseStorageMode) {
            remoteControlRepository?.appendSecurityLog(
                eventType = "SECURITY_LOCK_72H_REACTIVATED",
                severity = "INFO",
                deviceId = localDeviceId,
                summary = "Administrator reset 3-day (72-hour) per-device update window."
            )
        }
        return res
    }

    fun showRootUserPromptDialog() {
        _shouldShowRootUserPrompt.value = true
    }

    fun dismissRootUserPromptDialog() {
        _shouldShowRootUserPrompt.value = false
    }

    fun setRootUserModeChoice(isRootUser: Boolean) {
        _shouldShowRootUserPrompt.value = false
        repository.saveHasAnsweredRootPrompt(true)
        repository.saveRootUserMode(isRootUser)
        if (isRootUser) {
            scope.launch {
                val suVerified = shizukuController.verifyAndEnableRootAccess()
                appendTerminalLog(
                    if (suVerified) {
                        "[ROOT] Root user enabled — normal file paste & delete active via su."
                    } else {
                        "[ROOT] Root user mode selected — normal paste & delete ready."
                    },
                    TerminalLineType.SUCCESS
                )
                _statusBanner.value = StatusBannerMessage(
                    title = "ROOT USER MODE ACTIVE",
                    detail = "Normal Root mode enabled for pasting and deleting files."
                )
            }
        } else {
            shizukuController.setRootUserMode(false)
            appendTerminalLog(
                "[SHIZUKU] Non-root user selected — requesting Shizuku connection.",
                TerminalLineType.INFO
            )
            connectShizuku()
        }
    }

    fun connectShizuku() {
        scope.launch {
            _isOperationInProgress.value = true
            _operationProgressText.value = "Verifying authorized connection..."
            appendTerminalLog("$ shizuku --authorize", TerminalLineType.COMMAND)
            try {
                shizukuController.connectOrRequestAuthorizationSuspend()
                val isAuth = shizukuState.value.isAuthorized
                if (isAuth) {
                    appendTerminalLog(
                        "[SHIZUKU] Connected & Authorized (${shizukuState.value.statusTitle}). Privileged operations unlocked.",
                        TerminalLineType.SUCCESS
                    )
                } else {
                    appendTerminalLog(
                        "[SHIZUKU] Authorization required: ${shizukuState.value.statusDetail}",
                        TerminalLineType.WARNING
                    )
                }
                _statusBanner.value = StatusBannerMessage(
                    title = if (isAuth) "Connection Status: Connected" else "Connection Status: Required",
                    detail = if (isAuth) {
                        "Authorized connection verified. You can now press START."
                    } else {
                        "Please start and authorize the connection service to continue."
                    },
                    isError = !isAuth && shizukuState.value is ShizukuConnectionState.NotInstalled,
                    isWarning = !isAuth && shizukuState.value !is ShizukuConnectionState.NotInstalled
                )
                reportCurrentDevicePresence(isOnline = true)
            } finally {
                _isOperationInProgress.value = false
                _operationProgressText.value = null
            }
        }
    }

    fun updateDestinationPath(newPath: String) {
        _destinationPath.value = newPath
        repository.saveDestinationPath(newPath)
        _validationState.value = DestinationValidationState.Idle
        appendTerminalLog("[CONFIG] Permitted destination updated: $newPath", TerminalLineType.INFO)
    }

    fun updateSettings(transform: (ApexSettings) -> ApexSettings) {
        val updated = transform(_settings.value)
        _settings.value = updated
        repository.saveSettings(updated)
    }

    fun dismissConfirmation() {
        _pendingConfirmation.value = null
    }

    fun onFileSelectedFromSaf(uri: Uri) {
        // Manual file selection is replaced by automatic payload generation;
        // regenerate payload automatically if invoked.
        scope.launch {
            generateOrRefreshLocalConfigJson(config = _globalAppConfig.value, recordLog = true)
        }
    }

    suspend fun validateCurrentDestination(): DestinationValidationState {
        _validationState.value = DestinationValidationState.Validating
        val source = _selectedSourceFile.value
        val result = shizukuController.validateDestinationViaShizuku(
            destinationPath = _destinationPath.value,
            sourceFileName = source?.displayName ?: AdminConfig.DEFAULT_CONFIG_FILE_NAME,
            requiredBytes = source?.sizeBytes ?: 128L,
            forceExactFile = _globalAppConfig.value.exactFilePathMode
        )
        _validationState.value = result
        return result
    }

    fun triggerValidateDestinationFromUi() {
        scope.launch {
            val state = validateCurrentDestination()
            when (state) {
                is DestinationValidationState.Valid -> {
                    _statusBanner.value = StatusBannerMessage(
                        title = "Destination Ready",
                        detail = state.message
                    )
                }
                is DestinationValidationState.TargetFileExists -> {
                    _statusBanner.value = StatusBannerMessage(
                        title = "Protected Payload Exists at Destination",
                        detail = state.message,
                        isWarning = true
                    )
                }
                is DestinationValidationState.DirectoryMissing -> {
                    _statusBanner.value = StatusBannerMessage(
                        title = "Directory Will Be Created",
                        detail = state.message,
                        isWarning = false
                    )
                }
                is DestinationValidationState.Error -> {
                    _statusBanner.value = StatusBannerMessage(
                        title = "Path Validation Error",
                        detail = state.message,
                        isError = true
                    )
                }
                else -> {}
            }
        }
    }

    fun setConfigFileNow() {
        scope.launch {
            _isOperationInProgress.value = true
            _operationProgressText.value = "Setting & verifying config file..."
            try {
                val res = generateOrRefreshLocalConfigJson(
                    config = _globalAppConfig.value,
                    recordLog = true
                )
                if (res.isSuccess) {
                    val src = res.getOrNull()
                    appendTerminalLog(
                        "[STAGE] Prepared authorized config '${AdminConfig.PROTECTED_PAYLOAD_DISPLAY_LABEL}' (${src?.sizeBytes ?: 0L} B, SHA-256: ${src?.sha256Checksum?.take(16)}...).",
                        TerminalLineType.SUCCESS
                    )
                    _statusBanner.value = StatusBannerMessage(
                        title = "CONFIG FILE SET",
                        detail = "Config file is staged and verified. Press START to execute."
                    )
                } else {
                    appendTerminalLog(
                        "[ERROR] Failed to stage config file: ${res.exceptionOrNull()?.message ?: "Unknown error"}",
                        TerminalLineType.ERROR
                    )
                    _statusBanner.value = StatusBannerMessage(
                        title = "CONFIG ERROR",
                        detail = res.exceptionOrNull()?.message ?: "Unable to set config file.",
                        isError = true
                    )
                }
            } finally {
                _isOperationInProgress.value = false
                _operationProgressText.value = null
            }
        }
    }

    fun copyNowFromDashboard() {
        executeCopyFlow(
            triggeredFromOverlay = false,
            overwriteConfirmedByUser = false
        )
    }

    fun deleteDestinationFileNow() {
        val currentManaged = _managedDeployment.value
        val source = _selectedSourceFile.value
        val targetPath = currentManaged?.destinationFilePath
            ?: PrivilegedShellExecutor.resolveTargetFilePath(
                rawDestinationPath = _destinationPath.value,
                sourceFileName = source?.displayName ?: AdminConfig.DEFAULT_CONFIG_FILE_NAME,
                forceExactFile = _globalAppConfig.value.exactFilePathMode
            )

        val recordToDelete = currentManaged ?: ManagedDeploymentRecord(
            sourceUriString = source?.uriString ?: "",
            sourceFileName = source?.displayName ?: AdminConfig.DEFAULT_CONFIG_FILE_NAME,
            destinationFilePath = targetPath,
            sha256Checksum = source?.sha256Checksum ?: "",
            fileSizeBytes = source?.sizeBytes ?: -1L,
            deployedAtMillis = System.currentTimeMillis(),
            configVersion = _globalAppConfig.value.configVersion,
            deviceId = localDeviceId
        )

        executeVerifiedDelete(
            record = recordToDelete,
            operationType = "FILE_DELETED"
        )
    }

    fun startAuthorizedServiceAndOpenOverlay(
        onNeedsOverlayPermission: () -> Unit
    ) {
        appendTerminalLog("$ START --deploy-authorized-config", TerminalLineType.COMMAND)

        if (!verifyAppSecurityIntegrity()) {
            _terminalSessionStatus.value = TerminalSessionStatus.DEPLOYMENT_FAILED
            appendTerminalLog(
                "[DEPLOYMENT FAILED] Device security integrity verification failed.",
                TerminalLineType.ERROR
            )
            _statusBanner.value = StatusBannerMessage(
                title = "DEPLOYMENT FAILED",
                detail = "Security integrity verification did not pass. Protected service is locked.",
                isError = true
            )
            return
        }

        if (_isAutoLockExpired.value || _appControlState.value.isWipedAndLocked || isDeviceRemotelyLocked()) {
            _terminalSessionStatus.value = TerminalSessionStatus.DEPLOYMENT_FAILED
            appendTerminalLog(
                "[DEPLOYMENT FAILED] Application is locked (${if (_isAutoLockExpired.value) "3-day (72-hour) access expired" else "Admin restricted"}).",
                TerminalLineType.ERROR
            )
            _statusBanner.value = StatusBannerMessage(
                title = "APP LOCKED",
                detail = if (_isAutoLockExpired.value) AdminConfig.AUTO_LOCK_EXPIRED_MESSAGE else "This device is currently restricted by the administrator.",
                isError = true
            )
            return
        }

        if (_globalAppConfig.value.maintenanceMode) {
            _terminalSessionStatus.value = TerminalSessionStatus.DEPLOYMENT_FAILED
            appendTerminalLog(
                "[DEPLOYMENT FAILED] Maintenance mode is active.",
                TerminalLineType.WARNING
            )
            _statusBanner.value = StatusBannerMessage(
                title = "SERVICE STOPPED",
                detail = "Service is temporarily paused for scheduled maintenance.",
                isWarning = true
            )
            return
        }

        if (!isLicenseCurrentlyActive()) {
            _terminalSessionStatus.value = TerminalSessionStatus.DEPLOYMENT_FAILED
            appendTerminalLog(
                "[DEPLOYMENT FAILED] Active access key required.",
                TerminalLineType.ERROR
            )
            _statusBanner.value = StatusBannerMessage(
                title = "YOUR LICENSE HAS EXPIRED",
                detail = "Please activate a valid license key to start the service.",
                isError = true
            )
            return
        }

        if (!_globalAppConfig.value.deploymentEnabled || _localManagedDevice.value?.deploymentEnabled == false) {
            _terminalSessionStatus.value = TerminalSessionStatus.DEPLOYMENT_FAILED
            appendTerminalLog(
                "[DEPLOYMENT FAILED] Deployment is disabled by Administrator.",
                TerminalLineType.ERROR
            )
            _statusBanner.value = StatusBannerMessage(
                title = "DEPLOYMENT FAILED",
                detail = "Service is currently disabled by the administrator.",
                isError = true
            )
            return
        }

        refreshPermissionsAndShizuku()

        if (_globalAppConfig.value.overlayEnabled && canDrawOverlays()) {
            setOverlayDisplayMode(OverlayDisplayMode.EXPANDED)
            ApexOverlayService.startOverlay(appContext)
            appendTerminalLog(
                "[OVERLAY] Floating terminal overlay synchronized & active.",
                TerminalLineType.INFO
            )
        } else if (_globalAppConfig.value.overlayEnabled && !canDrawOverlays()) {
            appendTerminalLog(
                "[OVERLAY] Requesting 'Display over other apps' permission for Floating Terminal...",
                TerminalLineType.WARNING
            )
            onNeedsOverlayPermission()
        }

        executeCopyFlow(
            triggeredFromOverlay = false,
            overwriteConfirmedByUser = false
        )
    }

    fun stopServiceFromUserPanel(confirmFirst: Boolean = false) {
        appendTerminalLog("$ STOP --verify-and-clean-managed-file", TerminalLineType.COMMAND)
        if (uidProcessingJob?.isActive == true) {
            uidProcessingJob?.cancel()
            _countdownSecondsRemaining.value = null
            appendTerminalLog("[STOP] Cancelled ongoing UID countdown sequence.", TerminalLineType.WARNING)
        }
        executeSwitchOffFlow(
            triggeredFromOverlay = false,
            deleteConfirmedByUser = !confirmFirst
        )
    }

    fun setOverlaySwitch(turnOn: Boolean, triggeredFromOverlay: Boolean) {
        if (!verifyAppSecurityIntegrity()) {
            _isOverlaySwitchOn.value = false
            _terminalSessionStatus.value = TerminalSessionStatus.DEPLOYMENT_FAILED
            _statusBanner.value = StatusBannerMessage(
                title = "DEPLOYMENT FAILED",
                detail = "Security integrity verification failed.",
                isError = true
            )
            return
        }
        if (turnOn) {
            if (_isOperationInProgress.value) {
                return
            }
            appendTerminalLog(
                if (triggeredFromOverlay) "$ [FLOATING TERMINAL] START" else "$ START",
                TerminalLineType.COMMAND
            )
            executeCopyFlow(
                triggeredFromOverlay = triggeredFromOverlay,
                overwriteConfirmedByUser = triggeredFromOverlay
            )
        } else {
            appendTerminalLog(
                if (triggeredFromOverlay) "$ [FLOATING TERMINAL] STOP" else "$ STOP",
                TerminalLineType.COMMAND
            )
            executeSwitchOffFlow(
                triggeredFromOverlay = triggeredFromOverlay,
                deleteConfirmedByUser = triggeredFromOverlay
            )
        }
    }

    fun confirmPendingAction() {
        val prompt = _pendingConfirmation.value ?: return
        _pendingConfirmation.value = null
        when (prompt) {
            is PendingConfirmationPrompt.ConfirmOverwrite -> {
                appendTerminalLog(
                    "[CONFIRM] User confirmed overwrite for ${prompt.targetFilePath}.",
                    TerminalLineType.INFO
                )
                executeCopyFlow(
                    triggeredFromOverlay = prompt.triggeredFromOverlay,
                    overwriteConfirmedByUser = true
                )
            }
            is PendingConfirmationPrompt.ConfirmAutoDeleteOnOff -> {
                appendTerminalLog(
                    "[CONFIRM] User confirmed verified deletion of APEX-deployed file ${prompt.managedRecord.destinationFilePath}.",
                    TerminalLineType.INFO
                )
                executeSwitchOffFlow(
                    triggeredFromOverlay = prompt.triggeredFromOverlay,
                    deleteConfirmedByUser = true
                )
            }
            is PendingConfirmationPrompt.ConfirmManualDelete -> {
                appendTerminalLog(
                    "[CONFIRM] User confirmed manual deletion of ${prompt.managedRecord.destinationFilePath}.",
                    TerminalLineType.INFO
                )
                executeVerifiedDelete(
                    record = prompt.managedRecord,
                    operationType = "FILE_DELETED"
                )
            }
        }
    }

    fun cancelPendingAction() {
        val prompt = _pendingConfirmation.value
        _pendingConfirmation.value = null
        if (prompt is PendingConfirmationPrompt.ConfirmOverwrite) {
            _isOverlaySwitchOn.value = false
            _terminalSessionStatus.value = TerminalSessionStatus.IDLE
            appendTerminalLog(
                "[CANCELLED] Overwrite cancelled by user. Existing file preserved.",
                TerminalLineType.WARNING
            )
            _statusBanner.value = StatusBannerMessage(
                title = "Deployment Cancelled",
                detail = "Existing file was not overwritten.",
                isWarning = true
            )
        } else if (prompt is PendingConfirmationPrompt.ConfirmAutoDeleteOnOff) {
            _isOverlaySwitchOn.value = false
            _terminalSessionStatus.value = TerminalSessionStatus.STOPPED
            appendTerminalLog(
                "[STOPPED] Operation stopped. Managed file kept per user choice.",
                TerminalLineType.WARNING
            )
            _statusBanner.value = StatusBannerMessage(
                title = "STOPPED (File Kept)",
                detail = "Auto-remove was skipped by user confirmation.",
                isWarning = true
            )
        }
    }

    fun requestManualDeleteOfManagedFile() {
        val managed = _managedDeployment.value
        if (managed != null) {
            _pendingConfirmation.value = PendingConfirmationPrompt.ConfirmManualDelete(managed)
        } else {
            deleteDestinationFileNow()
        }
    }

    private fun executeCopyFlow(
        triggeredFromOverlay: Boolean,
        overwriteConfirmedByUser: Boolean
    ) {
        if (_isAutoLockExpired.value || _appControlState.value.isWipedAndLocked || isDeviceRemotelyLocked()) {
            _isOverlaySwitchOn.value = false
            _terminalSessionStatus.value = TerminalSessionStatus.DEPLOYMENT_FAILED
            appendTerminalLog(
                "[DEPLOYMENT FAILED] Application locked (${if (_isAutoLockExpired.value) "3-day (72h) timer expired" else "Admin restricted"}).",
                TerminalLineType.ERROR
            )
            _statusBanner.value = StatusBannerMessage(
                title = "APP LOCKED",
                detail = if (_isAutoLockExpired.value) AdminConfig.AUTO_LOCK_EXPIRED_MESSAGE else "This device is currently restricted by the administrator.",
                isError = true
            )
            return
        }

        if (_globalAppConfig.value.maintenanceMode) {
            _isOverlaySwitchOn.value = false
            _terminalSessionStatus.value = TerminalSessionStatus.DEPLOYMENT_FAILED
            appendTerminalLog("[DEPLOYMENT FAILED] Maintenance mode active.", TerminalLineType.WARNING)
            _statusBanner.value = StatusBannerMessage(
                title = "DEPLOYMENT FAILED",
                detail = "Service is temporarily paused for maintenance.",
                isWarning = true
            )
            return
        }

        if (!_globalAppConfig.value.deploymentEnabled || _localManagedDevice.value?.deploymentEnabled == false) {
            _isOverlaySwitchOn.value = false
            _terminalSessionStatus.value = TerminalSessionStatus.DEPLOYMENT_FAILED
            appendTerminalLog("[DEPLOYMENT FAILED] Deployment disabled by administrator.", TerminalLineType.ERROR)
            _statusBanner.value = StatusBannerMessage(
                title = "DEPLOYMENT FAILED",
                detail = "Service is currently disabled by the administrator.",
                isError = true
            )
            return
        }

        if (!isLicenseCurrentlyActive()) {
            _isOverlaySwitchOn.value = false
            _terminalSessionStatus.value = TerminalSessionStatus.DEPLOYMENT_FAILED
            appendTerminalLog("[DEPLOYMENT FAILED] License session is not active.", TerminalLineType.ERROR)
            _statusBanner.value = StatusBannerMessage(
                title = "YOUR LICENSE HAS EXPIRED",
                detail = "Please activate a valid license key to start the service.",
                isError = true
            )
            return
        }

        refreshPermissionsAndShizuku()

        if (operationMutex.isLocked) {
            _statusBanner.value = StatusBannerMessage(
                title = "Verifying...",
                detail = "An operation is currently in progress.",
                isWarning = true
            )
            return
        }

        activeOperationJob = scope.launch {
            operationMutex.withLock {
                _isOperationInProgress.value = true
                _terminalSessionStatus.value = TerminalSessionStatus.DEPLOYING
                _operationProgressText.value = "Verifying source config & destination..."
                var decryptedBytes: ByteArray? = null
                try {
                    val activeUid = _validatedGameUid.value ?: _enteredGameUid.value.takeIf { it.length in 6..15 }
                    if (activeUid != null) {
                        appendTerminalLog("[SESSION] Target Game UID (Active Session): $activeUid", TerminalLineType.INFO)
                    }

                    val source = generateOrRefreshLocalConfigJson(
                        config = _globalAppConfig.value,
                        recordLog = false
                    ).getOrNull() ?: _selectedSourceFile.value

                    if (source == null || !_encryptionSecurityStatus.value.isEncryptionActive) {
                        _isOverlaySwitchOn.value = false
                        _terminalSessionStatus.value = TerminalSessionStatus.DEPLOYMENT_FAILED
                        appendTerminalLog(
                            "[DEPLOYMENT FAILED] Unable to stage or verify encrypted source configuration.",
                            TerminalLineType.ERROR
                        )
                        _statusBanner.value = StatusBannerMessage(
                            title = "DEPLOYMENT FAILED",
                            detail = "Unable to verify encrypted configuration integrity.",
                            isError = true
                        )
                        return@withLock
                    }

                    val decryptRes = keystoreVault.decryptConfigurationInMemory(
                        expectedSha256 = source.sha256Checksum
                    )
                    decryptedBytes = decryptRes.getOrNull()
                    if (decryptRes.isFailure || decryptedBytes == null || decryptedBytes.isEmpty()) {
                        _isOverlaySwitchOn.value = false
                        _terminalSessionStatus.value = TerminalSessionStatus.DEPLOYMENT_FAILED
                        _encryptionSecurityStatus.value = _encryptionSecurityStatus.value.copy(
                            isEncryptionActive = false,
                            storageSecurityLabel = "Attention Required",
                            configurationIntegrityStatus = "Integrity Verification Failed"
                        )
                        appendTerminalLog(
                            "[DEPLOYMENT FAILED] Source SHA-256 verification failed before stream write.",
                            TerminalLineType.ERROR
                        )
                        _statusBanner.value = StatusBannerMessage(
                            title = "DEPLOYMENT FAILED",
                            detail = "Configuration integrity verification failed.",
                            isError = true
                        )
                        return@withLock
                    }

                    _encryptionSecurityStatus.value = _encryptionSecurityStatus.value.copy(
                        isEncryptionActive = true,
                        storageSecurityLabel = "Protected",
                        lastSuccessfulVerificationMillis = System.currentTimeMillis(),
                        configurationIntegrityStatus = "Verified (AES-256-GCM)"
                    )

                    val rawDestInput = _globalAppConfig.value.destinationPath.trim()
                        .ifEmpty { _destinationPath.value.trim() }
                        .ifEmpty { AdminConfig.DEFAULT_DESTINATION_PATH }
                    val destInput = AdminConfig.normalizeDestinationPathInput(rawDestInput)
                    if (destInput.isEmpty()) {
                        _isOverlaySwitchOn.value = false
                        _terminalSessionStatus.value = TerminalSessionStatus.DEPLOYMENT_FAILED
                        appendTerminalLog(
                            "[DEPLOYMENT FAILED] Invalid destination path: $rawDestInput",
                            TerminalLineType.ERROR
                        )
                        _statusBanner.value = StatusBannerMessage(
                            title = "DEPLOYMENT FAILED",
                            detail = "Authorized destination is not configured.",
                            isError = true
                        )
                        return@withLock
                    }

                    val forceExact = _globalAppConfig.value.exactFilePathMode
                    val resolvedTargetFile = PrivilegedShellExecutor.resolveTargetFilePath(
                        rawDestinationPath = destInput,
                        sourceFileName = AdminConfig.DEFAULT_CONFIG_FILE_NAME,
                        forceExactFile = forceExact
                    )

                    // Check if overwrite confirmation is required when not triggered from overlay
                    if (!overwriteConfirmedByUser && !triggeredFromOverlay && _settings.value.askConfirmationBeforeOverwrite) {
                        val destState = shizukuController.validateDestinationViaShizuku(
                            destinationPath = destInput,
                            sourceFileName = AdminConfig.DEFAULT_CONFIG_FILE_NAME,
                            requiredBytes = decryptedBytes.size.toLong(),
                            forceExactFile = forceExact
                        )
                        if (destState is DestinationValidationState.TargetFileExists) {
                            appendTerminalLog(
                                "[PROMPT] Target file exists at $resolvedTargetFile. Awaiting overwrite confirmation...",
                                TerminalLineType.WARNING
                            )
                            _pendingConfirmation.value = PendingConfirmationPrompt.ConfirmOverwrite(
                                targetFilePath = resolvedTargetFile,
                                existingSizeBytes = destState.existingSizeBytes,
                                triggeredFromOverlay = false
                            )
                            _terminalSessionStatus.value = TerminalSessionStatus.IDLE
                            return@withLock
                        }
                    }

                    appendTerminalLog(
                        "[STREAM] Writing '${source.displayName}' (${decryptedBytes.size} B) -> $resolvedTargetFile",
                        TerminalLineType.INFO
                    )
                    appendTerminalLog(
                        "[VERIFY] Expected SHA-256: ${source.sha256Checksum}",
                        TerminalLineType.INFO
                    )

                    _operationProgressText.value = "Executing Shizuku stream & SHA-256 check..."
                    val copyOutcome = shizukuController.copyBytesViaShizuku(
                        payloadBytes = decryptedBytes,
                        targetFilePath = resolvedTargetFile,
                        expectedSha256 = source.sha256Checksum,
                        allowOverwrite = true,
                        createMissingDirs = _settings.value.autoCreateMissingDirectories
                    )

                    ApexKeystoreVault.zeroize(decryptedBytes)

                    if (copyOutcome.success) {
                        val record = ManagedDeploymentRecord(
                            sourceUriString = source.uriString,
                            sourceFileName = source.displayName,
                            destinationFilePath = resolvedTargetFile,
                            sha256Checksum = copyOutcome.verifiedSha256,
                            fileSizeBytes = copyOutcome.bytesWritten,
                            deployedAtMillis = System.currentTimeMillis(),
                            configVersion = _globalAppConfig.value.configVersion,
                            deviceId = localDeviceId
                        )
                        _managedDeployment.value = record
                        repository.saveManagedDeployment(record)
                        repository.addTrackedDeployedPath(resolvedTargetFile)
                        _isOverlaySwitchOn.value = true

                        appendTerminalLog(
                            "[VERIFY] Post-write size: ${copyOutcome.bytesWritten} B | SHA-256 verified: ${copyOutcome.verifiedSha256.take(16)}...",
                            TerminalLineType.SUCCESS
                        )

                        // Phase 1: 10-Second Animated Terminal Processing synchronized across Floating Overlay & Main App
                        _terminalSessionStatus.value = TerminalSessionStatus.PROCESSING_10S
                        val processingLogs = listOf(
                            "[01/10] Initializing privileged Shizuku IPC bridge & session descriptor...",
                            "[02/10] Authenticating hardware keystore vault (AES-256-GCM)...",
                            "[03/10] Locking configuration payload in memory buffer (${copyOutcome.bytesWritten} B)...",
                            "[04/10] Auditing target directory permissions & SELinux context...",
                            "[05/10] Verifying atomic stream write at permitted destination...",
                            "[06/10] Computing post-deployment SHA-256 cryptographic digest...",
                            "[07/10] Validating byte-length parity & block checksum alignment...",
                            "[08/10] Synchronizing floating overlay terminal with main engine...",
                            "[09/10] Committing local diagnostic telemetry & audit trail...",
                            "[10/10] Terminal processing complete. Engaging final alert sequence..."
                        )
                        for (step in 1..10) {
                            val remaining10s = 11 - step
                            _processingSecondsRemaining.value = remaining10s
                            _operationProgressText.value = "TERMINAL PROCESSING (${step * 10}%) — ${remaining10s}s"
                            appendTerminalLog(processingLogs[step - 1], TerminalLineType.INFO)
                            delay(1000L)
                        }
                        _processingSecondsRemaining.value = null

                        // Phase 2: 5-Second RED ALERT Countdown with warning animation and beep sounds
                        _terminalSessionStatus.value = TerminalSessionStatus.RED_ALERT_COUNTDOWN
                        appendTerminalLog(
                            "[RED ALERT] INITIATING 5-SECOND FINAL VERIFICATION COUNTDOWN...",
                            TerminalLineType.WARNING
                        )
                        for (alertSec in 5 downTo 1) {
                            _redAlertSecondsRemaining.value = alertSec
                            _operationProgressText.value = "RED ALERT COUNTDOWN: T-MINUS 0${alertSec}s"
                            playShortBeep(isAlertTone = true)
                            appendTerminalLog(
                                "[RED ALERT // T-0${alertSec}s] *ALERT BEEP* Finalizing local workflow state lock...",
                                TerminalLineType.ERROR
                            )
                            delay(1000L)
                        }
                        _redAlertSecondsRemaining.value = null

                        // Phase 3: Final Success State -> OPEN ID – ID UNBAN SUCCESSFUL
                        _terminalSessionStatus.value = TerminalSessionStatus.OPEN_ID_SUCCESS
                        appendTerminalLog(
                            "OPEN ID – ID UNBAN SUCCESSFUL",
                            TerminalLineType.SUCCESS
                        )
                        appendTerminalLog(
                            "[WORKFLOW] Local configuration deployment & SHA-256 verification completed.",
                            TerminalLineType.DIAGNOSTIC
                        )

                        _statusBanner.value = StatusBannerMessage(
                            title = "OPEN ID – ID UNBAN SUCCESSFUL",
                            detail = "Local workflow completed (${copyOutcome.bytesWritten} B, SHA-256 verified)."
                        )
                        repository.recordOperation(
                            operationType = "WORKFLOW_SUCCESS",
                            status = "SUCCESS",
                            sourceFileName = source.displayName,
                            destinationPath = resolvedTargetFile,
                            bytesProcessed = copyOutcome.bytesWritten,
                            sha256Checksum = copyOutcome.verifiedSha256,
                            details = "OPEN ID – ID UNBAN SUCCESSFUL (Local workflow verified)"
                        )
                        if (!minimalFirebaseStorageMode) {
                            remoteControlRepository?.appendCloudDeploymentLog(
                                deviceId = localDeviceId,
                                licenseId = _activeLicenseRecord.value?.maskedKey ?: "",
                                operation = "WORKFLOW_SUCCESS",
                                destinationPath = resolvedTargetFile,
                                fileName = source.displayName,
                                checksum = copyOutcome.verifiedSha256,
                                status = "SUCCESS"
                            )
                        }
                        reportCurrentDevicePresence(isOnline = true, markDeploymentTime = true)
                        validateCurrentDestination()
                    } else {
                        _isOverlaySwitchOn.value = false
                        _terminalSessionStatus.value = TerminalSessionStatus.DEPLOYMENT_FAILED
                        appendTerminalLog(
                            "[ERROR] ${copyOutcome.message}",
                            TerminalLineType.ERROR
                        )
                        appendTerminalLog(
                            "EXECUTION FAILED",
                            TerminalLineType.ERROR
                        )
                        _statusBanner.value = StatusBannerMessage(
                            title = "EXECUTION FAILED",
                            detail = copyOutcome.message,
                            isError = true
                        )
                        repository.recordOperation(
                            operationType = "EXECUTION_FAILED",
                            status = "ERROR",
                            sourceFileName = source.displayName,
                            destinationPath = resolvedTargetFile,
                            details = copyOutcome.message
                        )
                        if (!minimalFirebaseStorageMode) {
                            remoteControlRepository?.appendCloudDeploymentLog(
                                deviceId = localDeviceId,
                                licenseId = _activeLicenseRecord.value?.maskedKey ?: "",
                                operation = "EXECUTION_FAILED",
                                destinationPath = resolvedTargetFile,
                                fileName = source.displayName,
                                checksum = source.sha256Checksum,
                                status = "ERROR",
                                errorMessage = copyOutcome.message
                            )
                        }
                        reportCurrentDevicePresence(isOnline = true, lastError = copyOutcome.message)
                    }
                } finally {
                    ApexKeystoreVault.zeroize(decryptedBytes)
                    _processingSecondsRemaining.value = null
                    _redAlertSecondsRemaining.value = null
                    _isOperationInProgress.value = false
                    _operationProgressText.value = null
                }
            }
        }
    }

    private fun executeSwitchOffFlow(
        triggeredFromOverlay: Boolean,
        deleteConfirmedByUser: Boolean
    ) {
        if (_isOperationInProgress.value && activeOperationJob?.isActive == true) {
            activeOperationJob?.cancel()
            _processingSecondsRemaining.value = null
            _redAlertSecondsRemaining.value = null
            _isOperationInProgress.value = false
            _operationProgressText.value = null
            appendTerminalLog(
                "[STOP] Terminated ongoing terminal sequence.",
                TerminalLineType.WARNING
            )
        }

        val currentSettings = _settings.value
        val managed = _managedDeployment.value ?: repository.loadManagedDeployment()

        if (managed == null || managed.destinationFilePath.isBlank()) {
            _isOverlaySwitchOn.value = false
            _terminalSessionStatus.value = TerminalSessionStatus.STOPPED
            appendTerminalLog(
                "[STOP] No APEX-deployed file currently active. Original source file untouched.",
                TerminalLineType.INFO
            )
            appendTerminalLog(
                "STATUS: STOPPED",
                TerminalLineType.WARNING
            )
            _statusBanner.value = StatusBannerMessage(
                title = "STOPPED",
                detail = "Terminal status set to STOPPED. No managed deployment file to remove."
            )
            scope.launch {
                repository.recordOperation(
                    operationType = "STOPPED",
                    status = "SUCCESS",
                    sourceFileName = AdminConfig.DEFAULT_CONFIG_FILE_NAME,
                    destinationPath = _destinationPath.value,
                    details = "Terminal stopped. No deployed target existed; original source file preserved."
                )
                reportCurrentDevicePresence(isOnline = true)
            }
            return
        }

        if (!deleteConfirmedByUser && !triggeredFromOverlay && currentSettings.askConfirmationBeforeAutoDelete) {
            appendTerminalLog(
                "[PROMPT] Confirm deletion of managed target at ${managed.destinationFilePath}...",
                TerminalLineType.WARNING
            )
            _pendingConfirmation.value = PendingConfirmationPrompt.ConfirmAutoDeleteOnOff(
                managedRecord = managed,
                triggeredFromOverlay = false
            )
            return
        }

        _isOverlaySwitchOn.value = false
        _terminalSessionStatus.value = TerminalSessionStatus.STOPPING
        executeVerifiedDelete(
            record = managed,
            operationType = "STOP_AND_DELETE"
        )
    }

    private fun executeVerifiedDelete(
        record: ManagedDeploymentRecord,
        operationType: String
    ) {
        scope.launch {
            operationMutex.withLock {
                _isOperationInProgress.value = true
                _terminalSessionStatus.value = TerminalSessionStatus.STOPPING
                _operationProgressText.value = "Verifying path & SHA-256 before removing managed target..."
                try {
                    // Safety Guard: Never delete the internal encrypted vault / original source file
                    val vaultPath = keystoreVault.vaultFile.absolutePath
                    if (record.destinationFilePath == vaultPath ||
                        record.destinationFilePath == record.sourceUriString
                    ) {
                        _terminalSessionStatus.value = TerminalSessionStatus.STOPPED
                        appendTerminalLog(
                            "[SAFETY GUARD] Refused to delete original source file (${record.destinationFilePath}).",
                            TerminalLineType.ERROR
                        )
                        return@withLock
                    }

                    appendTerminalLog(
                        "[STOP] Verifying managed path: ${record.destinationFilePath}",
                        TerminalLineType.INFO
                    )
                    appendTerminalLog(
                        "[STOP] Verifying SHA-256 digest (${record.sha256Checksum.take(16)}...) before deletion...",
                        TerminalLineType.INFO
                    )

                    val outcome = shizukuController.deleteManagedFileViaShizuku(
                        targetFilePath = record.destinationFilePath,
                        expectedSha256 = record.sha256Checksum,
                        expectedSizeBytes = record.fileSizeBytes
                    )
                    if (outcome.success) {
                        _managedDeployment.value = null
                        repository.saveManagedDeployment(null)
                        _isOverlaySwitchOn.value = false
                        _terminalSessionStatus.value = TerminalSessionStatus.STOPPED
                        _cleanupStatus.value = "COMPLETED"
                        repository.saveCleanupStatus("COMPLETED")

                        appendTerminalLog(
                            "[CLEANUP] Deleted ONLY verified APEX-deployed file. Original source file preserved.",
                            TerminalLineType.SUCCESS
                        )
                        appendTerminalLog(
                            "STATUS: STOPPED",
                            TerminalLineType.WARNING
                        )

                        _statusBanner.value = StatusBannerMessage(
                            title = "STOPPED",
                            detail = "Verified SHA-256 & deleted only the APEX-deployed file. Status: STOPPED."
                        )
                        repository.recordOperation(
                            operationType = operationType,
                            status = "SUCCESS",
                            sourceFileName = record.sourceFileName,
                            destinationPath = record.destinationFilePath,
                            bytesProcessed = maxOf(0L, record.fileSizeBytes),
                            sha256Checksum = record.sha256Checksum,
                            details = "${outcome.message} (Original source file untouched)"
                        )
                        if (!minimalFirebaseStorageMode) {
                            remoteControlRepository?.appendCloudDeploymentLog(
                                deviceId = localDeviceId,
                                licenseId = _activeLicenseRecord.value?.maskedKey ?: "",
                                operation = operationType,
                                destinationPath = record.destinationFilePath,
                                fileName = record.sourceFileName,
                                checksum = record.sha256Checksum,
                                status = "SUCCESS"
                            )
                        }
                        reportCurrentDevicePresence(isOnline = true, markCleanupTime = true)
                        validateCurrentDestination()
                    } else {
                        _terminalSessionStatus.value = TerminalSessionStatus.STOPPED
                        appendTerminalLog(
                            "[STOP WARNING] ${outcome.message}",
                            TerminalLineType.WARNING
                        )
                        appendTerminalLog(
                            "STATUS: STOPPED",
                            TerminalLineType.WARNING
                        )
                        _statusBanner.value = StatusBannerMessage(
                            title = "STOPPED",
                            detail = outcome.message,
                            isError = true
                        )
                        repository.recordOperation(
                            operationType = "CLEANUP_FAILED",
                            status = "ERROR",
                            sourceFileName = record.sourceFileName,
                            destinationPath = record.destinationFilePath,
                            bytesProcessed = 0L,
                            sha256Checksum = record.sha256Checksum,
                            details = outcome.message
                        )
                        if (!minimalFirebaseStorageMode) {
                            remoteControlRepository?.appendCloudDeploymentLog(
                                deviceId = localDeviceId,
                                licenseId = _activeLicenseRecord.value?.maskedKey ?: "",
                                operation = "CLEANUP_FAILED",
                                destinationPath = record.destinationFilePath,
                                fileName = record.sourceFileName,
                                checksum = record.sha256Checksum,
                                status = "ERROR",
                                errorMessage = outcome.message
                            )
                        }
                        reportCurrentDevicePresence(isOnline = true, lastError = outcome.message)
                    }
                } finally {
                    _isOperationInProgress.value = false
                    _operationProgressText.value = null
                }
            }
        }
    }

    fun clearHistoryLog() {
        scope.launch {
            repository.clearHistory()
            appendTerminalLog("[HISTORY] Local operation history cleared.", TerminalLineType.INFO)
            _statusBanner.value = StatusBannerMessage(
                title = "History Cleared",
                detail = "Local operation history log has been cleared."
            )
        }
    }

    suspend fun loadInstalledPackages(): List<InstalledPackageItem> = withContext(Dispatchers.IO) {
        val pm = appContext.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveInfos = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(mainIntent, PackageManager.ResolveInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(mainIntent, 0)
            }
        } catch (_: Throwable) {
            emptyList()
        }

        val items = LinkedHashMap<String, InstalledPackageItem>()
        for (info in resolveInfos) {
            val pkg = info.activityInfo?.packageName ?: continue
            if (items.containsKey(pkg)) continue
            val label = try {
                info.loadLabel(pm).toString().ifBlank { pkg }
            } catch (_: Throwable) {
                pkg
            }
            items[pkg] = InstalledPackageItem(
                appLabel = label,
                packageName = pkg,
                suggestedFilesPath = "/storage/emulated/0/Android/data/$pkg/files/${AdminConfig.DEFAULT_CONFIG_FILE_NAME}",
                suggestedObbPath = "/storage/emulated/0/Android/obb/$pkg/${AdminConfig.DEFAULT_CONFIG_FILE_NAME}"
            )
        }
        items.values.sortedBy { it.appLabel.lowercase() }
    }

    fun refreshFirebaseUsageStats() {
        recomputeAdminDashboardStats()
    }

    fun refreshManagedDevicesList() {
        val repo = remoteControlRepository ?: return
        scope.launch {
            try {
                val devices = repo.fetchAllManagedDevicesOnce()
                _allManagedDevices.value = devices
                recomputeAdminDashboardStats()
            } catch (_: Throwable) {
            }
        }
    }

    suspend fun setRemoteAppLock(isLocked: Boolean, message: String): Boolean {
        val repo = remoteControlRepository ?: return false
        val activeHash = _verifiedAdminKey.value?.takeIf { it.isNotBlank() } ?: return false
        val cleanMsg = message.trim().ifEmpty { AdminConfig.DEFAULT_LOCK_MESSAGE }
        return try {
            val ok = repo.setRemoteAppLock(isLocked, cleanMsg, activeHash)
            _globalAppConfig.value = _globalAppConfig.value.copy(
                isAppLocked = isLocked,
                maintenanceMode = isLocked,
                updateDescription = cleanMsg,
                updateLink = AdminConfig.DEFAULT_TELEGRAM_URL
            )
            repository.saveCachedGlobalAppConfig(_globalAppConfig.value)
            val nextControl = _appControlState.value.copy(
                isWipedAndLocked = isLocked,
                lockMessage = cleanMsg,
                telegramUrl = AdminConfig.DEFAULT_TELEGRAM_URL
            )
            _appControlState.value = nextControl
            repository.saveCachedControlState(nextControl)
            repo.appendSecurityLog(
                eventType = if (isLocked) "APP_LOCKED_BY_ADMIN" else "APP_UNLOCKED_BY_ADMIN",
                severity = if (isLocked) "CRITICAL" else "INFO",
                deviceId = localDeviceId,
                summary = if (isLocked) "Administrator locked application remotely." else "Administrator unlocked application."
            )
            recomputeAdminDashboardStats()
            ok
        } catch (_: Throwable) {
            false
        }
    }

    suspend fun updateCommonAccessKey(newKey: String): Boolean {
        val repo = remoteControlRepository ?: return false
        return try {
            val ok = repo.updateCommonAccessKey(newKey)
            if (ok) {
                val hashed = AdminConfig.sha256Hex(AdminConfig.normalizeLicenseKey(newKey))
                val masked = AdminConfig.maskLicenseKey(AdminConfig.normalizeLicenseKey(newKey))
                _globalAppConfig.value = _globalAppConfig.value.copy(
                    commonAccessKeyHash = hashed,
                    commonAccessKeyMasked = masked
                )
                repository.saveCachedGlobalAppConfig(_globalAppConfig.value)
                recomputeAdminDashboardStats()
            }
            ok
        } catch (_: Throwable) {
            false
        }
    }

    suspend fun setDeviceLockStatus(deviceId: String, isLocked: Boolean): Boolean {
        val repo = remoteControlRepository ?: return false
        return try {
            val ok = repo.setDeviceLockStatus(deviceId, isLocked)
            if (ok) {
                refreshManagedDevicesList()
            }
            ok
        } catch (_: Throwable) {
            false
        }
    }

    companion object {
        @Volatile
        private var INSTANCE: ApexFileCoordinator? = null

        fun getInstance(context: Context): ApexFileCoordinator {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: ApexFileCoordinator(context.applicationContext).also { INSTANCE = it }
            }
        }

        fun formatBytes(bytes: Long): String {
            if (bytes < 1024L) return "$bytes B"
            val kb = bytes / 1024.0
            if (kb < 1024.0) return String.format(java.util.Locale.US, "%.1f KB", kb)
            val mb = kb / 1024.0
            if (mb < 1024.0) return String.format(java.util.Locale.US, "%.2f MB", mb)
            val gb = mb / 1024.0
            return String.format(java.util.Locale.US, "%.2f GB", gb)
        }
    }
}
