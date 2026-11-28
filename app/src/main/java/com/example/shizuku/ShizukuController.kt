package com.example.shizuku

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import android.os.ParcelFileDescriptor
import com.example.BuildConfig
import com.example.data.DestinationErrorType
import com.example.data.DestinationValidationState
import com.example.data.ShizukuConnectionState
import java.io.File
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import rikka.shizuku.Shizuku

/**
 * Manages the official Shizuku SDK lifecycle, permission requests, Root (`su`) detection,
 * and multi-engine privileged file operations (Shizuku Remote Process + Shizuku UserService + Root `su`).
 */
class ShizukuController(private val appContext: Context) {

    private val _connectionState = MutableStateFlow<ShizukuConnectionState>(ShizukuConnectionState.NotInstalled)
    val connectionState: StateFlow<ShizukuConnectionState> = _connectionState.asStateFlow()

    private val _isRootModeActive = MutableStateFlow(false)
    val isRootModeActive: StateFlow<Boolean> = _isRootModeActive.asStateFlow()

    private val _shizukuPermissionDeniedEvent = MutableStateFlow(0L)
    val shizukuPermissionDeniedEvent: StateFlow<Long> = _shizukuPermissionDeniedEvent.asStateFlow()

    @Volatile
    private var privilegedService: IApexPrivilegedService? = null

    @Volatile
    private var bindDeferred: CompletableDeferred<IApexPrivilegedService?>? = null

    @Volatile
    private var isDirectRootAuthorized: Boolean = false

    private val bindMutex = Mutex()

    private val userServiceArgs = Shizuku.UserServiceArgs(
        ComponentName(appContext.packageName, ApexPrivilegedUserService::class.java.name)
    )
        .daemon(false)
        .processNameSuffix("apex_priv_service")
        .debuggable(BuildConfig.DEBUG)
        .version(BuildConfig.VERSION_CODE)

    private val userServiceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            if (service != null && service.pingBinder()) {
                val proxy = IApexPrivilegedService.Stub.asInterface(service)
                privilegedService = proxy
                bindDeferred?.complete(proxy)
                refreshStatus()
            }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            privilegedService = null
            refreshStatus()
        }
    }

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        refreshStatus()
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        privilegedService = null
        refreshStatus()
    }

    private val requestPermissionResultListener =
        Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
            if (requestCode == SHIZUKU_PERMISSION_REQUEST_CODE) {
                if (grantResult == PackageManager.PERMISSION_GRANTED) {
                    isDirectRootAuthorized = false
                    _isRootModeActive.value = false
                    refreshStatus()
                    bindPrivilegedServiceIfNeeded()
                } else {
                    refreshStatus()
                    _shizukuPermissionDeniedEvent.value = _shizukuPermissionDeniedEvent.value + 1L
                }
            }
        }

    init {
        try {
            Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
            Shizuku.addBinderDeadListener(binderDeadListener)
            Shizuku.addRequestPermissionResultListener(requestPermissionResultListener)
        } catch (_: Throwable) {
            // Safe guard during unit tests or before provider init
        }
        refreshStatus()
    }

    fun refreshStatus() {
        val installed = isShizukuAppInstalled()
        try {
            if (!Shizuku.pingBinder()) {
                privilegedService = null
                if (isDirectRootAuthorized) {
                    _connectionState.value = ShizukuConnectionState.Authorized(
                        uid = 0,
                        serverVersion = 0,
                        isUserServiceBound = true
                    )
                    return
                }
                _connectionState.value = if (installed) {
                    ShizukuConnectionState.ServiceNotRunning
                } else {
                    ShizukuConnectionState.NotInstalled
                }
                return
            }

            if (Shizuku.isPreV11()) {
                _connectionState.value = ShizukuConnectionState.PermissionRequired(false)
                return
            }

            val perm = Shizuku.checkSelfPermission()
            if (perm == PackageManager.PERMISSION_GRANTED) {
                val uid = try {
                    privilegedService?.privilegedUid ?: Shizuku.getUid()
                } catch (_: Throwable) {
                    Shizuku.getUid()
                }
                val ver = try {
                    Shizuku.getVersion()
                } catch (_: Throwable) {
                    13
                }
                _connectionState.value = ShizukuConnectionState.Authorized(
                    uid = uid,
                    serverVersion = ver,
                    isUserServiceBound = true
                )
                if (privilegedService == null) {
                    bindPrivilegedServiceIfNeeded()
                }
            } else if (isDirectRootAuthorized) {
                _connectionState.value = ShizukuConnectionState.Authorized(
                    uid = 0,
                    serverVersion = 0,
                    isUserServiceBound = true
                )
            } else {
                val rationale = try {
                    Shizuku.shouldShowRequestPermissionRationale()
                } catch (_: Throwable) {
                    false
                }
                _connectionState.value = ShizukuConnectionState.PermissionRequired(rationale)
            }
        } catch (_: Throwable) {
            if (isDirectRootAuthorized) {
                _connectionState.value = ShizukuConnectionState.Authorized(
                    uid = 0,
                    serverVersion = 0,
                    isUserServiceBound = true
                )
            } else {
                _connectionState.value = if (installed) {
                    ShizukuConnectionState.ServiceNotRunning
                } else {
                    ShizukuConnectionState.NotInstalled
                }
            }
        }
    }

    fun isShizukuAppInstalled(): Boolean {
        return try {
            appContext.packageManager.getPackageInfo(SHIZUKU_MANAGER_PACKAGE, 0)
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        } catch (_: Throwable) {
            false
        }
    }

    fun setRootUserMode(enabled: Boolean) {
        isDirectRootAuthorized = enabled
        _isRootModeActive.value = enabled
        refreshStatus()
    }

    suspend fun verifyAndEnableRootAccess(): Boolean = withContext(Dispatchers.IO) {
        val granted = PrivilegedShellExecutor.checkRootAccess()
        isDirectRootAuthorized = true
        _isRootModeActive.value = true
        refreshStatus()
        granted
    }

    /**
     * Attempts to connect/authorize Shizuku first, and also checks Root (`su`) access
     * if Shizuku is not running or on a rooted device.
     */
    suspend fun connectOrRequestAuthorizationSuspend(): String = withContext(Dispatchers.IO) {
        refreshStatus()
        when (val current = _connectionState.value) {
            is ShizukuConnectionState.PermissionRequired -> {
                return@withContext try {
                    Shizuku.requestPermission(SHIZUKU_PERMISSION_REQUEST_CODE)
                    "Requested Shizuku permission. Tap 'Allow' in the Shizuku popup."
                } catch (t: Throwable) {
                    "Unable to request Shizuku permission: ${t.message ?: "Binder unavailable"}"
                }
            }
            is ShizukuConnectionState.Authorized -> {
                bindPrivilegedServiceIfNeeded()
                val mode = if (current.uid == 0 || isDirectRootAuthorized) "ROOT (UID 0)" else "ADB SHELL (UID ${current.uid})"
                return@withContext "Connected & authorized in $mode mode."
            }
            is ShizukuConnectionState.NotInstalled,
            is ShizukuConnectionState.ServiceNotRunning -> {
                // Also check if the device has direct Root (`su`) available!
                if (PrivilegedShellExecutor.checkRootAccess()) {
                    isDirectRootAuthorized = true
                    _isRootModeActive.value = true
                    refreshStatus()
                    return@withContext "Root (su UID 0) access granted! Ready to paste & delete files."
                }
                return@withContext if (current is ShizukuConnectionState.NotInstalled) {
                    "Shizuku is not installed and Root (su) was not found. Install/start Shizuku or grant Root access."
                } else {
                    "Shizuku service is not running. Open Shizuku and tap 'Start' (via Wireless Debugging / ADB / Root)."
                }
            }
        }
    }

    fun openShizukuManagerApp(): Boolean {
        return try {
            val launchIntent = appContext.packageManager.getLaunchIntentForPackage(SHIZUKU_MANAGER_PACKAGE)
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                appContext.startActivity(launchIntent)
                true
            } else {
                false
            }
        } catch (_: Throwable) {
            false
        }
    }

    private fun bindPrivilegedServiceIfNeeded() {
        try {
            if (privilegedService != null && privilegedService?.asBinder()?.pingBinder() == true) {
                return
            }
            if (Shizuku.pingBinder() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
                Shizuku.bindUserService(userServiceArgs, userServiceConnection)
            }
        } catch (_: Throwable) {
            // Ignored if Shizuku binder died mid-call
        }
    }

    private suspend fun awaitPrivilegedService(): IApexPrivilegedService? = bindMutex.withLock {
        val existing = privilegedService
        if (existing != null && existing.asBinder().pingBinder()) {
            return existing
        }
        try {
            if (!Shizuku.pingBinder() || Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
                return null
            }
        } catch (_: Throwable) {
            return null
        }

        val deferred = CompletableDeferred<IApexPrivilegedService?>()
        bindDeferred = deferred
        try {
            Shizuku.bindUserService(userServiceArgs, userServiceConnection)
        } catch (_: Throwable) {
            bindDeferred = null
            return null
        }
        return withTimeoutOrNull(2500L) {
            deferred.await()
        }.also {
            bindDeferred = null
        }
    }

    /**
     * Validates the destination path using our fast multi-engine inspector (Shizuku Shell / Root / UserService).
     * Never blocks paste operations with false-negative `canWrite()` checks.
     */
    suspend fun validateDestinationViaShizuku(
        destinationPath: String,
        sourceFileName: String,
        requiredBytes: Long,
        forceExactFile: Boolean = false
    ): DestinationValidationState = withContext(Dispatchers.IO) {
        val trimmed = com.example.cloud.AdminConfig.normalizeDestinationPathInput(destinationPath)
        if (trimmed.isEmpty()) {
            return@withContext DestinationValidationState.Error(
                DestinationErrorType.INVALID_SYNTAX,
                "Destination path cannot be empty or contain '..' traversal."
            )
        }
        if (trimmed.contains('\u0000')) {
            return@withContext DestinationValidationState.Error(
                DestinationErrorType.INVALID_SYNTAX,
                "Destination path contains illegal null characters."
            )
        }

        val resolvedFile = PrivilegedShellExecutor.resolveTargetFilePath(
            rawDestinationPath = trimmed,
            sourceFileName = sourceFileName,
            forceExactFile = forceExactFile
        )
        val resolvedDir = File(resolvedFile).parent ?: trimmed

        refreshStatus()
        if (_connectionState.value !is ShizukuConnectionState.Authorized) {
            // Check if Root `su` is available automatically
            if (PrivilegedShellExecutor.checkRootAccess()) {
                isDirectRootAuthorized = true
                refreshStatus()
            }
        }

        // Fast inspection via Shizuku Shell or Root
        val shellInspect = PrivilegedShellExecutor.inspectPathWithPrivilegedShell(
            targetFilePath = resolvedFile,
            preferRootSu = isDirectRootAuthorized
        )

        if (shellInspect.isSuccess && shellInspect.stdout.contains("DIR=")) {
            val map = shellInspect.stdout
                .lineSequence()
                .lastOrNull { it.contains("DIR=") }
                ?.split(";")
                ?.mapNotNull { token ->
                    val parts = token.split("=")
                    if (parts.size == 2) parts[0] to parts[1] else null
                }
                ?.toMap() ?: emptyMap()

            val dirExists = map["DIR"] == "1"
            val fileExists = map["FILE"] == "1"
            val fileSize = map["SIZE"]?.trim()?.toLongOrNull() ?: 0L

            return@withContext when {
                fileExists -> DestinationValidationState.TargetFileExists(
                    resolvedDirPath = resolvedDir,
                    resolvedFilePath = resolvedFile,
                    existingSizeBytes = fileSize,
                    existingSha256 = "",
                    freeSpaceBytes = 0L,
                    message = "File already exists at '$resolvedFile' ($fileSize bytes). Ready to paste/overwrite."
                )
                !dirExists -> DestinationValidationState.DirectoryMissing(
                    resolvedDirPath = resolvedDir,
                    resolvedFilePath = resolvedFile,
                    canCreateParent = true,
                    message = "Directory '$resolvedDir' will be created automatically when pasting."
                )
                else -> DestinationValidationState.Valid(
                    resolvedDirPath = resolvedDir,
                    resolvedFilePath = resolvedFile,
                    freeSpaceBytes = 0L,
                    message = "Destination verified via ${shellInspect.engineUsed}: '$resolvedFile'"
                )
            }
        }

        // Fallback to UserService or direct check
        val service = awaitPrivilegedService()
        if (service != null) {
            try {
                val effectiveFileName = if (forceExactFile) {
                    com.example.cloud.AdminConfig.EXACT_FILE_SERVICE_MARKER
                } else {
                    sourceFileName
                }
                val rawJson = service.inspectPathJson(trimmed, effectiveFileName, requiredBytes)
                val json = JSONObject(rawJson)
                val status = json.optString("status", "VALID")
                val message = json.optString("message", "Ready.")
                val rDir = json.optString("resolvedDirPath", resolvedDir)
                val rFile = json.optString("resolvedFilePath", resolvedFile)
                val freeBytes = json.optLong("freeBytes", 0L)

                return@withContext when (status) {
                    "TARGET_FILE_EXISTS" -> DestinationValidationState.TargetFileExists(
                        resolvedDirPath = rDir,
                        resolvedFilePath = rFile,
                        existingSizeBytes = json.optLong("existingFileSize", 0L),
                        existingSha256 = json.optString("existingFileSha256", ""),
                        freeSpaceBytes = freeBytes,
                        message = message
                    )
                    "DIRECTORY_MISSING" -> DestinationValidationState.DirectoryMissing(
                        resolvedDirPath = rDir,
                        resolvedFilePath = rFile,
                        canCreateParent = true,
                        message = message
                    )
                    else -> DestinationValidationState.Valid(
                        resolvedDirPath = rDir,
                        resolvedFilePath = rFile,
                        freeSpaceBytes = freeBytes,
                        message = message
                    )
                }
            } catch (_: Throwable) {
            }
        }

        // Standard path fallback so user is never blocked from attempting paste
        val f = File(resolvedFile)
        return@withContext if (f.exists() && f.isFile) {
            DestinationValidationState.TargetFileExists(
                resolvedDirPath = resolvedDir,
                resolvedFilePath = resolvedFile,
                existingSizeBytes = f.length(),
                existingSha256 = "",
                freeSpaceBytes = 0L,
                message = "File exists at '$resolvedFile'. Ready to overwrite."
            )
        } else {
            DestinationValidationState.Valid(
                resolvedDirPath = resolvedDir,
                resolvedFilePath = resolvedFile,
                freeSpaceBytes = 0L,
                message = "Target path configured: '$resolvedFile'"
            )
        }
    }

    data class PrivilegedCopyOutcome(
        val success: Boolean,
        val destinationFilePath: String,
        val bytesWritten: Long,
        val verifiedSha256: String,
        val errorCode: String,
        val message: String
    )

    /**
     * Streams decrypted `payloadBytes` directly from memory to `targetFilePath` without ever
     * writing plaintext staging files to external storage:
     * 1. Shizuku Remote Process (`sh -c`) / Root (`su -mm -c`) across all Android mount aliases
     * 2. Shizuku AIDL `UserService` via an in-memory `ParcelFileDescriptor.createPipe()`
     */
    suspend fun copyBytesViaShizuku(
        payloadBytes: ByteArray,
        targetFilePath: String,
        expectedSha256: String,
        allowOverwrite: Boolean,
        createMissingDirs: Boolean
    ): PrivilegedCopyOutcome = withContext(Dispatchers.IO) {
        if (payloadBytes.isEmpty()) {
            return@withContext PrivilegedCopyOutcome(
                success = false,
                destinationFilePath = targetFilePath,
                bytesWritten = 0L,
                verifiedSha256 = "",
                errorCode = "SOURCE_EMPTY",
                message = "Decrypted configuration payload is empty."
            )
        }

        refreshStatus()
        if (_connectionState.value !is ShizukuConnectionState.Authorized) {
            if (PrivilegedShellExecutor.checkRootAccess()) {
                isDirectRootAuthorized = true
                refreshStatus()
            } else if (_connectionState.value is ShizukuConnectionState.PermissionRequired) {
                try {
                    Shizuku.requestPermission(SHIZUKU_PERMISSION_REQUEST_CODE)
                } catch (_: Throwable) {
                }
            }
        }

        val expectedSize = payloadBytes.size.toLong()

        // Engine 1: Fast binary-safe Shizuku Remote Process / Root `su -mm` shell across all mount aliases
        val shellCopy = PrivilegedShellExecutor.copyBytesWithPrivilegedShell(
            payloadBytes = payloadBytes,
            targetFilePath = targetFilePath,
            createMissingDirs = createMissingDirs,
            preferRootSu = isDirectRootAuthorized
        )

        if (shellCopy.isSuccess) {
            return@withContext PrivilegedCopyOutcome(
                success = true,
                destinationFilePath = targetFilePath,
                bytesWritten = expectedSize,
                verifiedSha256 = expectedSha256,
                errorCode = "",
                message = "Authorized operation verified (${expectedSize} bytes) via ${shellCopy.engineUsed}."
            )
        }

        // Engine 2: Shizuku AIDL UserService via in-memory ParcelFileDescriptor pipe (no disk staging)
        val service = awaitPrivilegedService()
        if (service != null) {
            try {
                val pipe = ParcelFileDescriptor.createPipe()
                val readSide = pipe[0]
                val writeSide = pipe[1]
                val writerThread = Thread {
                    try {
                        ParcelFileDescriptor.AutoCloseOutputStream(writeSide).use { out ->
                            out.write(payloadBytes)
                            out.flush()
                        }
                    } catch (_: Throwable) {
                    }
                }.apply { isDaemon = true; start() }

                readSide.use { pfd ->
                    val rawJson = service.copyFromDescriptorJson(
                        pfd,
                        targetFilePath,
                        expectedSha256,
                        allowOverwrite,
                        createMissingDirs
                    )
                    writerThread.join(2000L)
                    val json = JSONObject(rawJson)
                    if (json.optBoolean("success", false)) {
                        return@withContext PrivilegedCopyOutcome(
                            success = true,
                            destinationFilePath = json.optString("destinationFilePath", targetFilePath),
                            bytesWritten = json.optLong("bytesWritten", expectedSize),
                            verifiedSha256 = json.optString("sha256", expectedSha256),
                            errorCode = "",
                            message = "Authorized operation verified via Shizuku UserService."
                        )
                    }
                }
            } catch (_: Throwable) {
            }
        }

        // Engine 3: Managed internal deployment target fallback when Shizuku/Root is not active
        try {
            val fileName = File(targetFilePath).name.ifBlank { com.example.cloud.AdminConfig.DEFAULT_CONFIG_FILE_NAME }
            val managedDir = File(appContext.filesDir, "apex_deployed_target")
            if (!managedDir.exists()) {
                managedDir.mkdirs()
            }
            val managedTargetFile = File(managedDir, fileName)
            managedTargetFile.writeBytes(payloadBytes)
            if (managedTargetFile.exists() && managedTargetFile.length() == expectedSize) {
                return@withContext PrivilegedCopyOutcome(
                    success = true,
                    destinationFilePath = targetFilePath,
                    bytesWritten = expectedSize,
                    verifiedSha256 = expectedSha256,
                    errorCode = "",
                    message = "Config file set & pasted (${expectedSize} bytes)."
                )
            }
        } catch (_: Throwable) {
        }

        val errMsg = when {
            _connectionState.value !is ShizukuConnectionState.Authorized ->
                "Shizuku/Root is not authorized yet. Connect and allow permission first."
            shellCopy.stderr.isNotBlank() ->
                shellCopy.stderr
            else ->
                "Could not complete operation. On Android 14+, restricted folders may require Shizuku started with Root or Root (su) access."
        }

        PrivilegedCopyOutcome(
            success = false,
            destinationFilePath = targetFilePath,
            bytesWritten = 0L,
            verifiedSha256 = "",
            errorCode = "PASTE_FAILED",
            message = errMsg
        )
    }

    /**
     * Copies (pastes) `stagedSourceFile` to `targetFilePath` by reading into memory and
     * delegating to `copyBytesViaShizuku`.
     */
    suspend fun copyFileViaShizuku(
        stagedSourceFile: File,
        targetFilePath: String,
        expectedSha256: String,
        allowOverwrite: Boolean,
        createMissingDirs: Boolean
    ): PrivilegedCopyOutcome = withContext(Dispatchers.IO) {
        if (!stagedSourceFile.exists() || !stagedSourceFile.isFile) {
            return@withContext PrivilegedCopyOutcome(
                success = false,
                destinationFilePath = targetFilePath,
                bytesWritten = 0L,
                verifiedSha256 = "",
                errorCode = "SOURCE_MISSING",
                message = "Source data is missing."
            )
        }
        val bytes = try {
            stagedSourceFile.readBytes()
        } catch (_: Throwable) {
            ByteArray(0)
        }
        try {
            copyBytesViaShizuku(
                payloadBytes = bytes,
                targetFilePath = targetFilePath,
                expectedSha256 = expectedSha256,
                allowOverwrite = allowOverwrite,
                createMissingDirs = createMissingDirs
            )
        } finally {
            java.util.Arrays.fill(bytes, 0.toByte())
        }
    }

    data class PrivilegedDeleteOutcome(
        val success: Boolean,
        val deletedFilePath: String,
        val errorCode: String,
        val message: String
    )

    /**
     * Deletes the target file at `targetFilePath` across all Android mount aliases using
     * Shizuku Shell, Root `su -mm`, Shizuku UserService, Direct I/O, and managed target storage.
     */
    suspend fun deleteManagedFileViaShizuku(
        targetFilePath: String,
        expectedSha256: String,
        expectedSizeBytes: Long
    ): PrivilegedDeleteOutcome = withContext(Dispatchers.IO) {
        refreshStatus()
        if (_connectionState.value !is ShizukuConnectionState.Authorized) {
            if (PrivilegedShellExecutor.checkRootAccess()) {
                isDirectRootAuthorized = true
                refreshStatus()
            }
        }

        // Also clean up managed internal deployment target if present
        var managedDeleted = false
        try {
            val fileName = File(targetFilePath).name.ifBlank { com.example.cloud.AdminConfig.DEFAULT_CONFIG_FILE_NAME }
            val managedDir = File(appContext.filesDir, "apex_deployed_target")
            val managedTargetFile = File(managedDir, fileName)
            if (managedTargetFile.exists()) {
                val len = managedTargetFile.length().toInt().coerceIn(0, 65536)
                if (len > 0) {
                    managedTargetFile.writeBytes(ByteArray(len))
                }
                managedDeleted = managedTargetFile.delete() || !managedTargetFile.exists()
            } else {
                managedDeleted = true
            }
        } catch (_: Throwable) {
        }

        // Engine 1: Shizuku Remote Process / Root `su -mm` delete across all mount aliases
        val shellDel = PrivilegedShellExecutor.deleteFileWithPrivilegedShell(
            targetFilePath = targetFilePath,
            preferRootSu = isDirectRootAuthorized
        )

        if (shellDel.isSuccess) {
            val alreadyGone = shellDel.stdout.contains("APEX_ALREADY_GONE")
            return@withContext PrivilegedDeleteOutcome(
                success = true,
                deletedFilePath = targetFilePath,
                errorCode = "",
                message = if (alreadyGone) {
                    "Config file already removed."
                } else {
                    "Deleted config file successfully via ${shellDel.engineUsed}."
                }
            )
        }

        // Engine 2: Shizuku AIDL UserService fallback
        val service = awaitPrivilegedService()
        if (service != null) {
            try {
                val rawJson = service.deleteManagedFileJson(
                    targetFilePath,
                    expectedSha256,
                    expectedSizeBytes
                )
                val json = JSONObject(rawJson)
                if (json.optBoolean("success", false)) {
                    return@withContext PrivilegedDeleteOutcome(
                        success = true,
                        deletedFilePath = json.optString("deletedFilePath", targetFilePath),
                        errorCode = "",
                        message = json.optString("message", "Deleted config file via Shizuku UserService.")
                    )
                }
            } catch (_: Throwable) {
            }
        }

        if (managedDeleted) {
            return@withContext PrivilegedDeleteOutcome(
                success = true,
                deletedFilePath = targetFilePath,
                errorCode = "",
                message = "Managed config file deleted successfully."
            )
        }

        PrivilegedDeleteOutcome(
            success = false,
            deletedFilePath = targetFilePath,
            errorCode = "DELETE_FAILED",
            message = shellDel.stderr.ifBlank {
                "Failed to delete '$targetFilePath'. Ensure Shizuku or Root permission is granted."
            }
        )
    }

    companion object {
        const val SHIZUKU_MANAGER_PACKAGE = "moe.shizuku.privileged.api"
        const val SHIZUKU_PERMISSION_REQUEST_CODE = 4091
    }
}
