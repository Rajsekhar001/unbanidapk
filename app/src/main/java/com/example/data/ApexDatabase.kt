package com.example.data

import android.content.Context
import android.os.Build
import android.provider.Settings
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.cloud.AdminConfig
import com.example.cloud.AppControlState
import com.example.cloud.DeviceTrialStamp
import com.example.cloud.GlobalAppConfig
import com.example.cloud.LicenseKeyRecord
import com.example.cloud.UidRequestRecord
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject

@Dao
interface OperationHistoryDao {
    @Query("SELECT * FROM operation_history ORDER BY timestampMillis DESC LIMIT 120")
    fun observeHistory(): Flow<List<OperationHistoryEntity>>

    @Query("SELECT * FROM operation_history")
    suspend fun getAllHistoryList(): List<OperationHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(entry: OperationHistoryEntity)

    @Query("DELETE FROM operation_history")
    suspend fun clearHistory()
}

@Database(
    entities = [OperationHistoryEntity::class],
    version = 1,
    exportSchema = false
)
abstract class ApexDatabase : RoomDatabase() {
    abstract fun operationHistoryDao(): OperationHistoryDao

    companion object {
        @Volatile
        private var INSTANCE: ApexDatabase? = null

        fun getInstance(context: Context): ApexDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ApexDatabase::class.java,
                    "apex_file_manager.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

class ApexLocalRepository(
    private val historyDao: OperationHistoryDao,
    context: Context
) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(
        "apex_manager_prefs",
        Context.MODE_PRIVATE
    )

    init {
        runUnlockAnd90hMigrationV2()
        runUpgradeMigrationV3()
    }

    private fun runUnlockAnd90hMigrationV2() {
        if (prefs.getBoolean(KEY_UNLOCK_MIGRATION_V2, false)) return
        val editor = prefs.edit()
        editor
            .putBoolean(KEY_LOCKED_BY_ADMIN, false)
            .putBoolean(KEY_CFG_APP_LOCKED, false)
            .putBoolean(KEY_CFG_MAINTENANCE, false)
            .putBoolean(KEY_CFG_DEPLOY_ENABLED, true)
            .remove(KEY_LOCAL_AUTO_LOCK_DEADLINE)
            .putLong(KEY_CFG_AUTO_LOCK_AT_MILLIS, 0L)
            .putInt(KEY_CFG_AUTO_LOCK_HOURS, AdminConfig.DEFAULT_AUTO_LOCK_DURATION_HOURS)
            .putInt(KEY_CFG_LATEST_VERSION, maxOf(prefs.getInt(KEY_CFG_LATEST_VERSION, 3), 3))
            .putLong(KEY_CFG_AUTO_LOCK_RESET_VERSION, maxOf(prefs.getLong(KEY_CFG_AUTO_LOCK_RESET_VERSION, 3L), 3L))
            .putLong(
                KEY_LAST_EXECUTED_WIPE_VERSION,
                maxOf(prefs.getLong(KEY_LAST_EXECUTED_WIPE_VERSION, 0L), prefs.getLong(KEY_WIPE_VERSION, 0L))
            )
        val currentUpdateLink = prefs.getString(KEY_CFG_UPDATE_LINK, "") ?: ""
        if (AdminConfig.isLegacyOrEmptyTelegramUrl(currentUpdateLink)) {
            editor.putString(KEY_CFG_UPDATE_LINK, AdminConfig.DEFAULT_TELEGRAM_URL)
        }
        val currentTg = prefs.getString(KEY_TELEGRAM_URL, "") ?: ""
        if (AdminConfig.isLegacyOrEmptyTelegramUrl(currentTg)) {
            editor.putString(KEY_TELEGRAM_URL, AdminConfig.DEFAULT_TELEGRAM_URL)
        }
        editor.putBoolean(KEY_UNLOCK_MIGRATION_V2, true).apply()
    }

    private fun runUpgradeMigrationV3() {
        if (prefs.getBoolean(KEY_UPGRADE_MIGRATION_V3, false)) return
        val editor = prefs.edit()
        editor
            .putBoolean(KEY_CFG_AUTO_LOCK_ENABLED, true)
            .putInt(KEY_CFG_AUTO_LOCK_HOURS, AdminConfig.DEFAULT_AUTO_LOCK_DURATION_HOURS)
            .remove(KEY_LOCAL_AUTO_LOCK_DEADLINE)
            .putLong(KEY_CFG_AUTO_LOCK_AT_MILLIS, 0L)
            .putInt(KEY_CFG_LATEST_VERSION, maxOf(prefs.getInt(KEY_CFG_LATEST_VERSION, 3), 3))
        val curServer = prefs.getString(KEY_CFG_SERVER_URL, "") ?: ""
        if (AdminConfig.isLegacyOrEmptyServerUrl(curServer)) {
            editor.putString(KEY_CFG_SERVER_URL, AdminConfig.DEFAULT_SERVER_URL)
        }
        editor.putBoolean(KEY_UPGRADE_MIGRATION_V3, true).apply()
    }

    val operationHistoryFlow: Flow<List<OperationHistoryEntity>> = historyDao.observeHistory()

    suspend fun getAllHistoryEntries(): List<OperationHistoryEntity> {
        return historyDao.getAllHistoryList()
    }

    suspend fun recordOperation(
        operationType: String,
        status: String,
        sourceFileName: String,
        destinationPath: String,
        bytesProcessed: Long = 0L,
        sha256Checksum: String = "",
        details: String
    ) {
        historyDao.insertLog(
            OperationHistoryEntity(
                operationType = operationType,
                status = status,
                sourceFileName = sourceFileName,
                destinationPath = destinationPath,
                bytesProcessed = bytesProcessed,
                sha256Checksum = sha256Checksum,
                details = AdminConfig.redactSensitiveTokens(details)
            )
        )
    }

    suspend fun clearHistory() {
        historyDao.clearHistory()
    }

    fun loadDestinationPath(): String {
        val raw = prefs.getString(
            KEY_DESTINATION_PATH,
            AdminConfig.DEFAULT_DESTINATION_PATH
        ) ?: AdminConfig.DEFAULT_DESTINATION_PATH
        val migratedAlready = prefs.getBoolean(KEY_MIGRATED_FFI_PATH_V1, false)
        return if (raw.isBlank() ||
            raw == AdminConfig.LEGACY_FF_INDIA_PATH ||
            (!migratedAlready && raw == AdminConfig.PRESET_FF_MAX_PATH)
        ) {
            prefs.edit()
                .putString(KEY_DESTINATION_PATH, AdminConfig.DEFAULT_DESTINATION_PATH)
                .putBoolean(KEY_MIGRATED_FFI_PATH_V1, true)
                .apply()
            AdminConfig.DEFAULT_DESTINATION_PATH
        } else {
            if (!migratedAlready) {
                prefs.edit().putBoolean(KEY_MIGRATED_FFI_PATH_V1, true).apply()
            }
            raw
        }
    }

    fun saveDestinationPath(path: String) {
        prefs.edit().putString(KEY_DESTINATION_PATH, path).apply()
    }

    fun loadCachedGlobalAppConfig(): GlobalAppConfig {
        val rawUrl = prefs.getString(KEY_CFG_SERVER_URL, AdminConfig.DEFAULT_SERVER_URL)
            ?: AdminConfig.DEFAULT_SERVER_URL
        val url = if (AdminConfig.isLegacyOrEmptyServerUrl(rawUrl)) {
            AdminConfig.DEFAULT_SERVER_URL
        } else {
            rawUrl
        }
        val dest = loadDestinationPath()
        val rawLink = prefs.getString(KEY_CFG_UPDATE_LINK, AdminConfig.DEFAULT_TELEGRAM_URL)
            ?: AdminConfig.DEFAULT_TELEGRAM_URL
        val resolvedLink = if (AdminConfig.isLegacyOrEmptyTelegramUrl(rawLink)) {
            AdminConfig.DEFAULT_TELEGRAM_URL
        } else {
            rawLink
        }
        val storedHours = prefs.getInt(
            KEY_CFG_AUTO_LOCK_HOURS,
            AdminConfig.DEFAULT_AUTO_LOCK_DURATION_HOURS
        ).coerceIn(1, 720)

        return GlobalAppConfig(
            configFileName = AdminConfig.DEFAULT_CONFIG_FILE_NAME,
            configContent = "",
            serverUrl = url,
            configVersion = prefs.getLong(KEY_CFG_VERSION, 1L),
            destinationPath = dest,
            exactFilePathMode = prefs.getBoolean(KEY_CFG_EXACT_FILE_MODE, false),
            deploymentEnabled = prefs.getBoolean(KEY_CFG_DEPLOY_ENABLED, true),
            overlayEnabled = prefs.getBoolean(KEY_CFG_OVERLAY_ENABLED, true),
            autoDeleteEnabled = prefs.getBoolean(KEY_CFG_AUTO_DELETE, true),
            minimumAppVersion = prefs.getInt(KEY_CFG_MIN_VERSION, 1),
            latestAppVersion = prefs.getInt(KEY_CFG_LATEST_VERSION, 2),
            appVersionName = prefs.getString(
                KEY_CFG_APP_VERSION_NAME,
                AdminConfig.CURRENT_APP_VERSION_NAME
            ) ?: AdminConfig.CURRENT_APP_VERSION_NAME,
            updateDescription = prefs.getString(
                KEY_CFG_UPDATE_DESC,
                "APEX X DX BOSS — Free Fire India Cybersecurity Configuration & Shizuku Deployment Terminal."
            ) ?: "APEX X DX BOSS — Free Fire India Cybersecurity Configuration & Shizuku Deployment Terminal.",
            maintenanceMode = prefs.getBoolean(KEY_CFG_MAINTENANCE, false),
            isAppLocked = prefs.getBoolean(KEY_CFG_APP_LOCKED, false),
            commonAccessKeyHash = prefs.getString(
                KEY_CFG_COMMON_KEY_HASH,
                AdminConfig.DEFAULT_USER_ACCESS_KEY_HASH
            ) ?: AdminConfig.DEFAULT_USER_ACCESS_KEY_HASH,
            commonAccessKeyMasked = prefs.getString(
                KEY_CFG_COMMON_KEY_MASKED,
                AdminConfig.DEFAULT_USER_ACCESS_KEY_MASKED
            ) ?: AdminConfig.DEFAULT_USER_ACCESS_KEY_MASKED,
            updateLink = resolvedLink,
            apkDownloadUrl = prefs.getString(KEY_CFG_APK_DOWNLOAD_URL, "") ?: "",
            githubServerUrl = prefs.getString(KEY_CFG_GITHUB_SERVER_URL, "") ?: "",
            backgroundVideoUrl = prefs.getString(KEY_CFG_BG_VIDEO_URL, "") ?: "",
            backgroundVideoEnabled = prefs.getBoolean(KEY_CFG_BG_VIDEO_ENABLED, true),
            autoLockEnabled = prefs.getBoolean(KEY_CFG_AUTO_LOCK_ENABLED, true),
            autoLockDurationHours = storedHours,
            autoLockAtMillis = prefs.getLong(KEY_CFG_AUTO_LOCK_AT_MILLIS, 0L),
            autoLockResetVersion = prefs.getLong(KEY_CFG_AUTO_LOCK_RESET_VERSION, 3L),
            preferGitHubOverFirebase = prefs.getBoolean(KEY_CFG_PREFER_GITHUB, true),
            lockWhenFirebaseDown = prefs.getBoolean(KEY_CFG_LOCK_WHEN_FIREBASE_DOWN, false),
            lockedDeviceIds = loadStringListPref(KEY_CFG_LOCKED_DEVICE_IDS),
            revokedKeyHashes = loadStringListPref(KEY_CFG_REVOKED_KEY_HASHES),
            updatedAtMillis = prefs.getLong(KEY_CFG_UPDATED_AT, 0L)
        )
    }

    private fun loadStringListPref(key: String): List<String> {
        val raw = prefs.getString(key, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { idx ->
                arr.optString(idx, "").trim().takeIf { it.isNotEmpty() }
            }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    fun saveCachedGlobalAppConfig(config: GlobalAppConfig) {
        prefs.edit()
            .putString(KEY_CFG_SERVER_URL, config.serverUrl)
            .remove(KEY_CFG_CONTENT)
            .putLong(KEY_CFG_VERSION, config.configVersion)
            .putString(KEY_DESTINATION_PATH, config.destinationPath)
            .putBoolean(KEY_CFG_EXACT_FILE_MODE, config.exactFilePathMode)
            .putBoolean(KEY_CFG_DEPLOY_ENABLED, config.deploymentEnabled)
            .putBoolean(KEY_CFG_OVERLAY_ENABLED, config.overlayEnabled)
            .putBoolean(KEY_CFG_AUTO_DELETE, config.autoDeleteEnabled)
            .putInt(KEY_CFG_MIN_VERSION, config.minimumAppVersion)
            .putInt(KEY_CFG_LATEST_VERSION, config.latestAppVersion)
            .putString(KEY_CFG_APP_VERSION_NAME, config.appVersionName)
            .putString(KEY_CFG_UPDATE_DESC, config.updateDescription)
            .putBoolean(KEY_CFG_MAINTENANCE, config.maintenanceMode)
            .putBoolean(KEY_CFG_APP_LOCKED, config.isAppLocked)
            .putString(KEY_CFG_COMMON_KEY_HASH, config.commonAccessKeyHash)
            .putString(KEY_CFG_COMMON_KEY_MASKED, config.commonAccessKeyMasked)
            .putString(KEY_CFG_UPDATE_LINK, config.updateLink)
            .putString(KEY_CFG_APK_DOWNLOAD_URL, config.apkDownloadUrl)
            .putString(KEY_CFG_GITHUB_SERVER_URL, config.githubServerUrl)
            .putString(KEY_CFG_BG_VIDEO_URL, config.backgroundVideoUrl)
            .putBoolean(KEY_CFG_BG_VIDEO_ENABLED, config.backgroundVideoEnabled)
            .putBoolean(KEY_CFG_AUTO_LOCK_ENABLED, config.autoLockEnabled)
            .putInt(KEY_CFG_AUTO_LOCK_HOURS, config.autoLockDurationHours)
            .putLong(KEY_CFG_AUTO_LOCK_AT_MILLIS, config.autoLockAtMillis)
            .putLong(KEY_CFG_AUTO_LOCK_RESET_VERSION, config.autoLockResetVersion)
            .putBoolean(KEY_CFG_PREFER_GITHUB, config.preferGitHubOverFirebase)
            .putBoolean(KEY_CFG_LOCK_WHEN_FIREBASE_DOWN, config.lockWhenFirebaseDown)
            .putString(KEY_CFG_LOCKED_DEVICE_IDS, JSONArray(config.lockedDeviceIds).toString())
            .putString(KEY_CFG_REVOKED_KEY_HASHES, JSONArray(config.revokedKeyHashes).toString())
            .putLong(KEY_CFG_UPDATED_AT, config.updatedAtMillis)
            .apply()
    }

    fun ensureAndLoadLocalAutoLockDeadlineMillis(
        nowMillis: Long,
        durationHours: Int = AdminConfig.DEFAULT_AUTO_LOCK_DURATION_HOURS
    ): Long {
        val safeHours = durationHours.coerceIn(1, 720)
        val maxCap = nowMillis + (safeHours.toLong() * 3600L * 1000L)
        val existing = prefs.getLong(KEY_LOCAL_AUTO_LOCK_DEADLINE, 0L)
        if (existing > 0L) {
            if (existing > maxCap) {
                prefs.edit().putLong(KEY_LOCAL_AUTO_LOCK_DEADLINE, maxCap).apply()
                return maxCap
            }
            return existing
        }
        prefs.edit()
            .putLong(KEY_LOCAL_AUTO_LOCK_DEADLINE, maxCap)
            .putLong(KEY_LOCAL_LAST_KNOWN_NOW, maxOf(nowMillis, prefs.getLong(KEY_LOCAL_LAST_KNOWN_NOW, 0L)))
            .apply()
        return maxCap
    }

    fun loadLocalAutoLockResetVersion(): Long {
        return prefs.getLong(KEY_LOCAL_AUTO_LOCK_RESET_VERSION, 3L)
    }

    fun resetLocalAutoLockDeadline(deadlineMillis: Long, resetVersion: Long) {
        prefs.edit()
            .putLong(KEY_LOCAL_AUTO_LOCK_DEADLINE, deadlineMillis)
            .putLong(KEY_LOCAL_AUTO_LOCK_RESET_VERSION, resetVersion)
            .apply()
    }

    fun recordMonotonicNowMillis(candidateNowMillis: Long): Long {
        val prev = prefs.getLong(KEY_LOCAL_LAST_KNOWN_NOW, 0L)
        val effective = maxOf(prev, candidateNowMillis)
        if (effective > prev) {
            prefs.edit().putLong(KEY_LOCAL_LAST_KNOWN_NOW, effective).apply()
        }
        return effective
    }

    fun getHardwareDeviceFingerprintHash(): String {
        val cached = prefs.getString(KEY_HARDWARE_FINGERPRINT_HASH, null)?.trim()
        if (!cached.isNullOrEmpty() && AdminConfig.isSha256Hex(cached)) {
            return cached
        }
        val androidId = try {
            Settings.Secure.getString(appContext.contentResolver, Settings.Secure.ANDROID_ID)
                ?.trim()
                ?.takeIf { it.isNotEmpty() && !it.equals("9774d56d682e549c", ignoreCase = true) }
                ?: ""
        } catch (_: Throwable) {
            ""
        }
        val hwSpec = listOf(
            Build.BOARD.orEmpty(),
            Build.BRAND.orEmpty(),
            Build.DEVICE.orEmpty(),
            Build.HARDWARE.orEmpty(),
            Build.MODEL.orEmpty()
        ).joinToString("|")
        val raw = if (androidId.isNotEmpty() || hwSpec.replace("|", "").isNotEmpty()) {
            "$androidId|$hwSpec"
        } else {
            getOrCreateDeviceId()
        }
        val hash = AdminConfig.sha256Hex("apex-hw:$raw")
        prefs.edit().putString(KEY_HARDWARE_FINGERPRINT_HASH, hash).apply()
        return hash
    }

    fun getOrInitDeviceFirstLaunchMillis(currentVersionCode: Int, nowMillis: Long): Long {
        val safeVersion = currentVersionCode.coerceAtLeast(1)
        val recordedVersion = prefs.getInt(KEY_TRIAL_VERSION_CODE, 0)
        val recordedFirstLaunch = prefs.getLong(KEY_DEVICE_FIRST_LAUNCH_AT_MILLIS, 0L)
        return when {
            recordedVersion == 0 || recordedFirstLaunch <= 0L -> {
                prefs.edit()
                    .putInt(KEY_TRIAL_VERSION_CODE, safeVersion)
                    .putLong(KEY_DEVICE_FIRST_LAUNCH_AT_MILLIS, nowMillis)
                    .putLong(KEY_LOCAL_LAST_KNOWN_NOW, maxOf(nowMillis, prefs.getLong(KEY_LOCAL_LAST_KNOWN_NOW, 0L)))
                    .apply()
                nowMillis
            }
            safeVersion > recordedVersion -> {
                prefs.edit()
                    .putInt(KEY_TRIAL_VERSION_CODE, safeVersion)
                    .putLong(KEY_DEVICE_FIRST_LAUNCH_AT_MILLIS, nowMillis)
                    .putBoolean(KEY_TRIAL_STAMP_SYNCED_VERSION_PREFIX + safeVersion, false)
                    .putLong(KEY_LOCAL_LAST_KNOWN_NOW, maxOf(nowMillis, prefs.getLong(KEY_LOCAL_LAST_KNOWN_NOW, 0L)))
                    .apply()
                nowMillis
            }
            safeVersion < recordedVersion -> {
                1L
            }
            else -> recordedFirstLaunch
        }
    }

    fun mergeRemoteDeviceTrialStamp(stamp: DeviceTrialStamp, currentVersionCode: Int): Long {
        val safeVersion = currentVersionCode.coerceAtLeast(1)
        val now = System.currentTimeMillis()
        val localFirstLaunch = getOrInitDeviceFirstLaunchMillis(safeVersion, now)
        if (stamp.versionCode <= 0 || stamp.firstLaunchAtMillis <= 0L) {
            return localFirstLaunch
        }
        return when {
            stamp.versionCode > safeVersion -> {
                prefs.edit()
                    .putInt(KEY_TRIAL_VERSION_CODE, safeVersion)
                    .putLong(KEY_DEVICE_FIRST_LAUNCH_AT_MILLIS, 1L)
                    .apply()
                1L
            }
            stamp.versionCode == safeVersion -> {
                val merged = minOf(localFirstLaunch, stamp.firstLaunchAtMillis)
                if (merged != localFirstLaunch) {
                    prefs.edit()
                        .putInt(KEY_TRIAL_VERSION_CODE, safeVersion)
                        .putLong(KEY_DEVICE_FIRST_LAUNCH_AT_MILLIS, merged)
                        .apply()
                }
                merged
            }
            else -> localFirstLaunch
        }
    }

    fun resetDeviceTrialForAdmin(nowMillis: Long, currentVersionCode: Int): Long {
        val safeVersion = currentVersionCode.coerceAtLeast(1)
        prefs.edit()
            .putInt(KEY_TRIAL_VERSION_CODE, safeVersion)
            .putLong(KEY_DEVICE_FIRST_LAUNCH_AT_MILLIS, nowMillis)
            .putLong(KEY_LOCAL_LAST_KNOWN_NOW, nowMillis)
            .remove(KEY_LOCAL_AUTO_LOCK_DEADLINE)
            .apply()
        return nowMillis
    }

    fun isTrialStampSyncedToFirebase(versionCode: Int): Boolean {
        return prefs.getBoolean(KEY_TRIAL_STAMP_SYNCED_VERSION_PREFIX + versionCode.coerceAtLeast(1), false)
    }

    fun markTrialStampSyncedToFirebase(versionCode: Int) {
        prefs.edit().putBoolean(KEY_TRIAL_STAMP_SYNCED_VERSION_PREFIX + versionCode.coerceAtLeast(1), true).apply()
    }

    fun loadGitHubRepoSlug(): String = prefs.getString(KEY_GH_REPO_SLUG, "") ?: ""
    fun saveGitHubRepoSlug(slug: String) {
        prefs.edit().putString(KEY_GH_REPO_SLUG, slug.trim()).apply()
    }

    fun loadGitHubBranch(): String = prefs.getString(KEY_GH_BRANCH, "main")?.ifBlank { "main" } ?: "main"
    fun saveGitHubBranch(branch: String) {
        prefs.edit().putString(KEY_GH_BRANCH, branch.trim().ifEmpty { "main" }).apply()
    }

    fun loadGitHubFilePath(): String = prefs.getString(KEY_GH_FILE_PATH, "config.json")?.ifBlank { "config.json" } ?: "config.json"
    fun saveGitHubFilePath(filePath: String) {
        prefs.edit().putString(KEY_GH_FILE_PATH, filePath.trim().ifEmpty { "config.json" }).apply()
    }

    fun loadGitHubVideoFilePath(): String = prefs.getString(KEY_GH_VIDEO_FILE_PATH, "assets/apex_bg.mp4")?.ifBlank { "assets/apex_bg.mp4" } ?: "assets/apex_bg.mp4"
    fun saveGitHubVideoFilePath(filePath: String) {
        prefs.edit().putString(KEY_GH_VIDEO_FILE_PATH, filePath.trim().ifEmpty { "assets/apex_bg.mp4" }).apply()
    }

    fun loadCachedLicenseRecord(): LicenseKeyRecord? {
        val keyId = prefs.getString(KEY_LIC_ID, null)?.takeIf { it.isNotBlank() } ?: return null
        return LicenseKeyRecord(
            keyId = keyId,
            keyHash = prefs.getString(KEY_LIC_HASH, keyId) ?: keyId,
            maskedKey = prefs.getString(KEY_LIC_MASKED, "APEX-****") ?: "APEX-****",
            status = prefs.getString(KEY_LIC_STATUS, "ACTIVE") ?: "ACTIVE",
            durationSeconds = prefs.getLong(KEY_LIC_DURATION, 86400L),
            durationLabel = prefs.getString(KEY_LIC_DURATION_LABEL, "90 Hours") ?: "90 Hours",
            activatedAtMillis = prefs.getLong(KEY_LIC_ACTIVATED_AT, 0L),
            expiresAtMillis = prefs.getLong(KEY_LIC_EXPIRES_AT, 0L),
            createdAtMillis = prefs.getLong(KEY_LIC_CREATED_AT, 0L),
            updatedAtMillis = prefs.getLong(KEY_LIC_UPDATED_AT, 0L),
            deviceId = prefs.getString(KEY_LIC_DEVICE_ID, "") ?: "",
            deviceLimit = prefs.getInt(KEY_LIC_DEVICE_LIMIT, 0),
            autoDeleteEnabled = prefs.getBoolean(KEY_LIC_AUTO_DELETE, true)
        )
    }

    fun saveCachedLicenseRecord(record: LicenseKeyRecord?) {
        if (record == null) {
            prefs.edit()
                .remove(KEY_LIC_ID)
                .remove(KEY_LIC_HASH)
                .remove(KEY_LIC_MASKED)
                .remove(KEY_LIC_STATUS)
                .remove(KEY_LIC_DURATION)
                .remove(KEY_LIC_DURATION_LABEL)
                .remove(KEY_LIC_ACTIVATED_AT)
                .remove(KEY_LIC_EXPIRES_AT)
                .remove(KEY_LIC_CREATED_AT)
                .remove(KEY_LIC_UPDATED_AT)
                .remove(KEY_LIC_DEVICE_ID)
                .remove(KEY_LIC_DEVICE_LIMIT)
                .remove(KEY_LIC_AUTO_DELETE)
                .apply()
        } else {
            prefs.edit()
                .putString(KEY_LIC_ID, record.keyId)
                .putString(KEY_LIC_HASH, record.keyHash)
                .putString(KEY_LIC_MASKED, record.maskedKey)
                .putString(KEY_LIC_STATUS, record.status)
                .putLong(KEY_LIC_DURATION, record.durationSeconds)
                .putString(KEY_LIC_DURATION_LABEL, record.durationLabel)
                .putLong(KEY_LIC_ACTIVATED_AT, record.activatedAtMillis)
                .putLong(KEY_LIC_EXPIRES_AT, record.expiresAtMillis)
                .putLong(KEY_LIC_CREATED_AT, record.createdAtMillis)
                .putLong(KEY_LIC_UPDATED_AT, record.updatedAtMillis)
                .putString(KEY_LIC_DEVICE_ID, record.deviceId)
                .putInt(KEY_LIC_DEVICE_LIMIT, record.deviceLimit)
                .putBoolean(KEY_LIC_AUTO_DELETE, record.autoDeleteEnabled)
                .apply()
        }
    }

    fun isCommonKeySessionValid(): Boolean {
        return prefs.getBoolean(KEY_COMMON_SESSION_VALID, false) &&
            loadCachedLicenseRecord() != null
    }

    fun saveCommonKeySession(
        isValid: Boolean,
        accessKeyMasked: String = AdminConfig.DEFAULT_USER_ACCESS_KEY_MASKED
    ) {
        prefs.edit()
            .putBoolean(KEY_COMMON_SESSION_VALID, isValid)
            .putString(KEY_COMMON_MASKED, accessKeyMasked)
            .putLong(KEY_COMMON_VALIDATED_AT, if (isValid) System.currentTimeMillis() else 0L)
            .apply()
    }

    fun isDeviceRegisteredLocally(): Boolean {
        return prefs.getBoolean("device_registered_locally", false)
    }

    fun setDeviceRegisteredLocally(registered: Boolean) {
        prefs.edit().putBoolean("device_registered_locally", registered).apply()
    }

    // Failed login rate-limiting (User & Admin kept strictly separate)
    fun loadUserFailedAttempts(): Int = prefs.getInt(KEY_USER_FAIL_COUNT, 0)
    fun loadUserLockoutUntilMillis(): Long = prefs.getLong(KEY_USER_LOCKOUT_UNTIL, 0L)
    fun saveUserAuthAttemptState(failCount: Int, lockoutUntilMillis: Long) {
        prefs.edit()
            .putInt(KEY_USER_FAIL_COUNT, failCount)
            .putLong(KEY_USER_LOCKOUT_UNTIL, lockoutUntilMillis)
            .apply()
    }

    fun loadAdminFailedAttempts(): Int = prefs.getInt(KEY_ADMIN_FAIL_COUNT, 0)
    fun loadAdminLockoutUntilMillis(): Long = prefs.getLong(KEY_ADMIN_LOCKOUT_UNTIL, 0L)
    fun saveAdminAuthAttemptState(failCount: Int, lockoutUntilMillis: Long) {
        prefs.edit()
            .putInt(KEY_ADMIN_FAIL_COUNT, failCount)
            .putLong(KEY_ADMIN_LOCKOUT_UNTIL, lockoutUntilMillis)
            .apply()
    }

    fun saveAdminSessionExpiryMillis(expiryMillis: Long) {
        prefs.edit().putLong(KEY_ADMIN_SESSION_EXPIRES_AT, expiryMillis).apply()
    }

    fun loadAdminSessionExpiryMillis(): Long = prefs.getLong(KEY_ADMIN_SESSION_EXPIRES_AT, 0L)

    // Local UID Request cache for instant UX & offline resilience
    fun loadLocalUidRequests(): List<UidRequestRecord> {
        val raw = prefs.getString(KEY_LOCAL_UID_REQUESTS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { idx ->
                val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
                UidRequestRecord(
                    requestId = obj.optString("requestId"),
                    uid = obj.optString("uid"),
                    deviceId = obj.optString("deviceId"),
                    status = obj.optString("status", "PENDING"),
                    note = obj.optString("note", ""),
                    createdAtMillis = obj.optLong("createdAtMillis"),
                    updatedAtMillis = obj.optLong("updatedAtMillis")
                )
            }.sortedByDescending { it.createdAtMillis }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    fun saveLocalUidRequests(records: List<UidRequestRecord>) {
        val arr = JSONArray()
        records.take(50).forEach { rec ->
            arr.put(
                JSONObject().apply {
                    put("requestId", rec.requestId)
                    put("uid", rec.uid)
                    put("deviceId", rec.deviceId)
                    put("status", rec.status)
                    put("note", rec.note)
                    put("createdAtMillis", rec.createdAtMillis)
                    put("updatedAtMillis", rec.updatedAtMillis)
                }
            )
        }
        prefs.edit().putString(KEY_LOCAL_UID_REQUESTS, arr.toString()).apply()
    }

    fun loadCleanupStatus(): String {
        return prefs.getString(KEY_CLEANUP_STATUS, "NONE") ?: "NONE"
    }

    fun saveCleanupStatus(status: String) {
        prefs.edit().putString(KEY_CLEANUP_STATUS, status).apply()
    }

    fun loadSettings(): ApexSettings {
        return ApexSettings(
            askConfirmationBeforeOverwrite = prefs.getBoolean(KEY_CONFIRM_OVERWRITE, false),
            autoRemoveOnSwitchOff = prefs.getBoolean(KEY_AUTO_REMOVE_ON_OFF, true),
            askConfirmationBeforeAutoDelete = prefs.getBoolean(KEY_CONFIRM_AUTO_DELETE, false),
            autoCreateMissingDirectories = prefs.getBoolean(KEY_CREATE_MISSING_DIRS, true)
        )
    }

    fun saveSettings(settings: ApexSettings) {
        prefs.edit()
            .putBoolean(KEY_CONFIRM_OVERWRITE, settings.askConfirmationBeforeOverwrite)
            .putBoolean(KEY_AUTO_REMOVE_ON_OFF, settings.autoRemoveOnSwitchOff)
            .putBoolean(KEY_CONFIRM_AUTO_DELETE, settings.askConfirmationBeforeAutoDelete)
            .putBoolean(KEY_CREATE_MISSING_DIRS, settings.autoCreateMissingDirectories)
            .apply()
    }

    fun loadStagedSourceFile(): SelectedSourceFile? {
        val stagedPath = prefs.getString(KEY_SOURCE_STAGED_PATH, null) ?: return null
        val stagedFile = java.io.File(stagedPath)
        if (!stagedFile.exists() || !stagedFile.isFile) return null
        return SelectedSourceFile(
            uriString = prefs.getString(KEY_SOURCE_URI, "") ?: "",
            displayName = prefs.getString(KEY_SOURCE_NAME, AdminConfig.DEFAULT_CONFIG_FILE_NAME)
                ?: AdminConfig.DEFAULT_CONFIG_FILE_NAME,
            sizeBytes = prefs.getLong(KEY_SOURCE_SIZE, stagedFile.length()),
            mimeType = prefs.getString(KEY_SOURCE_MIME, "application/octet-stream") ?: "application/octet-stream",
            originalDisplayPath = prefs.getString(KEY_SOURCE_ORIG_PATH, "") ?: "",
            stagedCacheFilePath = stagedPath,
            sha256Checksum = prefs.getString(KEY_SOURCE_SHA256, "") ?: "",
            configVersion = prefs.getLong(KEY_SOURCE_CFG_VERSION, 1L),
            jsonContent = "",
            serverUrl = "",
            selectedAtMillis = prefs.getLong(KEY_SOURCE_TIME, System.currentTimeMillis())
        )
    }

    fun saveStagedSourceFile(source: SelectedSourceFile?) {
        if (source == null) {
            prefs.edit()
                .remove(KEY_SOURCE_STAGED_PATH)
                .remove(KEY_SOURCE_URI)
                .remove(KEY_SOURCE_NAME)
                .remove(KEY_SOURCE_SIZE)
                .remove(KEY_SOURCE_MIME)
                .remove(KEY_SOURCE_ORIG_PATH)
                .remove(KEY_SOURCE_SHA256)
                .remove(KEY_SOURCE_CFG_VERSION)
                .remove(KEY_SOURCE_JSON_CONTENT)
                .remove(KEY_SOURCE_SERVER_URL)
                .remove(KEY_SOURCE_TIME)
                .apply()
        } else {
            prefs.edit()
                .putString(KEY_SOURCE_STAGED_PATH, source.stagedCacheFilePath)
                .putString(KEY_SOURCE_URI, source.uriString)
                .putString(KEY_SOURCE_NAME, source.displayName)
                .putLong(KEY_SOURCE_SIZE, source.sizeBytes)
                .putString(KEY_SOURCE_MIME, source.mimeType)
                .putString(KEY_SOURCE_ORIG_PATH, source.originalDisplayPath)
                .putString(KEY_SOURCE_SHA256, source.sha256Checksum)
                .putLong(KEY_SOURCE_CFG_VERSION, source.configVersion)
                .remove(KEY_SOURCE_JSON_CONTENT)
                .remove(KEY_SOURCE_SERVER_URL)
                .putLong(KEY_SOURCE_TIME, source.selectedAtMillis)
                .apply()
        }
    }

    fun loadManagedDeployment(): ManagedDeploymentRecord? {
        val destPath = prefs.getString(KEY_MANAGED_DEST_PATH, null) ?: return null
        val sha256 = prefs.getString(KEY_MANAGED_SHA256, null) ?: return null
        return ManagedDeploymentRecord(
            sourceUriString = prefs.getString(KEY_MANAGED_SOURCE_URI, "") ?: "",
            sourceFileName = prefs.getString(KEY_MANAGED_SOURCE_NAME, AdminConfig.DEFAULT_CONFIG_FILE_NAME)
                ?: AdminConfig.DEFAULT_CONFIG_FILE_NAME,
            destinationFilePath = destPath,
            sha256Checksum = sha256,
            fileSizeBytes = prefs.getLong(KEY_MANAGED_SIZE, 0L),
            deployedAtMillis = prefs.getLong(KEY_MANAGED_TIME, 0L),
            configVersion = prefs.getLong(KEY_MANAGED_CFG_VERSION, 1L),
            deviceId = prefs.getString(KEY_MANAGED_DEVICE_ID, "") ?: ""
        )
    }

    fun saveManagedDeployment(record: ManagedDeploymentRecord?) {
        if (record == null) {
            prefs.edit()
                .remove(KEY_MANAGED_DEST_PATH)
                .remove(KEY_MANAGED_SHA256)
                .remove(KEY_MANAGED_SOURCE_URI)
                .remove(KEY_MANAGED_SOURCE_NAME)
                .remove(KEY_MANAGED_SIZE)
                .remove(KEY_MANAGED_TIME)
                .remove(KEY_MANAGED_CFG_VERSION)
                .remove(KEY_MANAGED_DEVICE_ID)
                .apply()
        } else {
            addTrackedDeployedPath(record.destinationFilePath)
            prefs.edit()
                .putString(KEY_MANAGED_DEST_PATH, record.destinationFilePath)
                .putString(KEY_MANAGED_SHA256, record.sha256Checksum)
                .putString(KEY_MANAGED_SOURCE_URI, record.sourceUriString)
                .putString(KEY_MANAGED_SOURCE_NAME, record.sourceFileName)
                .putLong(KEY_MANAGED_SIZE, record.fileSizeBytes)
                .putLong(KEY_MANAGED_TIME, record.deployedAtMillis)
                .putLong(KEY_MANAGED_CFG_VERSION, record.configVersion)
                .putString(KEY_MANAGED_DEVICE_ID, record.deviceId)
                .apply()
        }
    }

    fun addTrackedDeployedPath(path: String) {
        if (path.isBlank()) return
        val existing = prefs.getStringSet(KEY_ALL_DEPLOYED_PATHS, emptySet())?.toMutableSet() ?: mutableSetOf()
        existing.add(path)
        prefs.edit().putStringSet(KEY_ALL_DEPLOYED_PATHS, existing).apply()
    }

    fun getTrackedDeployedPaths(): Set<String> {
        return prefs.getStringSet(KEY_ALL_DEPLOYED_PATHS, emptySet()) ?: emptySet()
    }

    fun clearAllLocalAppDataExceptLockState() {
        prefs.edit()
            .remove(KEY_DESTINATION_PATH)
            .remove(KEY_SOURCE_STAGED_PATH)
            .remove(KEY_SOURCE_URI)
            .remove(KEY_SOURCE_NAME)
            .remove(KEY_SOURCE_SIZE)
            .remove(KEY_SOURCE_MIME)
            .remove(KEY_SOURCE_ORIG_PATH)
            .remove(KEY_SOURCE_SHA256)
            .remove(KEY_SOURCE_TIME)
            .remove(KEY_MANAGED_DEST_PATH)
            .remove(KEY_MANAGED_SHA256)
            .remove(KEY_MANAGED_SOURCE_URI)
            .remove(KEY_MANAGED_SOURCE_NAME)
            .remove(KEY_MANAGED_SIZE)
            .remove(KEY_MANAGED_TIME)
            .remove(KEY_ALL_DEPLOYED_PATHS)
            .apply()
    }

    fun getOrCreateDeviceId(): String {
        val existing = prefs.getString(KEY_INSTALLATION_DEVICE_ID, null)?.trim()
        if (!existing.isNullOrEmpty() && existing.length >= 6) {
            return existing
        }
        val generated = "apex-dev-" + java.util.UUID.randomUUID().toString()
        prefs.edit().putString(KEY_INSTALLATION_DEVICE_ID, generated).apply()
        return generated
    }

    fun saveCachedAdminClaimState(isKeyConfigured: Boolean, boundDeviceId: String) {
        prefs.edit()
            .putBoolean(KEY_ADMIN_KEY_CONFIGURED, isKeyConfigured)
            .putString(KEY_ADMIN_BOUND_DEVICE_ID, boundDeviceId.trim())
            .apply()
    }

    fun loadCachedBoundDeviceId(): String {
        return prefs.getString(KEY_ADMIN_BOUND_DEVICE_ID, "")?.trim() ?: ""
    }

    fun isCachedAdminKeyConfigured(): Boolean {
        return prefs.getBoolean(KEY_ADMIN_KEY_CONFIGURED, false)
    }

    // Stores only the verified SHA-256 admin key hash — never plaintext
    fun saveBoundDeviceVerifiedKeyHash(adminKeyHashOrRaw: String?) {
        if (adminKeyHashOrRaw.isNullOrBlank()) {
            prefs.edit().remove(KEY_BOUND_VERIFIED_ADMIN_KEY_HASH).apply()
        } else {
            val hash = AdminConfig.resolveKeyHash(adminKeyHashOrRaw)
            prefs.edit().putString(KEY_BOUND_VERIFIED_ADMIN_KEY_HASH, hash).apply()
        }
    }

    fun loadBoundDeviceVerifiedKeyHash(): String? {
        // Clear any legacy non-hash stored value cleanly
        val raw = prefs.getString(KEY_BOUND_VERIFIED_ADMIN_KEY_HASH, null)?.trim()
        if (raw.isNullOrEmpty()) {
            prefs.edit().remove("bound_verified_admin_key").apply()
            return null
        }
        return if (AdminConfig.isSha256Hex(raw)) raw.lowercase() else null
    }

    fun saveRootUserMode(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ROOT_USER_MODE, enabled).apply()
    }

    fun loadRootUserMode(): Boolean {
        return prefs.getBoolean(KEY_ROOT_USER_MODE, false)
    }

    fun saveHasAnsweredRootPrompt(answered: Boolean) {
        prefs.edit().putBoolean(KEY_HAS_ANSWERED_ROOT_PROMPT, answered).apply()
    }

    fun hasAnsweredRootPrompt(): Boolean {
        return prefs.getBoolean(KEY_HAS_ANSWERED_ROOT_PROMPT, false)
    }

    fun getLastExecutedWipeVersion(): Long {
        return prefs.getLong(KEY_LAST_EXECUTED_WIPE_VERSION, 0L)
    }

    fun setLastExecutedWipeVersion(version: Long) {
        prefs.edit().putLong(KEY_LAST_EXECUTED_WIPE_VERSION, version).apply()
    }

    fun saveCachedControlState(state: AppControlState) {
        prefs.edit()
            .putBoolean(KEY_LOCKED_BY_ADMIN, state.isWipedAndLocked)
            .putLong(KEY_WIPE_VERSION, state.wipeCommandVersion)
            .putString(KEY_LOCK_TITLE, state.lockTitle)
            .putString(KEY_LOCK_MESSAGE, state.lockMessage)
            .putString(KEY_TELEGRAM_URL, state.telegramUrl)
            .putString(KEY_TELEGRAM_BTN, state.telegramButtonText)
            .apply()
    }

    fun loadCachedControlState(): AppControlState {
        val rawTgUrl = prefs.getString(KEY_TELEGRAM_URL, AdminConfig.DEFAULT_TELEGRAM_URL)
            ?: AdminConfig.DEFAULT_TELEGRAM_URL
        val resolvedTgUrl = if (AdminConfig.isLegacyOrEmptyTelegramUrl(rawTgUrl)) {
            AdminConfig.DEFAULT_TELEGRAM_URL
        } else {
            rawTgUrl
        }
        return AppControlState(
            isWipedAndLocked = prefs.getBoolean(KEY_LOCKED_BY_ADMIN, false),
            wipeCommandVersion = prefs.getLong(KEY_WIPE_VERSION, 0L),
            lockTitle = prefs.getString(KEY_LOCK_TITLE, AdminConfig.DEFAULT_LOCK_TITLE)
                ?: AdminConfig.DEFAULT_LOCK_TITLE,
            lockMessage = prefs.getString(KEY_LOCK_MESSAGE, AdminConfig.DEFAULT_LOCK_MESSAGE)
                ?: AdminConfig.DEFAULT_LOCK_MESSAGE,
            telegramUrl = resolvedTgUrl,
            telegramButtonText = prefs.getString(KEY_TELEGRAM_BTN, AdminConfig.DEFAULT_BUTTON_TEXT)
                ?: AdminConfig.DEFAULT_BUTTON_TEXT
        )
    }

    companion object {
        private const val KEY_DESTINATION_PATH = "destination_path"
        private const val KEY_CONFIRM_OVERWRITE = "confirm_overwrite"
        private const val KEY_AUTO_REMOVE_ON_OFF = "auto_remove_on_off"
        private const val KEY_CONFIRM_AUTO_DELETE = "confirm_auto_delete"
        private const val KEY_CREATE_MISSING_DIRS = "create_missing_dirs"

        private const val KEY_CFG_SERVER_URL = "cfg_server_url"
        private const val KEY_CFG_CONTENT = "cfg_content"
        private const val KEY_CFG_VERSION = "cfg_version"
        private const val KEY_CFG_DEPLOY_ENABLED = "cfg_deploy_enabled"
        private const val KEY_CFG_OVERLAY_ENABLED = "cfg_overlay_enabled"
        private const val KEY_CFG_AUTO_DELETE = "cfg_auto_delete"
        private const val KEY_CFG_MIN_VERSION = "cfg_min_version"
        private const val KEY_CFG_LATEST_VERSION = "cfg_latest_version"
        private const val KEY_CFG_APP_VERSION_NAME = "cfg_app_version_name"
        private const val KEY_CFG_UPDATE_DESC = "cfg_update_desc"
        private const val KEY_CFG_MAINTENANCE = "cfg_maintenance"
        private const val KEY_CFG_APP_LOCKED = "cfg_app_locked"
        private const val KEY_CFG_COMMON_KEY_HASH = "cfg_common_key_hash"
        private const val KEY_CFG_COMMON_KEY_MASKED = "cfg_common_key_masked"
        private const val KEY_CFG_UPDATE_LINK = "cfg_update_link"
        private const val KEY_CFG_AUTO_LOCK_ENABLED = "cfg_auto_lock_enabled"
        private const val KEY_CFG_AUTO_LOCK_HOURS = "cfg_auto_lock_hours"
        private const val KEY_CFG_AUTO_LOCK_AT_MILLIS = "cfg_auto_lock_at_millis"
        private const val KEY_CFG_AUTO_LOCK_RESET_VERSION = "cfg_auto_lock_reset_version"
        private const val KEY_CFG_PREFER_GITHUB = "cfg_prefer_github_over_firebase"
        private const val KEY_CFG_LOCK_WHEN_FIREBASE_DOWN = "cfg_lock_when_firebase_down"
        private const val KEY_CFG_LOCKED_DEVICE_IDS = "cfg_locked_device_ids_json"
        private const val KEY_CFG_REVOKED_KEY_HASHES = "cfg_revoked_key_hashes_json"
        private const val KEY_CFG_UPDATED_AT = "cfg_updated_at"

        private const val KEY_LOCAL_AUTO_LOCK_DEADLINE = "local_auto_lock_deadline_millis"
        private const val KEY_LOCAL_AUTO_LOCK_RESET_VERSION = "local_auto_lock_reset_version"
        private const val KEY_LOCAL_LAST_KNOWN_NOW = "local_last_known_now_millis"

        private const val KEY_COMMON_SESSION_VALID = "common_key_session_valid"
        private const val KEY_CFG_EXACT_FILE_MODE = "cfg_exact_file_mode"
        private const val KEY_CFG_APK_DOWNLOAD_URL = "cfg_apk_download_url"
        private const val KEY_CFG_GITHUB_SERVER_URL = "cfg_github_server_url"
        private const val KEY_CFG_BG_VIDEO_URL = "cfg_bg_video_url"
        private const val KEY_CFG_BG_VIDEO_ENABLED = "cfg_bg_video_enabled"
        private const val KEY_COMMON_MASKED = "common_key_masked"
        private const val KEY_COMMON_VALIDATED_AT = "common_key_validated_at"

        private const val KEY_UNLOCK_MIGRATION_V2 = "unlock_migration_v2"
        private const val KEY_UPGRADE_MIGRATION_V3 = "upgrade_migration_v3_72h"
        private const val KEY_HARDWARE_FINGERPRINT_HASH = "hardware_fingerprint_hash"
        private const val KEY_DEVICE_FIRST_LAUNCH_AT_MILLIS = "device_first_launch_at_millis"
        private const val KEY_TRIAL_VERSION_CODE = "device_trial_version_code"
        private const val KEY_TRIAL_STAMP_SYNCED_VERSION_PREFIX = "device_trial_stamp_synced_v_"
        private const val KEY_GH_REPO_SLUG = "gh_repo_slug"
        private const val KEY_GH_BRANCH = "gh_branch"
        private const val KEY_GH_FILE_PATH = "gh_file_path"
        private const val KEY_GH_VIDEO_FILE_PATH = "gh_video_file_path"

        private const val KEY_USER_FAIL_COUNT = "user_auth_fail_count"
        private const val KEY_USER_LOCKOUT_UNTIL = "user_auth_lockout_until"
        private const val KEY_ADMIN_FAIL_COUNT = "admin_auth_fail_count"
        private const val KEY_ADMIN_LOCKOUT_UNTIL = "admin_auth_lockout_until"
        private const val KEY_ADMIN_SESSION_EXPIRES_AT = "admin_session_expires_at"

        private const val KEY_LOCAL_UID_REQUESTS = "local_uid_requests_json"

        private const val KEY_LIC_ID = "lic_id"
        private const val KEY_LIC_HASH = "lic_hash"
        private const val KEY_LIC_MASKED = "lic_masked"
        private const val KEY_LIC_STATUS = "lic_status"
        private const val KEY_LIC_DURATION = "lic_duration"
        private const val KEY_LIC_DURATION_LABEL = "lic_duration_label"
        private const val KEY_LIC_ACTIVATED_AT = "lic_activated_at"
        private const val KEY_LIC_EXPIRES_AT = "lic_expires_at"
        private const val KEY_LIC_CREATED_AT = "lic_created_at"
        private const val KEY_LIC_UPDATED_AT = "lic_updated_at"
        private const val KEY_LIC_DEVICE_ID = "lic_device_id"
        private const val KEY_LIC_DEVICE_LIMIT = "lic_device_limit"
        private const val KEY_LIC_AUTO_DELETE = "lic_auto_delete"
        private const val KEY_CLEANUP_STATUS = "cleanup_status"

        private const val KEY_SOURCE_STAGED_PATH = "source_staged_path"
        private const val KEY_SOURCE_URI = "source_uri"
        private const val KEY_SOURCE_NAME = "source_name"
        private const val KEY_SOURCE_SIZE = "source_size"
        private const val KEY_SOURCE_MIME = "source_mime"
        private const val KEY_SOURCE_ORIG_PATH = "source_orig_path"
        private const val KEY_SOURCE_SHA256 = "source_sha256"
        private const val KEY_SOURCE_CFG_VERSION = "source_cfg_version"
        private const val KEY_SOURCE_JSON_CONTENT = "source_json_content"
        private const val KEY_SOURCE_SERVER_URL = "source_server_url"
        private const val KEY_SOURCE_TIME = "source_time"

        private const val KEY_MANAGED_DEST_PATH = "managed_dest_path"
        private const val KEY_MANAGED_SHA256 = "managed_sha256"
        private const val KEY_MANAGED_SOURCE_URI = "managed_source_uri"
        private const val KEY_MANAGED_SOURCE_NAME = "managed_source_name"
        private const val KEY_MANAGED_SIZE = "managed_size"
        private const val KEY_MANAGED_TIME = "managed_time"
        private const val KEY_MANAGED_CFG_VERSION = "managed_cfg_version"
        private const val KEY_MANAGED_DEVICE_ID = "managed_device_id"

        private const val KEY_ALL_DEPLOYED_PATHS = "all_deployed_paths"
        private const val KEY_LAST_EXECUTED_WIPE_VERSION = "last_executed_wipe_version"
        private const val KEY_LOCKED_BY_ADMIN = "locked_by_admin"
        private const val KEY_WIPE_VERSION = "wipe_version"
        private const val KEY_LOCK_TITLE = "lock_title"
        private const val KEY_LOCK_MESSAGE = "lock_message"
        private const val KEY_TELEGRAM_URL = "telegram_url"
        private const val KEY_TELEGRAM_BTN = "telegram_btn"

        private const val KEY_INSTALLATION_DEVICE_ID = "installation_device_id"
        private const val KEY_ADMIN_KEY_CONFIGURED = "admin_key_configured"
        private const val KEY_ADMIN_BOUND_DEVICE_ID = "admin_bound_device_id"
        private const val KEY_BOUND_VERIFIED_ADMIN_KEY_HASH = "bound_verified_admin_key_hash"
        private const val KEY_MIGRATED_FFI_PATH_V1 = "migrated_ffi_path_v1"
        private const val KEY_ROOT_USER_MODE = "root_user_mode_enabled"
        private const val KEY_HAS_ANSWERED_ROOT_PROMPT = "has_answered_root_prompt"
    }
}
