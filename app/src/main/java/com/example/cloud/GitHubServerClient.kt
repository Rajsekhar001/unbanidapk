package com.example.cloud

import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

data class GitHubRemotePayload(
    val sourceUrl: String,
    val serverUrl: String? = null,
    val destinationPath: String? = null,
    val exactFilePathMode: Boolean? = null,
    val deploymentEnabled: Boolean? = null,
    val overlayEnabled: Boolean? = null,
    val isAppLocked: Boolean? = null,
    val maintenanceMode: Boolean? = null,
    val updateLink: String? = null,
    val lockTitle: String? = null,
    val lockMessage: String? = null,
    val telegramButtonText: String? = null,
    val latestAppVersion: Int? = null,
    val updateDescription: String? = null,
    val commonAccessKeyHash: String? = null,
    val fetchedAtMillis: Long = System.currentTimeMillis()
)

object GitHubServerClient {
    private const val CONNECT_TIMEOUT_MS = 6_000
    private const val READ_TIMEOUT_MS = 6_000
    private const val MAX_BODY_BYTES = 256 * 1024

    suspend fun fetchRemoteConfig(rawUrl: String): Result<GitHubRemotePayload> = withContext(Dispatchers.IO) {
        val normalizedUrl = AdminConfig.normalizeGitHubServerUrl(rawUrl)
        if (normalizedUrl.isBlank() || !normalizedUrl.startsWith("https://", ignoreCase = true)) {
            return@withContext Result.failure(
                IllegalArgumentException("GitHub Server URL must be a valid HTTPS link (e.g. https://raw.githubusercontent.com/...).")
            )
        }

        var conn: HttpURLConnection? = null
        try {
            val url = URL(normalizedUrl)
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("Accept", "application/json, text/plain")
                setRequestProperty("Cache-Control", "no-cache")
                setRequestProperty("User-Agent", "APEX-UNBAN-Client/1.0")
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

            val json = JSONObject(bodyText)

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

            val rawDest = optNonBlank("destinationPath", "filePath", "path")
            val cleanDest = rawDest?.let { AdminConfig.normalizeDestinationPathInput(it) }?.takeIf { it.isNotEmpty() }
            val rawKeyHash = optNonBlank("commonAccessKeyHash", "accessKeyHash")?.takeIf { AdminConfig.isSha256Hex(it) }

            Result.success(
                GitHubRemotePayload(
                    sourceUrl = normalizedUrl,
                    serverUrl = optNonBlank("serverUrl"),
                    destinationPath = cleanDest,
                    exactFilePathMode = optBooleanOrNull("exactFilePathMode"),
                    deploymentEnabled = optBooleanOrNull("deploymentEnabled"),
                    overlayEnabled = optBooleanOrNull("overlayEnabled"),
                    isAppLocked = optBooleanOrNull("isAppLocked"),
                    maintenanceMode = optBooleanOrNull("maintenanceMode"),
                    updateLink = optNonBlank("updateLink", "telegramUrl"),
                    lockTitle = optNonBlank("lockTitle"),
                    lockMessage = optNonBlank("lockMessage"),
                    telegramButtonText = optNonBlank("telegramButtonText"),
                    latestAppVersion = if (json.has("latestAppVersion") && !json.isNull("latestAppVersion")) {
                        json.optInt("latestAppVersion", 1).coerceAtLeast(1)
                    } else null,
                    updateDescription = optNonBlank("updateDescription"),
                    commonAccessKeyHash = rawKeyHash
                )
            )
        } catch (t: Throwable) {
            Result.failure(t)
        } finally {
            try {
                conn?.disconnect()
            } catch (_: Throwable) {
            }
        }
    }

    fun buildGitHubTemplateJson(
        config: GlobalAppConfig,
        controlState: AppControlState
    ): String {
        return JSONObject().apply {
            put("serverUrl", config.serverUrl.ifBlank { AdminConfig.DEFAULT_SERVER_URL })
            put("destinationPath", config.destinationPath.ifBlank { AdminConfig.DEFAULT_DESTINATION_PATH })
            put("exactFilePathMode", config.exactFilePathMode)
            put("deploymentEnabled", config.deploymentEnabled)
            put("overlayEnabled", config.overlayEnabled)
            put("isAppLocked", controlState.isWipedAndLocked || config.isAppLocked)
            put("maintenanceMode", config.maintenanceMode)
            put("updateLink", config.updateLink.ifBlank { AdminConfig.DEFAULT_TELEGRAM_URL })
            put("lockTitle", controlState.lockTitle.ifBlank { AdminConfig.DEFAULT_LOCK_TITLE })
            put("lockMessage", controlState.lockMessage.ifBlank { AdminConfig.DEFAULT_LOCK_MESSAGE })
            put("latestAppVersion", config.latestAppVersion)
            put("updateDescription", config.updateDescription)
            put("commonAccessKeyHash", config.commonAccessKeyHash)
        }.toString(2)
    }
}
