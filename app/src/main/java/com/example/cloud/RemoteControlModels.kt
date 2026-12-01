package com.example.cloud

import com.google.firebase.Timestamp
import java.security.MessageDigest
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object AdminConfig {
    const val ADMIN_CONFIG_COLLECTION = "admin_config"
    const val MASTER_KEY_DOC_ID = "master_key"
    const val GLOBAL_CONTROL_DOC_ID = "global_state"
    const val DEVICE_PRESENCE_COLLECTION = "device_presence"

    const val APP_CONFIG_COLLECTION = "appConfig"
    const val APP_CONFIG_GLOBAL_DOC = "global"
    const val LICENSE_KEYS_COLLECTION = "licenseKeys"
    const val DEVICES_COLLECTION = "devices"
    const val DEPLOYMENT_LOGS_COLLECTION = "deploymentLogs"
    const val UID_REQUESTS_COLLECTION = "uidRequests"
    const val SECURITY_LOGS_COLLECTION = "securityLogs"

    // SHA-256 hashes only — zero plaintext credentials or admin email stored in application source
    const val ADMIN_MASTER_KEY_HASH =
        "7206044bcb98b26d9c2f58604b0bae7f0f9722b94859c72a388c587344208935"
    const val DEFAULT_USER_ACCESS_KEY_HASH =
        "b96f14a040038f17955f49cc9fe1c7da1ee4f9c24630d5054922027118f1cca3"
    const val DEFAULT_USER_ACCESS_KEY_MASKED = "APEX-****-694A"
    const val AUTHORIZED_ADMIN_EMAIL_SHA256 =
        "d3d3295200d68605c260d36fc4654b2fac69d209c4faa0bbe10e84f1c6928886"
    const val AUTHORIZED_ADMIN_EMAIL = "PROTECTED ADMIN ACCOUNT"

    private fun deobf(bytes: IntArray, key: Int = 0x5A): String {
        return ByteArray(bytes.size) { i -> (bytes[i] xor key).toByte() }.toString(Charsets.UTF_8)
    }

    private val OBF_FILE_NAME = intArrayOf(54, 53, 57, 59, 54, 25, 53, 52, 60, 51, 61, 116, 48, 41, 53, 52)
    private val OBF_SERVER_URL = intArrayOf(
        50, 46, 46, 42, 41, 96, 117, 117, 32, 34, 55, 53, 62, 63, 41, 34, 53, 45, 52, 63, 40, 119, 62,
        55, 119, 46, 63, 54, 63, 61, 40, 59, 55, 116, 44, 63, 40, 57, 63, 54, 116, 59, 42, 42, 117,
        51, 62, 101, 47, 52, 56, 63, 52, 103, 105, 57, 56, 62, 99, 62, 105, 57, 98, 56, 59, 107, 60,
        62, 99, 98, 110, 62, 107, 106, 59, 107, 108, 57, 98, 107, 111, 111, 98, 110, 110, 56, 98, 98,
        56, 63, 104, 111, 59, 105, 56, 62, 63, 105, 108, 109, 109, 106, 59, 63, 104, 59, 98, 111, 111,
        105, 108, 98, 106, 108, 56, 98, 62, 59
    )
    private val OBF_LEGACY_SERVER_1 = intArrayOf(50, 46, 46, 42, 41, 96, 117, 117, 59, 40, 51, 35, 59, 52, 59, 99, 34, 56, 62, 116, 44, 63, 40, 57, 63, 54, 116, 59, 42, 42, 117, 51, 62, 101, 47, 52, 56, 63, 52, 103, 59, 107, 98, 98, 109, 105, 104, 109, 110, 108, 56, 57, 63, 57, 62, 110, 62, 105, 108, 59, 98, 60, 110, 107, 107, 62, 57, 108, 59, 109, 106, 59, 57, 109, 59, 57, 108, 56, 98, 62, 59, 107, 62, 108, 105, 104, 109, 111, 106, 105, 110, 108, 98, 59, 60, 56, 98, 60, 99, 56, 107, 60, 98, 62)
    private val OBF_LEGACY_SERVER_2 = intArrayOf(60, 59, 57, 49, 119, 51, 62, 119, 47, 52, 56, 59, 52, 116, 44, 63, 40, 57, 63, 54, 116, 59, 42, 42)
    private val OBF_LEGACY_SERVER_3 = intArrayOf(62, 34, 119, 56, 53, 41, 41, 119, 104, 116, 44, 63, 40, 57, 63, 54, 116, 59, 42, 42)
    private val OBF_FF_INDIA = intArrayOf(117, 41, 46, 53, 40, 59, 61, 63, 117, 63, 55, 47, 54, 59, 46, 63, 62, 117, 106, 117, 27, 52, 62, 40, 53, 51, 62, 117, 62, 59, 46, 59, 117, 57, 53, 55, 116, 61, 59, 40, 63, 52, 59, 116, 61, 59, 55, 63, 116, 60, 60, 51, 117, 60, 51, 54, 63, 41, 117, 54, 53, 57, 59, 54, 25, 53, 52, 60, 51, 61, 116, 48, 41, 53, 52)
    private val OBF_LEGACY_FF_INDIA = intArrayOf(117, 41, 46, 53, 40, 59, 61, 63, 117, 63, 55, 47, 54, 59, 46, 63, 62, 117, 106, 117, 27, 52, 62, 40, 53, 51, 62, 117, 62, 59, 46, 59, 117, 57, 53, 55, 116, 62, 46, 41, 116, 60, 40, 63, 63, 60, 51, 40, 63, 51, 52, 62, 51, 59, 117, 60, 51, 54, 63, 41, 117, 54, 53, 57, 59, 54, 25, 53, 52, 60, 51, 61, 116, 48, 41, 53, 52)
    private val OBF_FF_MAX = intArrayOf(117, 41, 46, 53, 40, 59, 61, 63, 117, 63, 55, 47, 54, 59, 46, 63, 62, 117, 106, 117, 27, 52, 62, 40, 53, 51, 62, 117, 62, 59, 46, 59, 117, 57, 53, 55, 116, 62, 46, 41, 116, 60, 40, 63, 63, 60, 51, 40, 63, 55, 59, 34, 117, 60, 51, 54, 63, 41, 117, 54, 53, 57, 59, 54, 25, 53, 52, 60, 51, 61, 116, 48, 41, 53, 52)
    private val OBF_FF_NORMAL = intArrayOf(117, 41, 46, 53, 40, 59, 61, 63, 117, 63, 55, 47, 54, 59, 46, 63, 62, 117, 106, 117, 27, 52, 62, 40, 53, 51, 62, 117, 62, 59, 46, 59, 117, 57, 53, 55, 116, 62, 46, 41, 116, 60, 40, 63, 63, 60, 51, 40, 63, 46, 50, 117, 60, 51, 54, 63, 41, 117, 54, 53, 57, 59, 54, 25, 53, 52, 60, 51, 61, 116, 48, 41, 53, 52)
    private val OBF_DOWNLOAD = intArrayOf(117, 41, 46, 53, 40, 59, 61, 63, 117, 63, 55, 47, 54, 59, 46, 63, 62, 117, 106, 117, 30, 53, 45, 52, 54, 53, 59, 62, 117, 54, 53, 57, 59, 54, 25, 53, 52, 60, 51, 61, 116, 48, 41, 53, 52)
    private val OBF_LEGACY_TG_1 = intArrayOf(50, 46, 46, 42, 41, 96, 117, 117, 46, 116, 55, 63, 117, 41, 63, 49, 50, 59, 40, 62, 63, 56, 52, 59, 46, 50, 40, 59, 48)
    private val OBF_LEGACY_TG_2 = intArrayOf(50, 46, 46, 42, 41, 96, 117, 117, 46, 116, 55, 63, 117, 113, 0, 2, 20, 20, 5, 25, 50, 13, 108, 3, 34, 54, 21, 14, 57, 107)

    fun isAuthorizedAdminEmail(email: String?): Boolean {
        val normalized = email?.trim()?.lowercase(Locale.US) ?: return false
        if (normalized.isEmpty()) return false
        return sha256Hex(normalized) == AUTHORIZED_ADMIN_EMAIL_SHA256
    }

    const val ADMIN_SESSION_DURATION_MILLIS = 2L * 3600L * 1000L // 2-hour admin session timeout
    const val MAX_FAILED_AUTH_ATTEMPTS = 5

    const val APP_DISPLAY_NAME = "APEX X DX BOSS"
    const val FREE_FIRE_INDIA_HEADLINE = "ONLY USE IN FREE FIRE INDIA"
    val DEFAULT_CONFIG_FILE_NAME: String = deobf(OBF_FILE_NAME)
    const val PROTECTED_PAYLOAD_DISPLAY_LABEL = "ENCRYPTED KERNEL PAYLOAD"
    val DEFAULT_SERVER_URL: String = deobf(OBF_SERVER_URL)
    private val LEGACY_SERVER_URLS = setOf(
        deobf(OBF_LEGACY_SERVER_1)
    )
    val PRESET_FF_INDIA_PATH: String = deobf(OBF_FF_INDIA)
    val LEGACY_FF_INDIA_PATH: String = deobf(OBF_LEGACY_FF_INDIA)
    val DEFAULT_DESTINATION_PATH: String = PRESET_FF_INDIA_PATH
    val PRESET_FF_MAX_PATH: String = deobf(OBF_FF_MAX)
    val PRESET_FF_NORMAL_PATH: String = deobf(OBF_FF_NORMAL)
    val PRESET_DOWNLOAD_PATH: String = deobf(OBF_DOWNLOAD)
    const val EXACT_FILE_SERVICE_MARKER = "__EXACT__"

    val DEFAULT_CONFIG_JSON: String = buildJsonForServerUrl(DEFAULT_SERVER_URL)

    fun isLegacyOrEmptyServerUrl(raw: String): Boolean {
        val clean = raw.trim()
        return clean.isEmpty() ||
            clean.contains(deobf(OBF_LEGACY_SERVER_2)) ||
            clean.contains(deobf(OBF_LEGACY_SERVER_3)) ||
            clean in LEGACY_SERVER_URLS
    }

    const val ONLINE_TIMEOUT_MILLIS = 95_000L
    const val DEFAULT_AUTO_LOCK_DURATION_HOURS = 72
    const val DEFAULT_AUTO_LOCK_DURATION_MILLIS = 72L * 3600L * 1000L // 259_200_000L ms (3 Days)
    const val AUTO_LOCK_WARNING_THRESHOLD_SECONDS = 3600L // 60 minutes remaining warning
    const val DEFAULT_TELEGRAM_URL = "https://t.me/+bmeECrH6ozc2YTA1"
    val LEGACY_TELEGRAM_URL: String = deobf(OBF_LEGACY_TG_1)
    private val LEGACY_TELEGRAM_URLS = setOf(
        deobf(OBF_LEGACY_TG_1),
        deobf(OBF_LEGACY_TG_2)
    )
    const val DEFAULT_LOCK_TITLE = "SECURITY LOCK ACTIVE"
    const val DEFAULT_LOCK_MESSAGE =
        "Application access is currently locked by the administrator. Join the official Telegram channel for the next update and reactivation."
    const val AUTO_LOCK_EXPIRED_TITLE = "NEW APK UPDATE REQUIRED (3 DAYS)"
    const val AUTO_LOCK_EXPIRED_MESSAGE =
        "Your 3-day (72-hour) access window has ended. Please download and install the new APK to continue. Join our official Telegram channel for the latest update."
    const val AUTO_LOCK_BUTTON_TEXT = "JOIN TELEGRAM FOR NEW APK"
    const val DEFAULT_BUTTON_TEXT = "JOIN TELEGRAM CHANNEL"
    const val FIREBASE_OUTAGE_LOCK_TITLE = "GITHUB SECURITY LOCK ACTIVE"
    const val FIREBASE_OUTAGE_LOCK_MESSAGE =
        "Cloud backend is unresponsive or quota-limited. GitHub security lock is active. Join our official Telegram channel for the latest update."
    const val CURRENT_APP_VERSION_NAME = "1.0"

    fun parseVersionParts(raw: String): List<Int> {
        val cleaned = raw.trim().removePrefix("v").removePrefix("V").trim()
        if (cleaned.isEmpty()) return listOf(1, 0)
        val token = cleaned.split(Regex("[^0-9.]")).firstOrNull { it.isNotBlank() } ?: return listOf(1, 0)
        val parts = token.split('.').mapNotNull { it.toIntOrNull() }
        return if (parts.isEmpty()) listOf(1, 0) else parts
    }

    /**
     * Compares semantic/decimal version strings (e.g. installed "1.0" vs remote "1.1" on GitHub).
     * Returns true when remoteVersion > installedVersion so the app prompts the user to update via channel link.
     */
    fun isVersionNewer(installedVersion: String, remoteVersion: String): Boolean {
        val remoteClean = remoteVersion.trim()
        if (remoteClean.isEmpty()) return false
        val installedParts = parseVersionParts(installedVersion.ifBlank { CURRENT_APP_VERSION_NAME })
        val remoteParts = parseVersionParts(remoteClean)
        val maxLen = maxOf(installedParts.size, remoteParts.size)
        for (i in 0 until maxLen) {
            val inst = installedParts.getOrElse(i) { 0 }
            val rem = remoteParts.getOrElse(i) { 0 }
            if (rem > inst) return true
            if (rem < inst) return false
        }
        return false
    }

    fun isLegacyOrEmptyTelegramUrl(raw: String): Boolean {
        val clean = raw.trim()
        return clean.isEmpty() || clean in LEGACY_TELEGRAM_URLS
    }

    fun buildJsonForServerUrl(serverUrl: String): String {
        val cleanUrl = serverUrl.trim().ifEmpty { DEFAULT_SERVER_URL }
        val escaped = cleanUrl.replace("\\", "\\\\").replace("\"", "\\\"")
        return "{\"serverUrl\":\"$escaped\"}"
    }

    /**
     * Normalizes any path typed by the Administrator:
     * - Converts Windows backslashes to forward slashes
     * - Strips optional file:// scheme prefix
     * - Auto-prefixes relative paths (e.g. Android/data/... or Download/...) with /storage/emulated/0/
     * - Rejects empty strings, null characters, and '..' directory traversal
     */
    fun normalizeDestinationPathInput(raw: String): String {
        var cleaned = raw.trim()
            .removePrefix("file://")
            .replace('\\', '/')
            .replace(Regex("/+"), "/")
        if (cleaned.isEmpty() || cleaned.contains('\u0000')) return ""
        val hadTrailingSlash = cleaned.length > 1 && cleaned.endsWith("/")
        cleaned = when {
            cleaned.startsWith("/") -> cleaned
            cleaned.startsWith("storage/") ||
                cleaned.startsWith("sdcard/") ||
                cleaned.startsWith("mnt/") ||
                cleaned.startsWith("data/") -> "/$cleaned"
            else -> "/storage/emulated/0/${cleaned.trimStart('/')}"
        }
        val segments = cleaned.split('/').filter { it.isNotEmpty() }
        if (segments.isEmpty() || segments.any { it == ".." || it == "." }) return ""
        val rebuilt = "/" + segments.joinToString("/")
        return if (hadTrailingSlash) "$rebuilt/" else rebuilt
    }

    /**
     * Converts standard GitHub repository/blob URLs to raw.githubusercontent.com URLs
     * so any GitHub Raw, Gist Raw, GitHub Pages, or HTTPS JSON URL works seamlessly as a server.
     */
    fun normalizeGitHubServerUrl(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        val blobRegex = Regex("^https?://github\\.com/([^/]+)/([^/]+)/blob/([^/]+)/(.+)$", RegexOption.IGNORE_CASE)
        val match = blobRegex.matchEntire(trimmed)
        if (match != null) {
            val (owner, repo, branch, path) = match.destructured
            return "https://raw.githubusercontent.com/$owner/$repo/$branch/$path"
        }
        return if (trimmed.startsWith("https://", ignoreCase = true) ||
            trimmed.startsWith("http://", ignoreCase = true)
        ) {
            trimmed
        } else {
            "https://$trimmed"
        }
    }

    fun normalizeLicenseKey(raw: String): String {
        return raw.trim().uppercase(Locale.US)
    }

    fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val bytes = digest.digest(input.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun isSha256Hex(candidate: String): Boolean {
        return candidate.length == 64 && candidate.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }
    }

    fun resolveKeyHash(rawOrHash: String): String {
        val trimmed = rawOrHash.trim()
        if (trimmed.isEmpty()) return ""
        return if (isSha256Hex(trimmed)) {
            trimmed.lowercase(Locale.US)
        } else {
            sha256Hex(normalizeLicenseKey(trimmed))
        }
    }

    fun isDefaultUserAccessKey(raw: String): Boolean {
        val normalized = normalizeLicenseKey(raw)
        if (normalized.isEmpty()) return false
        return sha256Hex(normalized) == DEFAULT_USER_ACCESS_KEY_HASH
    }

    fun isMasterAdminKey(raw: String): Boolean {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return false
        return if (isSha256Hex(trimmed)) {
            trimmed.equals(ADMIN_MASTER_KEY_HASH, ignoreCase = true)
        } else {
            sha256Hex(normalizeLicenseKey(trimmed)) == ADMIN_MASTER_KEY_HASH
        }
    }

    fun maskLicenseKey(rawKey: String): String {
        val clean = normalizeLicenseKey(rawKey)
        if (clean.length <= 8) return "APEX-****"
        val suffix = clean.takeLast(4)
        return "APEX-****-****-$suffix"
    }

    fun redactSensitiveTokens(raw: String): String {
        return raw
            .replace(Regex("APEX-[A-Z0-9]{4,}(?:-[A-Z0-9]{4,})*", RegexOption.IGNORE_CASE), "APEX-[REDACTED]")
            .replace(Regex("(?i)(key|token|secret|password|adminKey)\\s*[:=]\\s*[^\\s,;]+"), "$1=[REDACTED]")
            .replace(Regex("\\b[0-9a-fA-F]{64}\\b"), "[HASH_REDACTED]")
    }

    fun generateRandomLicenseKey(random: SecureRandom = SecureRandom()): String {
        val alphabet = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ"
        fun block(): String = (1..4)
            .map { alphabet[random.nextInt(alphabet.length)] }
            .joinToString("")
        return "APEX-${block()}-${block()}-${block()}"
    }

    fun formatDurationHms(totalSeconds: Long): String {
        val clamped = maxOf(0L, totalSeconds)
        val hours = clamped / 3600L
        val minutes = (clamped % 3600L) / 60L
        val seconds = clamped % 60L
        return String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
    }

    fun formatBannerCountdown(totalSeconds: Long): String {
        val clamped = maxOf(0L, totalSeconds)
        val hours = clamped / 3600L
        val minutes = (clamped % 3600L) / 60L
        val seconds = clamped % 60L
        return String.format(
            Locale.US,
            "%02d HOURS : %02d MINUTES : %02d SECONDS",
            hours,
            minutes,
            seconds
        )
    }

    fun formatTimestampDate(millis: Long): String {
        if (millis <= 0L) return "—"
        val sdf = SimpleDateFormat("dd MMM yyyy, hh:mm:ss a", Locale.US)
        return sdf.format(Date(millis))
    }

    fun formatShortDate(millis: Long): String {
        if (millis <= 0L) return "—"
        val sdf = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US)
        return sdf.format(Date(millis))
    }

    fun exportLicensesToCsv(records: List<LicenseKeyRecord>): String {
        val sb = StringBuilder()
        sb.appendLine("License Name,Masked Key,Status,Duration,Created Date,Expiration Date,Bound Devices,Device Limit")
        for (rec in records) {
            val safeName = rec.licenseName.ifBlank { "Standard License" }.replace("\"", "\"\"")
            val keyDisplay = rec.maskedKey.replace("\"", "\"\"")
            val status = rec.effectiveStatus()
            val duration = rec.durationLabel.replace("\"", "\"\"")
            val created = formatTimestampDate(rec.createdAtMillis).replace("\"", "\"\"")
            val expires = if (rec.expiresAtMillis > 0L) {
                formatTimestampDate(rec.expiresAtMillis).replace("\"", "\"\"")
            } else {
                "Upon Activation (${rec.durationLabel})".replace("\"", "\"\"")
            }
            val devices = rec.boundDeviceList().joinToString("; ").replace("\"", "\"\"")
            sb.appendLine("\"$safeName\",\"$keyDisplay\",\"$status\",\"$duration\",\"$created\",\"$expires\",\"$devices\",\"UNLIMITED\"")
        }
        return sb.toString()
    }
}

enum class LicenseDurationPreset(val label: String, val seconds: Long) {
    MIN_5("5 Minutes", 5 * 60L),
    MIN_15("15 Minutes", 15 * 60L),
    MIN_30("30 Minutes", 30 * 60L),
    HOUR_1("1 Hour", 3600L),
    HOUR_3("3 Hours", 3 * 3600L),
    HOUR_6("6 Hours", 6 * 3600L),
    HOUR_12("12 Hours", 12 * 3600L),
    HOUR_15("15 Hours", 15 * 3600L),
    HOUR_24("24 Hours", 24 * 3600L),
    DAY_1("1 Day", 1 * 86400L),
    DAY_3("3 Days", 3 * 86400L),
    DAY_7("7 Days", 7 * 86400L),
    DAY_15("15 Days", 15 * 86400L),
    DAY_30("30 Days", 30 * 86400L),
    DAY_90("90 Days", 90 * 86400L),
    DAY_180("180 Days", 180 * 86400L),
    DAY_365("365 Days", 365 * 86400L),
    LIFETIME("Lifetime", 3650 * 86400L),
    CUSTOM("Custom Duration", 3600L)
}

enum class CustomDurationUnit(val label: String, val multiplierSeconds: Long) {
    MINUTES("Minutes", 60L),
    HOURS("Hours", 3600L),
    DAYS("Days", 86400L)
}

enum class UidRequestStatus(val label: String) {
    PENDING("PENDING"),
    PROCESSING("PROCESSING"),
    COMPLETED("COMPLETED"),
    REJECTED("REJECTED");

    companion object {
        fun fromRaw(raw: String?): UidRequestStatus {
            return entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: PENDING
        }
    }
}

data class UidRequestRecord(
    val requestId: String = "",
    val uid: String = "",
    val deviceId: String = "",
    val status: String = UidRequestStatus.PENDING.label,
    val note: String = "",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    val statusEnum: UidRequestStatus
        get() = UidRequestStatus.fromRaw(status)

    val isActiveQueueItem: Boolean
        get() = statusEnum == UidRequestStatus.PENDING || statusEnum == UidRequestStatus.PROCESSING
}

data class SecurityLogRecord(
    val logId: String = "",
    val eventType: String = "",
    val severity: String = "INFO", // INFO, WARNING, CRITICAL
    val deviceId: String = "",
    val summary: String = "",
    val timestampMillis: Long = System.currentTimeMillis()
)

enum class DestinationPathMode(val label: String) {
    AUTO("AUTO"),
    EXACT_FILE("EXACT FILE"),
    FOLDER("FOLDER")
}

data class GlobalAppConfig(
    val configFileName: String = AdminConfig.DEFAULT_CONFIG_FILE_NAME,
    val configContent: String = AdminConfig.DEFAULT_CONFIG_JSON,
    val serverUrl: String = AdminConfig.DEFAULT_SERVER_URL,
    val configVersion: Long = 1L,
    val destinationPath: String = AdminConfig.DEFAULT_DESTINATION_PATH,
    val exactFilePathMode: Boolean = false,
    val deploymentEnabled: Boolean = true,
    val overlayEnabled: Boolean = true,
    val autoDeleteEnabled: Boolean = true,
    val minimumAppVersion: Int = 1,
    val latestAppVersion: Int = 3,
    val appVersionName: String = AdminConfig.CURRENT_APP_VERSION_NAME,
    val updateDescription: String = "APEX X DX BOSS — Free Fire India Cybersecurity Configuration & Shizuku Deployment Terminal.",
    val maintenanceMode: Boolean = false,
    val isAppLocked: Boolean = false,
    val commonAccessKeyHash: String = AdminConfig.DEFAULT_USER_ACCESS_KEY_HASH,
    val commonAccessKeyMasked: String = AdminConfig.DEFAULT_USER_ACCESS_KEY_MASKED,
    val deviceVerificationRequired: Boolean = true,
    val updateLink: String = AdminConfig.DEFAULT_TELEGRAM_URL,
    val apkDownloadUrl: String = "",
    val githubServerUrl: String = "",
    val backgroundVideoUrl: String = "",
    val backgroundVideoEnabled: Boolean = true,
    val autoLockEnabled: Boolean = true,
    val autoLockDurationHours: Int = AdminConfig.DEFAULT_AUTO_LOCK_DURATION_HOURS,
    val autoLockAtMillis: Long = 0L,
    val autoLockResetVersion: Long = 3L,
    val preferGitHubOverFirebase: Boolean = true,
    val lockWhenFirebaseDown: Boolean = false,
    val lockedDeviceIds: List<String> = emptyList(),
    val revokedKeyHashes: List<String> = emptyList(),
    val updatedAtMillis: Long = 0L
)

data class DeviceTrialStamp(
    val fingerprintHash: String,
    val versionCode: Int,
    val firstLaunchAtMillis: Long
)

data class LicenseKeyRecord(
    val keyId: String,
    val keyHash: String,
    val maskedKey: String,
    val plaintextKeyIfKnown: String = "",
    val licenseName: String = "",
    val status: String = "AVAILABLE", // AVAILABLE, ACTIVE, EXPIRED, DISABLED, REVOKED
    val durationSeconds: Long = 86400L,
    val durationLabel: String = "24 Hours",
    val activatedAtMillis: Long = 0L,
    val expiresAtMillis: Long = 0L,
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L,
    val createdBy: String = "ADMIN",
    val deviceId: String = "",
    val deviceLimit: Int = 0, // 0 = Unlimited devices per key
    val autoDeleteEnabled: Boolean = true,
    val revokedAtMillis: Long = 0L
) {
    fun boundDeviceList(): List<String> = deviceId
        .split(",")
        .map { it.trim() }
        .filter { it.isNotEmpty() }

    fun effectiveStatus(nowServerMillis: Long = System.currentTimeMillis()): String {
        val upper = status.uppercase(Locale.US)
        if (upper == "REVOKED") return "REVOKED"
        if (upper == "DISABLED") return "DISABLED"
        if (upper == "EXPIRED" || isExpiredNow(nowServerMillis)) return "EXPIRED"
        if (upper == "ACTIVE") return "ACTIVE"
        return "AVAILABLE"
    }

    fun computeRemainingSeconds(nowServerMillis: Long = System.currentTimeMillis()): Long {
        val eff = effectiveStatus(nowServerMillis)
        if (eff == "REVOKED" || eff == "EXPIRED" || eff == "DISABLED") {
            return 0L
        }
        if (eff == "AVAILABLE" || expiresAtMillis <= 0L) {
            return durationSeconds
        }
        return maxOf(0L, (expiresAtMillis - nowServerMillis) / 1000L)
    }

    fun isExpiredNow(nowServerMillis: Long = System.currentTimeMillis()): Boolean {
        if (status.equals("EXPIRED", ignoreCase = true)) return true
        if (status.equals("ACTIVE", ignoreCase = true) && expiresAtMillis > 0L) {
            return nowServerMillis >= expiresAtMillis
        }
        return false
    }
}

sealed class AccessKeyValidationResult {
    data class Success(val keyHash: String, val maskedKey: String) : AccessKeyValidationResult()
    data object InvalidKey : AccessKeyValidationResult()
    data class AppLocked(val message: String) : AccessKeyValidationResult()
    data class DeviceRevoked(val reason: String = "Device access revoked by administrator") : AccessKeyValidationResult()
    data class ConnectionError(val message: String) : AccessKeyValidationResult()
}

data class CommonKeySessionRecord(
    val accessKeyMasked: String = AdminConfig.DEFAULT_USER_ACCESS_KEY_MASKED,
    val isValidated: Boolean = true,
    val validatedAtMillis: Long = System.currentTimeMillis(),
    val deviceId: String = ""
)

data class FirebaseUsageStats(
    val todayReads: Long = 0L,
    val todayWrites: Long = 0L,
    val todayDeletes: Long = 0L,
    val monthlyReads: Long = 0L,
    val monthlyWrites: Long = 0L,
    val currentPlan: String = "FREE (Spark Tier)",
    val usageStatus: String = "OPTIMIZED (MINIMAL FOOTPRINT)",
    val dailyReadLimit: Long = 50_000L,
    val dailyWriteLimit: Long = 20_000L,
    val dailyDeleteLimit: Long = 20_000L,
    val storedDataStatus: String = "USAGE DATA AVAILABLE IN FIREBASE CONSOLE",
    val authActivityStatus: String = "ON-DEMAND (SESSION CACHED)",
    val cloudFunctionsStatus: String = "NONE CONFIGURED"
)

sealed class LicenseActivationResult {
    data class Activated(val record: LicenseKeyRecord, val serverTimeMillis: Long) : LicenseActivationResult()
    data class InvalidOrNotFound(val message: String) : LicenseActivationResult()
    data class Expired(val record: LicenseKeyRecord) : LicenseActivationResult()
    data class Disabled(val record: LicenseKeyRecord) : LicenseActivationResult()
    data class Revoked(val record: LicenseKeyRecord) : LicenseActivationResult()
    data class BoundToAnotherDevice(val boundDeviceId: String) : LicenseActivationResult()
    data class Error(val message: String) : LicenseActivationResult()
}

data class ManagedDeviceRecord(
    val deviceId: String,
    val deviceName: String,
    val deviceModel: String,
    val appVersion: String = "1.0 (1)",
    val licenseStatus: String = "VERIFIED",
    val licenseId: String = "COMMON_KEY",
    val remainingSeconds: Long = 0L,
    val isLocked: Boolean = false,
    val deploymentEnabled: Boolean = true,
    val deploymentStatus: String = "IDLE",
    val shizukuStatus: String = "REQUIRED",
    val configVersion: Long = 1L,
    val isOnline: Boolean = true,
    val boundAtMillis: Long = 0L,
    val lastSeenMillis: Long = 0L,
    val lastDeploymentTimeMillis: Long = 0L,
    val cleanupStatus: String = "NONE",
    val cleanupTimestampMillis: Long = 0L,
    val lastError: String = ""
) {
    fun isActivelyOnline(nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (!isOnline) return false
        if (lastSeenMillis <= 0L) return true
        return (nowMillis - lastSeenMillis) <= AdminConfig.ONLINE_TIMEOUT_MILLIS
    }
}

data class CloudDeploymentLog(
    val logId: String = "",
    val deviceId: String = "",
    val licenseId: String = "",
    val operation: String = "",
    val destinationPath: String = "",
    val fileName: String = AdminConfig.DEFAULT_CONFIG_FILE_NAME,
    val checksum: String = "",
    val status: String = "SUCCESS",
    val timestampMillis: Long = System.currentTimeMillis(),
    val errorMessage: String = ""
)

data class AdminDashboardStats(
    val totalRegisteredUsers: Int = 0,
    val activeUsersCount: Int = 0,
    val blockedUsersCount: Int = 0,
    val totalGeneratedKeys: Int = 0,
    val activeKeysCount: Int = 0,
    val availableKeysCount: Int = 0,
    val expiredKeysCount: Int = 0,
    val disabledKeysCount: Int = 0,
    val revokedKeysCount: Int = 0,
    val totalUidRequests: Int = 0,
    val pendingUidRequests: Int = 0,
    val processingUidRequests: Int = 0,
    val completedUidRequests: Int = 0,
    val rejectedUidRequests: Int = 0,
    val connectedDevicesCount: Int = 0,
    val verifiedDevicesCount: Int = 0,
    val currentlyActiveOnlineDevices: Int = 0,
    val offlineDevicesCount: Int = 0,
    val successfulDeploymentsCount: Int = 0,
    val failedDeploymentsCount: Int = 0,
    val pendingFileCleanupsCount: Int = 0,
    val isAppLocked: Boolean = false,
    val commonAccessKeyMasked: String = AdminConfig.DEFAULT_USER_ACCESS_KEY_MASKED,
    val authorizedDevicesCount: Int = 0,
    val firebaseUsageStats: FirebaseUsageStats = FirebaseUsageStats()
)

sealed class FirebaseKeyVerificationResult {
    data class Verified(val adminKeyHash: String, val boundDeviceId: String = "") : FirebaseKeyVerificationResult()
    data object InvalidKey : FirebaseKeyVerificationResult()
    data object DeviceAlreadyBound : FirebaseKeyVerificationResult()
    data class Error(val message: String) : FirebaseKeyVerificationResult()
}

data class AdminClaimState(
    val isKeyConfigured: Boolean = false,
    val boundDeviceId: String = ""
) {
    val isClaimedByAnyDevice: Boolean
        get() = boundDeviceId.isNotBlank()

    fun isBoundToThisDevice(localDeviceId: String): Boolean =
        boundDeviceId.isNotBlank() && boundDeviceId == localDeviceId

    fun isClaimedByAnotherDevice(localDeviceId: String): Boolean =
        boundDeviceId.isNotBlank() && boundDeviceId != localDeviceId
}

data class AppControlState(
    val isWipedAndLocked: Boolean = false,
    val wipeCommandVersion: Long = 0L,
    val lockTitle: String = AdminConfig.DEFAULT_LOCK_TITLE,
    val lockMessage: String = AdminConfig.DEFAULT_LOCK_MESSAGE,
    val telegramUrl: String = AdminConfig.DEFAULT_TELEGRAM_URL,
    val telegramButtonText: String = AdminConfig.DEFAULT_BUTTON_TEXT,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

data class DevicePresenceRecord(
    val deviceId: String,
    val deviceName: String,
    val androidVersion: String,
    val isOnlineFlag: Boolean,
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L
) {
    fun isActivelyOnline(nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (!isOnlineFlag) return false
        if (updatedAtMillis <= 0L) return true
        val elapsed = nowMillis - updatedAtMillis
        return elapsed <= AdminConfig.ONLINE_TIMEOUT_MILLIS
    }
}

data class DevicePresenceItemUi(
    val deviceId: String,
    val shortDeviceId: String,
    val deviceName: String,
    val androidVersion: String,
    val isOnline: Boolean,
    val lastSeenRelative: String,
    val isCurrentAdminDevice: Boolean = false
)

data class DevicePresenceSummary(
    val activeOnlineCount: Int = 0,
    val offlineCount: Int = 0,
    val totalDevices: Int = 0,
    val devices: List<DevicePresenceItemUi> = emptyList()
) {
    companion object {
        fun fromRecords(
            records: List<DevicePresenceRecord>,
            localDeviceId: String,
            nowMillis: Long = System.currentTimeMillis()
        ): DevicePresenceSummary {
            val items = records.map { rec ->
                val online = rec.isActivelyOnline(nowMillis)
                val relative = if (online) {
                    "Active now"
                } else {
                    formatRelativeTime(rec.updatedAtMillis, nowMillis)
                }
                DevicePresenceItemUi(
                    deviceId = rec.deviceId,
                    shortDeviceId = rec.deviceId.take(12),
                    deviceName = rec.deviceName.ifBlank { "Android Device" },
                    androidVersion = rec.androidVersion.ifBlank { "Android" },
                    isOnline = online,
                    lastSeenRelative = relative,
                    isCurrentAdminDevice = rec.deviceId == localDeviceId
                )
            }.sortedWith(
                compareByDescending<DevicePresenceItemUi> { it.isOnline }
                    .thenByDescending { it.isCurrentAdminDevice }
                    .thenBy { it.deviceName.lowercase() }
            )

            val onlineCount = items.count { it.isOnline }
            val offlineCount = items.size - onlineCount
            return DevicePresenceSummary(
                activeOnlineCount = onlineCount,
                offlineCount = offlineCount,
                totalDevices = items.size,
                devices = items
            )
        }

        fun formatRelativeTime(timestampMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
            if (timestampMillis <= 0L) return "Offline"
            val diffSec = maxOf(0L, (nowMillis - timestampMillis) / 1000L)
            return when {
                diffSec < 60L -> "${diffSec}s ago"
                diffSec < 3600L -> "${diffSec / 60L}m ago"
                diffSec < 86400L -> "${diffSec / 3600L}h ago"
                else -> "${diffSec / 86400L}d ago"
            }
        }
    }
}

data class CollectionDiagnosticResult(
    val collectionName: String,
    val connectionStatus: String,
    val readStatus: String,
    val writeStatus: String,
    val errorCode: String,
    val errorDescription: String
)

data class FirebaseDiagnosticsState(
    val isInitialized: Boolean = true,
    val projectId: String = "gen-lang-client-0646747372",
    val applicationId: String = "com.aistudio.apexfilemanager.kxzqpm",
    val databaseId: String = "ai-studio-android-d5553509-fa12-4d75-9f4a-847d4e9d392f",
    val authStatus: String = "INITIALIZED",
    val authenticatedUid: String = "UNAUTHENTICATED",
    val authProvider: String = "NONE",
    val authEmail: String = "N/A",
    val isUserSignedIn: Boolean = false,
    val isAdminAuthorized: Boolean = false,
    val adminRoleLabel: String = "CLIENT_DEVICE",
    val sha1Fingerprint: String = "E5:D6:D4:C8:18:6A:8B:E7:C5:91:B9:DC:44:B7:63:57:1F:BF:F6:17",
    val sha256Fingerprint: String = "0A:3B:5A:67:BA:10:BA:7F:B7:A5:69:9B:62:21:A2:F2:0E:A1:44:48:6D:D0:69:93:91:00:99:E0:07:F9:07:14",
    val certificateType: String = "Debug (androiddebugkey / debug.keystore)",
    val sha1CollisionStatus: String = "OAUTH WEB CLIENT ACTIVE (PRESERVED)",
    val sha1Details: String = "Existing OAuth2 client preserved. Web Client ID 1020592943970-ub5lfv5vol098in7lfns4sc2kt0mc0o5.apps.googleusercontent.com is provisioned in google-services.json for Google Sign-In with Credential Manager without requiring SHA-1 registration.",
    val packageNameValidation: String = "MATCH (com.aistudio.apexfilemanager.kxzqpm)",
    val lastTestTimestampMillis: Long = 0L,
    val collectionResults: List<CollectionDiagnosticResult> = emptyList()
)
