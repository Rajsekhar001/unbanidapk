package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class MainNavTab(val label: String) {
    DASHBOARD("Dashboard"),
    TERMINAL("Terminal"),
    SHIZUKU("Shizuku"),
    REQUESTS("Requests"),
    SETTINGS("Settings")
}

enum class AdminNavTab(val label: String) {
    DASHBOARD("Dashboard"),
    UID_REQUESTS("UID Requests"),
    APP_CONTROL("App Control"),
    DEVICE_MANAGEMENT("Devices"),
    SECURITY_LOGS("Security Logs"),
    FIREBASE_MANAGEMENT("Diagnostics")
}

/**
 * Represents the automatically generated localConfig.json file stored in private app storage,
 * verified for JSON syntax and SHA-256 checksum prior to Shizuku deployment.
 */
data class SelectedSourceFile(
    val uriString: String,
    val displayName: String,
    val sizeBytes: Long,
    val mimeType: String,
    val originalDisplayPath: String,
    val stagedCacheFilePath: String,
    val sha256Checksum: String,
    val configVersion: Long = 1L,
    val jsonContent: String = "",
    val serverUrl: String = "",
    val selectedAtMillis: Long = System.currentTimeMillis()
)

/**
 * Tracks the live Android Keystore AES-256-GCM encryption and integrity verification state
 * for private application storage. Never contains keys or plaintext payloads.
 */
data class EncryptionSecurityStatus(
    val isEncryptionActive: Boolean = false,
    val storageSecurityLabel: String = "Initializing",
    val lastSuccessfulVerificationMillis: Long = 0L,
    val configurationIntegrityStatus: String = "Pending Verification",
    val encryptedSizeBytes: Long = 0L,
    val plaintextSha256Checksum: String = ""
)

/**
 * Represents the live state of Shizuku installation, service binder, and runtime authorization.
 */
sealed class ShizukuConnectionState {
    data object NotInstalled : ShizukuConnectionState()
    data object ServiceNotRunning : ShizukuConnectionState()
    data class PermissionRequired(val shouldShowRationale: Boolean = false) : ShizukuConnectionState()
    data class Authorized(
        val uid: Int,
        val serverVersion: Int,
        val isUserServiceBound: Boolean
    ) : ShizukuConnectionState()

    val isAuthorized: Boolean
        get() = this is Authorized

    val statusTitle: String
        get() = when (this) {
            is Authorized -> "CONNECTED"
            is NotInstalled -> "DISCONNECTED"
            is ServiceNotRunning -> "DISCONNECTED"
            is PermissionRequired -> "AUTHORIZATION REQUIRED"
        }

    val statusDetail: String
        get() = when (this) {
            is Authorized -> "Shizuku v$serverVersion (UID $uid) authorized."
            is NotInstalled -> "Install Shizuku to authorize privileged file deployment."
            is ServiceNotRunning -> "Start the Shizuku service via Wireless Debugging or ADB, then tap Authorize."
            is PermissionRequired -> "Tap AUTHORIZE SHIZUKU and grant permission in the prompt."
        }
}

/**
 * Detailed pre-flight destination validation state.
 */
sealed class DestinationValidationState {
    data object Idle : DestinationValidationState()
    data object Validating : DestinationValidationState()
    data class Valid(
        val resolvedDirPath: String,
        val resolvedFilePath: String,
        val freeSpaceBytes: Long,
        val message: String
    ) : DestinationValidationState()

    data class TargetFileExists(
        val resolvedDirPath: String,
        val resolvedFilePath: String,
        val existingSizeBytes: Long,
        val existingSha256: String,
        val freeSpaceBytes: Long,
        val message: String
    ) : DestinationValidationState()

    data class DirectoryMissing(
        val resolvedDirPath: String,
        val resolvedFilePath: String,
        val canCreateParent: Boolean,
        val message: String
    ) : DestinationValidationState()

    data class Error(
        val errorType: DestinationErrorType,
        val message: String
    ) : DestinationValidationState()
}

enum class DestinationErrorType {
    SHIZUKU_UNAUTHORIZED,
    INVALID_SYNTAX,
    PERMISSION_DENIED,
    INSUFFICIENT_STORAGE,
    DIRECTORY_MISSING
}

/**
 * Record of the exact destination file created and managed by APEX ID UNBAN VIP.
 * Used to verify SHA-256 identity before safe automatic cleanup on OFF or expiration.
 */
data class ManagedDeploymentRecord(
    val sourceUriString: String,
    val sourceFileName: String,
    val destinationFilePath: String,
    val sha256Checksum: String,
    val fileSizeBytes: Long,
    val deployedAtMillis: Long,
    val configVersion: Long = 1L,
    val deviceId: String = ""
)

/**
 * User-configurable operational safety preferences.
 */
data class ApexSettings(
    val askConfirmationBeforeOverwrite: Boolean = false,
    val autoRemoveOnSwitchOff: Boolean = true,
    val askConfirmationBeforeAutoDelete: Boolean = false,
    val autoCreateMissingDirectories: Boolean = true
)

sealed class PendingConfirmationPrompt {
    data class ConfirmOverwrite(
        val targetFilePath: String,
        val existingSizeBytes: Long,
        val triggeredFromOverlay: Boolean
    ) : PendingConfirmationPrompt()

    data class ConfirmAutoDeleteOnOff(
        val managedRecord: ManagedDeploymentRecord,
        val triggeredFromOverlay: Boolean
    ) : PendingConfirmationPrompt()

    data class ConfirmManualDelete(
        val managedRecord: ManagedDeploymentRecord
    ) : PendingConfirmationPrompt()
}

data class InstalledPackageItem(
    val appLabel: String,
    val packageName: String,
    val suggestedFilesPath: String,
    val suggestedObbPath: String
)

@Entity(tableName = "operation_history")
data class OperationHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestampMillis: Long = System.currentTimeMillis(),
    val operationType: String,
    val status: String,
    val sourceFileName: String,
    val destinationPath: String,
    val bytesProcessed: Long,
    val sha256Checksum: String,
    val details: String
)

enum class TerminalLineType {
    COMMAND,
    INFO,
    SUCCESS,
    WARNING,
    ERROR,
    DIAGNOSTIC
}

data class TerminalLogLine(
    val id: Long = System.nanoTime(),
    val timestampMillis: Long = System.currentTimeMillis(),
    val text: String,
    val type: TerminalLineType = TerminalLineType.INFO
)

enum class TerminalSessionStatus(val label: String) {
    IDLE("READY"),
    PROCESSING_UID("VERIFYING UID"),
    UID_READY("REQUEST SUBMITTED SUCCESSFULLY"),
    DEPLOYING("INITIALIZING"),
    PROCESSING_10S("TERMINAL PROCESSING"),
    RED_ALERT_COUNTDOWN("RED ALERT COUNTDOWN"),
    OPEN_ID_SUCCESS("OPEN ID – ID UNBAN SUCCESSFUL"),
    DEPLOYMENT_SUCCESS("OPEN ID – ID UNBAN SUCCESSFUL"),
    DEPLOYMENT_FAILED("EXECUTION FAILED"),
    STOPPING("STOPPING"),
    STOPPED("STOPPED")
}
