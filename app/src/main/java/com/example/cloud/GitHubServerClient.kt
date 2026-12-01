package com.example.cloud

import android.util.Base64
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

data class GitHubRemotePayload(
    val sourceUrl: String,
    val appVersionName: String? = null,
    val serverUrl: String? = null,
    val destinationPath: String? = null,
    val exactFilePathMode: Boolean? = null,
    val deploymentEnabled: Boolean? = null,
    val overlayEnabled: Boolean? = null,
    val autoDeleteEnabled: Boolean? = null,
    val isAppLocked: Boolean? = null,
    val maintenanceMode: Boolean? = null,
    val autoLockEnabled: Boolean? = null,
    val autoLockDurationHours: Int? = null,
    val updateLink: String? = null,
    val apkDownloadUrl: String? = null,
    val backgroundVideoUrl: String? = null,
    val backgroundVideoEnabled: Boolean? = null,
    val lockTitle: String? = null,
    val lockMessage: String? = null,
    val telegramButtonText: String? = null,
    val minimumAppVersion: Int? = null,
    val latestAppVersion: Int? = null,
    val updateDescription: String? = null,
    val commonAccessKeyHash: String? = null,
    val preferGitHubOverFirebase: Boolean? = null,
    val lockWhenFirebaseDown: Boolean? = null,
    val lockedDeviceIds: List<String>? = null,
    val revokedKeyHashes: List<String>? = null,
    val fetchedAtMillis: Long = System.currentTimeMillis()
)

object GitHubServerClient {
    private const val CONNECT_TIMEOUT_MS = 6_000
    private const val READ_TIMEOUT_MS = 6_000
    private const val MAX_BODY_BYTES = 256 * 1024

    fun parsePayloadJson(sourceUrl: String, bodyText: String): GitHubRemotePayload {
        val trimmedBody = bodyText.trim()
        if (!trimmedBody.startsWith("{")) {
            val gradleVersionMatch = Regex("""versionName\s*=?\s*["']([0-9]+(?:\.[0-9]+)*)["']""")
                .find(trimmedBody)
                ?.groupValues
                ?.getOrNull(1)
            val gradleCodeMatch = Regex("""versionCode\s*=?\s*([0-9]+)""")
                .find(trimmedBody)
                ?.groupValues
                ?.getOrNull(1)
                ?.toIntOrNull()
            val plainVersionMatch = Regex("""^v?([0-9]+\.[0-9]+(?:\.[0-9]+)*)$""", RegexOption.IGNORE_CASE)
                .find(trimmedBody.lines().firstOrNull()?.trim().orEmpty())
                ?.groupValues
                ?.getOrNull(1)
            val resolvedVer = gradleVersionMatch ?: plainVersionMatch
            if (!resolvedVer.isNullOrBlank()) {
                return GitHubRemotePayload(
                    sourceUrl = sourceUrl,
                    appVersionName = resolvedVer,
                    updateLink = AdminConfig.DEFAULT_TELEGRAM_URL,
                    minimumAppVersion = gradleCodeMatch,
                    latestAppVersion = gradleCodeMatch
                )
            }
        }
        val json = JSONObject(trimmedBody)

        fun optNonBlank(vararg keys: String): String? {
            for (key in keys) {
                if (json.has(key) && !json.isNull(key)) {
                    val v = json.optString(key, "").trim()
                    if (v.isNotEmpty()) return v
                }
            }
            return null
        }

        fun optBooleanOrNull(key: String): Boolean? {
            return if (json.has(key) && !json.isNull(key)) json.optBoolean(key) else null
        }

        fun optIntOrNull(key: String): Int? {
            if (!json.has(key) || json.isNull(key)) return null
            val rawStr = json.optString(key, "").trim()
            if (rawStr.contains('.')) return null
            return json.optInt(key, -1).takeIf { it > 0 }
        }

        fun optStringListOrNull(key: String): List<String>? {
            if (!json.has(key) || json.isNull(key)) return null
            val arr = json.optJSONArray(key)
            if (arr != null) {
                return (0 until arr.length())
                    .mapNotNull { idx -> arr.optString(idx, "").trim().takeIf { it.isNotEmpty() } }
            }
            val str = json.optString(key, "").trim()
            return if (str.isEmpty()) emptyList() else str.split(',').map { it.trim() }.filter { it.isNotEmpty() }
        }

        val explicitVersionName = optNonBlank(
            "version",
            "appVersion",
            "appVersionName",
            "versionName",
            "latestVersion",
            "minimumVersion",
            "updateVersion"
        ) ?: optNonBlank("minimumAppVersion", "latestAppVersion")?.takeIf { it.contains('.') }

        val rawDest = optNonBlank("destinationPath", "filePath", "path")
        val cleanDest = rawDest?.let { AdminConfig.normalizeDestinationPathInput(it) }?.takeIf { it.isNotEmpty() }
        val rawKeyHash = optNonBlank("commonAccessKeyHash", "accessKeyHash")?.takeIf { AdminConfig.isSha256Hex(it) }
        val rawTgLink = optNonBlank(
            "updateLink",
            "channelLink",
            "channelUpdateLink",
            "telegramUrl",
            "telegramChannelUrl"
        )?.let { link ->
            if (AdminConfig.isLegacyOrEmptyTelegramUrl(link)) AdminConfig.DEFAULT_TELEGRAM_URL else link
        }

        val rawVideoUrl = optNonBlank("backgroundVideoUrl", "videoUrl", "bgVideoUrl")
            ?.let { AdminConfig.normalizeGitHubServerUrl(it) }
            ?.takeIf { it.isNotEmpty() }

        return GitHubRemotePayload(
            sourceUrl = sourceUrl,
            appVersionName = explicitVersionName,
            serverUrl = optNonBlank("serverUrl"),
            destinationPath = cleanDest,
            exactFilePathMode = optBooleanOrNull("exactFilePathMode"),
            deploymentEnabled = optBooleanOrNull("deploymentEnabled"),
            overlayEnabled = optBooleanOrNull("overlayEnabled"),
            autoDeleteEnabled = optBooleanOrNull("autoDeleteEnabled"),
            isAppLocked = optBooleanOrNull("isAppLocked"),
            maintenanceMode = optBooleanOrNull("maintenanceMode"),
            autoLockEnabled = optBooleanOrNull("autoLockEnabled"),
            autoLockDurationHours = optIntOrNull("autoLockDurationHours")?.coerceIn(1, 720),
            updateLink = rawTgLink,
            apkDownloadUrl = optNonBlank("apkDownloadUrl", "downloadUrl"),
            backgroundVideoUrl = rawVideoUrl,
            backgroundVideoEnabled = optBooleanOrNull("backgroundVideoEnabled"),
            lockTitle = optNonBlank("lockTitle"),
            lockMessage = optNonBlank("lockMessage"),
            telegramButtonText = optNonBlank("telegramButtonText"),
            minimumAppVersion = optIntOrNull("minimumAppVersion"),
            latestAppVersion = optIntOrNull("latestAppVersion"),
            updateDescription = optNonBlank("updateDescription"),
            commonAccessKeyHash = rawKeyHash,
            preferGitHubOverFirebase = optBooleanOrNull("preferGitHubOverFirebase"),
            lockWhenFirebaseDown = optBooleanOrNull("lockWhenFirebaseDown"),
            lockedDeviceIds = optStringListOrNull("lockedDeviceIds"),
            revokedKeyHashes = optStringListOrNull("revokedKeyHashes")
                ?.mapNotNull { raw -> AdminConfig.resolveKeyHash(raw).takeIf { AdminConfig.isSha256Hex(it) } }
        )
    }

    suspend fun fetchRemoteConfig(rawUrl: String): Result<GitHubRemotePayload> = withContext(Dispatchers.IO) {
        val normalizedUrl = AdminConfig.normalizeGitHubServerUrl(rawUrl)
        if (normalizedUrl.isBlank() || !normalizedUrl.startsWith("https://", ignoreCase = true)) {
            return@withContext Result.failure(
                IllegalArgumentException("GitHub Server URL must be a valid HTTPS link (e.g. https://raw.githubusercontent.com/...).")
            )
        }

        var conn: HttpURLConnection? = null
        try {
            val separator = if (normalizedUrl.contains("?")) "&" else "?"
            val cacheBustedUrl = "$normalizedUrl${separator}t=${System.currentTimeMillis()}"
            val url = URL(cacheBustedUrl)
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                useCaches = false
                setRequestProperty("Accept", "application/json, text/plain")
                setRequestProperty("Cache-Control", "no-cache, no-store, must-revalidate")
                setRequestProperty("Pragma", "no-cache")
                setRequestProperty("User-Agent", "APEX-X-DX-BOSS-Client/1.0")
            }

            val code = conn.responseCode
            if (code !in 200..299) {
                return@withContext Result.failure(
                    IllegalStateException("GitHub server returned HTTP $code.")
                )
            }

            val bodyText = conn.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
                val buffer = CharArray(4096)
                val sb = StringBuilder()
                var read: Int
                while (reader.read(buffer).also { read = it } != -1) {
                    if (sb.length + read > MAX_BODY_BYTES) {
                        sb.appendRange(buffer, 0, MAX_BODY_BYTES - sb.length)
                        break
                    }
                    sb.append(buffer, 0, read)
                }
                sb.toString().trim()
            }

            if (bodyText.isEmpty()) {
                return@withContext Result.failure(IllegalStateException("GitHub server returned empty response."))
            }

            Result.success(parsePayloadJson(normalizedUrl, bodyText))
        } catch (t: Throwable) {
            Result.failure(t)
        } finally {
            try {
                conn?.disconnect()
            } catch (_: Throwable) {
            }
        }
    }

    fun normalizeRepoSlug(rawRepoInput: String): String {
        val trimmed = rawRepoInput.trim()
            .removePrefix("https://github.com/")
            .removePrefix("http://github.com/")
            .removeSuffix(".git")
            .trim('/')
        val parts = trimmed.split('/').filter { it.isNotBlank() }
        return if (parts.size >= 2) "${parts[0]}/${parts[1]}" else ""
    }

    fun buildRawUrl(repoInput: String, branch: String, filePath: String): String {
        val slug = normalizeRepoSlug(repoInput)
        if (slug.isEmpty()) return ""
        val cleanBranch = branch.trim().ifEmpty { "main" }
        val cleanPath = filePath.trim().trimStart('/').ifEmpty { "config.json" }
        return "https://raw.githubusercontent.com/$slug/$cleanBranch/$cleanPath"
    }

    /**
     * Pushes the 99% GitHub remote configuration JSON directly to the administrator's GitHub repository
     * using the GitHub Contents REST API. Token is passed per-call from secure local input and never logged.
     */
    suspend fun pushRemoteConfigToGitHub(
        repoOwnerSlashName: String,
        branch: String,
        filePath: String,
        githubPatToken: String,
        jsonContent: String
    ): Result<String> = pushBinaryFileToGitHub(
        repoOwnerSlashName = repoOwnerSlashName,
        branch = branch,
        filePath = filePath.trim().trimStart('/').ifEmpty { "config.json" },
        githubPatToken = githubPatToken,
        bytes = jsonContent.toByteArray(Charsets.UTF_8),
        commitMessage = "Update APEX X DX BOSS 99% remote config"
    )

    suspend fun pushBinaryFileToGitHub(
        repoOwnerSlashName: String,
        branch: String,
        filePath: String,
        githubPatToken: String,
        bytes: ByteArray,
        commitMessage: String = "Upload APEX X DX BOSS asset to GitHub"
    ): Result<String> = withContext(Dispatchers.IO) {
        val slug = normalizeRepoSlug(repoOwnerSlashName)
        if (slug.isEmpty()) {
            return@withContext Result.failure(
                IllegalArgumentException("Enter GitHub repository as owner/repo or https://github.com/owner/repo.")
            )
        }
        val cleanToken = githubPatToken.trim()
        if (cleanToken.length < 10) {
            return@withContext Result.failure(
                IllegalArgumentException("Enter a valid GitHub Personal Access Token with repo contents write access.")
            )
        }
        val cleanBranch = branch.trim().ifEmpty { "main" }
        val cleanPath = filePath.trim().trimStart('/').ifEmpty { "config.json" }
        val apiEndpoint = "https://api.github.com/repos/$slug/contents/$cleanPath"

        var getConn: HttpURLConnection? = null
        var putConn: HttpURLConnection? = null
        try {
            // 1. Check existing file SHA (if it already exists)
            var existingSha: String? = null
            getConn = (URL("$apiEndpoint?ref=$cleanBranch").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("Authorization", "Bearer $cleanToken")
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
                setRequestProperty("User-Agent", "APEX-X-DX-BOSS-Admin/1.0")
            }
            val getCode = getConn.responseCode
            if (getCode == 200) {
                val respText = getConn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                existingSha = JSONObject(respText).optString("sha", "").trim().takeIf { it.isNotEmpty() }
            } else if (getCode != 404) {
                val errBody = getConn.errorStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                return@withContext Result.failure(
                    IllegalStateException("GitHub lookup failed (HTTP $getCode): ${errBody.take(160)}")
                )
            }

            // 2. PUT updated base64 content
            val encodedContent = Base64.encodeToString(bytes, Base64.NO_WRAP)
            val putBody = JSONObject().apply {
                put("message", commitMessage)
                put("content", encodedContent)
                put("branch", cleanBranch)
                if (!existingSha.isNullOrBlank()) {
                    put("sha", existingSha)
                }
            }.toString()

            putConn = (URL(apiEndpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "PUT"
                doOutput = true
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("Authorization", "Bearer $cleanToken")
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("User-Agent", "APEX-X-DX-BOSS-Admin/1.0")
            }
            putConn.outputStream.use { os ->
                os.write(putBody.toByteArray(Charsets.UTF_8))
                os.flush()
            }
            val putCode = putConn.responseCode
            if (putCode !in 200..299) {
                val errBody = putConn.errorStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                return@withContext Result.failure(
                    IllegalStateException("GitHub push failed (HTTP $putCode): ${errBody.take(180)}")
                )
            }

            val rawUrl = buildRawUrl(slug, cleanBranch, cleanPath)
            Result.success(rawUrl)
        } catch (t: Throwable) {
            Result.failure(t)
        } finally {
            try {
                getConn?.disconnect()
            } catch (_: Throwable) {
            }
            try {
                putConn?.disconnect()
            } catch (_: Throwable) {
            }
        }
    }

    fun buildGitHubTemplateJson(
        config: GlobalAppConfig,
        controlState: AppControlState
    ): String {
        val resolvedTelegram = if (AdminConfig.isLegacyOrEmptyTelegramUrl(config.updateLink)) {
            AdminConfig.DEFAULT_TELEGRAM_URL
        } else {
            config.updateLink
        }
        val cleanVersionName = config.appVersionName.trim().ifEmpty { AdminConfig.CURRENT_APP_VERSION_NAME }
        return JSONObject().apply {
            put("version", cleanVersionName)
            put("appVersion", cleanVersionName)
            put("updateLink", resolvedTelegram)
            put("channelLink", resolvedTelegram)
            put("apkDownloadUrl", config.apkDownloadUrl)
            put("serverUrl", config.serverUrl.ifBlank { AdminConfig.DEFAULT_SERVER_URL })
            put("destinationPath", config.destinationPath.ifBlank { AdminConfig.DEFAULT_DESTINATION_PATH })
            put("exactFilePathMode", config.exactFilePathMode)
            put("deploymentEnabled", config.deploymentEnabled)
            put("overlayEnabled", config.overlayEnabled)
            put("autoDeleteEnabled", config.autoDeleteEnabled)
            put("isAppLocked", controlState.isWipedAndLocked || config.isAppLocked)
            put("maintenanceMode", config.maintenanceMode)
            put("autoLockEnabled", config.autoLockEnabled)
            put("autoLockDurationHours", config.autoLockDurationHours.coerceAtLeast(1))
            put("minimumAppVersion", config.minimumAppVersion.coerceAtLeast(1))
            put("latestAppVersion", config.latestAppVersion.coerceAtLeast(2))
            put("backgroundVideoUrl", config.backgroundVideoUrl)
            put("backgroundVideoEnabled", config.backgroundVideoEnabled)
            put("lockTitle", controlState.lockTitle.ifBlank { AdminConfig.DEFAULT_LOCK_TITLE })
            put("lockMessage", controlState.lockMessage.ifBlank { AdminConfig.DEFAULT_LOCK_MESSAGE })
            put("telegramButtonText", controlState.telegramButtonText.ifBlank { AdminConfig.DEFAULT_BUTTON_TEXT })
            put("updateDescription", config.updateDescription)
            put("commonAccessKeyHash", config.commonAccessKeyHash)
            put("preferGitHubOverFirebase", config.preferGitHubOverFirebase)
            put("lockWhenFirebaseDown", config.lockWhenFirebaseDown)
            put("lockedDeviceIds", org.json.JSONArray(config.lockedDeviceIds))
            put("revokedKeyHashes", org.json.JSONArray(config.revokedKeyHashes))
        }.toString(2)
    }
}
