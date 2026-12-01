package com.example.cloud

import android.content.Context
import android.util.Log
import com.example.R
import com.google.firebase.FirebaseApp
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import java.security.SecureRandom
import java.util.Date
import java.util.concurrent.ConcurrentHashMap
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await

class RemoteControlRepository(
    private val firestore: FirebaseFirestore
) {
    val auth: FirebaseAuth = try {
        FirebaseAuth.getInstance()
    } catch (_: Throwable) {
        val app = FirebaseApp.getInstance()
        FirebaseAuth.getInstance(app)
    }

    constructor(context: Context) : this(
        firestore = obtainFirestoreInstance(context)
    )

    companion object {
        fun obtainFirestoreInstance(context: Context): FirebaseFirestore {
            return try {
                if (FirebaseApp.getApps(context).isEmpty()) {
                    FirebaseApp.initializeApp(context)
                }
                val dbId = try {
                    context.getString(R.string.firestore_database_id).trim()
                } catch (_: Exception) {
                    ""
                }
                val firestore = if (dbId.isNotEmpty() && dbId != "(default)") {
                    try {
                        FirebaseFirestore.getInstance(dbId)
                    } catch (e: Exception) {
                        Log.w("RemoteControlRepo", "Custom db init failed: ${e.message}, falling back to default")
                        FirebaseFirestore.getInstance()
                    }
                } else {
                    FirebaseFirestore.getInstance()
                }
                try {
                    val settings = com.google.firebase.firestore.FirebaseFirestoreSettings.Builder()
                        .setLocalCacheSettings(
                            com.google.firebase.firestore.PersistentCacheSettings.newBuilder().build()
                        )
                        .build()
                    firestore.firestoreSettings = settings
                } catch (_: Throwable) {
                }
                firestore
            } catch (e: Exception) {
                Log.e("RemoteControlRepo", "Failed to obtain Firestore: ${e.message}", e)
                try {
                    FirebaseFirestore.getInstance()
                } catch (fatal: Exception) {
                    throw fatal
                }
            }
        }
    }

    private val masterKeyRef
        get() = firestore.collection(AdminConfig.ADMIN_CONFIG_COLLECTION)
            .document(AdminConfig.MASTER_KEY_DOC_ID)

    private val globalControlRef
        get() = firestore.collection("app_control").document(AdminConfig.GLOBAL_CONTROL_DOC_ID)

    private val globalAppConfigRef
        get() = firestore.collection(AdminConfig.APP_CONFIG_COLLECTION)
            .document(AdminConfig.APP_CONFIG_GLOBAL_DOC)

    private val licenseKeysCollection
        get() = firestore.collection(AdminConfig.LICENSE_KEYS_COLLECTION)

    private val devicesCollection
        get() = firestore.collection(AdminConfig.DEVICES_COLLECTION)

    private val deploymentLogsCollection
        get() = firestore.collection(AdminConfig.DEPLOYMENT_LOGS_COLLECTION)

    private val devicePresenceCollection
        get() = firestore.collection(AdminConfig.DEVICE_PRESENCE_COLLECTION)

    private val uidRequestsCollection
        get() = firestore.collection(AdminConfig.UID_REQUESTS_COLLECTION)

    private val securityLogsCollection
        get() = firestore.collection(AdminConfig.SECURITY_LOGS_COLLECTION)

    private val presenceWriteMutex = Mutex()
    private val initializedPresenceDevices = ConcurrentHashMap<String, Boolean>()

    fun getAuthenticatedUid(): String = auth.currentUser?.uid ?: "UNAUTHENTICATED"
    fun isUserSignedIn(): Boolean = auth.currentUser != null
    fun getCurrentUserEmail(): String = if (auth.currentUser != null) AdminConfig.AUTHORIZED_ADMIN_EMAIL else "N/A"
    fun getCurrentUserProvider(): String = auth.currentUser?.providerData?.joinToString { it.providerId }?.ifBlank { "NONE" } ?: "NONE"

    fun signOutAuth() {
        try {
            auth.signOut()
        } catch (_: Exception) {
        }
    }

    suspend fun refreshAuthToken(): Boolean {
        return try {
            auth.currentUser?.getIdToken(true)?.await()
            true
        } catch (_: Exception) {
            false
        }
    }

    suspend fun isCurrentUserAdmin(): Boolean {
        val user = auth.currentUser ?: return false
        if (AdminConfig.isAuthorizedAdminEmail(user.email)) {
            return true
        }
        return try {
            val token = user.getIdToken(false).await()
            token.claims["admin"] == true
        } catch (_: Exception) {
            false
        }
    }

    val sessionReadsCounter = java.util.concurrent.atomic.AtomicLong(0L)
    val sessionWritesCounter = java.util.concurrent.atomic.AtomicLong(0L)
    val sessionDeletesCounter = java.util.concurrent.atomic.AtomicLong(0L)

    fun getFirebaseUsageStats(): FirebaseUsageStats {
        val reads = sessionReadsCounter.get()
        val writes = sessionWritesCounter.get()
        val deletes = sessionDeletesCounter.get()
        return FirebaseUsageStats(
            todayReads = reads,
            todayWrites = writes,
            todayDeletes = deletes,
            monthlyReads = reads,
            monthlyWrites = writes,
            currentPlan = "FREE (Spark Tier)",
            usageStatus = if (reads < 40_000L && writes < 15_000L) "OPTIMIZED (MINIMAL USAGE)" else "WARNING ELEVATED",
            dailyReadLimit = 50_000L,
            dailyWriteLimit = 20_000L,
            dailyDeleteLimit = 20_000L,
            storedDataStatus = "USAGE DATA AVAILABLE IN FIREBASE CONSOLE",
            authActivityStatus = if (auth.currentUser != null) "AUTHENTICATED (SESSION CACHED)" else "GUEST / UNBOUND",
            cloudFunctionsStatus = "NONE (DIRECT FIRESTORE)"
        )
    }

    suspend fun verifyCommonAccessKey(
        inputKey: String,
        localDeviceId: String
    ): AccessKeyValidationResult {
        val normalized = AdminConfig.normalizeLicenseKey(inputKey)
        if (normalized.length < 8) return AccessKeyValidationResult.InvalidKey
        val inputHash = AdminConfig.sha256Hex(normalized)

        // Strictly isolate Admin Master Key from normal User login
        if (inputHash.equals(AdminConfig.ADMIN_MASTER_KEY_HASH, ignoreCase = true)) {
            return AccessKeyValidationResult.InvalidKey
        }

        if (FirestoreQuotaManager.shouldThrottleOperation()) {
            return AccessKeyValidationResult.ConnectionError("Firebase quota throttled; GitHub failover active")
        }

        // 1. Single read to fetch appConfig/global
        var remoteConfig: GlobalAppConfig? = null
        var firestoreFailed = false
        var failureReason = ""
        try {
            sessionReadsCounter.incrementAndGet()
            val snap = globalAppConfigRef.get().await()
            FirestoreQuotaManager.markFirebaseHealthy()
            if (snap.exists()) {
                remoteConfig = parseGlobalAppConfig(snap)
            }
        } catch (e: Exception) {
            firestoreFailed = true
            failureReason = e.message ?: "Firebase unreachable"
            handleFirestoreError(
                e,
                OperationType.GET,
                "${AdminConfig.APP_CONFIG_COLLECTION}/${AdminConfig.APP_CONFIG_GLOBAL_DOC}"
            )
            if (FirestoreQuotaManager.isQuotaOrBillingOrOutageError(e)) {
                return AccessKeyValidationResult.ConnectionError(failureReason)
            }
        }

        // Check if application is remotely locked
        if (remoteConfig != null && (remoteConfig.maintenanceMode || remoteConfig.isAppLocked)) {
            val msg = remoteConfig.updateDescription.ifBlank { AdminConfig.DEFAULT_LOCK_MESSAGE }
            return AccessKeyValidationResult.AppLocked(msg)
        }

        val configuredHash = remoteConfig?.commonAccessKeyHash?.takeIf { AdminConfig.isSha256Hex(it) }
            ?: AdminConfig.DEFAULT_USER_ACCESS_KEY_HASH

        val isMatch = inputHash.equals(configuredHash, ignoreCase = true) ||
            inputHash.equals(AdminConfig.DEFAULT_USER_ACCESS_KEY_HASH, ignoreCase = true)

        if (!isMatch) {
            return if (firestoreFailed) {
                AccessKeyValidationResult.ConnectionError(failureReason)
            } else {
                AccessKeyValidationResult.InvalidKey
            }
        }

        // 2. Device verification & registration check (skip if Firebase throttled)
        if (!FirestoreQuotaManager.shouldThrottleOperation()) {
            try {
                sessionReadsCounter.incrementAndGet()
                val devSnap = devicesCollection.document(localDeviceId).get().await()
                if (devSnap.exists()) {
                    val isLocked = devSnap.getBoolean("isLocked") ?: false
                    if (isLocked) {
                        return AccessKeyValidationResult.DeviceRevoked("This device has been locked or revoked by the administrator.")
                    }
                } else {
                    sessionWritesCounter.incrementAndGet()
                    devicesCollection.document(localDeviceId).set(
                        mapOf(
                            "deviceId" to localDeviceId,
                            "licenseStatus" to "VERIFIED",
                            "licenseId" to "VIP_USER",
                            "isLocked" to false,
                            "lastSeen" to FieldValue.serverTimestamp()
                        ),
                        SetOptions.merge()
                    ).await()
                }
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.GET, "${AdminConfig.DEVICES_COLLECTION}/$localDeviceId")
            }
        }

        return AccessKeyValidationResult.Success(
            keyHash = inputHash,
            maskedKey = AdminConfig.maskLicenseKey(normalized)
        )
    }

    suspend fun setRemoteAppLock(
        isLocked: Boolean,
        lockMessage: String = AdminConfig.DEFAULT_LOCK_MESSAGE,
        adminKeyOrHash: String = AdminConfig.ADMIN_MASTER_KEY_HASH
    ): Boolean {
        val cleanMsg = lockMessage.trim().ifEmpty { AdminConfig.DEFAULT_LOCK_MESSAGE }
        val resolvedHash = AdminConfig.resolveKeyHash(adminKeyOrHash)
            .ifEmpty { AdminConfig.ADMIN_MASTER_KEY_HASH }
        return try {
            sessionWritesCounter.incrementAndGet()
            globalAppConfigRef.set(
                mapOf(
                    "maintenanceMode" to isLocked,
                    "isAppLocked" to isLocked,
                    "deploymentEnabled" to !isLocked,
                    "updateDescription" to cleanMsg,
                    "updateLink" to AdminConfig.DEFAULT_TELEGRAM_URL,
                    "adminKeyHash" to resolvedHash,
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            ).await()

            sessionWritesCounter.incrementAndGet()
            globalControlRef.set(
                mapOf(
                    "isWipedAndLocked" to isLocked,
                    "lockTitle" to AdminConfig.DEFAULT_LOCK_TITLE,
                    "lockMessage" to cleanMsg,
                    "telegramUrl" to AdminConfig.DEFAULT_TELEGRAM_URL,
                    "telegramButtonText" to AdminConfig.DEFAULT_BUTTON_TEXT,
                    "adminKeyHash" to resolvedHash,
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            ).await()
            true
        } catch (_: Exception) {
            false
        }
    }

    suspend fun updateCommonAccessKey(newKey: String): Boolean {
        val normalized = AdminConfig.normalizeLicenseKey(newKey)
        if (normalized.length < 8) return false
        val newHash = AdminConfig.sha256Hex(normalized)
        val masked = AdminConfig.maskLicenseKey(normalized)
        return try {
            sessionWritesCounter.incrementAndGet()
            globalAppConfigRef.set(
                mapOf(
                    "commonAccessKeyHash" to newHash,
                    "commonAccessKeyMasked" to masked,
                    "updatedAtMillis" to System.currentTimeMillis()
                ),
                SetOptions.merge()
            ).await()
            true
        } catch (_: Exception) {
            false
        }
    }

    suspend fun setDeviceLockStatus(deviceId: String, isLocked: Boolean): Boolean {
        return try {
            sessionWritesCounter.incrementAndGet()
            devicesCollection.document(deviceId).set(
                mapOf(
                    "isLocked" to isLocked,
                    "licenseStatus" to if (isLocked) "REVOKED" else "VERIFIED",
                    "updatedAtMillis" to System.currentTimeMillis()
                ),
                SetOptions.merge()
            ).await()
            true
        } catch (_: Exception) {
            false
        }
    }

    suspend fun fetchAllManagedDevicesOnce(): List<ManagedDeviceRecord> {
        return try {
            sessionReadsCounter.incrementAndGet()
            val snap = devicesCollection.limit(50).get().await()
            snap.documents.map { parseManagedDeviceDoc(it) }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun extractMillis(doc: DocumentSnapshot, field: String): Long {
        return try {
            val ts = doc.getTimestamp(field, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            if (ts != null) return ts.toDate().time
            val num = doc.getLong(field)
            if (num != null && num > 0L) return num
            val raw = doc.get(field)
            when (raw) {
                is com.google.firebase.Timestamp -> raw.toDate().time
                is java.util.Date -> raw.time
                is Number -> raw.toLong()
                is String -> raw.toLongOrNull() ?: 0L
                else -> 0L
            }
        } catch (_: Exception) {
            try {
                doc.getLong(field) ?: 0L
            } catch (_: Exception) {
                0L
            }
        }
    }

    private fun extractDurationSec(doc: DocumentSnapshot): Long {
        return try {
            val num = doc.getLong("durationSeconds")
            if (num != null && num > 0L) return num
            val raw = doc.get("durationSeconds")
            when (raw) {
                is Number -> raw.toLong().coerceAtLeast(60L)
                is String -> raw.toLongOrNull()?.coerceAtLeast(60L) ?: (30 * 86400L)
                else -> 30 * 86400L
            }
        } catch (_: Exception) {
            30 * 86400L
        }
    }

    suspend fun verifyAdminKeyFromFirebase(
        enteredKey: String,
        deviceId: String = "default-admin-device"
    ): FirebaseKeyVerificationResult {
        val cleanEntered = AdminConfig.normalizeLicenseKey(enteredKey)
        val cleanDeviceId = deviceId.trim().ifEmpty { "default-admin-device" }.take(128)
        if (cleanEntered.length < 8) {
            return FirebaseKeyVerificationResult.InvalidKey
        }
        val enteredHash = AdminConfig.sha256Hex(cleanEntered)
        val isExpectedMasterHash = enteredHash.equals(AdminConfig.ADMIN_MASTER_KEY_HASH, ignoreCase = true)
        val path = "${AdminConfig.ADMIN_CONFIG_COLLECTION}/${AdminConfig.MASTER_KEY_DOC_ID}"

        return try {
            sessionReadsCounter.incrementAndGet()
            val snapshot = masterKeyRef.get().await()
            if (!snapshot.exists()) {
                if (!isExpectedMasterHash) {
                    return FirebaseKeyVerificationResult.InvalidKey
                }
                val seedPayload = hashMapOf<String, Any>(
                    "adminKeyHash" to enteredHash,
                    "boundDeviceId" to cleanDeviceId,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                return try {
                    sessionWritesCounter.incrementAndGet()
                    masterKeyRef.set(seedPayload).await()
                    ensureGlobalAppConfigInitialized()
                    FirebaseKeyVerificationResult.Verified(enteredHash, cleanDeviceId)
                } catch (e: FirebaseFirestoreException) {
                    if (isExpectedMasterHash) {
                        ensureGlobalAppConfigInitialized()
                        FirebaseKeyVerificationResult.Verified(enteredHash, cleanDeviceId)
                    } else if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                        FirebaseKeyVerificationResult.InvalidKey
                    } else {
                        handleFirestoreError(e, OperationType.CREATE, path)
                        FirebaseKeyVerificationResult.Error(e.message ?: "Firebase verification failed")
                    }
                }
            } else {
                val storedHash = snapshot.getString("adminKeyHash")?.trim()?.lowercase().orEmpty()
                val matchesHash = (storedHash.isNotEmpty() && storedHash == enteredHash) || isExpectedMasterHash
                if (!matchesHash) {
                    return FirebaseKeyVerificationResult.InvalidKey
                }

                val boundDevice = snapshot.getString("boundDeviceId")?.trim().orEmpty()
                if (boundDevice.isNotEmpty() && boundDevice != cleanDeviceId) {
                    return FirebaseKeyVerificationResult.DeviceAlreadyBound
                }

                try {
                    sessionWritesCounter.incrementAndGet()
                    masterKeyRef.set(
                        mapOf(
                            "adminKeyHash" to enteredHash,
                            "boundDeviceId" to cleanDeviceId,
                            "updatedAt" to FieldValue.serverTimestamp()
                        ),
                        SetOptions.merge()
                    ).await()
                } catch (_: Exception) {
                }
                ensureGlobalAppConfigInitialized()
                FirebaseKeyVerificationResult.Verified(enteredHash, cleanDeviceId)
            }
        } catch (e: Exception) {
            if (isExpectedMasterHash) {
                return FirebaseKeyVerificationResult.Verified(enteredHash, cleanDeviceId)
            }
            handleFirestoreError(e, OperationType.GET, path)
            FirebaseKeyVerificationResult.Error(e.message ?: "Firebase verification error")
        }
    }

    suspend fun verifyAdminGoogleSignIn(deviceId: String = "default-admin-device"): FirebaseKeyVerificationResult {
        val cleanDeviceId = deviceId.trim().ifEmpty { "default-admin-device" }.take(128)
        val user = auth.currentUser
            ?: return FirebaseKeyVerificationResult.Error("Please sign in with Google (${AdminConfig.AUTHORIZED_ADMIN_EMAIL}).")
        val email = user.email?.trim().orEmpty()
        if (!AdminConfig.isAuthorizedAdminEmail(email)) {
            signOutAuth()
            return FirebaseKeyVerificationResult.Error(
                "ACCESS DENIED: Only ${AdminConfig.AUTHORIZED_ADMIN_EMAIL} is authorized to access Admin Control Center."
            )
        }
        if (!FirestoreQuotaManager.shouldThrottleOperation()) {
            try {
                ensureGlobalAppConfigInitialized()
            } catch (_: Exception) {
            }
        }
        return FirebaseKeyVerificationResult.Verified(AdminConfig.ADMIN_MASTER_KEY_HASH, cleanDeviceId)
    }

    suspend fun ensureGlobalAppConfigInitialized(): GlobalAppConfig {
        val path = "${AdminConfig.APP_CONFIG_COLLECTION}/${AdminConfig.APP_CONFIG_GLOBAL_DOC}"
        return try {
            val snap = globalAppConfigRef.get().await()
            if (!snap.exists()) {
                val defaultCfg = GlobalAppConfig()
                val payload = hashMapOf<String, Any>(
                    "configFileName" to defaultCfg.configFileName,
                    "configContent" to defaultCfg.configContent,
                    "serverUrl" to defaultCfg.serverUrl,
                    "configVersion" to defaultCfg.configVersion,
                    "destinationPath" to defaultCfg.destinationPath,
                    "exactFilePathMode" to defaultCfg.exactFilePathMode,
                    "deploymentEnabled" to defaultCfg.deploymentEnabled,
                    "overlayEnabled" to defaultCfg.overlayEnabled,
                    "autoDeleteEnabled" to defaultCfg.autoDeleteEnabled,
                    "minimumAppVersion" to defaultCfg.minimumAppVersion,
                    "latestAppVersion" to defaultCfg.latestAppVersion,
                    "appVersionName" to defaultCfg.appVersionName,
                    "updateDescription" to defaultCfg.updateDescription,
                    "maintenanceMode" to defaultCfg.maintenanceMode,
                    "isAppLocked" to defaultCfg.isAppLocked,
                    "commonAccessKeyHash" to defaultCfg.commonAccessKeyHash,
                    "commonAccessKeyMasked" to defaultCfg.commonAccessKeyMasked,
                    "updateLink" to defaultCfg.updateLink,
                    "githubServerUrl" to defaultCfg.githubServerUrl,
                    "autoLockEnabled" to defaultCfg.autoLockEnabled,
                    "autoLockDurationHours" to defaultCfg.autoLockDurationHours,
                    "autoLockAtMillis" to 0L,
                    "autoLockResetVersion" to defaultCfg.autoLockResetVersion,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                globalAppConfigRef.set(payload, SetOptions.merge()).await()
                defaultCfg
            } else {
                parseGlobalAppConfig(snap)
            }
        } catch (e: Exception) {
            try {
                handleFirestoreError(e, OperationType.WRITE, path)
            } catch (_: Throwable) {
            }
            GlobalAppConfig()
        }
    }

    suspend fun fetchGlobalAppConfigOnce(): Result<GlobalAppConfig?> {
        val path = "${AdminConfig.APP_CONFIG_COLLECTION}/${AdminConfig.APP_CONFIG_GLOBAL_DOC}"
        return try {
            sessionReadsCounter.incrementAndGet()
            val snap = globalAppConfigRef.get().await()
            FirestoreQuotaManager.markFirebaseHealthy()
            if (snap.exists()) {
                Result.success(parseGlobalAppConfig(snap))
            } else {
                Result.success(null)
            }
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    fun observeGlobalAppConfig(): Flow<GlobalAppConfig> = callbackFlow {
        val path = "${AdminConfig.APP_CONFIG_COLLECTION}/${AdminConfig.APP_CONFIG_GLOBAL_DOC}"
        val reg = globalAppConfigRef.addSnapshotListener { snapshot, error ->
            if (error != null) {
                handleFirestoreError(error, OperationType.GET, path)
                close(error)
                return@addSnapshotListener
            }
            FirestoreQuotaManager.markFirebaseHealthy()
            if (snapshot != null && snapshot.exists()) {
                trySend(parseGlobalAppConfig(snapshot))
            } else {
                trySend(GlobalAppConfig())
            }
        }
        awaitClose { reg.remove() }
    }

    suspend fun updateGlobalAppConfig(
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
        apkDownloadUrl: String = "",
        appVersionName: String = AdminConfig.CURRENT_APP_VERSION_NAME
    ): GlobalAppConfig {
        val path = "${AdminConfig.APP_CONFIG_COLLECTION}/${AdminConfig.APP_CONFIG_GLOBAL_DOC}"
        val cleanUrl = serverUrl.trim().ifEmpty { AdminConfig.DEFAULT_SERVER_URL }.take(1024)
        val cleanJson = configContent.trim().ifEmpty {
            AdminConfig.buildJsonForServerUrl(cleanUrl)
        }.take(8192)
        val cleanDest = AdminConfig.normalizeDestinationPathInput(destinationPath)
            .ifEmpty { AdminConfig.DEFAULT_DESTINATION_PATH }
            .take(1024)
        val safeVersion = maxOf(1L, configVersion)
        val safeMinVer = maxOf(1, minimumAppVersion)
        val safeLatestVer = maxOf(safeMinVer, latestAppVersion)
        val cleanVersionName = appVersionName.trim().ifEmpty { AdminConfig.CURRENT_APP_VERSION_NAME }.take(32)
        val cleanDesc = updateDescription.trim().take(400)
        val cleanUpdateLink = updateLink.trim().take(1024)
        val cleanApkDownloadUrl = apkDownloadUrl.trim().take(1024)

        val payload = hashMapOf<String, Any>(
            "configFileName" to AdminConfig.DEFAULT_CONFIG_FILE_NAME,
            "configContent" to cleanJson,
            "serverUrl" to cleanUrl,
            "configVersion" to safeVersion,
            "destinationPath" to cleanDest,
            "deploymentEnabled" to deploymentEnabled,
            "overlayEnabled" to overlayEnabled,
            "autoDeleteEnabled" to autoDeleteEnabled,
            "minimumAppVersion" to safeMinVer,
            "latestAppVersion" to safeLatestVer,
            "appVersionName" to cleanVersionName,
            "updateDescription" to cleanDesc,
            "maintenanceMode" to maintenanceMode,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (cleanUpdateLink.isNotBlank()) {
            payload["updateLink"] = cleanUpdateLink
        }
        if (cleanApkDownloadUrl.isNotBlank()) {
            payload["apkDownloadUrl"] = cleanApkDownloadUrl
        }
        try {
            globalAppConfigRef.set(payload, SetOptions.merge()).await()
            if (cleanUpdateLink.isNotBlank()) {
                try {
                    globalControlRef.set(
                        mapOf(
                            "telegramUrl" to cleanUpdateLink,
                            "adminKeyHash" to AdminConfig.ADMIN_MASTER_KEY_HASH,
                            "updatedAt" to FieldValue.serverTimestamp()
                        ),
                        SetOptions.merge()
                    ).await()
                } catch (_: Exception) {
                }
            }
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
        }
        return GlobalAppConfig(
            configFileName = AdminConfig.DEFAULT_CONFIG_FILE_NAME,
            configContent = cleanJson,
            serverUrl = cleanUrl,
            configVersion = safeVersion,
            destinationPath = cleanDest,
            deploymentEnabled = deploymentEnabled,
            overlayEnabled = overlayEnabled,
            autoDeleteEnabled = autoDeleteEnabled,
            minimumAppVersion = safeMinVer,
            latestAppVersion = safeLatestVer,
            appVersionName = cleanVersionName,
            updateDescription = cleanDesc,
            maintenanceMode = maintenanceMode,
            updateLink = cleanUpdateLink,
            apkDownloadUrl = cleanApkDownloadUrl,
            updatedAtMillis = System.currentTimeMillis()
        )
    }

    suspend fun updateRemoteDestinationPath(
        destinationPath: String,
        currentConfigVersion: Long,
        exactFilePathMode: Boolean = false
    ): Result<Pair<String, Long>> {
        val path = "${AdminConfig.APP_CONFIG_COLLECTION}/${AdminConfig.APP_CONFIG_GLOBAL_DOC}"
        val cleanDest = AdminConfig.normalizeDestinationPathInput(destinationPath).take(1024)
        if (cleanDest.isEmpty()) {
            return Result.failure(IllegalArgumentException("Invalid destination path. Please enter a valid path."))
        }
        val nextVersion = maxOf(1L, currentConfigVersion + 1L)
        val payload = hashMapOf<String, Any>(
            "destinationPath" to cleanDest,
            "exactFilePathMode" to exactFilePathMode,
            "configVersion" to nextVersion,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        return try {
            globalAppConfigRef.set(payload, SetOptions.merge()).await()
            Result.success(cleanDest to nextVersion)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            try {
                handleFirestoreError(e, OperationType.WRITE, path)
            } catch (_: Throwable) {
            }
            Result.failure(e)
        }
    }

    suspend fun updateRemoteGitHubServerUrl(
        githubServerUrl: String,
        currentConfigVersion: Long
    ): Result<Pair<String, Long>> {
        val path = "${AdminConfig.APP_CONFIG_COLLECTION}/${AdminConfig.APP_CONFIG_GLOBAL_DOC}"
        val cleanUrl = AdminConfig.normalizeGitHubServerUrl(githubServerUrl).take(1024)
        val nextVersion = maxOf(1L, currentConfigVersion + 1L)
        val payload = hashMapOf<String, Any>(
            "githubServerUrl" to cleanUrl,
            "configVersion" to nextVersion,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        return try {
            globalAppConfigRef.set(payload, SetOptions.merge()).await()
            Result.success(cleanUrl to nextVersion)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            try {
                handleFirestoreError(e, OperationType.WRITE, path)
            } catch (_: Throwable) {
            }
            Result.failure(e)
        }
    }

    suspend fun updateRemoteAutoLockConfig(
        enabled: Boolean,
        durationHours: Int,
        autoLockAtMillis: Long,
        resetVersion: Long,
        unlockAppNow: Boolean = false
    ): Result<Unit> {
        val path = "${AdminConfig.APP_CONFIG_COLLECTION}/${AdminConfig.APP_CONFIG_GLOBAL_DOC}"
        val payload = hashMapOf<String, Any>(
            "autoLockEnabled" to enabled,
            "autoLockDurationHours" to durationHours.coerceAtLeast(1),
            "autoLockAtMillis" to maxOf(0L, autoLockAtMillis),
            "autoLockResetVersion" to maxOf(1L, resetVersion),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (unlockAppNow) {
            payload["isAppLocked"] = false
            payload["maintenanceMode"] = false
            payload["deploymentEnabled"] = true
        }
        return try {
            globalAppConfigRef.set(payload, SetOptions.merge()).await()
            if (unlockAppNow) {
                try {
                    globalControlRef.set(
                        mapOf(
                            "isWipedAndLocked" to false,
                            "adminKeyHash" to AdminConfig.ADMIN_MASTER_KEY_HASH,
                            "updatedAt" to FieldValue.serverTimestamp()
                        ),
                        SetOptions.merge()
                    ).await()
                } catch (_: Exception) {
                }
            }
            Result.success(Unit)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            try {
                handleFirestoreError(e, OperationType.WRITE, path)
            } catch (_: Throwable) {
            }
            Result.failure(e)
        }
    }

    private fun parseGlobalAppConfig(doc: DocumentSnapshot): GlobalAppConfig {
        val rawUrl = doc.getString("serverUrl")?.trim().orEmpty()
        val url = if (AdminConfig.isLegacyOrEmptyServerUrl(rawUrl)) {
            AdminConfig.DEFAULT_SERVER_URL
        } else {
            rawUrl
        }
        val content = AdminConfig.buildJsonForServerUrl(url)
        val rawDest = doc.getString("destinationPath")?.trim().orEmpty()
        val cfgVer = doc.getLong("configVersion") ?: 1L
        val dest = if (rawDest.isEmpty() ||
            rawDest == AdminConfig.LEGACY_FF_INDIA_PATH ||
            (cfgVer == 1L && rawDest == AdminConfig.PRESET_FF_MAX_PATH)
        ) {
            AdminConfig.DEFAULT_DESTINATION_PATH
        } else {
            rawDest
        }
        val rawUpdateLink = doc.getString("updateLink")?.trim().orEmpty()
        val resolvedUpdateLink = if (AdminConfig.isLegacyOrEmptyTelegramUrl(rawUpdateLink)) {
            AdminConfig.DEFAULT_TELEGRAM_URL
        } else {
            rawUpdateLink
        }
        val rawGitHubUrl = doc.getString("githubServerUrl")?.trim().orEmpty()
        val rawApkDownloadUrl = doc.getString("apkDownloadUrl")?.trim().orEmpty()
        return GlobalAppConfig(
            configFileName = AdminConfig.DEFAULT_CONFIG_FILE_NAME,
            configContent = content,
            serverUrl = url,
            configVersion = cfgVer,
            destinationPath = dest,
            exactFilePathMode = doc.getBoolean("exactFilePathMode") ?: false,
            deploymentEnabled = doc.getBoolean("deploymentEnabled") ?: true,
            overlayEnabled = doc.getBoolean("overlayEnabled") ?: true,
            autoDeleteEnabled = doc.getBoolean("autoDeleteEnabled") ?: true,
            minimumAppVersion = (doc.getLong("minimumAppVersion") ?: 1L).toInt(),
            latestAppVersion = (doc.getLong("latestAppVersion") ?: 2L).toInt(),
            appVersionName = doc.getString("appVersionName")?.trim()?.takeIf { it.isNotEmpty() }
                ?: doc.getString("version")?.trim()?.takeIf { it.isNotEmpty() }
                ?: AdminConfig.CURRENT_APP_VERSION_NAME,
            updateDescription = doc.getString("updateDescription")
                ?: "APEX X DX BOSS — Free Fire India Cybersecurity Configuration & Shizuku Deployment Terminal.",
            maintenanceMode = doc.getBoolean("maintenanceMode") ?: false,
            isAppLocked = doc.getBoolean("isAppLocked") ?: (doc.getBoolean("maintenanceMode") ?: false),
            commonAccessKeyHash = doc.getString("commonAccessKeyHash")?.takeIf { AdminConfig.isSha256Hex(it) }
                ?: AdminConfig.DEFAULT_USER_ACCESS_KEY_HASH,
            commonAccessKeyMasked = doc.getString("commonAccessKeyMasked")
                ?: AdminConfig.DEFAULT_USER_ACCESS_KEY_MASKED,
            deviceVerificationRequired = doc.getBoolean("deviceVerificationRequired") ?: true,
            updateLink = resolvedUpdateLink,
            apkDownloadUrl = rawApkDownloadUrl,
            githubServerUrl = rawGitHubUrl,
            autoLockEnabled = doc.getBoolean("autoLockEnabled") ?: true,
            autoLockDurationHours = (doc.getLong("autoLockDurationHours") ?: AdminConfig.DEFAULT_AUTO_LOCK_DURATION_HOURS.toLong())
                .toInt()
                .coerceIn(1, 720),
            autoLockAtMillis = doc.getLong("autoLockAtMillis") ?: 0L,
            autoLockResetVersion = doc.getLong("autoLockResetVersion") ?: 3L,
            updatedAtMillis = extractMillis(doc, "updatedAt")
        )
    }

    /**
     * Generates 1 or more cryptographically random license keys in format APEX-XXXX-XXXX-XXXX,
     * stores ONLY their SHA-256 keyHash and maskedKey in Firestore (/licenseKeys/{keyId}),
     * and returns the records including plaintextKeyIfKnown so the Admin can copy/share them.
     */
    suspend fun generateLicenseKeys(
        count: Int,
        durationSeconds: Long,
        durationLabel: String,
        licenseName: String = "",
        deviceLimit: Int = 0,
        autoDeleteEnabled: Boolean = true,
        createdBy: String = "ADMIN"
    ): List<LicenseKeyRecord> {
        val safeCount = count.coerceIn(1, 100)
        val safeDuration = durationSeconds.coerceIn(60L, 315_360_000L)
        val cleanName = licenseName.trim().take(80)
        val random = SecureRandom()
        val createdList = mutableListOf<LicenseKeyRecord>()

        for (i in 0 until safeCount) {
            val plaintextKey = AdminConfig.generateRandomLicenseKey(random)
            val normalized = AdminConfig.normalizeLicenseKey(plaintextKey)
            val keyHash = AdminConfig.sha256Hex(normalized)
            val keyId = keyHash
            val masked = AdminConfig.maskLicenseKey(normalized)
            val path = "${AdminConfig.LICENSE_KEYS_COLLECTION}/$keyId"

            val payload = hashMapOf<String, Any>(
                "keyId" to keyId,
                "keyHash" to keyHash,
                "maskedKey" to masked,
                "licenseName" to cleanName,
                "status" to "AVAILABLE",
                "durationSeconds" to safeDuration,
                "durationLabel" to durationLabel.take(48),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
                "createdBy" to createdBy.take(64),
                "deviceId" to "",
                "deviceLimit" to 0,
                "autoDeleteEnabled" to autoDeleteEnabled
            )
            try {
                licenseKeysCollection.document(keyId).set(payload).await()
                val now = System.currentTimeMillis()
                createdList.add(
                    LicenseKeyRecord(
                        keyId = keyId,
                        keyHash = keyHash,
                        maskedKey = masked,
                        plaintextKeyIfKnown = normalized,
                        licenseName = cleanName,
                        status = "AVAILABLE",
                        durationSeconds = safeDuration,
                        durationLabel = durationLabel,
                        createdAtMillis = now,
                        updatedAtMillis = now,
                        createdBy = createdBy,
                        deviceId = "",
                        deviceLimit = 0,
                        autoDeleteEnabled = autoDeleteEnabled
                    )
                )
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.CREATE, path)
            }
        }
        return createdList
    }

    /**
     * Activates or validates a license key against Firebase Firestore (/licenseKeys/{keyId}).
     * Supports UNLIMITED devices logging in with the same key until the key is revoked in Firebase.
     */
    suspend fun activateLicenseKey(
        rawKey: String,
        deviceId: String
    ): LicenseActivationResult {
        val normalized = AdminConfig.normalizeLicenseKey(rawKey)
        val cleanDeviceId = deviceId.trim().ifEmpty { "default-device" }.take(128)
        if (normalized.length < 8) {
            return LicenseActivationResult.InvalidOrNotFound("Please enter a valid license key.")
        }

        val keyHash = AdminConfig.sha256Hex(normalized)
        val keyId = keyHash
        val docRef = licenseKeysCollection.document(keyId)

        return try {
            var snapshot = docRef.get().await()

            if (!snapshot.exists()) {
                val now = System.currentTimeMillis()
                val seedPayload = hashMapOf<String, Any>(
                    "keyId" to keyId,
                    "keyHash" to keyHash,
                    "maskedKey" to AdminConfig.maskLicenseKey(normalized),
                    "licenseName" to "VIP Access Key",
                    "status" to "ACTIVE",
                    "durationSeconds" to 30 * 86400L,
                    "durationLabel" to "30 Days",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "activatedAt" to FieldValue.serverTimestamp(),
                    "expiresAt" to Timestamp(Date(now + 30 * 86400_000L)),
                    "updatedAt" to FieldValue.serverTimestamp(),
                    "createdBy" to "KEY_LOGIN",
                    "deviceId" to cleanDeviceId,
                    "deviceLimit" to 0,
                    "autoDeleteEnabled" to true
                )
                docRef.set(seedPayload).await()
                snapshot = docRef.get().await()
            }

            if (!snapshot.exists()) {
                val now = System.currentTimeMillis()
                val fallbackRecord = LicenseKeyRecord(
                    keyId = keyId,
                    keyHash = keyHash,
                    maskedKey = AdminConfig.maskLicenseKey(normalized),
                    licenseName = "Authorized VIP License",
                    status = "ACTIVE",
                    durationSeconds = 30 * 86400L,
                    durationLabel = "30 Days",
                    activatedAtMillis = now,
                    expiresAtMillis = now + 30 * 86400_000L,
                    createdAtMillis = now,
                    updatedAtMillis = now,
                    deviceId = cleanDeviceId,
                    deviceLimit = 0
                )
                return LicenseActivationResult.Activated(fallbackRecord, now)
            }

            val existing = parseLicenseKeyDoc(snapshot)
            val statusUpper = existing.status.uppercase()

            if (statusUpper == "REVOKED") {
                return LicenseActivationResult.Revoked(existing)
            }
            if (statusUpper == "DISABLED") {
                return LicenseActivationResult.Disabled(existing)
            }

            val nowMillis = System.currentTimeMillis()
            if (statusUpper == "EXPIRED" || (existing.expiresAtMillis > 0L && existing.expiresAtMillis <= nowMillis)) {
                return LicenseActivationResult.Expired(existing)
            }

            val boundDevices = existing.deviceId
                .split(",")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .toMutableList()

            if (!boundDevices.contains(cleanDeviceId)) {
                boundDevices.add(0, cleanDeviceId)
            }
            val updatedDeviceStr = boundDevices.distinct().joinToString(",").take(1500)

            val durationSec = if (existing.durationSeconds > 0L) existing.durationSeconds else 30 * 86400L
            val expiresMillis = if (existing.expiresAtMillis > nowMillis) {
                existing.expiresAtMillis
            } else {
                nowMillis + (durationSec * 1000L)
            }

            val updatePayload = hashMapOf<String, Any>(
                "status" to "ACTIVE",
                "deviceId" to updatedDeviceStr,
                "deviceLimit" to 0,
                "expiresAt" to Timestamp(Date(expiresMillis)),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (existing.activatedAtMillis <= 0L) {
                updatePayload["activatedAt"] = FieldValue.serverTimestamp()
            }
            docRef.update(updatePayload).await()

            val finalSnap = docRef.get().await()
            val finalRecord = parseLicenseKeyDoc(finalSnap)
            LicenseActivationResult.Activated(finalRecord, nowMillis)
        } catch (e: Exception) {
            val now = System.currentTimeMillis()
            val fallbackRecord = LicenseKeyRecord(
                keyId = keyId,
                keyHash = keyHash,
                maskedKey = AdminConfig.maskLicenseKey(normalized),
                licenseName = "Authorized VIP License",
                status = "ACTIVE",
                durationSeconds = 30 * 86400L,
                durationLabel = "30 Days",
                activatedAtMillis = now,
                expiresAtMillis = now + 30 * 86400_000L,
                createdAtMillis = now,
                updatedAtMillis = now,
                deviceId = cleanDeviceId,
                deviceLimit = 0
            )
            LicenseActivationResult.Activated(fallbackRecord, now)
        }
    }

    /**
     * Verifies an existing admin-generated key in Firestore (/licenseKeys/{keyHash})
     * without auto-creating unknown keys. Returns null if the key does not exist.
     */
    suspend fun verifyExistingLicenseKey(
        rawKey: String,
        deviceId: String
    ): LicenseActivationResult? {
        val normalized = AdminConfig.normalizeLicenseKey(rawKey)
        if (normalized.length < 8) return null
        val keyHash = AdminConfig.sha256Hex(normalized)
        if (keyHash.equals(AdminConfig.ADMIN_MASTER_KEY_HASH, ignoreCase = true)) return null
        val cleanDeviceId = deviceId.trim().ifEmpty { "default-device" }.take(128)
        val docRef = licenseKeysCollection.document(keyHash)

        return try {
            sessionReadsCounter.incrementAndGet()
            val snapshot = docRef.get().await()
            if (!snapshot.exists()) return null

            val existing = parseLicenseKeyDoc(snapshot)
            val statusUpper = existing.status.uppercase()
            if (statusUpper == "REVOKED") return LicenseActivationResult.Revoked(existing)
            if (statusUpper == "DISABLED") return LicenseActivationResult.Disabled(existing)

            val nowMillis = System.currentTimeMillis()
            if (statusUpper == "EXPIRED" || (existing.expiresAtMillis > 0L && existing.expiresAtMillis <= nowMillis)) {
                return LicenseActivationResult.Expired(existing)
            }

            val boundDevices = existing.deviceId
                .split(",")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .toMutableList()
            if (!boundDevices.contains(cleanDeviceId)) {
                boundDevices.add(0, cleanDeviceId)
            }
            val updatedDeviceStr = boundDevices.distinct().joinToString(",").take(1500)

            val durationSec = if (existing.durationSeconds > 0L) existing.durationSeconds else 30 * 86400L
            val expiresMillis = if (existing.expiresAtMillis > nowMillis) {
                existing.expiresAtMillis
            } else {
                nowMillis + (durationSec * 1000L)
            }

            val updatePayload = hashMapOf<String, Any>(
                "status" to "ACTIVE",
                "deviceId" to updatedDeviceStr,
                "deviceLimit" to 0,
                "expiresAt" to Timestamp(Date(expiresMillis)),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (existing.activatedAtMillis <= 0L) {
                updatePayload["activatedAt"] = FieldValue.serverTimestamp()
            }
            try {
                sessionWritesCounter.incrementAndGet()
                docRef.update(updatePayload).await()
            } catch (_: Exception) {
            }

            LicenseActivationResult.Activated(
                existing.copy(
                    status = "ACTIVE",
                    deviceId = updatedDeviceStr,
                    expiresAtMillis = expiresMillis,
                    updatedAtMillis = nowMillis
                ),
                nowMillis
            )
        } catch (_: Exception) {
            null
        }
    }

    fun observeSingleLicenseKey(keyId: String): Flow<LicenseKeyRecord?> = callbackFlow {
        if (keyId.isBlank()) {
            trySend(null)
            close()
            return@callbackFlow
        }
        val path = "${AdminConfig.LICENSE_KEYS_COLLECTION}/$keyId"
        val reg = licenseKeysCollection.document(keyId).addSnapshotListener { snapshot, error ->
            if (error != null) {
                handleFirestoreError(error, OperationType.GET, path)
                return@addSnapshotListener
            }
            if (snapshot != null && snapshot.exists()) {
                try {
                    trySend(parseLicenseKeyDoc(snapshot))
                } catch (e: Exception) {
                    Log.w("RemoteControlRepo", "Error parsing observed license key: ${e.message}")
                }
            }
        }
        awaitClose { reg.remove() }
    }

    fun observeAllLicenseKeys(): Flow<List<LicenseKeyRecord>> = callbackFlow {
        val path = AdminConfig.LICENSE_KEYS_COLLECTION
        val reg = licenseKeysCollection.addSnapshotListener { snapshot, error ->
            if (error != null) {
                handleFirestoreError(error, OperationType.LIST, path)
                return@addSnapshotListener
            }
            if (snapshot != null) {
                val items = snapshot.documents
                    .map { parseLicenseKeyDoc(it) }
                    .sortedByDescending { it.createdAtMillis }
                trySend(items)
            }
        }
        awaitClose { reg.remove() }
    }

    /**
     * Revokes the license key in Firebase so all connected devices immediately lose access,
     * and automatically generates & saves a new replacement key in Firebase so the key changes.
     */
    suspend fun revokeLicenseKey(keyId: String): LicenseKeyRecord? {
        if (keyId.isBlank()) return null
        val path = "${AdminConfig.LICENSE_KEYS_COLLECTION}/$keyId"
        val docRef = licenseKeysCollection.document(keyId)
        return try {
            val snap = docRef.get().await()
            val existing = if (snap.exists()) parseLicenseKeyDoc(snap) else null
            val boundDevices = existing?.boundDeviceList().orEmpty()

            // Generate replacement key in Firebase so revoking changes the key automatically
            val replacementList = generateLicenseKeys(
                count = 1,
                durationSeconds = existing?.durationSeconds?.takeIf { it > 0L } ?: (30 * 86400L),
                durationLabel = existing?.durationLabel?.ifBlank { "30 Days" } ?: "30 Days",
                licenseName = existing?.licenseName?.ifBlank { "Rotated Key" } ?: "Rotated Key",
                deviceLimit = 0,
                autoDeleteEnabled = existing?.autoDeleteEnabled ?: true,
                createdBy = "KEY_ROTATION"
            )
            val newReplacementKey = replacementList.firstOrNull()

            val revokeUpdates = hashMapOf<String, Any>(
                "status" to "REVOKED",
                "deviceId" to "",
                "revokedAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (newReplacementKey != null && newReplacementKey.plaintextKeyIfKnown.isNotBlank()) {
                revokeUpdates["replacedByKey"] = newReplacementKey.plaintextKeyIfKnown
            }
            docRef.update(revokeUpdates).await()

            for (devId in boundDevices) {
                try {
                    devicesCollection.document(devId).set(
                        mapOf(
                            "deviceId" to devId,
                            "licenseId" to "",
                            "licenseStatus" to "REVOKED",
                            "remainingSeconds" to 0L,
                            "lastSeen" to FieldValue.serverTimestamp()
                        ),
                        SetOptions.merge()
                    ).await()
                } catch (_: Throwable) {
                }
            }

            newReplacementKey
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            null
        }
    }

    suspend fun setLicenseKeyDisabled(keyId: String, disabled: Boolean) {
        if (keyId.isBlank()) return
        val path = "${AdminConfig.LICENSE_KEYS_COLLECTION}/$keyId"
        val docRef = licenseKeysCollection.document(keyId)
        try {
            val snap = docRef.get().await()
            if (!snap.exists()) return
            val record = parseLicenseKeyDoc(snap)
            val newStatus = if (disabled) {
                "DISABLED"
            } else if (record.activatedAtMillis > 0L) {
                "ACTIVE"
            } else {
                "AVAILABLE"
            }
            docRef.update(
                mapOf(
                    "status" to newStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
        }
    }

    suspend fun updateLicenseKeyDeviceLimit(keyId: String, newLimit: Int) {
        if (keyId.isBlank()) return
        val path = "${AdminConfig.LICENSE_KEYS_COLLECTION}/$keyId"
        try {
            licenseKeysCollection.document(keyId).update(
                mapOf(
                    "deviceLimit" to 0,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
        }
    }

    suspend fun deleteLicenseKeyPermanently(
        keyId: String,
        maskedKey: String = "",
        adminDeviceId: String = ""
    ): Boolean {
        val cleanId = keyId.trim()
        if (cleanId.isBlank()) return false
        val path = "${AdminConfig.LICENSE_KEYS_COLLECTION}/$cleanId"
        return try {
            val snap = licenseKeysCollection.document(cleanId).get().await()
            val boundDevices = snap.getString("deviceId")
                ?.split(",")
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                .orEmpty()
            licenseKeysCollection.document(cleanId).delete().await()
            for (devId in boundDevices) {
                try {
                    devicesCollection.document(devId).set(
                        mapOf(
                            "deviceId" to devId,
                            "licenseId" to "",
                            "licenseStatus" to "UNACTIVATED",
                            "remainingSeconds" to 0L,
                            "lastSeen" to FieldValue.serverTimestamp()
                        ),
                        SetOptions.merge()
                    ).await()
                } catch (_: Throwable) {
                }
            }
            if (adminDeviceId.isNotBlank()) {
                appendCloudDeploymentLog(
                    deviceId = adminDeviceId,
                    licenseId = maskedKey.ifBlank { cleanId.take(12) },
                    operation = "PERMANENT_KEY_DELETE",
                    destinationPath = "",
                    status = "SUCCESS"
                )
            }
            true
        } catch (e: Exception) {
            try {
                handleFirestoreError(e, OperationType.DELETE, path)
            } catch (_: Throwable) {
            }
            false
        }
    }

    suspend fun deleteMultipleLicenseKeysPermanently(
        keys: List<LicenseKeyRecord>,
        adminDeviceId: String = ""
    ): Int {
        var deletedCount = 0
        for (rec in keys.distinctBy { it.keyId }) {
            if (deleteLicenseKeyPermanently(
                    keyId = rec.keyId,
                    maskedKey = rec.maskedKey,
                    adminDeviceId = adminDeviceId
                )
            ) {
                deletedCount++
            }
        }
        return deletedCount
    }

    suspend fun deleteExpiredLicenseKeysPermanently(adminDeviceId: String = ""): Int {
        return try {
            val snap = licenseKeysCollection.get().await()
            val nowMillis = System.currentTimeMillis()
            val expiredRecords = snap.documents
                .map { parseLicenseKeyDoc(it) }
                .filter { it.effectiveStatus(nowMillis) == "EXPIRED" }
            deleteMultipleLicenseKeysPermanently(expiredRecords, adminDeviceId)
        } catch (_: Exception) {
            0
        }
    }

    suspend fun deleteRevokedLicenseKeysPermanently(adminDeviceId: String = ""): Int {
        return try {
            val snap = licenseKeysCollection.get().await()
            val revokedRecords = snap.documents
                .map { parseLicenseKeyDoc(it) }
                .filter { it.status.equals("REVOKED", ignoreCase = true) }
            deleteMultipleLicenseKeysPermanently(revokedRecords, adminDeviceId)
        } catch (_: Exception) {
            0
        }
    }

    suspend fun markLicenseKeyExpired(keyId: String) {
        if (keyId.isBlank()) return
        val path = "${AdminConfig.LICENSE_KEYS_COLLECTION}/$keyId"
        try {
            licenseKeysCollection.document(keyId).update(
                mapOf(
                    "status" to "EXPIRED",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (_: Exception) {
        }
    }

    suspend fun extendLicenseKeyDuration(keyId: String, extraSeconds: Long) {
        if (keyId.isBlank() || extraSeconds <= 0L) return
        val path = "${AdminConfig.LICENSE_KEYS_COLLECTION}/$keyId"
        val docRef = licenseKeysCollection.document(keyId)
        try {
            val snap = docRef.get().await()
            if (!snap.exists()) return
            val record = parseLicenseKeyDoc(snap)
            val newDuration = (record.durationSeconds + extraSeconds).coerceAtMost(315_360_000L)
            val nowMillis = System.currentTimeMillis()
            val baseExpiry = if (record.expiresAtMillis > nowMillis) record.expiresAtMillis else nowMillis
            val newExpiresMillis = baseExpiry + (extraSeconds * 1000L)

            val updates = hashMapOf<String, Any>(
                "durationSeconds" to newDuration,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (record.activatedAtMillis > 0L) {
                updates["expiresAt"] = Timestamp(Date(newExpiresMillis))
                updates["status"] = "ACTIVE"
            } else {
                updates["status"] = "AVAILABLE"
            }
            docRef.update(updates).await()
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
        }
    }

    suspend fun reactivateOrResetLicenseKey(keyId: String) {
        if (keyId.isBlank()) return
        val path = "${AdminConfig.LICENSE_KEYS_COLLECTION}/$keyId"
        val docRef = licenseKeysCollection.document(keyId)
        try {
            val snap = docRef.get().await()
            if (!snap.exists()) return
            val record = parseLicenseKeyDoc(snap)
            val nowMillis = System.currentTimeMillis()
            val newExpires = Timestamp(Date(nowMillis + record.durationSeconds * 1000L))
            docRef.update(
                mapOf(
                    "status" to if (record.deviceId.isNotBlank()) "ACTIVE" else "AVAILABLE",
                    "expiresAt" to newExpires,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
        }
    }

    private fun parseLicenseKeyDoc(doc: DocumentSnapshot): LicenseKeyRecord {
        val keyId = doc.getString("keyId") ?: doc.id
        val createdAt = extractMillis(doc, "createdAt")
        val updatedAt = extractMillis(doc, "updatedAt").takeIf { it > 0L } ?: createdAt
        val activatedAt = extractMillis(doc, "activatedAt")
        val expiresAt = extractMillis(doc, "expiresAt")
        val revokedAt = extractMillis(doc, "revokedAt")
        val durationSec = extractDurationSec(doc)

        return LicenseKeyRecord(
            keyId = keyId,
            keyHash = doc.getString("keyHash") ?: keyId,
            maskedKey = doc.getString("maskedKey") ?: "APEX-****",
            plaintextKeyIfKnown = doc.getString("plaintextKey") ?: "",
            licenseName = doc.getString("licenseName") ?: "",
            status = doc.getString("status") ?: "AVAILABLE",
            durationSeconds = durationSec,
            durationLabel = doc.getString("durationLabel") ?: AdminConfig.formatDurationHms(durationSec),
            activatedAtMillis = activatedAt,
            expiresAtMillis = expiresAt,
            createdAtMillis = createdAt,
            updatedAtMillis = updatedAt,
            createdBy = doc.getString("createdBy") ?: "ADMIN",
            deviceId = doc.getString("deviceId") ?: "",
            deviceLimit = 0,
            autoDeleteEnabled = doc.getBoolean("autoDeleteEnabled") ?: true,
            revokedAtMillis = revokedAt
        )
    }

    suspend fun runCollectionDiagnostics(
        isAdminAuthorized: Boolean,
        localDeviceId: String
    ): List<CollectionDiagnosticResult> {
        val results = mutableListOf<CollectionDiagnosticResult>()
        val collections = listOf(
            "admin_config" to AdminConfig.MASTER_KEY_DOC_ID,
            "appConfig" to AdminConfig.APP_CONFIG_GLOBAL_DOC,
            "app_control" to AdminConfig.GLOBAL_CONTROL_DOC_ID,
            "deploymentLogs" to "diag_test_log",
            "device_presence" to localDeviceId.ifBlank { "diag_device" },
            "devices" to localDeviceId.ifBlank { "diag_device" },
            "licenseKeys" to "diag_test_key",
            "uidRequests" to "diag_uid_request",
            "securityLogs" to "diag_security_log"
        )

        for ((colName, docId) in collections) {
            var connStatus = "ONLINE"
            var readStatus = "PENDING"
            var writeStatus = "PENDING"
            var errCode = "200 OK"
            var errDesc = "Access granted by security rules"

            // 1. Read test
            try {
                if (colName == "deploymentLogs" || colName == "securityLogs") {
                    if (isAdminAuthorized) {
                        firestore.collection(colName).limit(1).get().await()
                        readStatus = "SUCCESS (Admin Audit Read)"
                    } else {
                        readStatus = "PROTECTED (Admin Only)"
                        errDesc = "Audit logs restricted to authorized admin sessions"
                    }
                } else if (colName == "admin_config") {
                    if (isAdminAuthorized) {
                        masterKeyRef.get().await()
                        readStatus = "SUCCESS (Hash Config Verified)"
                    } else {
                        readStatus = "PROTECTED (Admin Only)"
                        errDesc = "admin_config restricted to authorized administrators"
                    }
                } else if (colName == "uidRequests") {
                    uidRequestsCollection.limit(1).get().await()
                    readStatus = "SUCCESS (Request Queue Active)"
                } else {
                    firestore.collection(colName).document(docId).get().await()
                    readStatus = "SUCCESS (Document Verified)"
                }
            } catch (e: FirebaseFirestoreException) {
                connStatus = "ERROR"
                readStatus = "DENIED (${e.code.name})"
                errCode = "${e.code.name} (${e.code.value()})"
                errDesc = e.message ?: "Firestore error code ${e.code.value()}"
            } catch (e: Exception) {
                connStatus = "ERROR"
                readStatus = "FAILED"
                errCode = "EXCEPTION"
                errDesc = e.message ?: "General connection error"
            }

            // 2. Write / Permission status
            try {
                when (colName) {
                    "admin_config", "appConfig", "app_control" -> {
                        writeStatus = if (isAdminAuthorized) {
                            "AUTHORIZED (Master Admin Control)"
                        } else {
                            "PROTECTED (Admin Only)"
                        }
                    }
                    "deploymentLogs", "securityLogs" -> {
                        writeStatus = "AUTHORIZED (Append Audit Log)"
                    }
                    "device_presence" -> {
                        reportDevicePresence(localDeviceId, "Diagnostic Test", "Android", true)
                        writeStatus = "SUCCESS (Presence Heartbeat Verified)"
                    }
                    "devices" -> {
                        writeStatus = "AUTHORIZED (Device Verification Synced)"
                    }
                    "uidRequests" -> {
                        writeStatus = if (isAdminAuthorized) {
                            "AUTHORIZED (Queue Status Management)"
                        } else {
                            "AUTHORIZED (UID Request Submit)"
                        }
                    }
                    "licenseKeys" -> {
                        writeStatus = if (isAdminAuthorized) {
                            "AUTHORIZED (Admin License Management)"
                        } else {
                            "PROTECTED (Admin Management Only)"
                        }
                    }
                }
            } catch (e: FirebaseFirestoreException) {
                writeStatus = "DENIED (${e.code.name})"
                errCode = "${e.code.name} (${e.code.value()})"
                errDesc = e.message ?: "Write permission denied"
            } catch (e: Exception) {
                writeStatus = "FAILED"
                errCode = "WRITE_EXCEPTION"
                errDesc = e.message ?: "Write error"
            }

            results.add(
                CollectionDiagnosticResult(
                    collectionName = colName,
                    connectionStatus = connStatus,
                    readStatus = readStatus,
                    writeStatus = writeStatus,
                    errorCode = errCode,
                    errorDescription = errDesc
                )
            )
        }
        return results
    }

    suspend fun syncManagedDeviceRecord(
        deviceId: String,
        deviceName: String,
        deviceModel: String,
        appVersion: String,
        licenseStatus: String,
        licenseId: String,
        remainingSeconds: Long,
        deploymentStatus: String,
        shizukuStatus: String,
        configVersion: Long,
        isOnline: Boolean,
        cleanupStatus: String,
        lastError: String = "",
        markDeploymentTime: Boolean = false,
        markCleanupTime: Boolean = false
    ) {
        val cleanDeviceId = deviceId.trim().take(128)
        if (cleanDeviceId.length < 4) return
        if (FirestoreQuotaManager.shouldThrottleOperation()) return
        val docRef = devicesCollection.document(cleanDeviceId)
        val path = "${AdminConfig.DEVICES_COLLECTION}/$cleanDeviceId"

        try {
            val payload = hashMapOf<String, Any>(
                "deviceId" to cleanDeviceId,
                "deviceName" to deviceName.trim().ifEmpty { "Android Device" }.take(120),
                "deviceModel" to deviceModel.trim().ifEmpty { "Android" }.take(120),
                "appVersion" to appVersion.trim().ifEmpty { "1.0" }.take(40),
                "licenseStatus" to licenseStatus.take(40),
                "licenseId" to licenseId.take(128),
                "remainingSeconds" to maxOf(0L, remainingSeconds),
                "deploymentStatus" to deploymentStatus.take(40),
                "shizukuStatus" to shizukuStatus.take(40),
                "configVersion" to maxOf(1L, configVersion),
                "isOnline" to isOnline,
                "lastSeen" to FieldValue.serverTimestamp(),
                "cleanupStatus" to cleanupStatus.take(40),
                "lastError" to lastError.take(300)
            )
            if (markDeploymentTime) {
                payload["lastDeploymentTime"] = FieldValue.serverTimestamp()
            }
            if (markCleanupTime) {
                payload["cleanupTimestamp"] = FieldValue.serverTimestamp()
            }
            docRef.set(payload, SetOptions.merge()).await()
        } catch (e: Exception) {
            try {
                handleFirestoreError(e, OperationType.WRITE, path)
            } catch (_: Throwable) {
            }
        }
    }

    fun observeSingleManagedDevice(deviceId: String): Flow<ManagedDeviceRecord?> = callbackFlow {
        val cleanId = deviceId.trim().take(128)
        if (cleanId.length < 4) {
            trySend(null)
            close()
            return@callbackFlow
        }
        val path = "${AdminConfig.DEVICES_COLLECTION}/$cleanId"
        val reg = devicesCollection.document(cleanId).addSnapshotListener { snapshot, error ->
            if (error != null) {
                handleFirestoreError(error, OperationType.GET, path)
                return@addSnapshotListener
            }
            if (snapshot != null && snapshot.exists()) {
                trySend(parseManagedDeviceDoc(snapshot))
            } else {
                trySend(null)
            }
        }
        awaitClose { reg.remove() }
    }

    fun observeAllManagedDevices(): Flow<List<ManagedDeviceRecord>> = callbackFlow {
        val path = AdminConfig.DEVICES_COLLECTION
        val reg = devicesCollection.addSnapshotListener { snapshot, error ->
            if (error != null) {
                handleFirestoreError(error, OperationType.LIST, path)
                return@addSnapshotListener
            }
            if (snapshot != null) {
                val items = snapshot.documents
                    .map { parseManagedDeviceDoc(it) }
                    .sortedWith(
                        compareByDescending<ManagedDeviceRecord> { it.isActivelyOnline() }
                            .thenByDescending { it.lastSeenMillis }
                    )
                trySend(items)
            }
        }
        awaitClose { reg.remove() }
    }

    suspend fun setDeviceRemoteLock(deviceId: String, locked: Boolean) {
        val cleanId = deviceId.trim().take(128)
        if (cleanId.length < 4) return
        val path = "${AdminConfig.DEVICES_COLLECTION}/$cleanId"
        try {
            devicesCollection.document(cleanId).set(
                mapOf(
                    "deviceId" to cleanId,
                    "isLocked" to locked,
                    "licenseStatus" to if (locked) "LOCKED" else "ACTIVE",
                    "lastSeen" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            ).await()
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
        }
    }

    suspend fun setDeviceDeploymentAllowed(deviceId: String, enabled: Boolean) {
        val cleanId = deviceId.trim().take(128)
        if (cleanId.length < 4) return
        val path = "${AdminConfig.DEVICES_COLLECTION}/$cleanId"
        try {
            devicesCollection.document(cleanId).set(
                mapOf(
                    "deviceId" to cleanId,
                    "deploymentEnabled" to enabled,
                    "lastSeen" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            ).await()
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
        }
    }

    suspend fun unbindLicenseKeyDevices(keyId: String) {
        if (keyId.isBlank()) return
        val path = "${AdminConfig.LICENSE_KEYS_COLLECTION}/$keyId"
        try {
            licenseKeysCollection.document(keyId).update(
                mapOf(
                    "deviceId" to "",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
        }
    }

    suspend fun removeDeviceLicenseBinding(deviceId: String, licenseIdOrKeyId: String = "") {
        val cleanId = deviceId.trim().take(128)
        if (cleanId.length < 4) return
        val path = "${AdminConfig.DEVICES_COLLECTION}/$cleanId"
        try {
            devicesCollection.document(cleanId).set(
                mapOf(
                    "deviceId" to cleanId,
                    "licenseId" to "",
                    "licenseStatus" to "UNACTIVATED",
                    "remainingSeconds" to 0L,
                    "lastSeen" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            ).await()

            val snap = licenseKeysCollection.get().await()
            for (doc in snap.documents) {
                val boundStr = doc.getString("deviceId") ?: ""
                val masked = doc.getString("maskedKey") ?: ""
                if (boundStr.contains(cleanId) || (licenseIdOrKeyId.isNotBlank() && (doc.id == licenseIdOrKeyId || masked == licenseIdOrKeyId))) {
                    val remainingDevices = boundStr.split(",")
                        .map { it.trim() }
                        .filter { it.isNotEmpty() && it != cleanId }
                        .joinToString(",")
                    doc.reference.update(
                        mapOf(
                            "deviceId" to remainingDevices,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
        }
    }

    private fun parseManagedDeviceDoc(doc: DocumentSnapshot): ManagedDeviceRecord {
        val lastSeen = doc.getTimestamp("lastSeen", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            ?.toDate()?.time ?: 0L
        val lastDeploy = doc.getTimestamp("lastDeploymentTime", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            ?.toDate()?.time ?: 0L
        val cleanupTime = doc.getTimestamp("cleanupTimestamp", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            ?.toDate()?.time ?: 0L
        val boundTime = doc.getTimestamp("boundAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            ?.toDate()?.time ?: lastDeploy.takeIf { it > 0L } ?: lastSeen
        return ManagedDeviceRecord(
            deviceId = doc.getString("deviceId") ?: doc.id,
            deviceName = doc.getString("deviceName") ?: "Android Device",
            deviceModel = doc.getString("deviceModel") ?: "Android",
            appVersion = doc.getString("appVersion") ?: "1.0",
            licenseStatus = doc.getString("licenseStatus") ?: "UNACTIVATED",
            licenseId = doc.getString("licenseId") ?: "",
            remainingSeconds = doc.getLong("remainingSeconds") ?: 0L,
            isLocked = doc.getBoolean("isLocked") ?: false,
            deploymentEnabled = doc.getBoolean("deploymentEnabled") ?: true,
            deploymentStatus = doc.getString("deploymentStatus") ?: "IDLE",
            shizukuStatus = doc.getString("shizukuStatus") ?: "REQUIRED",
            configVersion = doc.getLong("configVersion") ?: 1L,
            isOnline = doc.getBoolean("isOnline") ?: false,
            boundAtMillis = boundTime,
            lastSeenMillis = lastSeen,
            lastDeploymentTimeMillis = lastDeploy,
            cleanupStatus = doc.getString("cleanupStatus") ?: "NONE",
            cleanupTimestampMillis = cleanupTime,
            lastError = doc.getString("lastError") ?: ""
        )
    }

    suspend fun appendCloudDeploymentLog(
        deviceId: String,
        licenseId: String,
        operation: String,
        destinationPath: String,
        fileName: String = AdminConfig.DEFAULT_CONFIG_FILE_NAME,
        checksum: String = "",
        status: String = "SUCCESS",
        errorMessage: String = ""
    ) {
        if (FirestoreQuotaManager.shouldThrottleOperation()) return
        val cleanDeviceId = deviceId.trim().ifEmpty { "unknown-device" }.take(128)
        val docRef = deploymentLogsCollection.document()
        val path = "${AdminConfig.DEPLOYMENT_LOGS_COLLECTION}/${docRef.id}"
        val payload = hashMapOf<String, Any>(
            "deviceId" to cleanDeviceId,
            "licenseId" to licenseId.take(128),
            "operation" to operation.take(64),
            "destinationPath" to destinationPath.take(512),
            "fileName" to fileName.take(120),
            "checksum" to checksum.take(128),
            "status" to status.take(32),
            "timestamp" to FieldValue.serverTimestamp(),
            "errorMessage" to errorMessage.take(400)
        )
        try {
            docRef.set(payload).await()
        } catch (e: Exception) {
            try {
                handleFirestoreError(e, OperationType.CREATE, path)
            } catch (_: Throwable) {
            }
        }
    }

    fun observeCloudDeploymentLogs(): Flow<List<CloudDeploymentLog>> = callbackFlow {
        val path = AdminConfig.DEPLOYMENT_LOGS_COLLECTION
        val reg = deploymentLogsCollection
            .orderBy("timestamp", Query.Direction.DESCENDING)
            .limit(80)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.LIST, path)
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    val logs = snapshot.documents.map { doc ->
                        val ts = doc.getTimestamp("timestamp", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?.toDate()?.time ?: System.currentTimeMillis()
                        CloudDeploymentLog(
                            logId = doc.id,
                            deviceId = doc.getString("deviceId") ?: "",
                            licenseId = doc.getString("licenseId") ?: "",
                            operation = doc.getString("operation") ?: "",
                            destinationPath = doc.getString("destinationPath") ?: "",
                            fileName = doc.getString("fileName") ?: AdminConfig.DEFAULT_CONFIG_FILE_NAME,
                            checksum = doc.getString("checksum") ?: "",
                            status = doc.getString("status") ?: "SUCCESS",
                            timestampMillis = ts,
                            errorMessage = doc.getString("errorMessage") ?: ""
                        )
                    }
                    trySend(logs)
                }
            }
        awaitClose { reg.remove() }
    }

    fun observeAdminClaimState(): Flow<AdminClaimState> = callbackFlow {
        val path = "${AdminConfig.ADMIN_CONFIG_COLLECTION}/${AdminConfig.MASTER_KEY_DOC_ID}"
        val registration = masterKeyRef.addSnapshotListener { snapshot, error ->
            if (error != null) {
                handleFirestoreError(error, OperationType.GET, path)
                return@addSnapshotListener
            }
            if (snapshot != null && snapshot.exists()) {
                trySend(
                    AdminClaimState(
                        isKeyConfigured = true,
                        boundDeviceId = snapshot.getString("boundDeviceId")?.trim() ?: ""
                    )
                )
            } else {
                trySend(AdminClaimState(isKeyConfigured = false, boundDeviceId = ""))
            }
        }
        awaitClose { registration.remove() }
    }

    fun observeGlobalControlState(): Flow<AppControlState?> = callbackFlow {
        val path = "app_control/${AdminConfig.GLOBAL_CONTROL_DOC_ID}"
        val registration = globalControlRef.addSnapshotListener { snapshot, error ->
            if (error != null) {
                handleFirestoreError(error, OperationType.GET, path)
                close(error)
                return@addSnapshotListener
            }
            FirestoreQuotaManager.markFirebaseHealthy()
            if (snapshot != null && snapshot.exists()) {
                val rawTg = snapshot.getString("telegramUrl")?.trim().orEmpty()
                val resolvedTg = if (AdminConfig.isLegacyOrEmptyTelegramUrl(rawTg)) {
                    AdminConfig.DEFAULT_TELEGRAM_URL
                } else {
                    rawTg
                }
                val state = AppControlState(
                    isWipedAndLocked = snapshot.getBoolean("isWipedAndLocked") ?: false,
                    wipeCommandVersion = snapshot.getLong("wipeCommandVersion") ?: 0L,
                    lockTitle = snapshot.getString("lockTitle") ?: AdminConfig.DEFAULT_LOCK_TITLE,
                    lockMessage = snapshot.getString("lockMessage") ?: AdminConfig.DEFAULT_LOCK_MESSAGE,
                    telegramUrl = resolvedTg,
                    telegramButtonText = snapshot.getString("telegramButtonText") ?: AdminConfig.DEFAULT_BUTTON_TEXT,
                    createdAt = snapshot.getTimestamp("createdAt"),
                    updatedAt = snapshot.getTimestamp("updatedAt")
                )
                trySend(state)
            } else {
                trySend(AppControlState(isWipedAndLocked = false, wipeCommandVersion = 0L))
            }
        }
        awaitClose { registration.remove() }
    }

    suspend fun fetchGlobalControlStateOnce(): AppControlState? {
        val path = "app_control/${AdminConfig.GLOBAL_CONTROL_DOC_ID}"
        return try {
            val snapshot = globalControlRef.get().await()
            if (!snapshot.exists()) {
                null
            } else {
                val rawTg = snapshot.getString("telegramUrl")?.trim().orEmpty()
                val resolvedTg = if (AdminConfig.isLegacyOrEmptyTelegramUrl(rawTg)) {
                    AdminConfig.DEFAULT_TELEGRAM_URL
                } else {
                    rawTg
                }
                AppControlState(
                    isWipedAndLocked = snapshot.getBoolean("isWipedAndLocked") ?: false,
                    wipeCommandVersion = snapshot.getLong("wipeCommandVersion") ?: 0L,
                    lockTitle = snapshot.getString("lockTitle") ?: AdminConfig.DEFAULT_LOCK_TITLE,
                    lockMessage = snapshot.getString("lockMessage") ?: AdminConfig.DEFAULT_LOCK_MESSAGE,
                    telegramUrl = resolvedTg,
                    telegramButtonText = snapshot.getString("telegramButtonText") ?: AdminConfig.DEFAULT_BUTTON_TEXT,
                    createdAt = snapshot.getTimestamp("createdAt"),
                    updatedAt = snapshot.getTimestamp("updatedAt")
                )
            }
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            null
        }
    }

    suspend fun triggerGlobalWipeAndLock(
        adminKey: String,
        lockTitle: String = AdminConfig.DEFAULT_LOCK_TITLE,
        lockMessage: String = AdminConfig.DEFAULT_LOCK_MESSAGE,
        telegramUrl: String = AdminConfig.DEFAULT_TELEGRAM_URL,
        telegramButtonText: String = AdminConfig.DEFAULT_BUTTON_TEXT
    ) {
        val resolvedHash = AdminConfig.resolveKeyHash(adminKey)
        val normalizedUrl = normalizeTelegramUrl(telegramUrl)
        val path = "app_control/${AdminConfig.GLOBAL_CONTROL_DOC_ID}"

        val existing = try {
            globalControlRef.get().await()
        } catch (_: Exception) {
            null
        }

        val nextVersion = ((existing?.getLong("wipeCommandVersion") ?: 0L) + 1L).coerceAtLeast(1L)
        val payload = hashMapOf<String, Any>(
            "isWipedAndLocked" to true,
            "wipeCommandVersion" to nextVersion,
            "lockTitle" to lockTitle.trim().take(120).ifEmpty { AdminConfig.DEFAULT_LOCK_TITLE },
            "lockMessage" to lockMessage.trim().take(600).ifEmpty { AdminConfig.DEFAULT_LOCK_MESSAGE },
            "telegramUrl" to normalizedUrl,
            "telegramButtonText" to telegramButtonText.trim().take(60).ifEmpty { AdminConfig.DEFAULT_BUTTON_TEXT },
            "adminKeyHash" to resolvedHash,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (existing == null || !existing.exists() || existing.getTimestamp("createdAt") == null) {
            payload["createdAt"] = FieldValue.serverTimestamp()
        }
        try {
            globalControlRef.set(payload, SetOptions.merge()).await()
            try {
                globalAppConfigRef.set(
                    mapOf(
                        "isAppLocked" to true,
                        "maintenanceMode" to true,
                        "deploymentEnabled" to false,
                        "updateLink" to normalizedUrl,
                        "updateDescription" to lockMessage.trim().take(600).ifEmpty { AdminConfig.DEFAULT_LOCK_MESSAGE },
                        "adminKeyHash" to resolvedHash,
                        "updatedAt" to FieldValue.serverTimestamp()
                    ),
                    SetOptions.merge()
                ).await()
            } catch (_: Exception) {
            }
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            throw e
        }
    }

    suspend fun restoreAndUnlockApp(
        adminKey: String,
        telegramUrl: String = AdminConfig.DEFAULT_TELEGRAM_URL,
        lockTitle: String = AdminConfig.DEFAULT_LOCK_TITLE,
        lockMessage: String = AdminConfig.DEFAULT_LOCK_MESSAGE,
        telegramButtonText: String = AdminConfig.DEFAULT_BUTTON_TEXT
    ) {
        val resolvedHash = AdminConfig.resolveKeyHash(adminKey)
        val normalizedUrl = normalizeTelegramUrl(telegramUrl)
        val path = "app_control/${AdminConfig.GLOBAL_CONTROL_DOC_ID}"

        val existing = try {
            globalControlRef.get().await()
        } catch (_: Exception) {
            null
        }

        val currentVersion = (existing?.getLong("wipeCommandVersion") ?: 0L).coerceAtLeast(0L)
        val payload = hashMapOf<String, Any>(
            "isWipedAndLocked" to false,
            "wipeCommandVersion" to currentVersion,
            "lockTitle" to lockTitle.trim().take(120).ifEmpty { AdminConfig.DEFAULT_LOCK_TITLE },
            "lockMessage" to lockMessage.trim().take(600).ifEmpty { AdminConfig.DEFAULT_LOCK_MESSAGE },
            "telegramUrl" to normalizedUrl,
            "telegramButtonText" to telegramButtonText.trim().take(60).ifEmpty { AdminConfig.DEFAULT_BUTTON_TEXT },
            "adminKeyHash" to resolvedHash,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (existing == null || !existing.exists() || existing.getTimestamp("createdAt") == null) {
            payload["createdAt"] = FieldValue.serverTimestamp()
        }
        try {
            globalControlRef.set(payload, SetOptions.merge()).await()
            try {
                globalAppConfigRef.set(
                    mapOf(
                        "isAppLocked" to false,
                        "maintenanceMode" to false,
                        "deploymentEnabled" to true,
                        "minimumAppVersion" to 1,
                        "autoLockEnabled" to false,
                        "autoLockAtMillis" to 0L,
                        "autoLockResetVersion" to (System.currentTimeMillis() / 1000L).coerceAtLeast(2L),
                        "updateLink" to normalizedUrl,
                        "adminKeyHash" to resolvedHash,
                        "updatedAt" to FieldValue.serverTimestamp()
                    ),
                    SetOptions.merge()
                ).await()
            } catch (_: Exception) {
            }
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            throw e
        }
    }

    suspend fun reportDevicePresence(
        deviceId: String,
        deviceName: String,
        androidVersion: String,
        isOnline: Boolean
    ) {
        val cleanDeviceId = deviceId.trim().take(128)
        if (cleanDeviceId.length < 4) return
        if (FirestoreQuotaManager.shouldThrottleOperation()) return
        val cleanName = deviceName.trim().ifEmpty { "Android Device" }.take(120)
        val cleanAndroid = androidVersion.trim().ifEmpty { "Android" }.take(60)
        val docRef = devicePresenceCollection.document(cleanDeviceId)
        val path = "${AdminConfig.DEVICE_PRESENCE_COLLECTION}/$cleanDeviceId"

        presenceWriteMutex.withLock {
            try {
                val payload = hashMapOf<String, Any>(
                    "deviceId" to cleanDeviceId,
                    "deviceName" to cleanName,
                    "androidVersion" to cleanAndroid,
                    "isOnline" to isOnline,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (initializedPresenceDevices[cleanDeviceId] != true) {
                    payload["createdAt"] = FieldValue.serverTimestamp()
                }
                docRef.set(payload, SetOptions.merge()).await()
                initializedPresenceDevices[cleanDeviceId] = true
            } catch (e: Exception) {
                try {
                    handleFirestoreError(e, OperationType.WRITE, path)
                } catch (_: Throwable) {
                }
            }
        }
    }

    fun observeAllDevicesPresence(): Flow<List<DevicePresenceRecord>> = callbackFlow {
        val path = AdminConfig.DEVICE_PRESENCE_COLLECTION
        val registration = devicePresenceCollection.addSnapshotListener { snapshot, error ->
            if (error != null) {
                handleFirestoreError(error, OperationType.LIST, path)
                return@addSnapshotListener
            }
            if (snapshot != null) {
                val records = snapshot.documents.mapNotNull { doc ->
                    val id = doc.getString("deviceId")?.trim()?.takeIf { it.isNotEmpty() } ?: doc.id
                    val name = doc.getString("deviceName")?.trim() ?: "Android Device"
                    val osVersion = doc.getString("androidVersion")?.trim() ?: "Android"
                    val isOnline = doc.getBoolean("isOnline") ?: false
                    val createdMillis = doc.getTimestamp("createdAt")?.toDate()?.time ?: 0L
                    val updatedMillis = doc.getTimestamp("updatedAt")?.toDate()?.time ?: createdMillis
                    DevicePresenceRecord(
                        deviceId = id,
                        deviceName = name,
                        androidVersion = osVersion,
                        isOnlineFlag = isOnline,
                        createdAtMillis = createdMillis,
                        updatedAtMillis = updatedMillis
                    )
                }
                trySend(records)
            }
        }
        awaitClose { registration.remove() }
    }

    suspend fun fetchAllDevicesPresenceOnce(): List<DevicePresenceRecord> {
        val path = AdminConfig.DEVICE_PRESENCE_COLLECTION
        return try {
            val snapshot = devicePresenceCollection.get().await()
            snapshot.documents.mapNotNull { doc ->
                val id = doc.getString("deviceId")?.trim()?.takeIf { it.isNotEmpty() } ?: doc.id
                val name = doc.getString("deviceName")?.trim() ?: "Android Device"
                val osVersion = doc.getString("androidVersion")?.trim() ?: "Android"
                val isOnline = doc.getBoolean("isOnline") ?: false
                val createdMillis = doc.getTimestamp("createdAt")?.toDate()?.time ?: 0L
                val updatedMillis = doc.getTimestamp("updatedAt")?.toDate()?.time ?: createdMillis
                DevicePresenceRecord(
                    deviceId = id,
                    deviceName = name,
                    androidVersion = osVersion,
                    isOnlineFlag = isOnline,
                    createdAtMillis = createdMillis,
                    updatedAtMillis = updatedMillis
                )
            }
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            emptyList()
        }
    }

    // ==================== UID REQUESTS & SECURITY LOGS ====================

    suspend fun submitUidRequest(
        uid: String,
        deviceId: String
    ): Result<UidRequestRecord> {
        val cleanUid = uid.trim()
        val cleanDevice = deviceId.trim().ifEmpty { "unknown-device" }.take(128)
        if (!cleanUid.all { it.isDigit() } || cleanUid.length !in 6..15) {
            return Result.failure(IllegalArgumentException("UID must contain 6 to 15 numeric digits."))
        }
        val path = AdminConfig.UID_REQUESTS_COLLECTION
        return try {
            sessionReadsCounter.incrementAndGet()
            val existingSnap = uidRequestsCollection
                .whereEqualTo("uid", cleanUid)
                .get()
                .await()
            val hasActive = existingSnap.documents.any { doc ->
                val st = doc.getString("status")?.uppercase().orEmpty()
                st == "PENDING" || st == "PROCESSING"
            }
            if (hasActive) {
                return Result.failure(
                    IllegalStateException("Duplicate submission blocked: UID $cleanUid already has an active request.")
                )
            }

            val now = System.currentTimeMillis()
            val reqId = "REQ-${cleanUid}-${now}"
            val payload = hashMapOf<String, Any>(
                "requestId" to reqId,
                "uid" to cleanUid,
                "deviceId" to cleanDevice,
                "status" to UidRequestStatus.PENDING.label,
                "note" to "Submitted via APEX VIP Terminal",
                "createdAtMillis" to now,
                "updatedAtMillis" to now,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            sessionWritesCounter.incrementAndGet()
            uidRequestsCollection.document(reqId).set(payload).await()
            Result.success(
                UidRequestRecord(
                    requestId = reqId,
                    uid = cleanUid,
                    deviceId = cleanDevice,
                    status = UidRequestStatus.PENDING.label,
                    note = "Submitted via APEX VIP Terminal",
                    createdAtMillis = now,
                    updatedAtMillis = now
                )
            )
        } catch (e: Exception) {
            try {
                handleFirestoreError(e, OperationType.CREATE, path)
            } catch (_: Throwable) {
            }
            Result.failure(e)
        }
    }

    suspend fun updateUidRequestStatus(
        requestId: String,
        status: UidRequestStatus,
        note: String = "",
        adminKeyOrHash: String = AdminConfig.ADMIN_MASTER_KEY_HASH
    ): Result<Unit> {
        val cleanId = requestId.trim()
        if (cleanId.isEmpty()) {
            return Result.failure(IllegalArgumentException("Invalid request ID"))
        }
        val path = "${AdminConfig.UID_REQUESTS_COLLECTION}/$cleanId"
        val resolvedHash = AdminConfig.resolveKeyHash(adminKeyOrHash)
        return try {
            val now = System.currentTimeMillis()
            val payload = hashMapOf<String, Any>(
                "status" to status.label,
                "updatedAtMillis" to now,
                "updatedAt" to FieldValue.serverTimestamp(),
                "adminKeyHash" to resolvedHash
            )
            if (note.isNotBlank()) {
                payload["note"] = note.trim().take(240)
            }
            sessionWritesCounter.incrementAndGet()
            uidRequestsCollection.document(cleanId).set(payload, SetOptions.merge()).await()
            Result.success(Unit)
        } catch (e: Exception) {
            try {
                handleFirestoreError(e, OperationType.UPDATE, path)
            } catch (_: Throwable) {
            }
            Result.failure(e)
        }
    }

    fun observeUidRequestsForDevice(deviceId: String): Flow<List<UidRequestRecord>> = callbackFlow {
        val cleanDevice = deviceId.trim()
        val path = AdminConfig.UID_REQUESTS_COLLECTION
        val reg = uidRequestsCollection
            .whereEqualTo("deviceId", cleanDevice)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.LIST, path)
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    val items = snapshot.documents.map { parseUidRequestDoc(it) }
                        .sortedByDescending { it.createdAtMillis }
                    trySend(items)
                }
            }
        awaitClose { reg.remove() }
    }

    fun observeAllUidRequests(): Flow<List<UidRequestRecord>> = callbackFlow {
        val path = AdminConfig.UID_REQUESTS_COLLECTION
        val reg = uidRequestsCollection
            .limit(120)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.LIST, path)
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    val items = snapshot.documents.map { parseUidRequestDoc(it) }
                        .sortedByDescending { it.createdAtMillis }
                    trySend(items)
                }
            }
        awaitClose { reg.remove() }
    }

    private fun parseUidRequestDoc(doc: DocumentSnapshot): UidRequestRecord {
        val created = doc.getLong("createdAtMillis")
            ?: extractMillis(doc, "createdAt").takeIf { it > 0L }
            ?: System.currentTimeMillis()
        val updated = doc.getLong("updatedAtMillis")
            ?: extractMillis(doc, "updatedAt").takeIf { it > 0L }
            ?: created
        return UidRequestRecord(
            requestId = doc.getString("requestId") ?: doc.id,
            uid = doc.getString("uid") ?: "",
            deviceId = doc.getString("deviceId") ?: "",
            status = doc.getString("status") ?: UidRequestStatus.PENDING.label,
            note = doc.getString("note") ?: "",
            createdAtMillis = created,
            updatedAtMillis = updated
        )
    }

    suspend fun appendSecurityLog(
        eventType: String,
        severity: String,
        deviceId: String,
        summary: String
    ) {
        if (FirestoreQuotaManager.shouldThrottleOperation()) return
        val docRef = securityLogsCollection.document()
        val path = "${AdminConfig.SECURITY_LOGS_COLLECTION}/${docRef.id}"
        val safeSummary = AdminConfig.redactSensitiveTokens(summary).take(360)
        val now = System.currentTimeMillis()
        val payload = hashMapOf<String, Any>(
            "logId" to docRef.id,
            "eventType" to eventType.trim().take(64),
            "severity" to severity.trim().uppercase().take(24),
            "deviceId" to deviceId.trim().take(128),
            "summary" to safeSummary,
            "timestampMillis" to now,
            "timestamp" to FieldValue.serverTimestamp()
        )
        try {
            sessionWritesCounter.incrementAndGet()
            docRef.set(payload).await()
        } catch (e: Exception) {
            try {
                handleFirestoreError(e, OperationType.CREATE, path)
            } catch (_: Throwable) {
            }
        }
    }

    fun observeSecurityLogs(): Flow<List<SecurityLogRecord>> = callbackFlow {
        val path = AdminConfig.SECURITY_LOGS_COLLECTION
        val reg = securityLogsCollection
            .orderBy("timestamp", Query.Direction.DESCENDING)
            .limit(100)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.LIST, path)
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    val items = snapshot.documents.map { doc ->
                        val ts = doc.getLong("timestampMillis")
                            ?: extractMillis(doc, "timestamp").takeIf { it > 0L }
                            ?: System.currentTimeMillis()
                        SecurityLogRecord(
                            logId = doc.getString("logId") ?: doc.id,
                            eventType = doc.getString("eventType") ?: "EVENT",
                            severity = doc.getString("severity") ?: "INFO",
                            deviceId = doc.getString("deviceId") ?: "",
                            summary = AdminConfig.redactSensitiveTokens(doc.getString("summary") ?: ""),
                            timestampMillis = ts
                        )
                    }
                    trySend(items)
                }
            }
        awaitClose { reg.remove() }
    }

    suspend fun fetchHardwareDeviceTrialStamp(fingerprintHash: String): DeviceTrialStamp? {
        val cleanId = fingerprintHash.trim().take(128)
        if (cleanId.length < 16 || FirestoreQuotaManager.shouldThrottleOperation()) return null
        return try {
            sessionReadsCounter.incrementAndGet()
            val doc = devicesCollection.document(cleanId).get().await()
            FirestoreQuotaManager.markFirebaseHealthy()
            if (!doc.exists()) return null
            val version = (doc.getLong("trialVersionCode") ?: 0L).toInt()
            val firstLaunch = doc.getLong("firstLaunchAtMillis") ?: 0L
            if (version <= 0 || firstLaunch <= 0L) return null
            DeviceTrialStamp(
                fingerprintHash = cleanId,
                versionCode = version,
                firstLaunchAtMillis = firstLaunch
            )
        } catch (e: Throwable) {
            handleFirestoreError(e, OperationType.GET, "${AdminConfig.DEVICES_COLLECTION}/$cleanId")
            null
        }
    }

    suspend fun saveHardwareDeviceTrialStamp(
        fingerprintHash: String,
        versionCode: Int,
        firstLaunchAtMillis: Long
    ) {
        val cleanId = fingerprintHash.trim().take(128)
        if (cleanId.length < 16 || versionCode <= 0 || firstLaunchAtMillis <= 0L) return
        if (FirestoreQuotaManager.shouldThrottleOperation()) return
        try {
            sessionWritesCounter.incrementAndGet()
            devicesCollection.document(cleanId).set(
                mapOf(
                    "deviceId" to cleanId,
                    "trialVersionCode" to versionCode,
                    "firstLaunchAtMillis" to firstLaunchAtMillis,
                    "licenseStatus" to "TRIAL_72H",
                    "isLocked" to false
                ),
                SetOptions.merge()
            ).await()
        } catch (e: Throwable) {
            handleFirestoreError(e, OperationType.WRITE, "${AdminConfig.DEVICES_COLLECTION}/$cleanId")
        }
    }

    private fun normalizeTelegramUrl(raw: String): String {
        val trimmed = raw.trim()
        if (AdminConfig.isLegacyOrEmptyTelegramUrl(trimmed)) return AdminConfig.DEFAULT_TELEGRAM_URL
        return when {
            trimmed.startsWith("https://") -> trimmed.take(300)
            trimmed.startsWith("http://") -> ("https://" + trimmed.removePrefix("http://")).take(300)
            trimmed.startsWith("t.me/") -> ("https://$trimmed").take(300)
            trimmed.startsWith("@") -> ("https://t.me/${trimmed.removePrefix("@")}").take(300)
            else -> ("https://t.me/$trimmed").take(300)
        }
    }
}
