package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.cloud.AdminConfig
import com.example.cloud.GoogleAuthHelper
import com.example.ui.AdminControlPanelContent
import com.example.ui.AdminMasterLoginScreen
import com.example.ui.ApexBackgroundVideoLayer
import com.example.ui.ApexViewModel
import com.example.ui.theme.ApexDangerRed
import com.example.ui.theme.MyApplicationTheme
import com.google.firebase.auth.auth

class AdminPanelActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: ApexViewModel = viewModel()
            MyApplicationTheme {
                StandaloneAdminPanelScreen(
                    viewModel = vm,
                    onBackToMainApp = {
                        vm.setAdminConsoleVisible(false)
                        startActivity(Intent(this, MainActivity::class.java))
                        finish()
                    }
                )
            }
        }
    }
}

@Composable
fun StandaloneAdminPanelScreen(
    viewModel: ApexViewModel = viewModel(),
    onBackToMainApp: () -> Unit
) {
    val verifiedAdminKey by viewModel.verifiedAdminKey.collectAsStateWithLifecycle()
    val canAccessAdminPanel by viewModel.canAccessAdminPanel.collectAsStateWithLifecycle()
    val appControlState by viewModel.appControlState.collectAsStateWithLifecycle()
    val globalAppConfig by viewModel.globalAppConfig.collectAsStateWithLifecycle()
    val devicePresenceSummary by viewModel.devicePresenceSummary.collectAsStateWithLifecycle()
    val isBusy by viewModel.isOperationInProgress.collectAsStateWithLifecycle()
    val adminStatusMessage by viewModel.adminStatusMessage.collectAsStateWithLifecycle()
    val adminAuthLockoutRemainingSec by viewModel.adminAuthLockoutRemainingSec.collectAsStateWithLifecycle()
    val adminSessionRemainingSec by viewModel.adminSessionRemainingSec.collectAsStateWithLifecycle()
    val shouldExitApp by viewModel.shouldExitApp.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val handleAdminLogout: () -> Unit = {
        viewModel.lockAdminPanelSession()
        GoogleAuthHelper.signOutGoogleAuth(
            credentialManager = credentialManager,
            scope = scope
        )
    }

    val verifyGoogleAdmin: () -> Unit = {
        viewModel.completeAdminGoogleSignIn(
            onUnauthorized = {
                GoogleAuthHelper.signOutGoogleAuth(
                    credentialManager = credentialManager,
                    scope = scope
                )
            }
        )
    }

    LaunchedEffect(shouldExitApp) {
        if (shouldExitApp) {
            viewModel.clearExitAppSignal()
            (context as? ComponentActivity)?.let { act ->
                try {
                    act.finishAndRemoveTask()
                } catch (_: Throwable) {
                    act.finishAffinity()
                }
            }
        }
    }

    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                if (com.google.firebase.Firebase.auth.currentUser != null && !canAccessAdminPanel) {
                    verifyGoogleAdmin()
                } else if (com.google.firebase.Firebase.auth.pendingAuthResult != null) {
                    GoogleAuthHelper.attemptAutoSignIn(
                        context = context,
                        credentialManager = credentialManager,
                        onAuthSuccess = { verifyGoogleAdmin() },
                        onUnauthenticated = { viewModel.syncAdminGoogleAuth() },
                        scope = scope
                    )
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.refreshSystemStates()
        viewModel.onAppForeground()
        GoogleAuthHelper.attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = { verifyGoogleAdmin() },
            onUnauthenticated = { viewModel.syncAdminGoogleAuth() },
            scope = scope
        )
    }

    LaunchedEffect(canAccessAdminPanel) {
        viewModel.setAdminConsoleVisible(canAccessAdminPanel)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        ApexBackgroundVideoLayer(
            videoUrl = globalAppConfig.backgroundVideoUrl,
            enabled = globalAppConfig.backgroundVideoEnabled,
            modifier = Modifier.fillMaxSize()
        )

        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing
        ) { innerPadding ->
            if (!canAccessAdminPanel || verifiedAdminKey.isNullOrBlank()) {
                AdminMasterLoginScreen(
                    isBusy = isBusy,
                    statusMessage = adminStatusMessage,
                    lockoutRemainingSec = adminAuthLockoutRemainingSec,
                    onGoogleSignInSuccess = { verifyGoogleAdmin() },
                    onGoogleSignInError = { err -> viewModel.onAdminSignInError(err) },
                    onReturnToUserTerminal = onBackToMainApp,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = onBackToMainApp,
                                modifier = Modifier.testTag("admin_back_to_main_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Open Main App",
                                    tint = Color.Black
                                )
                            }
                            Column {
                                Text(
                                    text = "APEX CONTROL CENTER",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.Black,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = "${AdminConfig.AUTHORIZED_ADMIN_EMAIL} • ${AdminConfig.formatDurationHms(adminSessionRemainingSec)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.sp,
                                    color = Color.Black
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(
                                onClick = handleAdminLogout,
                                modifier = Modifier.testTag("admin_top_logout_button")
                            ) {
                                Text("LOGOUT", color = ApexDangerRed, fontWeight = FontWeight.Bold)
                            }
                            TextButton(
                                onClick = onBackToMainApp,
                                modifier = Modifier.testTag("open_main_app_from_admin_button")
                            ) {
                                Text("User App", color = Color.Black, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    AdminControlPanelContent(
                        viewModel = viewModel,
                        verifiedAdminKey = verifiedAdminKey,
                        controlState = appControlState,
                        devicePresenceSummary = devicePresenceSummary,
                        isBusy = isBusy,
                        adminStatusMessage = adminStatusMessage,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }
}
