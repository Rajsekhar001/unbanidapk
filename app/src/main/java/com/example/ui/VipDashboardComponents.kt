package com.example.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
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
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Minimize
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WarningAmber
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.cloud.AdminConfig
import com.example.cloud.GlobalAppConfig
import com.example.cloud.LicenseKeyRecord
import com.example.cloud.UidRequestRecord
import com.example.cloud.UidRequestStatus
import com.example.data.ShizukuConnectionState
import com.example.domain.OverlayDisplayMode
import com.example.ui.theme.ApexBorder
import com.example.ui.theme.ApexChampagneGold
import com.example.ui.theme.ApexCyanAccent
import com.example.ui.theme.ApexDangerContainer
import com.example.ui.theme.ApexDangerRed
import com.example.ui.theme.ApexGoldBorder
import com.example.ui.theme.ApexLuxuryGold
import com.example.ui.theme.ApexPrimaryEmerald
import com.example.ui.theme.ApexTextMuted

@Composable
fun VipDashboardTab(
    shizukuState: ShizukuConnectionState,
    isRootModeActive: Boolean,
    activeLicenseRecord: LicenseKeyRecord?,
    autoLockRemainingSeconds: Long,
    isAutoLockWarning: Boolean,
    isCloudSyncActive: Boolean,
    isOverlayPermissionGranted: Boolean,
    isOverlayServiceRunning: Boolean,
    overlayDisplayMode: OverlayDisplayMode,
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
    onStartOverlayCommand: () -> Unit,
    onStopOverlayCommand: () -> Unit,
    onAuthorizeShizuku: () -> Unit,
    onRefreshShizuku: () -> Unit,
    onOpenShizukuApp: () -> Unit,
    onOpenSetupGuide: () -> Unit,
    onSelectRootUserChoice: (Boolean) -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onToggleOverlayService: (Boolean) -> Unit,
    onChangeOverlayMode: (OverlayDisplayMode) -> Unit,
    onLogoutSession: () -> Unit,
    onSecretAdminTap: () -> Unit = {},
    onUidBoxClicked: () -> Unit = {},
    githubSyncStatus: String = "NOT CONFIGURED",
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var secretTapCount by remember { mutableIntStateOf(0) }
    var lastSecretTapMillis by remember { mutableLongStateOf(0L) }
    val uidInputInteractionSource = remember { MutableInteractionSource() }

    LaunchedEffect(uidInputInteractionSource) {
        uidInputInteractionSource.interactions.collect { interaction ->
            if (interaction is PressInteraction.Release) {
                onUidBoxClicked()
            }
        }
    }

    val telegramUrl = globalConfig.updateLink.trim().takeIf {
        !AdminConfig.isLegacyOrEmptyTelegramUrl(it)
    } ?: AdminConfig.DEFAULT_TELEGRAM_URL

    val isPrivilegedReady = shizukuState.isAuthorized || isRootModeActive
    val connectionModeLabel = when {
        isRootModeActive -> "ROOT SU MODE"
        shizukuState is ShizukuConnectionState.Authorized -> "SHIZUKU CONNECTED"
        shizukuState is ShizukuConnectionState.PermissionRequired -> "PERMISSION REQUIRED"
        shizukuState is ShizukuConnectionState.ServiceNotRunning -> "NOT RUNNING"
        else -> "NOT INSTALLED"
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp)
            .testTag("vip_dashboard_tab"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. UNBAN HERO & 90H VIP SESSION CARD (Transparent Glass + Black Text)
        Surface(
            color = Color.Transparent,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.4.dp, Color.Black, RoundedCornerShape(18.dp))
                .testTag("vip_session_status_card")
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(CircleShape)
                                .background(Color.Transparent)
                                .border(1.5.dp, Color.Black, CircleShape)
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
                                .testTag("hero_apex_logo"),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.apex_vip_logo),
                                contentDescription = "APEX X DX BOSS Emblem",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "APEX X DX BOSS",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color.Black,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.testTag("unban_screen_title")
                                )
                                Surface(
                                    color = Color.Transparent,
                                    shape = RoundedCornerShape(6.dp),
                                    border = BorderStroke(1.2.dp, Color.Black)
                                ) {
                                    Text(
                                        text = "UNBAN",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.Black,
                                        fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(
                                text = AdminConfig.FREE_FIRE_INDIA_HEADLINE,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.Black,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.7.sp,
                                modifier = Modifier.testTag("hero_free_fire_india_headline")
                            )
                        }
                    }

                    IconButton(
                        onClick = onOpenSetupGuide,
                        modifier = Modifier.testTag("open_setup_guide_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.HelpOutline,
                            contentDescription = "Setup Guide",
                            tint = Color.Black
                        )
                    }
                }

                // 90H Device Timer & Logout Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.Transparent)
                        .border(1.dp, ApexBorder, RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Timer,
                            contentDescription = "3-Day (72H) Device Window",
                            tint = if (isAutoLockWarning) ApexDangerRed else Color.Black,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "DEVICE WINDOW (3 DAYS / 72H) • ${activeLicenseRecord?.maskedKey ?: AdminConfig.DEFAULT_USER_ACCESS_KEY_MASKED}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.Black,
                                fontSize = 10.sp
                            )
                            Text(
                                text = if (autoLockRemainingSeconds > 0L) {
                                    AdminConfig.formatDurationHms(autoLockRemainingSeconds)
                                } else {
                                    "ACTIVE"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontFamily = FontFamily.Monospace,
                                color = if (isAutoLockWarning) ApexDangerRed else Color.Black,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = onLogoutSession,
                        border = BorderStroke(1.2.dp, ApexDangerRed),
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

                // Minimal Telemetry Strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    VipTelemetryChip(
                        label = "FIREBASE",
                        value = if (isCloudSyncActive) "SYNCED" else "OFFLINE",
                        accent = Color.Black,
                        modifier = Modifier.weight(1f)
                    )
                    VipTelemetryChip(
                        label = "GITHUB",
                        value = if (globalConfig.githubServerUrl.isNotBlank()) "ACTIVE" else "STANDBY",
                        accent = Color.Black,
                        modifier = Modifier.weight(1f)
                    )
                    VipTelemetryChip(
                        label = "ACCESS",
                        value = if (isRootModeActive) "ROOT SU" else shizukuState.statusTitle,
                        accent = Color.Black,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (globalConfig.githubServerUrl.isNotBlank()) {
                    Text(
                        text = "GitHub Server: $githubSyncStatus",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = Color.Black,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Pre-expiry 90-hour warning banner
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
                            text = "3-DAY (72H) DEVICE UPDATE WARNING",
                            style = MaterialTheme.typography.labelMedium,
                            color = ApexDangerRed,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "Device window ends in ${AdminConfig.formatDurationHms(autoLockRemainingSeconds)}. Join Telegram for the new APK update.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.Black
                        )
                    }
                }
            }
        }

        // 2. TOP OPERATIONAL CARD: SHIZUKU / ROOT CONNECTION
        Surface(
            color = Color.Transparent,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.4.dp, Color.Black, RoundedCornerShape(16.dp))
                .testTag("unban_shizuku_root_card")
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
                            imageVector = if (isRootModeActive) Icons.Default.AdminPanelSettings else Icons.Default.Security,
                            contentDescription = null,
                            tint = Color.Black,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "SHIZUKU / ROOT CONNECTION",
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.Black,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }

                    Surface(
                        color = Color.Transparent,
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.2.dp, Color.Black)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(if (isPrivilegedReady) ApexPrimaryEmerald else ApexDangerRed)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = connectionModeLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                color = Color.Black,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }

                Text(
                    text = when {
                        isRootModeActive -> "Root SU Mode active — file paste & delete runs natively via root shell."
                        shizukuState.isAuthorized -> "Shizuku IPC authorized — ready for Free Fire India config operations."
                        else -> shizukuState.statusDetail
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.Black
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onAuthorizeShizuku,
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = Color.Transparent,
                            contentColor = Color.Black
                        ),
                        border = BorderStroke(1.4.dp, Color.Black),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("dashboard_authorize_shizuku_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = null,
                            tint = Color.Black,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (shizukuState.isAuthorized) "RE-VERIFY SHIZUKU" else "CONNECT SHIZUKU",
                            color = Color.Black,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    OutlinedButton(
                        onClick = onRefreshShizuku,
                        border = BorderStroke(1.2.dp, Color.Black),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("refresh_shizuku_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh Connection",
                            tint = Color.Black,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    OutlinedButton(
                        onClick = onOpenShizukuApp,
                        border = BorderStroke(1.2.dp, Color.Black),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("open_shizuku_app_button")
                    ) {
                        Text(
                            text = if (shizukuState is ShizukuConnectionState.NotInstalled) "GUIDE" else "OPEN",
                            color = Color.Black,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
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
                        text = "Root Access Fallback (No Shizuku)",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.Black,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = { onSelectRootUserChoice(!isRootModeActive) },
                        border = BorderStroke(
                            width = if (isRootModeActive) 1.6.dp else 1.1.dp,
                            color = if (isRootModeActive) ApexPrimaryEmerald else Color.Black
                        ),
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(40.dp)
                            .testTag("root_mode_toggle_pill")
                    ) {
                        Text(
                            text = if (isRootModeActive) "ROOT MODE: ON" else "ROOT MODE: OFF",
                            color = Color.Black,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }

        // 3. MIDDLE CARD: GAME UID UNBAN
        Surface(
            color = Color.Transparent,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.4.dp, Color.Black, RoundedCornerShape(16.dp))
                .testTag("dashboard_uid_submission_card")
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Verified,
                        contentDescription = null,
                        tint = Color.Black,
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "GAME UID UNBAN",
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.Black,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                Text(
                    text = "Enter your numeric Free Fire UID (6–15 digits) before starting the Floating Unban window.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.Black
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = enteredGameUid,
                        onValueChange = onUidInputChanged,
                        interactionSource = uidInputInteractionSource,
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
                            focusedBorderColor = Color.Black,
                            unfocusedBorderColor = ApexBorder,
                            focusedTextColor = Color.Black,
                            unfocusedTextColor = Color.Black,
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            cursorColor = Color.Black
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("dashboard_uid_input")
                    )

                    OutlinedButton(
                        onClick = onSubmitUid,
                        enabled = countdownSecondsRemaining == null,
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = Color.Transparent,
                            contentColor = Color.Black
                        ),
                        border = BorderStroke(1.5.dp, Color.Black),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .height(54.dp)
                            .testTag("dashboard_submit_uid_button")
                    ) {
                        if (countdownSecondsRemaining != null) {
                            CircularProgressIndicator(
                                color = Color.Black,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                "${countdownSecondsRemaining}s",
                                color = Color.Black,
                                fontWeight = FontWeight.ExtraBold
                            )
                        } else {
                            Text("SUBMIT UID", color = Color.Black, fontWeight = FontWeight.ExtraBold)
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
                        color = Color.Transparent,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.2.dp, Color.Black),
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
                                tint = Color.Black,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = uidSubmissionMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.Black,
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

        // 4. LOWER CARD: FLOATING WINDOW CONTROL
        Surface(
            color = Color.Transparent,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.4.dp, Color.Black, RoundedCornerShape(16.dp))
                .testTag("floating_window_control_card")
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
                            imageVector = Icons.Default.Layers,
                            contentDescription = null,
                            tint = Color.Black,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "FLOATING WINDOW CONTROL",
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.Black,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }

                    Surface(
                        color = Color.Transparent,
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, Color.Black)
                    ) {
                        Text(
                            text = when {
                                !isOverlayPermissionGranted -> "PERMISSION NEEDED"
                                isOverlayServiceRunning -> "FLOATING: ACTIVE"
                                else -> "FLOATING: STANDBY"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = Color.Black,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }

                Text(
                    text = "Hacker Matrix Floating Overlay runs on top of Free Fire India to apply & clean protected session payload.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.Black
                )

                if (!isOverlayPermissionGranted) {
                    OutlinedButton(
                        onClick = onRequestOverlayPermission,
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = Color.Transparent,
                            contentColor = Color.Black
                        ),
                        border = BorderStroke(1.4.dp, Color.Black),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("grant_overlay_permission_button")
                    ) {
                        Icon(imageVector = Icons.Default.Layers, contentDescription = null, tint = Color.Black)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "GRANT FLOATING PERMISSION",
                            color = Color.Black,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }

                // Start / Stop Unban Service Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onStartOverlayCommand,
                        enabled = !isBusy,
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = Color.Transparent,
                            contentColor = Color.Black,
                            disabledContentColor = Color.Black.copy(alpha = 0.4f)
                        ),
                        border = BorderStroke(1.5.dp, Color.Black),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("dashboard_quick_overlay_button")
                    ) {
                        Icon(imageVector = Icons.Default.PlayArrow, contentDescription = null, tint = Color.Black)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("START UNBAN", color = Color.Black, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                    }

                    OutlinedButton(
                        onClick = onStopOverlayCommand,
                        enabled = (isOverlaySwitchOn || isOverlayServiceRunning) && !isBusy,
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = Color.Transparent,
                            contentColor = Color.Black,
                            disabledContentColor = Color.Black.copy(alpha = 0.4f)
                        ),
                        border = BorderStroke(1.5.dp, ApexDangerRed),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("dashboard_stop_overlay_button")
                    ) {
                        Icon(imageVector = Icons.Default.Stop, contentDescription = null, tint = ApexDangerRed)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("STOP", color = Color.Black, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                    }
                }

                // Open / Close Floating Overlay Window
                OutlinedButton(
                    onClick = { onToggleOverlayService(!isOverlayServiceRunning) },
                    enabled = !isBusy,
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = Color.Transparent,
                        contentColor = Color.Black
                    ),
                    border = BorderStroke(
                        1.4.dp,
                        if (isOverlayServiceRunning) ApexDangerRed else Color.Black
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("toggle_overlay_service_button")
                ) {
                    Icon(
                        imageVector = if (isOverlayServiceRunning) Icons.Default.Stop else Icons.Default.Layers,
                        contentDescription = null,
                        tint = if (isOverlayServiceRunning) ApexDangerRed else Color.Black,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isOverlayServiceRunning) "CLOSE FLOATING" else "OPEN FLOATING",
                        color = Color.Black,
                        fontWeight = FontWeight.ExtraBold
                    )
                }

                AnimatedVisibility(visible = isOverlayServiceRunning) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onChangeOverlayMode(OverlayDisplayMode.EXPANDED) },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            border = BorderStroke(
                                if (overlayDisplayMode == OverlayDisplayMode.EXPANDED) 1.6.dp else 1.dp,
                                Color.Black
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("dashboard_expand_overlay_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Visibility,
                                contentDescription = null,
                                tint = Color.Black,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "FULL",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.Black,
                                fontWeight = if (overlayDisplayMode == OverlayDisplayMode.EXPANDED) {
                                    FontWeight.ExtraBold
                                } else {
                                    FontWeight.SemiBold
                                }
                            )
                        }

                        OutlinedButton(
                            onClick = { onChangeOverlayMode(OverlayDisplayMode.MINIMIZED) },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            border = BorderStroke(
                                if (overlayDisplayMode == OverlayDisplayMode.MINIMIZED) 1.6.dp else 1.dp,
                                Color.Black
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("dashboard_minimize_overlay_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Minimize,
                                contentDescription = null,
                                tint = Color.Black,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "LOGO",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.Black,
                                fontWeight = if (overlayDisplayMode == OverlayDisplayMode.MINIMIZED) {
                                    FontWeight.ExtraBold
                                } else {
                                    FontWeight.SemiBold
                                }
                            )
                        }

                        OutlinedButton(
                            onClick = { onChangeOverlayMode(OverlayDisplayMode.HIDDEN) },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            border = BorderStroke(
                                if (overlayDisplayMode == OverlayDisplayMode.HIDDEN) 1.6.dp else 1.dp,
                                Color.Black
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("dashboard_hide_overlay_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.VisibilityOff,
                                contentDescription = null,
                                tint = Color.Black,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "HIDE",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.Black,
                                fontWeight = if (overlayDisplayMode == OverlayDisplayMode.HIDDEN) {
                                    FontWeight.ExtraBold
                                } else {
                                    FontWeight.SemiBold
                                }
                            )
                        }
                    }
                }
            }
        }

        // 5. OFFICIAL VIP SUPPORT CHANNEL CARD
        Surface(
            color = Color.Transparent,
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
                        color = Color.Black,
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
                    border = BorderStroke(1.2.dp, Color.Black),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("dashboard_telegram_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = "Open Telegram Channel",
                        tint = Color.Black,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("JOIN", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            }
        }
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
            .background(Color.Transparent)
            .border(1.dp, ApexBorder, RoundedCornerShape(10.dp))
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.Black,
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
            .background(Color.Transparent)
            .border(1.dp, badgeColor.copy(alpha = 0.75f), RoundedCornerShape(12.dp))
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
                color = Color.Black,
                fontWeight = FontWeight.ExtraBold
            )
            Surface(
                color = Color.Transparent,
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, badgeColor)
            ) {
                Text(
                    text = request.statusEnum.label,
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = Color.Black,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
        }
        Text(
            text = "Request ID: ${request.requestId} • Submitted: ${AdminConfig.formatTimestampDate(request.createdAtMillis)}",
            style = MaterialTheme.typography.labelSmall,
            color = Color.Black
        )
        if (request.note.isNotBlank()) {
            Text(
                text = request.note,
                style = MaterialTheme.typography.bodySmall,
                color = Color.Black
            )
        }
    }
}
