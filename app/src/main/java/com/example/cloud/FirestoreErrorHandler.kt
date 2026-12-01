package com.example.cloud

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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
 * Global coordinator for tracking Firestore quota exhaustion, billing/upgrade blocks, and outages.
 * When daily quota limits or Spark-plan blocks occur, operations back off and notify the coordinator
 * so GitHub remote config can take over and lock/control the app seamlessly.
 */
object FirestoreQuotaManager {
    @Volatile
    var isQuotaExhausted: Boolean = false
        private set

    @Volatile
    var quotaExhaustedTimestamp: Long = 0L
        private set

    private val _isFirebaseUnavailableFlow = MutableStateFlow(false)
    val isFirebaseUnavailableFlow: StateFlow<Boolean> = _isFirebaseUnavailableFlow.asStateFlow()

    private val _lastFailureReasonFlow = MutableStateFlow<String?>(null)
    val lastFailureReasonFlow: StateFlow<String?> = _lastFailureReasonFlow.asStateFlow()

    fun markQuotaExhausted(reason: String = "Firebase quota exhausted or upgrade required") {
        isQuotaExhausted = true
        quotaExhaustedTimestamp = System.currentTimeMillis()
        _lastFailureReasonFlow.value = reason
        _isFirebaseUnavailableFlow.value = true
    }

    fun markFirebaseUnavailable(reason: String = "Firebase service is unresponsive") {
        _lastFailureReasonFlow.value = reason
        _isFirebaseUnavailableFlow.value = true
    }

    fun markFirebaseHealthy() {
        isQuotaExhausted = false
        _lastFailureReasonFlow.value = null
        _isFirebaseUnavailableFlow.value = false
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

    fun isQuotaOrBillingOrOutageError(error: Throwable): Boolean {
        val msg = error.message.orEmpty()
        if (msg.contains("RESOURCE_EXHAUSTED", ignoreCase = true) ||
            msg.contains("Quota exceeded", ignoreCase = true) ||
            msg.contains("billing", ignoreCase = true) ||
            msg.contains("upgrade", ignoreCase = true) ||
            msg.contains("disabled", ignoreCase = true) ||
            msg.contains("UNAVAILABLE", ignoreCase = true) ||
            msg.contains("DEADLINE_EXCEEDED", ignoreCase = true)
        ) {
            return true
        }
        if (error is FirebaseFirestoreException) {
            return error.code == FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED ||
                error.code == FirebaseFirestoreException.Code.UNAVAILABLE ||
                error.code == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED ||
                error.code == FirebaseFirestoreException.Code.FAILED_PRECONDITION
        }
        return false
    }
}

/**
 * Safely logs Firestore operations and diagnostic information without throwing exceptions.
 * Quota exhaustion (RESOURCE_EXHAUSTED), billing blocks, and network disconnects are tracked
 * in FirestoreQuotaManager so GitHub failover can immediately activate.
 */
fun handleFirestoreError(
    error: Throwable,
    operationType: OperationType,
    path: String?
) {
    try {
        val msg = error.message.orEmpty()
        val isQuotaOrBillingError = msg.contains("RESOURCE_EXHAUSTED", ignoreCase = true) ||
            msg.contains("Quota exceeded", ignoreCase = true) ||
            msg.contains("billing", ignoreCase = true) ||
            msg.contains("upgrade", ignoreCase = true) ||
            (error is FirebaseFirestoreException && error.code == FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED)

        if (isQuotaOrBillingError) {
            FirestoreQuotaManager.markQuotaExhausted(msg.ifBlank { "RESOURCE_EXHAUSTED" })
            Log.w(
                "FirestoreQuota",
                "Firestore quota/billing limit reached for operation=${operationType.name.lowercase()} path=$path: $msg"
            )
            return
        }

        val isNetworkOrUnavailable = msg.contains("UNAVAILABLE", ignoreCase = true) ||
            msg.contains("DEADLINE_EXCEEDED", ignoreCase = true) ||
            (error is FirebaseFirestoreException && (
                error.code == FirebaseFirestoreException.Code.UNAVAILABLE ||
                error.code == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED
            ))

        if (isNetworkOrUnavailable) {
            FirestoreQuotaManager.markFirebaseUnavailable(msg.ifBlank { "UNAVAILABLE" })
            Log.w(
                "FirestoreNetwork",
                "Firestore offline or network unavailable for operation=${operationType.name.lowercase()} path=$path: $msg"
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
