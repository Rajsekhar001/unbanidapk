package com.example.cloud

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Language
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.example.ui.theme.ApexChampagneGold
import com.example.ui.theme.ApexGoldBorder
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.OAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

object GoogleAuthHelper {

    /**
     * Authenticates with Google using Firebase Auth's Web OAuth Provider (client_type: 3).
     * This works on any device/APK without requiring Play Services SHA-1 Android OAuth client registration,
     * completely resolving "Developer console is not set up correctly" errors.
     */
    suspend fun signInWithFirebaseWebOAuth(activity: Activity) {
        val pendingTask = Firebase.auth.pendingAuthResult
        if (pendingTask != null) {
            pendingTask.await()
            return
        }
        val provider = OAuthProvider.newBuilder("google.com")
            .addCustomParameter("prompt", "select_account")
            .build()
        Firebase.auth.startActivityForSignInWithProvider(activity, provider).await()
    }

    fun attemptAutoSignIn(
        context: Context,
        credentialManager: CredentialManager,
        onAuthSuccess: () -> Unit,
        onUnauthenticated: () -> Unit,
        scope: CoroutineScope
    ) {
        if (Firebase.auth.currentUser != null) {
            onAuthSuccess()
            return
        }
        val pendingTask = Firebase.auth.pendingAuthResult
        if (pendingTask != null) {
            scope.launch {
                try {
                    pendingTask.await()
                    if (Firebase.auth.currentUser != null) {
                        onAuthSuccess()
                    } else {
                        onUnauthenticated()
                    }
                } catch (_: Exception) {
                    onUnauthenticated()
                }
            }
            return
        }
        val clientId = try {
            context.getString(R.string.default_web_client_id)
        } catch (_: Exception) {
            onUnauthenticated()
            return
        }
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(true)
            .setServerClientId(clientId)
            .setAutoSelectEnabled(true)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()
        scope.launch {
            try {
                val cred = credentialManager.getCredential(context, request).credential
                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                    Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                    onAuthSuccess()
                } else {
                    onUnauthenticated()
                }
            } catch (_: Exception) {
                onUnauthenticated()
            }
        }
    }

    fun onGoogleSignInClicked(
        context: Context,
        credentialManager: CredentialManager,
        onAuthSuccess: () -> Unit,
        onAuthError: (String) -> Unit,
        scope: CoroutineScope,
        onAuthCancelled: () -> Unit = {}
    ) {
        val activity = context as? Activity
        if (activity == null) {
            onAuthError("Unable to start Google Sign-In from non-Activity context.")
            return
        }
        val clientId = try {
            context.getString(R.string.default_web_client_id)
        } catch (_: Exception) {
            ""
        }

        scope.launch {
            // If Credential Manager is available and web client ID exists, try Credential Manager first,
            // and automatically fall back to Firebase Web Google OAuth on any Play Services / SHA-1 /
            // "Developer console is not set up" error.
            if (clientId.isNotBlank()) {
                try {
                    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
                    val request = GetCredentialRequest.Builder()
                        .addCredentialOption(signInOption)
                        .build()
                    val cred = credentialManager.getCredential(activity, request).credential
                    if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                        val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                        Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                        onAuthSuccess()
                        return@launch
                    }
                } catch (e: Exception) {
                    Log.w(
                        "Auth",
                        "CredentialManager failed (${e.javaClass.simpleName}: ${e.message}); falling back to Firebase Web Google OAuth",
                        e
                    )
                }
            }

            // Automatic Fallback: Firebase Web Google OAuth (bypasses Play Services SHA-1 / Developer Console check)
            try {
                signInWithFirebaseWebOAuth(activity)
                if (Firebase.auth.currentUser != null) {
                    onAuthSuccess()
                } else {
                    onAuthCancelled()
                }
            } catch (webErr: Exception) {
                Log.e("Auth", "Firebase Web Google OAuth failed", webErr)
                val msg = webErr.localizedMessage ?: "Google Sign-In failed."
                if (msg.contains("cancel", ignoreCase = true) || msg.contains("user", ignoreCase = true)) {
                    onAuthCancelled()
                } else {
                    onAuthError(msg)
                }
            }
        }
    }

    fun onDirectWebGoogleSignInClicked(
        context: Context,
        onAuthSuccess: () -> Unit,
        onAuthError: (String) -> Unit,
        scope: CoroutineScope,
        onAuthCancelled: () -> Unit = {}
    ) {
        val activity = context as? Activity
        if (activity == null) {
            onAuthError("Unable to start Google Sign-In from non-Activity context.")
            return
        }
        scope.launch {
            try {
                signInWithFirebaseWebOAuth(activity)
                if (Firebase.auth.currentUser != null) {
                    onAuthSuccess()
                } else {
                    onAuthCancelled()
                }
            } catch (e: Exception) {
                Log.e("Auth", "Direct Web Google OAuth failed", e)
                val msg = e.localizedMessage ?: "Google Sign-In failed."
                if (msg.contains("cancel", ignoreCase = true)) {
                    onAuthCancelled()
                } else {
                    onAuthError(msg)
                }
            }
        }
    }

    fun signOutGoogleAuth(
        credentialManager: CredentialManager,
        scope: CoroutineScope,
        onSignOutComplete: () -> Unit = {}
    ) {
        scope.launch {
            withContext(NonCancellable) {
                try {
                    credentialManager.clearCredentialState(ClearCredentialStateRequest())
                } catch (e: Exception) {
                    Log.w("Auth", "Failed to clear credential state: ${e.message}")
                } finally {
                    try {
                        Firebase.auth.signOut()
                    } catch (_: Throwable) {
                    }
                    onSignOutComplete()
                }
            }
        }
    }
}

@Composable
fun ApexGoogleSignInButton(
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String = "SIGN IN WITH GOOGLE (FIREBASE AUTH)"
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var isLoading by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        OutlinedButton(
            onClick = {
                isLoading = true
                GoogleAuthHelper.onGoogleSignInClicked(
                    context = context,
                    credentialManager = credentialManager,
                    onAuthSuccess = {
                        isLoading = false
                        onAuthSuccess()
                    },
                    onAuthError = { msg ->
                        isLoading = false
                        onAuthError(msg)
                    },
                    scope = scope,
                    onAuthCancelled = { isLoading = false }
                )
            },
            enabled = !isLoading,
            border = BorderStroke(1.5.dp, Color.Black),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("google_sign_in_button")
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    color = Color.Black,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("CONNECTING GOOGLE AUTH...", color = Color.Black, fontWeight = FontWeight.Bold)
            } else {
                Icon(
                    imageVector = Icons.Default.AccountCircle,
                    contentDescription = "Sign in with Google",
                    tint = Color.Black
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(label, color = Color.Black, fontWeight = FontWeight.ExtraBold)
            }
        }

        TextButton(
            onClick = {
                isLoading = true
                GoogleAuthHelper.onDirectWebGoogleSignInClicked(
                    context = context,
                    onAuthSuccess = {
                        isLoading = false
                        onAuthSuccess()
                    },
                    onAuthError = { msg ->
                        isLoading = false
                        onAuthError(msg)
                    },
                    scope = scope,
                    onAuthCancelled = { isLoading = false }
                )
            },
            enabled = !isLoading,
            modifier = Modifier
                .fillMaxWidth()
                .height(42.dp)
                .testTag("direct_browser_google_sign_in_button")
        ) {
            Icon(
                imageVector = Icons.Default.Language,
                contentDescription = "Browser Google Login",
                tint = Color.Black,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "DIRECT BROWSER GOOGLE LOGIN (FIX DEVELOPER CONSOLE ERROR)",
                color = Color.Black,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp
            )
        }
    }
}
