package com.example.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Verified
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import com.example.cloud.AdminConfig
import com.example.cloud.ApexGoogleSignInButton
import com.example.cloud.GlobalAppConfig
import com.example.cloud.GoogleAuthHelper
import com.example.cloud.LicenseKeyRecord
import com.example.cloud.UidRequestRecord
import com.example.cloud.UidRequestStatus
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.example.data.ApexSettings
import com.example.data.DestinationValidationState
import com.example.data.EncryptionSecurityStatus
import com.example.data.MainNavTab
import com.example.data.ManagedDeploymentRecord
import com.example.data.OperationHistoryEntity
import com.example.data.SelectedSourceFile
import com.example.data.ShizukuConnectionState
import com.example.domain.OverlayDisplayMode
import com.example.ui.theme.ApexBorder
import com.example.ui.theme.ApexCardBg
import com.example.ui.theme.ApexChampagneGold
import com.example.ui.theme.ApexCyanAccent
import com.example.ui.theme.ApexCyanContainer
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

@Composable
fun VipDashboardTab(
    shizukuState: ShizukuConnectionState,
    activeLicenseRecord: LicenseKeyRecord?,
    autoLockRemainingSeconds: Long,
    isAutoLockWarning: Boolean,
    isCloudSyncActive: Boolean,
    isOverlayServiceRunning: Boolean,
    isOverlaySwitchOn: Boolean,
    isBusy: Boolean,
    enteredGameUid: String,
    uidValidationError: String?,
    uidSubmissionMessage: String?,
    countdownSecondsRemaining: Int?,
    uidRequests: List<UidRequestRecord>,
    globalConfig: GlobalAppConfig,
    onUidInputChanged: (String) -> Unit,
    onSubmitUid: () -> Unit,
    onOpenTerminalTab: () -> Unit,
    onStartOverlayCommand: () -> Unit,
    onStopOverlayCommand: () -> Unit,
    onAuthorizeShizuku: () -> Unit,
    onOpenSetupGuide: () -> Unit,
    onLogoutSession: () -> Unit,
    githubSyncStatus: String = "NOT CONFIGURED",
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val telegramUrl = globalConfig.updateLink.trim().takeIf {
        !AdminConfig.isLegacyOrEmptyTelegramUrl(it)
    } ?: AdminConfig.DEFAULT_TELEGRAM_URL

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp)
            .testTag("vip_dashboard_tab"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        ApexTerminalHeroHeader(
            shizukuState = shizukuState,
            isOverlayRunning = isOverlayServiceRunning,
            onOpenSetupGuide = onOpenSetupGuide,
            isDeviceVerified = true
        )

        // Pre-expiry 90-hour device update warning banner (<= 60 minutes remaining)
        AnimatedVisibility(visible = isAutoLockWarning && autoLockRemainingSeconds > 0L) {
            Surface(
                color = ApexDangerContainer,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.5.dp, ApexDangerRed),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("auto_lock_pre_expiry_warning_banner")
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.WarningAmber,
                        contentDescription = "Session Expiring Soon",
                        tint = ApexDangerRed
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "90-HOUR DEVICE UPDATE WARNING",
                            style = MaterialTheme.typography.labelMedium,
                            color = ApexDangerRed,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "Device window ends in ${AdminConfig.formatDurationHms(autoLockRemainingSeconds)}. Join Telegram for the new APK update.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ApexTextPrimary
                        )
                    }
                }
            }
        }

        // VIP Session & 15h Timer Glass Card
        Surface(
            color = ApexCardBg,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, ApexGoldBorder, RoundedCornerShape(16.dp))
                .testTag("vip_session_status_card")
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Verified,
                            contentDescription = "VIP Verified",
                            tint = ApexChampagneGold,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "VIP ACCESS SESSION",
                            style = MaterialTheme.typography.titleSmall,
                            color = ApexChampagneGold,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    Surface(
                        color = ApexEmeraldContainer,
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, ApexPrimaryEmerald)
                    ) {
                        Text(
                            text = activeLicenseRecord?.maskedKey ?: AdminConfig.DEFAULT_USER_ACCESS_KEY_MASKED,
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = ApexPrimaryEmerald,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(ApexElevatedBg)
                        .border(1.dp, ApexBorder, RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Timer,
                            contentDescription = "90h Device Window Timer",
                            tint = if (isAutoLockWarning) ApexDangerRed else ApexLuxuryGold,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "DEVICE WINDOW (90H)",
                                style = MaterialTheme.typography.labelSmall,
                                color = ApexTextSecondary
                            )
                            Text(
                                text = if (autoLockRemainingSeconds > 0L) {
                                    AdminConfig.formatDurationHms(autoLockRemainingSeconds)
                                } else {
                                    "ACTIVE"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontFamily = FontFamily.Monospace,
                                color = if (isAutoLockWarning) ApexDangerRed else ApexChampagneGold,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = onLogoutSession,
                        border = BorderStroke(1.dp, ApexDangerRed.copy(alpha = 0.7f)),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("dashboard_logout_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                            contentDescription = "Logout",
                            tint = ApexDangerRed,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "LOGOUT",
                            color = ApexDangerRed,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                }

                // Cloud Sync, GitHub Server & Shizuku Quick Indicators
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    VipTelemetryChip(
                        label = "FIREBASE (1%)",
                        value = if (isCloudSyncActive) "MINIMAL" else "CONNECTING",
                        accent = if (isCloudSyncActive) ApexPrimaryEmerald else ApexLuxuryGold,
                        modifier = Modifier.weight(1f)
                    )
                    VipTelemetryChip(
                        label = "GITHUB (99%)",
                        value = if (globalConfig.githubServerUrl.isNotBlank()) "ACTIVE" else "STANDBY",
                        accent = if (globalConfig.githubServerUrl.isNotBlank()) ApexCyanAccent else ApexTextSecondary,
                        modifier = Modifier.weight(1f)
                    )
                    VipTelemetryChip(
                        label = "SHIZUKU",
                        value = shizukuState.statusTitle,
                        accent = if (shizukuState.isAuthorized) ApexPrimaryEmerald else ApexLuxuryGold,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (globalConfig.githubServerUrl.isNotBlank()) {
                    Text(
                        text = "GitHub Server: $githubSyncStatus",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = ApexCyanAccent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (!shizukuState.isAuthorized) {
                    Button(
                        onClick = onAuthorizeShizuku,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ApexLuxuryGold,
                            contentColor = ApexMainBg
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("dashboard_authorize_shizuku_button")
                    ) {
                        Icon(imageVector = Icons.Default.Security, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("AUTHORIZE SHIZUKU", fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }

        // Game UID Submission & Request Tracking Card
        Surface(
            color = ApexCardBg,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, ApexPrimaryEmerald.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                .testTag("dashboard_uid_submission_card")
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "ENTER GAME UID",
                    style = MaterialTheme.typography.titleSmall,
                    color = ApexChampagneGold,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "Submit a numeric Free Fire UID (6–15 digits) to log a tracked service request.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ApexTextSecondary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = enteredGameUid,
                        onValueChange = onUidInputChanged,
                        placeholder = {
                            Text(
                                text = "Numeric UID (6–15 digits)",
                                fontFamily = FontFamily.Monospace,
                                color = ApexTextMuted
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(onDone = { onSubmitUid() }),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ApexPrimaryEmerald,
                            unfocusedBorderColor = ApexBorder,
                            focusedTextColor = ApexTextPrimary,
                            unfocusedTextColor = ApexTextPrimary,
                            focusedContainerColor = ApexMainBg,
                            unfocusedContainerColor = ApexMainBg
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("dashboard_uid_input")
                    )

                    Button(
                        onClick = onSubmitUid,
                        enabled = countdownSecondsRemaining == null,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ApexPrimaryEmerald,
                            contentColor = ApexMainBg
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .height(54.dp)
                            .testTag("dashboard_submit_uid_button")
                    ) {
                        if (countdownSecondsRemaining != null) {
                            CircularProgressIndicator(
                                color = ApexMainBg,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("${countdownSecondsRemaining}s", fontWeight = FontWeight.ExtraBold)
                        } else {
                            Text("SUBMIT UID", fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }

                if (!uidValidationError.isNullOrBlank()) {
                    Text(
                        text = "[!] $uidValidationError",
                        style = MaterialTheme.typography.bodySmall,
                        color = ApexDangerRed,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.testTag("dashboard_uid_error_text")
                    )
                }

                if (!uidSubmissionMessage.isNullOrBlank()) {
                    Surface(
                        color = ApexEmeraldContainer,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, ApexPrimaryEmerald),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("uid_submission_success_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = "Request Submitted",
                                tint = ApexPrimaryEmerald,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = uidSubmissionMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = ApexPrimaryEmerald,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }

                uidRequests.firstOrNull()?.let { latest ->
                    UidRequestItemCard(request = latest)
                }
            }
        }

        // Terminal & Overlay Quick Launch Card
        Surface(
            color = ApexCardBg,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, ApexBorder, RoundedCornerShape(16.dp))
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "HACKER TERMINAL & FLOATING OVERLAY",
                    style = MaterialTheme.typography.titleSmall,
                    color = ApexPrimaryEmerald,
                    fontWeight = FontWeight.ExtraBold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onOpenTerminalTab,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ApexEmeraldContainer,
                            contentColor = ApexPrimaryEmerald
                        ),
                        border = BorderStroke(1.dp, ApexPrimaryEmerald),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("dashboard_open_terminal_button")
                    ) {
                        Icon(imageVector = Icons.Default.Terminal, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("OPEN TERMINAL", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }

                    Button(
                        onClick = {
                            if (isOverlaySwitchOn) onStopOverlayCommand() else onStartOverlayCommand()
                        },
                        enabled = shizukuState.isAuthorized && !isBusy,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isOverlaySwitchOn) ApexDangerRed else ApexPrimaryEmerald,
                            contentColor = if (isOverlaySwitchOn) Color.White else ApexMainBg
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("dashboard_quick_overlay_button")
                    ) {
                        Icon(
                            imageVector = if (isOverlaySwitchOn) Icons.Default.Stop else Icons.Default.PlayArrow,
                            contentDescription = null
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isOverlaySwitchOn) "STOP" else "START",
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }

        // Official Telegram Channel Card
        Surface(
            color = ApexCardBg,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, ApexGoldBorder, RoundedCornerShape(16.dp))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "OFFICIAL VIP SUPPORT CHANNEL",
                        style = MaterialTheme.typography.labelMedium,
                        color = ApexChampagneGold,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = telegramUrl,
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = ApexTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                OutlinedButton(
                    onClick = {
                        try {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse(telegramUrl)).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                            )
                        } catch (_: Throwable) {
                        }
                    },
                    border = BorderStroke(1.dp, ApexChampagneGold),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("dashboard_telegram_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = "Open Telegram Channel",
                        tint = ApexChampagneGold,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("JOIN", color = ApexChampagneGold, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun ShizukuTab(
    shizukuState: ShizukuConnectionState,
    encryptionStatus: EncryptionSecurityStatus,
    isOverlayPermissionGranted: Boolean,
    isOverlayServiceRunning: Boolean,
    overlayDisplayMode: OverlayDisplayMode,
    isOverlaySwitchOn: Boolean,
    isBusy: Boolean,
    destinationPath: String,
    validationState: DestinationValidationState,
    selectedSourceFile: SelectedSourceFile?,
    managedDeployment: ManagedDeploymentRecord?,
    onConnectShizuku: () -> Unit,
    onRefreshShizuku: () -> Unit,
    onOpenShizukuApp: () -> Unit,
    onOpenGuide: () -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onToggleOverlayService: (Boolean) -> Unit,
    onChangeOverlayMode: (OverlayDisplayMode) -> Unit,
    onToggleDeploymentSwitch: (Boolean) -> Unit,
    onValidatePath: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp)
            .testTag("shizuku_tab"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        ShizukuConnectionCard(
            shizukuState = shizukuState,
            isDeviceVerified = true,
            onConnectClick = onConnectShizuku,
            onRefreshClick = onRefreshShizuku,
            onOpenShizukuApp = onOpenShizukuApp,
            onOpenGuide = onOpenGuide
        )

        FloatingOverlayControlCard(
            isOverlayPermissionGranted = isOverlayPermissionGranted,
            isOverlayServiceRunning = isOverlayServiceRunning,
            overlayDisplayMode = overlayDisplayMode,
            isOverlaySwitchOn = isOverlaySwitchOn,
            isBusy = isBusy,
            onRequestOverlayPermission = onRequestOverlayPermission,
            onToggleOverlayService = onToggleOverlayService,
            onChangeOverlayMode = onChangeOverlayMode,
            onToggleDeploymentSwitch = onToggleDeploymentSwitch
        )

        // Vault & Target Path Card
        Surface(
            color = ApexCardBg,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, ApexBorder, RoundedCornerShape(16.dp))
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "ENCRYPTED CONFIG & TARGET PATH",
                    style = MaterialTheme.typography.titleSmall,
                    color = ApexChampagneGold,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "Vault Security: ${encryptionStatus.storageSecurityLabel} (${encryptionStatus.configurationIntegrityStatus})",
                    style = MaterialTheme.typography.bodySmall,
                    color = ApexPrimaryEmerald
                )
                Text(
                    text = "Source: ${selectedSourceFile?.displayName ?: AdminConfig.DEFAULT_CONFIG_FILE_NAME} (${selectedSourceFile?.sizeBytes ?: 0L} B)",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = ApexTextSecondary
                )
                Text(
                    text = "Target Path: $destinationPath",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = ApexCyanAccent
                )
                managedDeployment?.let { dep ->
                    Text(
                        text = "Active Deployment SHA-256: ${dep.sha256Checksum.take(24)}...",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = ApexPrimaryEmerald
                    )
                }
                OutlinedButton(
                    onClick = onValidatePath,
                    border = BorderStroke(1.dp, ApexCyanAccent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("validate_destination_button")
                ) {
                    Icon(imageVector = Icons.Default.Refresh, contentDescription = null, tint = ApexCyanAccent)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("VERIFY TARGET PATH VIA SHIZUKU", color = ApexCyanAccent, fontWeight = FontWeight.Bold)
                }
                if (validationState is DestinationValidationState.Valid) {
                    Text(
                        text = validationState.message,
                        style = MaterialTheme.typography.labelSmall,
                        color = ApexPrimaryEmerald
                    )
                } else if (validationState is DestinationValidationState.Error) {
                    Text(
                        text = validationState.message,
                        style = MaterialTheme.typography.labelSmall,
                        color = ApexDangerRed
                    )
                }
            }
        }
    }
}

@Composable
fun RequestsTab(
    uidRequests: List<UidRequestRecord>,
    operationHistory: List<OperationHistoryEntity>,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp)
            .testTag("requests_tab"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Surface(
            color = ApexCardBg,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, ApexGoldBorder, RoundedCornerShape(16.dp))
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "SUBMITTED GAME UID REQUESTS (${uidRequests.size})",
                        style = MaterialTheme.typography.titleSmall,
                        color = ApexChampagneGold,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "REAL-TIME SYNC",
                        style = MaterialTheme.typography.labelSmall,
                        color = ApexPrimaryEmerald,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (uidRequests.isEmpty()) {
                    Text(
                        text = "No UID requests submitted yet from this device. Submit a numeric UID from Dashboard or Terminal.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ApexTextSecondary
                    )
                } else {
                    uidRequests.forEach { req ->
                        UidRequestItemCard(request = req)
                    }
                }
            }
        }

        OperationHistoryCard(
            history = operationHistory,
            onClearHistory = onClearHistory
        )
    }
}

@Composable
fun SettingsTab(
    settings: ApexSettings,
    autoLockRemainingSeconds: Long,
    activeLicenseRecord: LicenseKeyRecord?,
    versionName: String,
    onUpdateSettings: ((ApexSettings) -> ApexSettings) -> Unit,
    onLogoutSession: () -> Unit,
    githubSyncStatus: String = "NOT CONFIGURED",
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var firebaseUserLabel by remember {
        mutableStateOf(
            try {
                Firebase.auth.currentUser?.email ?: Firebase.auth.currentUser?.uid
            } catch (_: Throwable) {
                null
            }
        )
    }
    var authStatusFeedback by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp)
            .testTag("settings_tab"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SafetySettingsCard(
            settings = settings,
            onUpdateSettings = onUpdateSettings
        )

        Surface(
            color = ApexCardBg,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, ApexGoldBorder, RoundedCornerShape(16.dp))
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "FIREBASE AUTH & GITHUB SERVER",
                    style = MaterialTheme.typography.titleSmall,
                    color = ApexCyanAccent,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "GitHub Remote Server: $githubSyncStatus",
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = ApexTextPrimary
                )
                if (!firebaseUserLabel.isNullOrBlank()) {
                    Text(
                        text = "Google Account: $firebaseUserLabel",
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = ApexPrimaryEmerald
                    )
                    OutlinedButton(
                        onClick = {
                            GoogleAuthHelper.signOutGoogleAuth(credentialManager, scope) {
                                firebaseUserLabel = null
                                authStatusFeedback = "Google Auth signed out."
                            }
                        },
                        border = BorderStroke(1.dp, ApexDangerRed),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_google_sign_out_button")
                    ) {
                        Text("SIGN OUT GOOGLE AUTH", color = ApexDangerRed, fontWeight = FontWeight.Bold)
                    }
                } else {
                    ApexGoogleSignInButton(
                        onAuthSuccess = {
                            firebaseUserLabel = try {
                                Firebase.auth.currentUser?.email ?: Firebase.auth.currentUser?.uid
                            } catch (_: Throwable) {
                                "Verified"
                            }
                            authStatusFeedback = null
                        },
                        onAuthError = { err ->
                            authStatusFeedback = err
                        }
                    )
                }
                if (!authStatusFeedback.isNullOrBlank()) {
                    Text(
                        text = authStatusFeedback.orEmpty(),
                        style = MaterialTheme.typography.labelSmall,
                        color = ApexChampagneGold
                    )
                }
            }
        }

        Surface(
            color = ApexCardBg,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, ApexGoldBorder, RoundedCornerShape(16.dp))
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "SECURITY & SESSION GOVERNANCE",
                    style = MaterialTheme.typography.titleSmall,
                    color = ApexChampagneGold,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "Access ID: ${activeLicenseRecord?.maskedKey ?: AdminConfig.DEFAULT_USER_ACCESS_KEY_MASKED}",
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = ApexPrimaryEmerald
                )
                Text(
                    text = "90-Hour Device Timer: ${AdminConfig.formatDurationHms(autoLockRemainingSeconds)}",
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = ApexTextPrimary
                )
                Button(
                    onClick = onLogoutSession,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ApexDangerRed,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("settings_logout_button")
                ) {
                    Icon(imageVector = Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("LOGOUT VIP SESSION", fontWeight = FontWeight.ExtraBold)
                }
            }
        }

        ApexAppFooter(versionName = versionName)
    }
}

@Composable
private fun VipTelemetryChip(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(ApexMainBg)
            .border(1.dp, ApexBorder, RoundedCornerShape(10.dp))
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = ApexTextMuted,
            fontSize = 9.sp
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall,
            fontFamily = FontFamily.Monospace,
            color = accent,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun UidRequestItemCard(
    request: UidRequestRecord,
    modifier: Modifier = Modifier
) {
    val badgeColor = when (request.statusEnum) {
        UidRequestStatus.PENDING -> ApexLuxuryGold
        UidRequestStatus.PROCESSING -> ApexCyanAccent
        UidRequestStatus.COMPLETED -> ApexPrimaryEmerald
        UidRequestStatus.REJECTED -> ApexDangerRed
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(ApexMainBg)
            .border(1.dp, badgeColor.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
            .padding(12.dp)
            .testTag("uid_request_card_${request.requestId}"),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "UID: ${request.uid}",
                style = MaterialTheme.typography.titleSmall,
                fontFamily = FontFamily.Monospace,
                color = ApexTextPrimary,
                fontWeight = FontWeight.ExtraBold
            )
            Surface(
                color = badgeColor.copy(alpha = 0.16f),
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, badgeColor)
            ) {
                Text(
                    text = request.statusEnum.label,
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = badgeColor,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
        }
        Text(
            text = "Request ID: ${request.requestId} • Submitted: ${AdminConfig.formatTimestampDate(request.createdAtMillis)}",
            style = MaterialTheme.typography.labelSmall,
            color = ApexTextMuted
        )
        if (request.note.isNotBlank()) {
            Text(
                text = request.note,
                style = MaterialTheme.typography.bodySmall,
                color = ApexTextSecondary
            )
        }
    }
}
