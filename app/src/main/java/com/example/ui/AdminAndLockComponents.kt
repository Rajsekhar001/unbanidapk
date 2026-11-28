package com.example.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.cloud.AdminConfig
import com.example.cloud.ApexGoogleSignInButton
import com.example.cloud.AppControlState
import com.example.cloud.GlobalAppConfig
import com.example.cloud.GoogleAuthHelper
import com.example.cloud.LicenseKeyRecord
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.example.ui.theme.ApexBorder
import com.example.ui.theme.ApexCardBg
import com.example.ui.theme.ApexChampagneGold
import com.example.ui.theme.ApexCyanAccent
import com.example.ui.theme.ApexDangerContainer
import com.example.ui.theme.ApexDangerRed
import com.example.ui.theme.ApexDeepEmerald
import com.example.ui.theme.ApexElevatedBg
import com.example.ui.theme.ApexEmeraldContainer
import com.example.ui.theme.ApexGoldBorder
import com.example.ui.theme.ApexGoldContainer
import com.example.ui.theme.ApexLuxuryGold
import com.example.ui.theme.ApexMainBg
import com.example.ui.theme.ApexPrimaryEmerald
import com.example.ui.theme.ApexSecondaryBg
import com.example.ui.theme.ApexTextMuted
import com.example.ui.theme.ApexTextPrimary
import com.example.ui.theme.ApexTextSecondary

/**
 * VIP User Access Key Login Screen — Strict separation from Admin credentials.
 * Zero plaintext keys, zero secret logo triggers, and zero admin entry points.
 */
@Composable
fun ApexLicenseActivationScreen(
    isCloudSyncActive: Boolean,
    localDeviceName: String,
    localDeviceId: String,
    isBusy: Boolean,
    activationMessage: String?,
    activationIsError: Boolean,
    userAuthLockoutRemainingSec: Long = 0L,
    onActivateKey: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var enteredKey by rememberSaveable { mutableStateOf("") }
    var showAccessKey by rememberSaveable { mutableStateOf(false) }
    val isLockedOut = userAuthLockoutRemainingSec > 0L

    val goldTitleBrush = Brush.horizontalGradient(
        colors = listOf(ApexLuxuryGold, ApexChampagneGold, ApexLuxuryGold)
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        ApexMainBg.copy(alpha = 0.25f),
                        ApexSecondaryBg.copy(alpha = 0.18f),
                        Color(0xFF0A140F).copy(alpha = 0.35f)
                    )
                )
            )
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = ApexCardBg.copy(alpha = 0.88f),
            shape = RoundedCornerShape(24.dp),
            shadowElevation = 12.dp,
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .border(
                    width = 1.5.dp,
                    brush = Brush.linearGradient(
                        colors = listOf(ApexPrimaryEmerald, ApexGoldBorder, ApexDeepEmerald)
                    ),
                    shape = RoundedCornerShape(24.dp)
                )
                .testTag("license_activation_screen")
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // VIP Emblem
                Box(
                    modifier = Modifier
                        .size(104.dp)
                        .clip(CircleShape)
                        .background(ApexMainBg)
                        .border(
                            width = 2.dp,
                            brush = Brush.linearGradient(listOf(ApexChampagneGold, ApexPrimaryEmerald)),
                            shape = CircleShape
                        )
                        .testTag("activation_apex_logo"),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.apex_vip_logo),
                        contentDescription = "APEX ID UNBAN VIP Logo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                    )
                }

                // Luxury Gold Heading + VIP Subtitle + Free Fire India Headline
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = AdminConfig.APP_DISPLAY_NAME,
                        style = MaterialTheme.typography.headlineMedium.merge(
                            TextStyle(brush = goldTitleBrush)
                        ),
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.2.sp,
                        textAlign = TextAlign.Center
                    )
                    Surface(
                        color = ApexGoldContainer,
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, ApexGoldBorder)
                    ) {
                        Text(
                            text = "PREMIUM VIP ACCESS TERMINAL",
                            style = MaterialTheme.typography.labelSmall,
                            color = ApexChampagneGold,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.1.sp,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }
                    Surface(
                        color = ApexDangerContainer.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.2.dp, ApexChampagneGold),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("free_fire_india_headline")
                    ) {
                        Text(
                            text = AdminConfig.FREE_FIRE_INDIA_HEADLINE,
                            style = MaterialTheme.typography.labelLarge,
                            color = ApexChampagneGold,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.2.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                }

                // Connection & Device Verification Status Glass Card
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(ApexElevatedBg)
                        .border(1.dp, ApexBorder, RoundedCornerShape(14.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Connection Status",
                            style = MaterialTheme.typography.labelMedium,
                            color = ApexTextSecondary
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(if (isCloudSyncActive) ApexPrimaryEmerald else ApexLuxuryGold)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isCloudSyncActive) "CONNECTED" else "CONNECTING...",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isCloudSyncActive) ApexPrimaryEmerald else ApexLuxuryGold,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    HorizontalDivider(color = ApexBorder)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Device Verification",
                            style = MaterialTheme.typography.labelMedium,
                            color = ApexTextSecondary
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Shield,
                                contentDescription = null,
                                tint = ApexCyanAccent,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "VERIFIED (${localDeviceName.take(18)})",
                                style = MaterialTheme.typography.labelSmall,
                                color = ApexCyanAccent,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Terminal Node ID",
                            style = MaterialTheme.typography.labelSmall,
                            color = ApexTextMuted
                        )
                        Text(
                            text = localDeviceId.take(14),
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = ApexTextSecondary
                        )
                    }
                }

                // VIP Access Key Input
                OutlinedTextField(
                    value = enteredKey,
                    onValueChange = { enteredKey = it.uppercase() },
                    label = { Text("Access Key") },
                    placeholder = { Text("Enter VIP Access Key") },
                    singleLine = true,
                    visualTransformation = if (showAccessKey) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Key,
                            contentDescription = "Access Key",
                            tint = ApexChampagneGold
                        )
                    },
                    trailingIcon = {
                        IconButton(onClick = { showAccessKey = !showAccessKey }) {
                            Icon(
                                imageVector = if (showAccessKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = "Toggle Access Key Visibility",
                                tint = ApexTextSecondary
                            )
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ApexPrimaryEmerald,
                        unfocusedBorderColor = ApexBorder,
                        focusedLabelColor = ApexChampagneGold,
                        unfocusedLabelColor = ApexTextSecondary,
                        focusedTextColor = ApexTextPrimary,
                        unfocusedTextColor = ApexTextPrimary,
                        focusedContainerColor = ApexMainBg,
                        unfocusedContainerColor = ApexMainBg,
                        cursorColor = ApexPrimaryEmerald
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("access_key_input")
                )

                // Failed Attempt Lockout Banner
                if (isLockedOut) {
                    Surface(
                        color = ApexDangerContainer,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, ApexDangerRed),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("user_auth_lockout_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.WarningAmber,
                                contentDescription = "Authentication Cooldown",
                                tint = ApexDangerRed
                            )
                            Text(
                                text = "Too many invalid attempts. Retry in ${userAuthLockoutRemainingSec}s.",
                                style = MaterialTheme.typography.bodySmall,
                                color = ApexDangerRed,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Error / Info Banner
                if (!activationMessage.isNullOrBlank()) {
                    Surface(
                        color = if (activationIsError) ApexDangerContainer else ApexEmeraldContainer,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            1.dp,
                            if (activationIsError) ApexDangerRed else ApexPrimaryEmerald
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("user_auth_message_banner")
                    ) {
                        Text(
                            text = activationMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (activationIsError) ApexDangerRed else ApexPrimaryEmerald,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                // LOGIN Button (min 48dp touch target)
                Button(
                    onClick = { onActivateKey(enteredKey) },
                    enabled = !isBusy && !isLockedOut && enteredKey.trim().length >= 4,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ApexPrimaryEmerald,
                        contentColor = ApexMainBg,
                        disabledContainerColor = ApexElevatedBg,
                        disabledContentColor = ApexTextMuted
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("login_button")
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(
                            color = ApexMainBg,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("VERIFYING CREDENTIALS...", fontWeight = FontWeight.ExtraBold)
                    } else {
                        Icon(
                            imageVector = Icons.Default.VerifiedUser,
                            contentDescription = null
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "LOGIN",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.sp
                        )
                    }
                }

                // Firebase Auth Google Sign-In Section
                val authContext = LocalContext.current
                val authScope = rememberCoroutineScope()
                val credentialManager = remember(authContext) { CredentialManager.create(authContext) }
                var firebaseAuthEmail by remember {
                    mutableStateOf(
                        try {
                            Firebase.auth.currentUser?.email ?: Firebase.auth.currentUser?.uid
                        } catch (_: Throwable) {
                            null
                        }
                    )
                }
                var googleAuthMessage by remember { mutableStateOf<String?>(null) }

                HorizontalDivider(color = ApexBorder)

                if (!firebaseAuthEmail.isNullOrBlank()) {
                    Surface(
                        color = ApexEmeraldContainer,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, ApexPrimaryEmerald),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("firebase_auth_signed_in_banner")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "FIREBASE GOOGLE AUTH VERIFIED",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ApexPrimaryEmerald,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = firebaseAuthEmail.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ApexTextPrimary
                                )
                            }
                            TextButton(
                                onClick = {
                                    GoogleAuthHelper.signOutGoogleAuth(
                                        credentialManager = credentialManager,
                                        scope = authScope
                                    ) {
                                        firebaseAuthEmail = null
                                        googleAuthMessage = "Signed out from Google Auth."
                                    }
                                },
                                modifier = Modifier.testTag("google_sign_out_button")
                            ) {
                                Text("SIGN OUT", color = ApexChampagneGold, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                } else {
                    ApexGoogleSignInButton(
                        onAuthSuccess = {
                            firebaseAuthEmail = try {
                                Firebase.auth.currentUser?.email ?: Firebase.auth.currentUser?.uid
                            } catch (_: Throwable) {
                                "Verified"
                            }
                            googleAuthMessage = null
                        },
                        onAuthError = { err ->
                            googleAuthMessage = err
                        }
                    )
                }

                if (!googleAuthMessage.isNullOrBlank()) {
                    Text(
                        text = googleAuthMessage.orEmpty(),
                        style = MaterialTheme.typography.labelSmall,
                        color = ApexCyanAccent,
                        textAlign = TextAlign.Center
                    )
                }

                Text(
                    text = "Backend SHA-256 & Firebase Google Auth verification • Session protected by Keystore AES-256-GCM.",
                    style = MaterialTheme.typography.labelSmall,
                    color = ApexTextMuted,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

/**
 * Isolated Admin Master Key Login Screen used solely by AdminPanelActivity.
 * Never exposed inside normal user flows.
 */
@Composable
fun AdminMasterLoginScreen(
    isBusy: Boolean,
    statusMessage: String?,
    lockoutRemainingSec: Long,
    onVerifyMasterKey: (String) -> Unit,
    onReturnToUserTerminal: () -> Unit,
    modifier: Modifier = Modifier
) {
    var masterKeyInput by rememberSaveable { mutableStateOf("") }
    var showKey by rememberSaveable { mutableStateOf(false) }
    val isLockedOut = lockoutRemainingSec > 0L
    val goldBrush = Brush.horizontalGradient(listOf(ApexLuxuryGold, ApexChampagneGold, ApexLuxuryGold))

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        ApexMainBg.copy(alpha = 0.25f),
                        ApexSecondaryBg.copy(alpha = 0.2f),
                        ApexMainBg.copy(alpha = 0.35f)
                    )
                )
            )
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = ApexCardBg.copy(alpha = 0.90f),
            shape = RoundedCornerShape(22.dp),
            shadowElevation = 10.dp,
            modifier = Modifier
                .widthIn(max = 500.dp)
                .fillMaxWidth()
                .border(1.5.dp, ApexGoldBorder, RoundedCornerShape(22.dp))
                .testTag("admin_master_login_screen")
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(76.dp)
                        .clip(CircleShape)
                        .background(ApexGoldContainer)
                        .border(2.dp, ApexChampagneGold, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.AdminPanelSettings,
                        contentDescription = "Administrator Control Center",
                        tint = ApexChampagneGold,
                        modifier = Modifier.size(38.dp)
                    )
                }

                Text(
                    text = "APEX CONTROL CENTER",
                    style = MaterialTheme.typography.headlineSmall.merge(TextStyle(brush = goldBrush)),
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = "Isolated Administrator Authentication • Hardware-Bound Firebase Verification",
                    style = MaterialTheme.typography.bodySmall,
                    color = ApexTextSecondary,
                    textAlign = TextAlign.Center
                )

                OutlinedTextField(
                    value = masterKeyInput,
                    onValueChange = { masterKeyInput = it },
                    label = { Text("Admin Master Key") },
                    placeholder = { Text("Enter Admin Master Key") },
                    singleLine = true,
                    visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Key,
                            contentDescription = "Admin Key",
                            tint = ApexChampagneGold
                        )
                    },
                    trailingIcon = {
                        IconButton(onClick = { showKey = !showKey }) {
                            Icon(
                                imageVector = if (showKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = "Toggle Key Visibility",
                                tint = ApexTextSecondary
                            )
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ApexChampagneGold,
                        unfocusedBorderColor = ApexBorder,
                        focusedLabelColor = ApexChampagneGold,
                        unfocusedLabelColor = ApexTextSecondary,
                        focusedTextColor = ApexTextPrimary,
                        unfocusedTextColor = ApexTextPrimary,
                        focusedContainerColor = ApexMainBg,
                        unfocusedContainerColor = ApexMainBg
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_key_input")
                )

                if (isLockedOut) {
                    Surface(
                        color = ApexDangerContainer,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, ApexDangerRed),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_auth_lockout_banner")
                    ) {
                        Text(
                            text = "Admin verification cooldown active. Retry in ${lockoutRemainingSec}s.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ApexDangerRed,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                if (!statusMessage.isNullOrBlank()) {
                    Surface(
                        color = ApexElevatedBg,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, ApexCyanAccent.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = statusMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = ApexTextPrimary,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                Button(
                    onClick = { onVerifyMasterKey(masterKeyInput) },
                    enabled = !isBusy && !isLockedOut && masterKeyInput.trim().length >= 4,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ApexChampagneGold,
                        contentColor = ApexMainBg
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("verify_admin_key_button")
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(
                            color = ApexMainBg,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("VALIDATING...", fontWeight = FontWeight.ExtraBold)
                    } else {
                        Icon(imageVector = Icons.Default.Security, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("UNLOCK APEX CONTROL CENTER", fontWeight = FontWeight.ExtraBold)
                    }
                }

                TextButton(
                    onClick = onReturnToUserTerminal,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("admin_login_return_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = null,
                        tint = ApexTextSecondary
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Return to User Terminal", color = ApexTextSecondary)
                }
            }
        }
    }
}

/**
 * License Expired / Revoked Full-Screen Page
 */
@Composable
fun ApexLicenseExpiredScreen(
    licenseRecord: LicenseKeyRecord?,
    cleanupStatus: String,
    cleanupError: String?,
    shizukuAuthorized: Boolean,
    isBusy: Boolean,
    onRemoveFileAndExit: () -> Unit,
    onConnectShizuku: () -> Unit,
    onEnterNewKey: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isCleanupFailed = cleanupStatus.equals("FAILED", ignoreCase = true) ||
        cleanupStatus.equals("PENDING", ignoreCase = true)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF1F070B).copy(alpha = 0.40f),
                        ApexMainBg.copy(alpha = 0.30f),
                        ApexSecondaryBg.copy(alpha = 0.35f)
                    )
                )
            )
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = ApexCardBg.copy(alpha = 0.90f),
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .border(1.5.dp, ApexDangerRed, RoundedCornerShape(22.dp))
                .testTag("license_expired_screen")
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(84.dp)
                        .clip(CircleShape)
                        .background(ApexDangerContainer)
                        .border(2.dp, ApexDangerRed, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.WarningAmber,
                        contentDescription = "Session Expired Warning",
                        tint = ApexDangerRed,
                        modifier = Modifier.size(44.dp)
                    )
                }

                Text(
                    text = if (licenseRecord?.status?.equals("REVOKED", ignoreCase = true) == true) {
                        "VIP ACCESS REVOKED"
                    } else {
                        "VIP SESSION EXPIRED"
                    },
                    style = MaterialTheme.typography.headlineSmall,
                    color = ApexDangerRed,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = "Your authorized session window has ended.\nComplete cleanup or log in with a valid access key.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ApexTextPrimary,
                    textAlign = TextAlign.Center
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(ApexElevatedBg)
                        .border(1.dp, ApexBorder, RoundedCornerShape(12.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ExpiredDetailRow("Masked Access ID", licenseRecord?.maskedKey ?: "APEX-****")
                    ExpiredDetailRow(
                        "Activation Date",
                        AdminConfig.formatTimestampDate(licenseRecord?.activatedAtMillis ?: 0L)
                    )
                    ExpiredDetailRow(
                        "Expiration Date",
                        AdminConfig.formatTimestampDate(licenseRecord?.expiresAtMillis ?: 0L)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Service Status",
                            style = MaterialTheme.typography.labelSmall,
                            color = ApexTextSecondary
                        )
                        Text(
                            text = if (cleanupStatus.equals("COMPLETED", ignoreCase = true) ||
                                cleanupStatus.equals("SKIPPED", ignoreCase = true)
                            ) {
                                "SERVICE STOPPED"
                            } else {
                                cleanupStatus
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = when (cleanupStatus.uppercase()) {
                                "COMPLETED", "SKIPPED" -> ApexPrimaryEmerald
                                "PENDING" -> ApexLuxuryGold
                                else -> ApexDangerRed
                            },
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }

                if (!cleanupError.isNullOrBlank()) {
                    Surface(
                        color = ApexDangerContainer,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, ApexDangerRed),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = cleanupError,
                            style = MaterialTheme.typography.bodySmall,
                            color = ApexDangerRed,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                if (!shizukuAuthorized && isCleanupFailed) {
                    OutlinedButton(
                        onClick = onConnectShizuku,
                        border = BorderStroke(1.dp, ApexLuxuryGold),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("expired_connect_shizuku_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Security,
                            contentDescription = null,
                            tint = ApexLuxuryGold
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "AUTHORIZE SHIZUKU CLEANUP",
                            color = ApexLuxuryGold,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Button(
                    onClick = onRemoveFileAndExit,
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isCleanupFailed) ApexLuxuryGold else ApexDangerRed,
                        contentColor = if (isCleanupFailed) ApexMainBg else Color.White
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("remove_file_and_exit_button")
                ) {
                    Icon(
                        imageVector = if (isCleanupFailed) Icons.Default.Refresh else Icons.Default.DeleteForever,
                        contentDescription = null
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isCleanupFailed) "RETRY CLEANUP" else "REMOVE CONFIG & EXIT",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }

                TextButton(
                    onClick = onEnterNewKey,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("expired_enter_new_key_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Key,
                        contentDescription = null,
                        tint = ApexPrimaryEmerald,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Enter VIP Access Key",
                        color = ApexPrimaryEmerald,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun ExpiredDetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = ApexTextSecondary
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = ApexTextPrimary,
            fontWeight = FontWeight.Bold
        )
    }
}

/**
 * Remote Device Lock, Maintenance Mode & App Update Required Screen
 */
@Composable
fun DeviceRemoteLockedOrMaintenanceScreen(
    isDeviceLocked: Boolean,
    isMaintenanceMode: Boolean,
    isUpdateRequired: Boolean,
    globalConfig: GlobalAppConfig,
    modifier: Modifier = Modifier
) {
    val headline = when {
        isDeviceLocked -> "DEVICE ACCESS RESTRICTED"
        isUpdateRequired -> "APP UPDATE REQUIRED (v${globalConfig.latestAppVersion})"
        else -> "MAINTENANCE MODE ACTIVE"
    }
    val subText = when {
        isDeviceLocked ->
            "This device has been remotely locked by the administrator. Protected terminal features are disabled."
        isUpdateRequired ->
            "Your installed version is below the minimum required version (v${globalConfig.minimumAppVersion}). ${globalConfig.updateDescription}"
        else ->
            "APEX ID UNBAN VIP is currently undergoing scheduled maintenance. ${globalConfig.updateDescription}"
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ApexMainBg.copy(alpha = 0.32f))
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = ApexCardBg.copy(alpha = 0.90f),
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier
                .widthIn(max = 500.dp)
                .fillMaxWidth()
                .border(1.5.dp, ApexLuxuryGold, RoundedCornerShape(22.dp))
                .testTag("device_restricted_screen")
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = "Restricted Access",
                    tint = ApexLuxuryGold,
                    modifier = Modifier.size(48.dp)
                )
                Text(
                    text = headline,
                    style = MaterialTheme.typography.titleLarge,
                    color = ApexChampagneGold,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = subText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = ApexTextPrimary,
                    textAlign = TextAlign.Center
                )

                val context = LocalContext.current
                val targetUrl = globalConfig.updateLink.trim().takeIf {
                    !AdminConfig.isLegacyOrEmptyTelegramUrl(it)
                } ?: AdminConfig.DEFAULT_TELEGRAM_URL

                Button(
                    onClick = {
                        try {
                            val intent = Intent(
                                Intent.ACTION_VIEW,
                                Uri.parse(targetUrl)
                            ).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            context.startActivity(intent)
                        } catch (_: Throwable) {
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ApexPrimaryEmerald,
                        contentColor = ApexMainBg
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("restricted_screen_update_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isUpdateRequired) "DOWNLOAD UPDATE NOW" else "OPEN OFFICIAL TELEGRAM CHANNEL",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.sp
                    )
                }
            }
        }
    }
}

/**
 * 90-Hour Per-Device Update Lock / Global Admin Lock Screen with Telegram Channel Redirect.
 * Locks only the expired device (persisting across same-APK reinstalls) and directs users to
 * https://t.me/+bmeECrH6ozc2YTA1 to download the new APK update.
 */
@Composable
fun WipedTelegramLockScreen(
    controlState: AppControlState,
    wipedFilesCount: Int = 0,
    apkDownloadUrl: String = "",
    installedVersionLabel: String = "",
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val resolvedTelegramUrl = controlState.telegramUrl.trim().takeIf {
        !AdminConfig.isLegacyOrEmptyTelegramUrl(it)
    } ?: AdminConfig.DEFAULT_TELEGRAM_URL
    val cleanApkUrl = apkDownloadUrl.trim()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF1F060A).copy(alpha = 0.42f),
                        ApexMainBg.copy(alpha = 0.30f),
                        ApexSecondaryBg.copy(alpha = 0.38f)
                    )
                )
            )
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = ApexCardBg.copy(alpha = 0.90f),
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .border(1.5.dp, ApexDangerRed.copy(alpha = 0.8f), RoundedCornerShape(22.dp))
                .testTag("wiped_telegram_lock_screen")
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(84.dp)
                        .clip(CircleShape)
                        .background(ApexDangerContainer)
                        .border(2.dp, ApexDangerRed, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "Security Lock Active",
                        tint = ApexDangerRed,
                        modifier = Modifier.size(44.dp)
                    )
                }

                Text(
                    text = controlState.lockTitle.ifBlank { AdminConfig.DEFAULT_LOCK_TITLE },
                    style = MaterialTheme.typography.headlineSmall,
                    color = ApexDangerRed,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = controlState.lockMessage.ifBlank { AdminConfig.DEFAULT_LOCK_MESSAGE },
                    style = MaterialTheme.typography.bodyLarge,
                    color = ApexTextPrimary,
                    textAlign = TextAlign.Center
                )

                if (installedVersionLabel.isNotBlank()) {
                    Text(
                        text = "Installed APK: $installedVersionLabel — Download & install the new APK to unlock this device.",
                        style = MaterialTheme.typography.labelMedium,
                        fontFamily = FontFamily.Monospace,
                        color = ApexChampagneGold,
                        textAlign = TextAlign.Center
                    )
                }

                Surface(
                    color = ApexMainBg,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, ApexGoldBorder, RoundedCornerShape(12.dp))
                        .clickable {
                            try {
                                val intent = Intent(
                                    Intent.ACTION_VIEW,
                                    Uri.parse(resolvedTelegramUrl)
                                ).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                context.startActivity(intent)
                            } catch (_: Throwable) {
                            }
                        }
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "OFFICIAL TELEGRAM REDIRECT (NEW APK UPDATES)",
                            style = MaterialTheme.typography.labelSmall,
                            color = ApexChampagneGold,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = resolvedTelegramUrl,
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            color = ApexPrimaryEmerald,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                if (cleanApkUrl.startsWith("https://", ignoreCase = true) ||
                    cleanApkUrl.startsWith("http://", ignoreCase = true)
                ) {
                    OutlinedButton(
                        onClick = {
                            try {
                                val intent = Intent(
                                    Intent.ACTION_VIEW,
                                    Uri.parse(cleanApkUrl)
                                ).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                context.startActivity(intent)
                            } catch (_: Throwable) {
                            }
                        },
                        border = BorderStroke(1.dp, ApexChampagneGold),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("download_new_apk_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = null,
                            tint = ApexChampagneGold
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "DOWNLOAD NEW APK UPDATE",
                            color = ApexChampagneGold,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }

                Button(
                    onClick = {
                        try {
                            val intent = Intent(
                                Intent.ACTION_VIEW,
                                Uri.parse(resolvedTelegramUrl)
                            ).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            context.startActivity(intent)
                        } catch (_: Throwable) {
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ApexPrimaryEmerald,
                        contentColor = ApexMainBg
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("join_telegram_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = null
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = controlState.telegramButtonText.ifBlank { AdminConfig.DEFAULT_BUTTON_TEXT },
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }
    }
}
