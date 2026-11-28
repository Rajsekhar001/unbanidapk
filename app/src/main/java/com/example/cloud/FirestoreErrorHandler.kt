package com.example.cloud

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType {
    CREATE,
    UPDATE,
    DELETE,
    LIST,
    GET,
    WRITE
}

/**
 * Global coordinator for tracking Firestore quota exhaustion and rate limiting.
 * When daily quota limits are exceeded on the free Spark plan, non-critical background
 * operations and presence sync back off gracefully.
 */
object FirestoreQuotaManager {
    @Volatile
    var isQuotaExhausted: Boolean = false
        private set

    @Volatile
    var quotaExhaustedTimestamp: Long = 0L
        private set

    fun markQuotaExhausted() {
        isQuotaExhausted = true
        quotaExhaustedTimestamp = System.currentTimeMillis()
    }

    fun shouldThrottleOperation(): Boolean {
        if (!isQuotaExhausted) return false
        val elapsed = System.currentTimeMillis() - quotaExhaustedTimestamp
        if (elapsed > 180_000L) { // 3-minute backoff before retrying
            isQuotaExhausted = false
            return false
        }
        return true
    }
}

/**
 * Safely logs Firestore operations and diagnostic information without throwing exceptions.
 * Permission denied errors ("Missing or insufficient permissions") are logged to
 * Log.e("FirestoreError") with structured JSON for security rule diagnostics.
 *
 * Quota exhaustion (RESOURCE_EXHAUSTED) and network disconnects are handled gracefully
 * as warnings without causing fatal crash reports or corrupting UI state.
 */
fun handleFirestoreError(
    error: Throwable,
    operationType: OperationType,
    path: String?
) {
    try {
        val isQuotaError = error.message?.contains("RESOURCE_EXHAUSTED", ignoreCase = true) == true ||
            error.message?.contains("Quota exceeded", ignoreCase = true) == true ||
            (error is FirebaseFirestoreException && error.code == FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED)

        if (isQuotaError) {
            FirestoreQuotaManager.markQuotaExhausted()
            Log.w(
                "FirestoreQuota",
                "Firestore quota limit reached for operation=${operationType.name.lowercase()} path=$path: ${error.message}"
            )
            return
        }

        val isNetworkOrUnavailable = error.message?.contains("UNAVAILABLE", ignoreCase = true) == true ||
            error.message?.contains("DEADLINE_EXCEEDED", ignoreCase = true) == true ||
            (error is FirebaseFirestoreException && (
                error.code == FirebaseFirestoreException.Code.UNAVAILABLE ||
                error.code == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED
            ))

        if (isNetworkOrUnavailable) {
            Log.w(
                "FirestoreNetwork",
                "Firestore offline or network unavailable for operation=${operationType.name.lowercase()} path=$path: ${error.message}"
            )
            return
        }

        val currentUser = try {
            Firebase.auth.currentUser
        } catch (_: Throwable) {
            null
        }

        val providerInfoArray = JSONArray()
        currentUser?.providerData?.forEach { userInfo ->
            providerInfoArray.put(
                JSONObject().apply {
                    put("providerId", userInfo.providerId)
                    put("displayName", userInfo.displayName)
                    put("email", userInfo.email)
                    put("photoUrl", userInfo.photoUrl?.toString())
                }
            )
        }

        val errorJson = JSONObject().apply {
            put("error", error.message ?: error.toString())
            put("operationType", operationType.name.lowercase())
            put("path", path)
            put(
                "authInfo",
                JSONObject().apply {
                    put("userId", currentUser?.uid)
                    put("email", currentUser?.email)
                    put("emailVerified", currentUser?.isEmailVerified)
                    put("isAnonymous", currentUser?.isAnonymous)
                    put("tenantId", currentUser?.tenantId)
                    put("providerInfo", providerInfoArray)
                }
            )
        }

        Log.e("FirestoreError", errorJson.toString(), error)
    } catch (loggingError: Throwable) {
        Log.e("FirestoreError", "Failed to log Firestore error: ${error.message}", loggingError)
    }
}
