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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.cloud.AdminConfig
import com.example.cloud.ApexGoogleSignInButton
import com.example.cloud.AppControlState
import com.example.cloud.GlobalAppConfig
import com.example.cloud.LicenseKeyRecord
import com.example.ui.theme.ApexBorder
import com.example.ui.theme.ApexDangerContainer
import com.example.ui.theme.ApexDangerRed
import com.example.ui.theme.ApexPrimaryEmerald
import com.example.ui.theme.ApexTextMuted
import com.example.ui.theme.ApexTextPrimary
import com.example.ui.theme.ApexTextSecondary

/**
 * VIP User Access Key Login Screen — Always shown first on app install/launch.
 * Admin login is completely hidden and only accessible via 5 rapid taps on the DP/photo.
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
    onSecretAdminTap: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var enteredKey by rememberSaveable { mutableStateOf("") }
    var showAccessKey by rememberSaveable { mutableStateOf(false) }
    var secretTapCount by remember { mutableIntStateOf(0) }
    var lastSecretTapMillis by remember { mutableLongStateOf(0L) }
    val isLockedOut = userAuthLockoutRemainingSec > 0L

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Transparent)
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = Color.Transparent,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .border(
                    width = 1.5.dp,
                    color = Color.Black.copy(alpha = 0.65f),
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
                // VIP Emblem (5-tap secret admin entry)
                Box(
                    modifier = Modifier
                        .size(104.dp)
                        .clip(CircleShape)
                        .background(Color.Transparent)
                        .border(
                            width = 2.dp,
                            color = Color.Black,
                            shape = CircleShape
                        )
                        .clickable {
                            val now = System.currentTimeMillis()
                            if (now - lastSecretTapMillis > 2500L) {
                                secretTapCount = 1
                            } else {
                                secretTapCount += 1
                            }
                            lastSecretTapMillis = now
                            if (secretTapCount >= 5) {
                                secretTapCount = 0
                                onSecretAdminTap()
                            }
                        }
                        .testTag("activation_apex_logo"),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.apex_vip_logo),
                        contentDescription = "APEX X DX BOSS Logo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                    )
                }

                // Heading + VIP Subtitle + Free Fire India Headline (all black text, transparent boxes)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = AdminConfig.APP_DISPLAY_NAME,
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.Black,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.2.sp,
                        textAlign = TextAlign.Center
                    )
                    Surface(
                        color = Color.Transparent,
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, Color.Black.copy(alpha = 0.7f))
                    ) {
                        Text(
                            text = "PREMIUM VIP ACCESS TERMINAL",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.Black,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.1.sp,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }
                    Surface(
                        color = Color.Transparent,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.2.dp, Color.Black.copy(alpha = 0.75f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("free_fire_india_headline")
                    ) {
                        Text(
                            text = AdminConfig.FREE_FIRE_INDIA_HEADLINE,
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.Black,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.2.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                }

                // Connection & Device Verification Status Transparent Box
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.Transparent)
                        .border(1.dp, Color.Black.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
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
                            color = Color.Black
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(if (isCloudSyncActive) ApexPrimaryEmerald else Color.Black)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isCloudSyncActive) "CONNECTED" else "CONNECTING...",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.Black,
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
                            color = Color.Black
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Shield,
                                contentDescription = null,
                                tint = Color.Black,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "VERIFIED (${localDeviceName.take(18)})",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.Black,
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
                            color = ApexTextSecondary
                        )
                        Text(
                            text = localDeviceId.take(14),
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = Color.Black
                        )
                    }
                }

                // Single VIP Access Key Input
                OutlinedTextField(
                    value = enteredKey,
                    onValueChange = { enteredKey = it.uppercase() },
                    label = { Text("Access Key", color = Color.Black) },
                    placeholder = { Text("Enter VIP Access Key", color = ApexTextMuted) },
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
                            tint = Color.Black
                        )
                    },
                    trailingIcon = {
                        IconButton(onClick = { showAccessKey = !showAccessKey }) {
                            Icon(
                                imageVector = if (showAccessKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = "Toggle Access Key Visibility",
                                tint = Color.Black
                            )
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color.Black,
                        unfocusedBorderColor = Color.Black.copy(alpha = 0.65f),
                        focusedLabelColor = Color.Black,
                        unfocusedLabelColor = Color.Black,
                        focusedTextColor = Color.Black,
                        unfocusedTextColor = Color.Black,
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        cursorColor = Color.Black
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("access_key_input")
                )

                // Failed Attempt Lockout Banner
                if (isLockedOut) {
                    Surface(
                        color = Color.Transparent,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.2.dp, ApexDangerRed),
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
                                color = Color.Black,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Error / Info Banner
                if (!activationMessage.isNullOrBlank()) {
                    Surface(
                        color = Color.Transparent,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            1.2.dp,
                            if (activationIsError) ApexDangerRed else Color.Black
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("user_auth_message_banner")
                    ) {
                        Text(
                            text = activationMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.Black,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                // Single Key LOGIN Button (Transparent with black border & black text)
                Button(
                    onClick = { onActivateKey(enteredKey) },
                    enabled = !isBusy && !isLockedOut && enteredKey.trim().length >= 4,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.Transparent,
                        contentColor = Color.Black,
                        disabledContainerColor = Color.Transparent,
                        disabledContentColor = Color.Black.copy(alpha = 0.45f)
                    ),
                    border = BorderStroke(1.5.dp, Color.Black),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("login_button")
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(
                            color = Color.Black,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("VERIFYING CREDENTIALS...", fontWeight = FontWeight.ExtraBold, color = Color.Black)
                    } else {
                        Icon(
                            imageVector = Icons.Default.VerifiedUser,
                            contentDescription = null,
                            tint = Color.Black
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "LOGIN",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.sp,
                            color = Color.Black
                        )
                    }
                }

                Text(
                    text = "Backend SHA-256 Access Key verification • Protected by Keystore AES-256-GCM.",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.Black,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

/**
 * Isolated Admin Google Sign-In Screen used solely by AdminPanelActivity.
 * Restricted exclusively via SHA-256 hash verification.
 * No Admin Key input is used and no owner email is ever exposed in UI or source.
 */
@Composable
fun AdminMasterLoginScreen(
    isBusy: Boolean,
    statusMessage: String?,
    lockoutRemainingSec: Long,
    onGoogleSignInSuccess: () -> Unit,
    onGoogleSignInError: (String) -> Unit,
    onReturnToUserTerminal: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isLockedOut = lockoutRemainingSec > 0L

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Transparent)
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = Color.Transparent,
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier
                .widthIn(max = 500.dp)
                .fillMaxWidth()
                .border(1.5.dp, Color.Black.copy(alpha = 0.7f), RoundedCornerShape(22.dp))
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
                        .background(Color.Transparent)
                        .border(2.dp, Color.Black, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.AdminPanelSettings,
                        contentDescription = "Administrator Control Center",
                        tint = Color.Black,
                        modifier = Modifier.size(38.dp)
                    )
                }

                Text(
                    text = "APEX CONTROL CENTER",
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.Black,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = "Direct Google Admin Login • No Key Required",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.Black,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )

                Surface(
                    color = Color.Transparent,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.2.dp, Color.Black),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "PROTECTED OWNER GOOGLE AUTH",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.Black,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = AdminConfig.AUTHORIZED_ADMIN_EMAIL,
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            color = Color.Black,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                if (isLockedOut) {
                    Surface(
                        color = Color.Transparent,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, ApexDangerRed),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_auth_lockout_banner")
                    ) {
                        Text(
                            text = "Admin verification cooldown active. Retry in ${lockoutRemainingSec}s.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.Black,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                if (!statusMessage.isNullOrBlank()) {
                    Surface(
                        color = Color.Transparent,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, Color.Black.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = statusMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.Black,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                if (isBusy) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(vertical = 4.dp)
                    ) {
                        CircularProgressIndicator(
                            color = Color.Black,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "VERIFYING GOOGLE ADMIN...",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.Black,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }

                if (!isLockedOut) {
                    ApexGoogleSignInButton(
                        onAuthSuccess = onGoogleSignInSuccess,
                        onAuthError = onGoogleSignInError,
                        label = "LOGIN WITH GOOGLE ADMIN"
                    )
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
                        tint = Color.Black
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Return to UNBAN App", color = Color.Black, fontWeight = FontWeight.Bold)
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
            .background(Color.Transparent)
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = Color.Transparent,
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
                    color = Color.Black,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = "Your authorized session window has ended.\nComplete cleanup or log in with a valid access key.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.Black,
                    textAlign = TextAlign.Center
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.Transparent)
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
                            color = Color.Black,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }

                if (!cleanupError.isNullOrBlank()) {
                    Surface(
                        color = Color.Transparent,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, ApexDangerRed),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = cleanupError,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.Black,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                if (!shizukuAuthorized && isCleanupFailed) {
                    OutlinedButton(
                        onClick = onConnectShizuku,
                        border = BorderStroke(1.dp, Color.Black),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("expired_connect_shizuku_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Security,
                            contentDescription = null,
                            tint = Color.Black
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "AUTHORIZE SHIZUKU CLEANUP",
                            color = Color.Black,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Button(
                    onClick = onRemoveFileAndExit,
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.Transparent,
                        contentColor = Color.Black
                    ),
                    border = BorderStroke(1.5.dp, if (isCleanupFailed) Color.Black else ApexDangerRed),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("remove_file_and_exit_button")
                ) {
                    Icon(
                        imageVector = if (isCleanupFailed) Icons.Default.Refresh else Icons.Default.DeleteForever,
                        contentDescription = null,
                        tint = Color.Black
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isCleanupFailed) "RETRY CLEANUP" else "REMOVE CONFIG & EXIT",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.Black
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
                        tint = Color.Black,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Enter VIP Access Key",
                        color = Color.Black,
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
    onSecretAdminTap: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var secretTapCount by remember { mutableIntStateOf(0) }
    var lastSecretTapMillis by remember { mutableLongStateOf(0L) }
    val requiredVersionLabel = globalConfig.appVersionName.trim().ifEmpty {
        globalConfig.latestAppVersion.toString()
    }
    val installedVersionLabel = com.example.BuildConfig.VERSION_NAME

    val headline = when {
        isDeviceLocked -> "DEVICE ACCESS RESTRICTED"
        isUpdateRequired -> "NEW APP UPDATE REQUIRED (v$requiredVersionLabel)"
        else -> "MAINTENANCE MODE ACTIVE"
    }
    val subText = when {
        isDeviceLocked ->
            "This device has been remotely locked by the administrator. Protected terminal features are disabled."
        isUpdateRequired ->
            "Installed Version: v$installedVersionLabel  •  Latest Online Version: v$requiredVersionLabel\n\nA new update is live on the official channel. Please update your app to v$requiredVersionLabel to continue.\n${globalConfig.updateDescription}"
        else ->
            "APEX X DX BOSS is currently undergoing scheduled maintenance. ${globalConfig.updateDescription}"
    }

    val context = LocalContext.current
    val channelUpdateUrl = globalConfig.updateLink.trim().takeIf {
        !AdminConfig.isLegacyOrEmptyTelegramUrl(it)
    } ?: AdminConfig.DEFAULT_TELEGRAM_URL
    val directApkUrl = globalConfig.apkDownloadUrl.trim()
    val primaryTargetUrl = directApkUrl.ifEmpty { channelUpdateUrl }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Transparent)
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = Color.Transparent,
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier
                .widthIn(max = 500.dp)
                .fillMaxWidth()
                .border(1.5.dp, Color.Black.copy(alpha = 0.7f), RoundedCornerShape(22.dp))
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
                    tint = Color.Black,
                    modifier = Modifier
                        .size(48.dp)
                        .clickable {
                            val now = System.currentTimeMillis()
                            if (now - lastSecretTapMillis > 2500L) {
                                secretTapCount = 1
                            } else {
                                secretTapCount += 1
                            }
                            lastSecretTapMillis = now
                            if (secretTapCount >= 5) {
                                secretTapCount = 0
                                onSecretAdminTap()
                            }
                        }
                )
                Text(
                    text = headline,
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.Black,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = subText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.Black,
                    textAlign = TextAlign.Center
                )

                Surface(
                    color = Color.Transparent,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, Color.Black.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "OFFICIAL CHANNEL UPDATE LINK",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.Black,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 10.sp
                        )
                        Text(
                            text = primaryTargetUrl,
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            color = Color.Black,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                Button(
                    onClick = {
                        try {
                            val intent = Intent(
                                Intent.ACTION_VIEW,
                                Uri.parse(primaryTargetUrl)
                            ).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            context.startActivity(intent)
                        } catch (_: Throwable) {
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.Transparent,
                        contentColor = Color.Black
                    ),
                    border = BorderStroke(1.5.dp, Color.Black),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("restricted_screen_update_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = null,
                        tint = Color.Black,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isUpdateRequired) "UPDATE APP NOW (OPEN CHANNEL LINK)" else "OPEN OFFICIAL TELEGRAM CHANNEL",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.sp,
                        color = Color.Black
                    )
                }

                if (directApkUrl.isNotEmpty() && directApkUrl != channelUpdateUrl) {
                    OutlinedButton(
                        onClick = {
                            try {
                                val intent = Intent(
                                    Intent.ACTION_VIEW,
                                    Uri.parse(channelUpdateUrl)
                                ).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                context.startActivity(intent)
                            } catch (_: Throwable) {
                            }
                        },
                        border = BorderStroke(1.2.dp, Color.Black),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                    ) {
                        Text(
                            text = "JOIN TELEGRAM CHANNEL FOR UPDATE",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = Color.Black
                        )
                    }
                }
            }
        }
    }
}

/**
 * 3-Day (72-Hour) Per-Device Update Lock / Global Admin Lock Screen with Telegram Channel Redirect.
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
            .background(Color.Transparent)
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = Color.Transparent,
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .border(1.5.dp, ApexDangerRed.copy(alpha = 0.85f), RoundedCornerShape(22.dp))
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
                    color = Color.Black,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = controlState.lockMessage.ifBlank { AdminConfig.DEFAULT_LOCK_MESSAGE },
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color.Black,
                    textAlign = TextAlign.Center
                )

                if (installedVersionLabel.isNotBlank()) {
                    Text(
                        text = "Installed APK: $installedVersionLabel — Download & install the new APK to unlock this device.",
                        style = MaterialTheme.typography.labelMedium,
                        fontFamily = FontFamily.Monospace,
                        color = Color.Black,
                        textAlign = TextAlign.Center
                    )
                }

                Surface(
                    color = Color.Transparent,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, Color.Black.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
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
                            color = Color.Black,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = resolvedTelegramUrl,
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            color = Color.Black,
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
                        border = BorderStroke(1.dp, Color.Black),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("download_new_apk_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = null,
                            tint = Color.Black
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "DOWNLOAD NEW APK UPDATE",
                            color = Color.Black,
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
                        containerColor = Color.Transparent,
                        contentColor = Color.Black
                    ),
                    border = BorderStroke(1.5.dp, Color.Black),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("join_telegram_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = null,
                        tint = Color.Black
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = controlState.telegramButtonText.ifBlank { AdminConfig.DEFAULT_BUTTON_TEXT },
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.Black
                    )
                }
            }
        }
    }
}
