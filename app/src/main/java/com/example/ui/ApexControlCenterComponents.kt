package com.example.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderSpecial
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.cloud.AdminConfig
import com.example.cloud.AppControlState
import com.example.cloud.CollectionDiagnosticResult
import com.example.cloud.CustomDurationUnit
import com.example.cloud.DestinationPathMode
import com.example.cloud.DevicePresenceSummary
import com.example.cloud.FirebaseDiagnosticsState
import com.example.cloud.FirebaseUsageStats
import com.example.cloud.GitHubServerClient
import com.example.cloud.LicenseDurationPreset
import com.example.cloud.LicenseKeyRecord
import com.example.data.AdminNavTab
import com.example.shizuku.PrivilegedShellExecutor
import com.example.ui.theme.ApexAmberWarning
import com.example.ui.theme.ApexBorderSubtle
import com.example.ui.theme.ApexCoralError
import com.example.ui.theme.ApexCyanAccent
import com.example.ui.theme.ApexElevatedCard
import com.example.ui.theme.ApexNeonGreen
import com.example.ui.theme.ApexObsidianBg
import com.example.ui.theme.ApexSurfaceCard
import com.example.ui.theme.ApexTextMuted
import com.example.ui.theme.ApexTextPrimary
import com.example.ui.theme.ApexTextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminControlPanelSheet(
    viewModel: ApexViewModel,
    verifiedAdminKey: String?,
    controlState: AppControlState,
    devicePresenceSummary: DevicePresenceSummary,
    isBusy: Boolean,
    adminStatusMessage: String?,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ApexSurfaceCard,
        contentColor = ApexTextPrimary,
        modifier = Modifier.testTag("admin_control_panel_sheet")
    ) {
        AdminControlPanelContent(
            viewModel = viewModel,
            verifiedAdminKey = verifiedAdminKey,
            controlState = controlState,
            devicePresenceSummary = devicePresenceSummary,
            isBusy = isBusy,
            adminStatusMessage = adminStatusMessage,
            onDismiss = onDismiss
        )
    }
}

@Composable
fun AdminControlPanelContent(
    viewModel: ApexViewModel,
    verifiedAdminKey: String?,
    controlState: AppControlState,
    devicePresenceSummary: DevicePresenceSummary,
    isBusy: Boolean,
    adminStatusMessage: String?,
    onDismiss: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isUnlocked = !verifiedAdminKey.isNullOrBlank()
    val adminAuthLockoutRemainingSec by viewModel.adminAuthLockoutRemainingSec.collectAsStateWithLifecycle()
    val adminSessionRemainingSec by viewModel.adminSessionRemainingSec.collectAsStateWithLifecycle()
    var enteredKeyInput by rememberSaveable { mutableStateOf("") }
    var showSecretKey by rememberSaveable { mutableStateOf(false) }
    var selectedTab by rememberSaveable { mutableStateOf(AdminNavTab.DASHBOARD) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.AdminPanelSettings,
                    contentDescription = null,
                    tint = if (isUnlocked) ApexNeonGreen else ApexCyanAccent,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "APEX CONTROL CENTER",
                        style = MaterialTheme.typography.titleLarge,
                        color = ApexNeonGreen,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = if (isUnlocked) {
                            "Authorized Admin • Session: ${AdminConfig.formatDurationHms(adminSessionRemainingSec)}"
                        } else {
                            "Enter Admin Master Key to unlock APEX CONTROL CENTER"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isUnlocked) ApexCyanAccent else ApexTextSecondary
                    )
                }
            }

            if (isUnlocked) {
                TextButton(
                    onClick = { viewModel.lockAdminPanelSession() },
                    modifier = Modifier.testTag("lock_admin_session_button")
                ) {
                    Text("LOGOUT", color = ApexAmberWarning, fontWeight = FontWeight.Bold)
                }
            }
        }

        if (!adminStatusMessage.isNullOrBlank()) {
            Surface(
                color = ApexElevatedCard,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, ApexCyanAccent.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
            ) {
                Text(
                    text = adminStatusMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = ApexTextPrimary,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        if (!isUnlocked) {
            OutlinedTextField(
                value = enteredKeyInput,
                onValueChange = { enteredKeyInput = it },
                label = { Text("Admin Master Key") },
                placeholder = { Text("Enter Admin Master Key") },
                singleLine = true,
                visualTransformation = if (showSecretKey) {
                    VisualTransformation.None
                } else {
                    PasswordVisualTransformation()
                },
                trailingIcon = {
                    IconButton(onClick = { showSecretKey = !showSecretKey }) {
                        Icon(
                            imageVector = if (showSecretKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = "Toggle Key Visibility",
                            tint = ApexTextSecondary
                        )
                    }
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ApexNeonGreen,
                    unfocusedBorderColor = ApexBorderSubtle,
                    focusedLabelColor = ApexNeonGreen,
                    unfocusedLabelColor = ApexTextSecondary,
                    focusedTextColor = ApexTextPrimary,
                    unfocusedTextColor = ApexTextPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_key_input")
            )

            if (adminAuthLockoutRemainingSec > 0L) {
                Text(
                    text = "Too many failed attempts. Retry in ${adminAuthLockoutRemainingSec}s.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ApexCoralError,
                    fontWeight = FontWeight.Bold
                )
            }

            Button(
                onClick = { viewModel.verifyAdminKeyFromFirebase(enteredKeyInput) },
                enabled = !isBusy && adminAuthLockoutRemainingSec == 0L && enteredKeyInput.trim().length >= 4,
                colors = ButtonDefaults.buttonColors(
                    containerColor = ApexNeonGreen,
                    contentColor = Color.Black
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("verify_admin_key_button")
            ) {
                Icon(imageVector = Icons.Default.Key, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "UNLOCK APEX CONTROL CENTER",
                    fontWeight = FontWeight.ExtraBold
                )
            }
        } else {
            AdminFirebaseAppLockQuickCard(
                controlState = controlState,
                isBusy = isBusy,
                onLockAppClick = {
                    viewModel.triggerAdminGlobalWipe(
                        lockTitle = controlState.lockTitle.ifBlank { AdminConfig.DEFAULT_LOCK_TITLE },
                        lockMessage = controlState.lockMessage.ifBlank { AdminConfig.DEFAULT_LOCK_MESSAGE },
                        telegramUrl = controlState.telegramUrl.ifBlank { AdminConfig.DEFAULT_TELEGRAM_URL },
                        telegramButtonText = controlState.telegramButtonText.ifBlank { AdminConfig.DEFAULT_BUTTON_TEXT }
                    )
                },
                onUnlockAppClick = {
                    viewModel.triggerAdminUnlockApp(
                        telegramUrl = controlState.telegramUrl.ifBlank { AdminConfig.DEFAULT_TELEGRAM_URL },
                        lockTitle = controlState.lockTitle.ifBlank { AdminConfig.DEFAULT_LOCK_TITLE },
                        lockMessage = controlState.lockMessage.ifBlank { AdminConfig.DEFAULT_LOCK_MESSAGE },
                        telegramButtonText = controlState.telegramButtonText.ifBlank { AdminConfig.DEFAULT_BUTTON_TEXT }
                    )
                }
            )

            // 6-Section Professional Admin Navigation Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AdminNavTab.entries.forEach { tab ->
                    val selected = tab == selectedTab
                    FilterChip(
                        selected = selected,
                        onClick = { selectedTab = tab },
                        label = {
                            Text(
                                text = tab.label,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ApexNeonGreen,
                            selectedLabelColor = Color.Black,
                            containerColor = ApexElevatedCard,
                            labelColor = ApexTextPrimary
                        ),
                        modifier = Modifier.testTag("admin_tab_${tab.name.lowercase()}")
                    )
                }
            }

            when (selectedTab) {
                AdminNavTab.DASHBOARD -> AdminDashboardSection(
                    viewModel = viewModel
                )
                AdminNavTab.UID_REQUESTS -> AdminUidRequestsSection(
                    viewModel = viewModel,
                    isBusy = isBusy
                )
                AdminNavTab.APP_CONTROL -> AdminAppControlSection(
                    viewModel = viewModel,
                    isBusy = isBusy
                )
                AdminNavTab.DEVICE_MANAGEMENT -> AdminDeviceManagementSection(
                    viewModel = viewModel,
                    devicePresenceSummary = devicePresenceSummary
                )
                AdminNavTab.SECURITY_LOGS -> AdminSecurityLogsSection(
                    viewModel = viewModel
                )
                AdminNavTab.FIREBASE_MANAGEMENT -> AdminFirebaseManagementSection(
                    viewModel = viewModel,
                    isBusy = isBusy
                )
            }
        }

        if (onDismiss != null) {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.align(Alignment.End)
            ) {
                Text("Close", color = ApexTextSecondary)
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun AdminFirebaseAppLockQuickCard(
    controlState: AppControlState,
    isBusy: Boolean,
    onLockAppClick: () -> Unit,
    onUnlockAppClick: () -> Unit
) {
    val isLocked = controlState.isWipedAndLocked
    Surface(
        color = ApexElevatedCard,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.5.dp,
                color = if (isLocked) ApexCoralError else ApexNeonGreen,
                shape = RoundedCornerShape(14.dp)
            )
            .testTag("admin_firebase_app_lock_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (isLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                        contentDescription = null,
                        tint = if (isLocked) ApexCoralError else ApexNeonGreen,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "FIREBASE APP LOCK CONTROL",
                        style = MaterialTheme.typography.titleSmall,
                        color = ApexTextPrimary,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                Text(
                    text = if (isLocked) "LOCKED" else "UNLOCKED",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isLocked) ApexCoralError else ApexNeonGreen,
                    fontWeight = FontWeight.ExtraBold
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onLockAppClick,
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ApexCoralError,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("admin_quick_firebase_lock_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "Lock App",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "LOCK APP",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.sp
                    )
                }

                Button(
                    onClick = onUnlockAppClick,
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ApexNeonGreen,
                        contentColor = Color.Black
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("admin_quick_firebase_unlock_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.LockOpen,
                        contentDescription = "Unlock App",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "UNLOCK APP",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.sp
                    )
                }
            }
        }
    }
}

/**
 * 1. DASHBOARD
 * - Total Generated Keys
 * - Active Keys
 * - Expired Keys
 * - Revoked Keys
 * - Verified Devices
 * - Active Users
 * - Recent Admin Activities
 */
@Composable
private fun AdminDashboardSection(
    viewModel: ApexViewModel
) {
    val stats by viewModel.adminDashboardStats.collectAsStateWithLifecycle()
    val globalConfig by viewModel.globalAppConfig.collectAsStateWithLifecycle()
    val isOverlaySwitchOn by viewModel.isOverlaySwitchOn.collectAsStateWithLifecycle()
    val cloudLogs by viewModel.cloudLogs.collectAsStateWithLifecycle()

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = "1. DASHBOARD OVERVIEW",
            style = MaterialTheme.typography.titleSmall,
            color = ApexCyanAccent,
            fontWeight = FontWeight.ExtraBold
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AdminMetricTile(
                value = stats.totalGeneratedKeys.toString(),
                label = "Total Generated Keys",
                accent = ApexCyanAccent,
                modifier = Modifier.weight(1f)
            )
            AdminMetricTile(
                value = stats.activeKeysCount.toString(),
                label = "Active Keys",
                accent = ApexNeonGreen,
                modifier = Modifier.weight(1f)
            )
            AdminMetricTile(
                value = stats.expiredKeysCount.toString(),
                label = "Expired Keys",
                accent = ApexAmberWarning,
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AdminMetricTile(
                value = stats.revokedKeysCount.toString(),
                label = "Revoked Keys",
                accent = ApexCoralError,
                modifier = Modifier.weight(1f)
            )
            AdminMetricTile(
                value = stats.verifiedDevicesCount.toString(),
                label = "Verified Devices",
                accent = ApexCyanAccent,
                modifier = Modifier.weight(1f)
            )
            AdminMetricTile(
                value = stats.currentlyActiveOnlineDevices.toString(),
                label = "Active Users",
                accent = ApexNeonGreen,
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AdminMetricTile(
                value = stats.disabledKeysCount.toString(),
                label = "Disabled Keys",
                accent = ApexAmberWarning,
                modifier = Modifier.weight(1f)
            )
            AdminMetricTile(
                value = if (globalConfig.deploymentEnabled && !globalConfig.maintenanceMode) {
                    "ACTIVE"
                } else {
                    "STOPPED"
                },
                label = "Service Status",
                accent = if (globalConfig.deploymentEnabled && !globalConfig.maintenanceMode) {
                    ApexNeonGreen
                } else {
                    ApexCoralError
                },
                modifier = Modifier.weight(1f)
            )
            AdminMetricTile(
                value = if (isOverlaySwitchOn) "ON" else "OFF",
                label = "Local Service",
                accent = if (isOverlaySwitchOn) ApexNeonGreen else ApexTextSecondary,
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AdminMetricTile(
                value = stats.totalUidRequests.toString(),
                label = "UID Requests",
                accent = ApexCyanAccent,
                modifier = Modifier.weight(1f)
            )
            AdminMetricTile(
                value = stats.pendingUidRequests.toString(),
                label = "Pending UID",
                accent = ApexAmberWarning,
                modifier = Modifier.weight(1f)
            )
            AdminMetricTile(
                value = stats.completedUidRequests.toString(),
                label = "Completed UID",
                accent = ApexNeonGreen,
                modifier = Modifier.weight(1f)
            )
        }

        val total = maxOf(1, stats.totalRegisteredUsers)
        val onlineFraction = (stats.currentlyActiveOnlineDevices.toFloat() / total.toFloat()).coerceIn(0f, 1f)
        Surface(
            color = ApexElevatedCard,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, ApexBorderSubtle, RoundedCornerShape(12.dp))
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Online Device Activity Ratio",
                        style = MaterialTheme.typography.labelSmall,
                        color = ApexTextSecondary
                    )
                    Text(
                        text = "${stats.currentlyActiveOnlineDevices} Active / ${stats.totalRegisteredUsers} Total Devices",
                        style = MaterialTheme.typography.labelSmall,
                        color = ApexNeonGreen,
                        fontWeight = FontWeight.Bold
                    )
                }
                LinearProgressIndicator(
                    progress = { onlineFraction },
                    color = ApexNeonGreen,
                    trackColor = ApexObsidianBg,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                )
            }
        }

        AdminFirebaseUsageCard(
            usageStats = stats.firebaseUsageStats,
            onRefreshClick = { viewModel.refreshFirebaseUsageStats() }
        )

        AdminEncryptionStatusCard(viewModel = viewModel)

        // Recent Admin Activities section
        Surface(
            color = ApexElevatedCard,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, ApexBorderSubtle, RoundedCornerShape(12.dp))
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "RECENT ADMIN ACTIVITIES",
                        style = MaterialTheme.typography.labelMedium,
                        color = ApexCyanAccent,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "${cloudLogs.size} Audit Records",
                        style = MaterialTheme.typography.labelSmall,
                        color = ApexTextMuted
                    )
                }
                if (cloudLogs.isEmpty()) {
                    Text(
                        text = "No recent admin activities recorded yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ApexTextMuted
                    )
                } else {
                    cloudLogs.take(5).forEach { log ->
                        val isErr = log.status.equals("ERROR", ignoreCase = true) ||
                            log.status.equals("FAILED", ignoreCase = true) ||
                            log.status.equals("BLOCKED", ignoreCase = true)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(ApexObsidianBg)
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${log.operation} • ${log.status}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isErr) ApexCoralError else ApexNeonGreen,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Key: ${log.licenseId.ifBlank { "—" }} • Dev: ${log.deviceId.take(12)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ApexTextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = AdminConfig.formatTimestampDate(log.timestampMillis),
                                style = MaterialTheme.typography.labelSmall,
                                color = ApexTextMuted
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Clean Encryption Status section for the Admin Panel:
 * - Encryption: Active / Inactive
 * - Storage Security: Protected
 * - Last Successful Verification
 * - Configuration Integrity Status
 * Never reveals encryption keys or plaintext configuration.
 */
@Composable
private fun AdminEncryptionStatusCard(
    viewModel: ApexViewModel
) {
    val encStatus by viewModel.encryptionSecurityStatus.collectAsStateWithLifecycle()
    val activeColor = if (encStatus.isEncryptionActive) ApexNeonGreen else ApexCoralError
    val lastVerifiedLabel = if (encStatus.lastSuccessfulVerificationMillis > 0L) {
        AdminConfig.formatTimestampDate(encStatus.lastSuccessfulVerificationMillis)
    } else {
        "Pending Verification"
    }

    Surface(
        color = ApexElevatedCard,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, activeColor.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = activeColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "ENCRYPTION STATUS",
                        style = MaterialTheme.typography.labelMedium,
                        color = ApexCyanAccent,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                Text(
                    text = if (encStatus.isEncryptionActive) "AES-256-GCM" else "UNVERIFIED",
                    style = MaterialTheme.typography.labelSmall,
                    color = activeColor,
                    fontWeight = FontWeight.ExtraBold
                )
            }

            FirebaseStatusRow(
                label = "Encryption",
                value = if (encStatus.isEncryptionActive) "Active" else "Inactive",
                valueColor = activeColor
            )
            FirebaseStatusRow(
                label = "Storage Security",
                value = if (encStatus.isEncryptionActive) "Protected" else encStatus.storageSecurityLabel,
                valueColor = if (encStatus.isEncryptionActive) ApexNeonGreen else ApexAmberWarning
            )
            FirebaseStatusRow(
                label = "Last Successful Verification",
                value = lastVerifiedLabel,
                valueColor = ApexCyanAccent
            )
            FirebaseStatusRow(
                label = "Configuration Integrity Status",
                value = encStatus.configurationIntegrityStatus,
                valueColor = activeColor
            )
        }
    }
}

@Composable
private fun AdminMetricTile(
    value: String,
    label: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(ApexObsidianBg)
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
            .padding(vertical = 10.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            color = accent,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = ApexTextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}


@Composable
private fun AdminFirebaseUsageCard(
    usageStats: FirebaseUsageStats,
    onRefreshClick: () -> Unit
) {
    Surface(
        color = ApexElevatedCard,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ApexBorderSubtle, RoundedCornerShape(14.dp))
            .testTag("admin_firebase_usage_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.CloudDone,
                        contentDescription = null,
                        tint = ApexCyanAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "FIREBASE USAGE",
                        style = MaterialTheme.typography.titleSmall,
                        color = ApexCyanAccent,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                Text(
                    text = "CURRENT PLAN: FREE",
                    style = MaterialTheme.typography.labelSmall,
                    color = ApexNeonGreen,
                    fontWeight = FontWeight.Bold
                )
            }
            HorizontalDivider(color = ApexBorderSubtle)

            FirebaseStatusRow(
                label = "TODAY'S USAGE",
                value = "${usageStats.todayReads} Reads • ${usageStats.todayWrites} Writes • ${usageStats.todayDeletes} Deletes",
                valueColor = ApexTextPrimary
            )
            FirebaseStatusRow(
                label = "DAILY FREE LIMITS",
                value = "50,000 Reads / 20,000 Writes / 20,000 Deletes",
                valueColor = ApexTextSecondary
            )
            FirebaseStatusRow(
                label = "MONTHLY USAGE",
                value = "USAGE DATA AVAILABLE IN FIREBASE CONSOLE",
                valueColor = ApexCyanAccent
            )
            FirebaseStatusRow(
                label = "USAGE STATUS",
                value = usageStats.usageStatus,
                valueColor = ApexNeonGreen
            )
            FirebaseStatusRow(
                label = "STORED DATA USAGE",
                value = usageStats.storedDataStatus,
                valueColor = ApexTextSecondary
            )
            FirebaseStatusRow(
                label = "AUTHENTICATION ACTIVITY",
                value = usageStats.authActivityStatus,
                valueColor = ApexTextSecondary
            )
            FirebaseStatusRow(
                label = "CLOUD FUNCTION INVOCATIONS",
                value = usageStats.cloudFunctionsStatus,
                valueColor = ApexTextSecondary
            )

            Text(
                text = "Note: Continuous collection listeners have been eliminated to protect your free plan quota. Metrics reflect operations executed in this session.",
                style = MaterialTheme.typography.labelSmall,
                color = ApexTextMuted,
                fontSize = 10.sp
            )
        }
    }
}

/**
 * 2. APP CONTROL
 * - Application Lock: ON/OFF
 * - Application Unlock: ON/OFF
 * - Common Access Key Update
 * - Device Verification Control
 * - Authorized Device Management
 */
@Composable
private fun AdminAppControlSection(
    viewModel: ApexViewModel,
    isBusy: Boolean
) {
    val globalConfig by viewModel.globalAppConfig.collectAsStateWithLifecycle()
    val controlState by viewModel.appControlState.collectAsStateWithLifecycle()
    val allDevices by viewModel.allManagedDevices.collectAsStateWithLifecycle()
    var newKeyInput by rememberSaveable { mutableStateOf("") }
    var customLockMessage by rememberSaveable { mutableStateOf(AdminConfig.DEFAULT_LOCK_MESSAGE) }
    var showLockConfirmDialog by remember { mutableStateOf(false) }

    val isLocked = globalConfig.isAppLocked || globalConfig.maintenanceMode || controlState.isWipedAndLocked

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(
            text = "2. APP CONTROL & ACCESS GOVERNANCE",
            style = MaterialTheme.typography.titleSmall,
            color = ApexCyanAccent,
            fontWeight = FontWeight.ExtraBold
        )

        // 1. Application Lock / Unlock Card
        Surface(
            color = ApexElevatedCard,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 1.5.dp,
                    color = if (isLocked) ApexCoralError else ApexNeonGreen,
                    shape = RoundedCornerShape(14.dp)
                )
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (isLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                            contentDescription = null,
                            tint = if (isLocked) ApexCoralError else ApexNeonGreen,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "APPLICATION LOCK STATUS",
                            style = MaterialTheme.typography.labelMedium,
                            color = ApexTextPrimary,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    Text(
                        text = if (isLocked) "LOCKED" else "UNLOCKED / ACTIVE",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isLocked) ApexCoralError else ApexNeonGreen,
                        fontWeight = FontWeight.ExtraBold
                    )
                }

                Text(
                    text = if (isLocked) {
                        "Application is remotely LOCKED. Protected features are disabled and ordinary users see the lock screen."
                    } else {
                        "Application is UNLOCKED. Valid users authenticated with the common access key can access the service."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = ApexTextSecondary,
                    fontSize = 12.sp
                )

                OutlinedTextField(
                    value = customLockMessage,
                    onValueChange = { customLockMessage = it },
                    label = { Text("Remote Lock / Maintenance Notice") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = false,
                    maxLines = 3,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ApexCyanAccent,
                        unfocusedBorderColor = ApexBorderSubtle,
                        focusedLabelColor = ApexCyanAccent,
                        unfocusedLabelColor = ApexTextSecondary
                    )
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            if (isLocked) {
                                viewModel.setRemoteAppLock(false, customLockMessage)
                            } else {
                                showLockConfirmDialog = true
                            }
                        },
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isLocked) ApexNeonGreen else ApexCoralError,
                            contentColor = if (isLocked) Color.Black else Color.White
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("admin_toggle_app_lock_button")
                    ) {
                        Icon(
                            imageVector = if (isLocked) Icons.Default.LockOpen else Icons.Default.Lock,
                            contentDescription = null
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isLocked) "UNLOCK APPLICATION (RESTORE ACCESS)" else "LOCK APPLICATION NOW",
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }

        // 1B. 90-Hour Per-Device Automatic APK Update Lock Timer Control Card
        val isAutoLockExpired by viewModel.isAutoLockExpired.collectAsStateWithLifecycle()
        val autoLockRemainingSeconds by viewModel.autoLockRemainingSeconds.collectAsStateWithLifecycle()
        Surface(
            color = ApexElevatedCard,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 1.5.dp,
                    color = when {
                        isAutoLockExpired -> ApexCoralError
                        globalConfig.autoLockEnabled -> ApexAmberWarning
                        else -> ApexBorderSubtle
                    },
                    shape = RoundedCornerShape(14.dp)
                )
                .testTag("admin_auto_lock_timer_card")
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "90-HOUR PER-DEVICE UPDATE TIMER",
                        style = MaterialTheme.typography.labelMedium,
                        color = ApexAmberWarning,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = when {
                            isAutoLockExpired -> "EXPIRED (NEW APK REQ)"
                            globalConfig.autoLockEnabled -> AdminConfig.formatDurationHms(autoLockRemainingSeconds)
                            else -> "DISABLED"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = when {
                            isAutoLockExpired -> ApexCoralError
                            globalConfig.autoLockEnabled -> ApexNeonGreen
                            else -> ApexTextMuted
                        },
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                HorizontalDivider(color = ApexBorderSubtle)
                Text(
                    text = "Each device runs its own independent 90-hour window (other phones stay unaffected). When expired, that device remains locked—even across reinstalls of the same APK—and redirects to Telegram (${globalConfig.updateLink}) until a new APK is installed.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ApexTextSecondary,
                    fontSize = 12.sp
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { viewModel.reactivate90HourSession() },
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ApexAmberWarning,
                            contentColor = Color.Black
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("admin_reset_15h_timer_button")
                    ) {
                        Text(
                            text = "REACTIVATE 90H WINDOW",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 11.sp
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            viewModel.configureAdminAutoLock(
                                enabled = false,
                                durationHours = AdminConfig.DEFAULT_AUTO_LOCK_DURATION_HOURS
                            )
                        },
                        enabled = !isBusy,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("admin_disable_15h_timer_button")
                    ) {
                        Text(
                            text = "DISABLE & UNLOCK",
                            color = ApexNeonGreen,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }

        // 2. Remote Destination File Path Control Card (Unrestricted Admin Paths Synced via Firebase)
        val githubSyncStatus by viewModel.githubSyncStatus.collectAsStateWithLifecycle()
        val context = LocalContext.current
        Surface(
            color = ApexElevatedCard,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.5.dp, ApexCyanAccent.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
                .testTag("admin_destination_path_card")
        ) {
            var destinationPathInput by rememberSaveable(globalConfig.destinationPath) {
                mutableStateOf(globalConfig.destinationPath.ifBlank { AdminConfig.DEFAULT_DESTINATION_PATH })
            }
            var pathMode by rememberSaveable(globalConfig.destinationPath, globalConfig.exactFilePathMode) {
                mutableStateOf(
                    when {
                        globalConfig.exactFilePathMode -> DestinationPathMode.EXACT_FILE
                        globalConfig.destinationPath.trim().endsWith("/") -> DestinationPathMode.FOLDER
                        else -> DestinationPathMode.AUTO
                    }
                )
            }
            val normalizedPath = AdminConfig.normalizeDestinationPathInput(destinationPathInput)
            val isValidCustomPath = normalizedPath.isNotEmpty() && !normalizedPath.contains("..")
            val finalPathToSave = remember(normalizedPath, pathMode) {
                if (normalizedPath.isEmpty()) {
                    ""
                } else {
                    when (pathMode) {
                        DestinationPathMode.FOLDER -> {
                            if (normalizedPath.endsWith("/")) normalizedPath else "$normalizedPath/"
                        }
                        DestinationPathMode.EXACT_FILE -> normalizedPath.trimEnd('/')
                        DestinationPathMode.AUTO -> normalizedPath
                    }
                }
            }
            val previewResolvedPath = remember(finalPathToSave, pathMode) {
                if (finalPathToSave.isEmpty()) {
                    "INVALID PATH"
                } else {
                    PrivilegedShellExecutor.resolveTargetFilePath(
                        rawDestinationPath = finalPathToSave,
                        sourceFileName = AdminConfig.DEFAULT_CONFIG_FILE_NAME,
                        forceExactFile = pathMode == DestinationPathMode.EXACT_FILE
                    )
                }
            }

            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.FolderSpecial,
                            contentDescription = null,
                            tint = ApexCyanAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "REMOTE FILE PATH CONTROL",
                            style = MaterialTheme.typography.labelMedium,
                            color = ApexCyanAccent,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    Text(
                        text = "ANY PATH ALLOWED",
                        style = MaterialTheme.typography.labelSmall,
                        color = ApexNeonGreen,
                        fontWeight = FontWeight.Bold
                    )
                }
                HorizontalDivider(color = ApexBorderSubtle)

                Text(
                    text = "Admin can enter ANY absolute, /sdcard, relative (e.g. Download/my.cfg), custom extension, or folder path. All user devices deploy localConfig.json to that exact target.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ApexTextSecondary,
                    fontSize = 12.sp
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(ApexObsidianBg)
                        .border(1.dp, ApexBorderSubtle, RoundedCornerShape(10.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = "CURRENT SYNCED PATH (ALL USERS):",
                        style = MaterialTheme.typography.labelSmall,
                        color = ApexNeonGreen,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp
                    )
                    Text(
                        text = globalConfig.destinationPath.ifBlank { AdminConfig.DEFAULT_DESTINATION_PATH },
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = ApexTextPrimary,
                        fontSize = 11.sp
                    )
                }

                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = normalizedPath == AdminConfig.PRESET_FF_INDIA_PATH,
                        onClick = {
                            destinationPathInput = AdminConfig.PRESET_FF_INDIA_PATH
                            pathMode = DestinationPathMode.AUTO
                        },
                        label = {
                            Text("FF INDIA", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ApexNeonGreen,
                            selectedLabelColor = Color.Black,
                            containerColor = ApexObsidianBg,
                            labelColor = ApexTextPrimary
                        ),
                        modifier = Modifier.testTag("admin_preset_ff_india_chip")
                    )
                    FilterChip(
                        selected = normalizedPath == AdminConfig.PRESET_FF_MAX_PATH,
                        onClick = {
                            destinationPathInput = AdminConfig.PRESET_FF_MAX_PATH
                            pathMode = DestinationPathMode.AUTO
                        },
                        label = {
                            Text("FF MAX", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ApexNeonGreen,
                            selectedLabelColor = Color.Black,
                            containerColor = ApexObsidianBg,
                            labelColor = ApexTextPrimary
                        ),
                        modifier = Modifier.testTag("admin_preset_ff_max_chip")
                    )
                    FilterChip(
                        selected = normalizedPath == AdminConfig.PRESET_FF_NORMAL_PATH,
                        onClick = {
                            destinationPathInput = AdminConfig.PRESET_FF_NORMAL_PATH
                            pathMode = DestinationPathMode.AUTO
                        },
                        label = {
                            Text("FF NORMAL", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ApexCyanAccent,
                            selectedLabelColor = Color.Black,
                            containerColor = ApexObsidianBg,
                            labelColor = ApexTextPrimary
                        ),
                        modifier = Modifier.testTag("admin_preset_ff_normal_chip")
                    )
                    FilterChip(
                        selected = normalizedPath == AdminConfig.PRESET_DOWNLOAD_PATH,
                        onClick = {
                            destinationPathInput = AdminConfig.PRESET_DOWNLOAD_PATH
                            pathMode = DestinationPathMode.AUTO
                        },
                        label = {
                            Text("DOWNLOADS", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ApexAmberWarning,
                            selectedLabelColor = Color.Black,
                            containerColor = ApexObsidianBg,
                            labelColor = ApexTextPrimary
                        ),
                        modifier = Modifier.testTag("admin_preset_downloads_chip")
                    )
                }

                // Path Resolution Mode Selector
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DestinationPathMode.entries.forEach { mode ->
                        FilterChip(
                            selected = pathMode == mode,
                            onClick = { pathMode = mode },
                            label = {
                                Text(mode.label, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ApexCyanAccent,
                                selectedLabelColor = Color.Black,
                                containerColor = ApexObsidianBg,
                                labelColor = ApexTextSecondary
                            ),
                            modifier = Modifier.testTag("admin_path_mode_${mode.name.lowercase()}")
                        )
                    }
                }

                OutlinedTextField(
                    value = destinationPathInput,
                    onValueChange = { destinationPathInput = it },
                    label = { Text("Any Custom File or Folder Path") },
                    placeholder = { Text(AdminConfig.PRESET_FF_INDIA_PATH) },
                    singleLine = false,
                    maxLines = 3,
                    trailingIcon = {
                        if (destinationPathInput.isNotEmpty()) {
                            IconButton(
                                onClick = { destinationPathInput = "" }
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Clear,
                                    contentDescription = "Clear Path",
                                    tint = ApexTextSecondary
                                )
                            }
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ApexCyanAccent,
                        unfocusedBorderColor = ApexBorderSubtle,
                        focusedLabelColor = ApexCyanAccent,
                        unfocusedLabelColor = ApexTextSecondary,
                        focusedTextColor = ApexTextPrimary,
                        unfocusedTextColor = ApexTextPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_destination_path_input")
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(ApexObsidianBg)
                        .border(1.dp, ApexCyanAccent.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "RESOLVED TARGET ON USER DEVICES:",
                        style = MaterialTheme.typography.labelSmall,
                        color = ApexCyanAccent,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp
                    )
                    Text(
                        text = previewResolvedPath,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = ApexTextPrimary,
                        fontSize = 11.sp
                    )
                }

                if (destinationPathInput.isNotBlank() && !isValidCustomPath) {
                    Text(
                        text = "Invalid path: Avoid '..' traversal and enter a valid file or folder path.",
                        style = MaterialTheme.typography.labelSmall,
                        color = ApexCoralError,
                        fontSize = 11.sp
                    )
                }

                Button(
                    onClick = {
                        viewModel.updateAdminDestinationPath(
                            newPath = finalPathToSave,
                            exactFilePathMode = pathMode == DestinationPathMode.EXACT_FILE
                        )
                    },
                    enabled = !isBusy && isValidCustomPath,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ApexCyanAccent,
                        contentColor = Color.Black
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("admin_save_destination_path_button")
                ) {
                    Icon(imageVector = Icons.Default.Save, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("SAVE FILE PATH TO FIREBASE", fontWeight = FontWeight.ExtraBold)
                }
            }
        }

        // 2B. GitHub Remote Server Control Card (99% Storage & Control / 1% Firebase Pointer)
        Surface(
            color = ApexElevatedCard,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.5.dp, ApexNeonGreen.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
                .testTag("admin_github_server_card")
        ) {
            var githubUrlInput by rememberSaveable(globalConfig.githubServerUrl) {
                mutableStateOf(globalConfig.githubServerUrl)
            }
            var repoInput by rememberSaveable {
                mutableStateOf(viewModel.coordinator.repository.loadGitHubRepoSlug())
            }
            var branchInput by rememberSaveable {
                mutableStateOf(viewModel.coordinator.repository.loadGitHubBranch())
            }
            var filePathInput by rememberSaveable {
                mutableStateOf(viewModel.coordinator.repository.loadGitHubFilePath())
            }
            var videoUrlInput by rememberSaveable(globalConfig.backgroundVideoUrl) {
                mutableStateOf(globalConfig.backgroundVideoUrl)
            }
            var videoEnabledInput by rememberSaveable(globalConfig.backgroundVideoEnabled) {
                mutableStateOf(globalConfig.backgroundVideoEnabled)
            }
            var videoFilePathInput by rememberSaveable {
                mutableStateOf(viewModel.coordinator.repository.loadGitHubVideoFilePath())
            }
            var patInput by remember { mutableStateOf("") }
            var showPat by remember { mutableStateOf(false) }

            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.CloudDone,
                            contentDescription = null,
                            tint = ApexNeonGreen,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "GITHUB REMOTE SERVER (99% CTRL)",
                            style = MaterialTheme.typography.labelMedium,
                            color = ApexNeonGreen,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    Text(
                        text = githubSyncStatus,
                        style = MaterialTheme.typography.labelSmall,
                        color = ApexCyanAccent,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                HorizontalDivider(color = ApexBorderSubtle)

                Text(
                    text = "Store 99% of app controls, paths, serverUrl, locks, 90h timer & APK update links on GitHub so Firebase stores only a ~1% footprint.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ApexTextSecondary,
                    fontSize = 12.sp
                )

                OutlinedTextField(
                    value = githubUrlInput,
                    onValueChange = { githubUrlInput = it },
                    label = { Text("GitHub Raw / Blob Config JSON URL") },
                    placeholder = { Text("https://raw.githubusercontent.com/<user>/<repo>/main/config.json") },
                    singleLine = false,
                    maxLines = 2,
                    trailingIcon = {
                        if (githubUrlInput.isNotEmpty()) {
                            IconButton(onClick = { githubUrlInput = "" }) {
                                Icon(
                                    imageVector = Icons.Default.Clear,
                                    contentDescription = "Clear GitHub URL",
                                    tint = ApexTextSecondary
                                )
                            }
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ApexNeonGreen,
                        unfocusedBorderColor = ApexBorderSubtle,
                        focusedLabelColor = ApexNeonGreen,
                        unfocusedLabelColor = ApexTextSecondary,
                        focusedTextColor = ApexTextPrimary,
                        unfocusedTextColor = ApexTextPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_github_server_url_input")
                )

                Button(
                    onClick = { viewModel.saveAndSyncGitHubServerUrl(githubUrlInput) },
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ApexNeonGreen,
                        contentColor = Color.Black
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("admin_save_github_server_button")
                ) {
                    Icon(imageVector = Icons.Default.CloudDone, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("SAVE & SYNC GITHUB SERVER", fontWeight = FontWeight.ExtraBold)
                }

                HorizontalDivider(color = ApexBorderSubtle)

                Text(
                    text = "DIRECT PUSH TO GITHUB REPOSITORY",
                    style = MaterialTheme.typography.labelSmall,
                    color = ApexCyanAccent,
                    fontWeight = FontWeight.Bold
                )

                OutlinedTextField(
                    value = repoInput,
                    onValueChange = { repoInput = it },
                    label = { Text("GitHub Repository (owner/repo)") },
                    placeholder = { Text("username/apex-config") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ApexCyanAccent,
                        unfocusedBorderColor = ApexBorderSubtle,
                        focusedLabelColor = ApexCyanAccent,
                        unfocusedLabelColor = ApexTextSecondary,
                        focusedTextColor = ApexTextPrimary,
                        unfocusedTextColor = ApexTextPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_github_repo_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = branchInput,
                        onValueChange = { branchInput = it },
                        label = { Text("Branch") },
                        placeholder = { Text("main") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ApexCyanAccent,
                            unfocusedBorderColor = ApexBorderSubtle,
                            focusedLabelColor = ApexCyanAccent,
                            unfocusedLabelColor = ApexTextSecondary,
                            focusedTextColor = ApexTextPrimary,
                            unfocusedTextColor = ApexTextPrimary
                        ),
                        modifier = Modifier
                            .weight(0.42f)
                            .testTag("admin_github_branch_input")
                    )
                    OutlinedTextField(
                        value = filePathInput,
                        onValueChange = { filePathInput = it },
                        label = { Text("File Path") },
                        placeholder = { Text("config.json") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ApexCyanAccent,
                            unfocusedBorderColor = ApexBorderSubtle,
                            focusedLabelColor = ApexCyanAccent,
                            unfocusedLabelColor = ApexTextSecondary,
                            focusedTextColor = ApexTextPrimary,
                            unfocusedTextColor = ApexTextPrimary
                        ),
                        modifier = Modifier
                            .weight(0.58f)
                            .testTag("admin_github_filepath_input")
                    )
                }

                OutlinedTextField(
                    value = patInput,
                    onValueChange = { patInput = it },
                    label = { Text("GitHub PAT Token (Session Only)") },
                    placeholder = { Text("github_pat_... (never stored)") },
                    singleLine = true,
                    visualTransformation = if (showPat) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showPat = !showPat }) {
                            Icon(
                                imageVector = if (showPat) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (showPat) "Hide token" else "Show token",
                                tint = ApexTextSecondary
                            )
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ApexCyanAccent,
                        unfocusedBorderColor = ApexBorderSubtle,
                        focusedLabelColor = ApexCyanAccent,
                        unfocusedLabelColor = ApexTextSecondary,
                        focusedTextColor = ApexTextPrimary,
                        unfocusedTextColor = ApexTextPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_github_pat_input")
                )

                Button(
                    onClick = {
                        viewModel.pushConfigToGitHubRepo(
                            repoInput = repoInput,
                            branch = branchInput,
                            filePath = filePathInput,
                            githubPatToken = patInput
                        )
                    },
                    enabled = !isBusy && repoInput.isNotBlank() && patInput.trim().length >= 10,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ApexCyanAccent,
                        contentColor = Color.Black
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("admin_push_github_config_button")
                ) {
                    Icon(imageVector = Icons.Default.Save, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("PUSH 99% CONFIG TO GITHUB", fontWeight = FontWeight.ExtraBold)
                }

                HorizontalDivider(color = ApexBorderSubtle)

                Text(
                    text = "GITHUB BACKGROUND VIDEO (MP4)",
                    style = MaterialTheme.typography.labelSmall,
                    color = ApexNeonGreen,
                    fontWeight = FontWeight.Bold
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Loop Video in App Background",
                        style = MaterialTheme.typography.bodySmall,
                        color = ApexTextPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Switch(
                        checked = videoEnabledInput,
                        onCheckedChange = { checked ->
                            videoEnabledInput = checked
                            viewModel.updateBackgroundVideoConfig(videoUrlInput, checked)
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.Black,
                            checkedTrackColor = ApexNeonGreen
                        ),
                        modifier = Modifier.testTag("admin_github_video_switch")
                    )
                }

                OutlinedTextField(
                    value = videoUrlInput,
                    onValueChange = { videoUrlInput = it },
                    label = { Text("GitHub Video Raw / Blob URL (MP4)") },
                    placeholder = { Text("https://raw.githubusercontent.com/<user>/<repo>/main/assets/apex_bg.mp4") },
                    singleLine = false,
                    maxLines = 2,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ApexNeonGreen,
                        unfocusedBorderColor = ApexBorderSubtle,
                        focusedLabelColor = ApexNeonGreen,
                        unfocusedLabelColor = ApexTextSecondary,
                        focusedTextColor = ApexTextPrimary,
                        unfocusedTextColor = ApexTextPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_github_video_url_input")
                )

                OutlinedTextField(
                    value = videoFilePathInput,
                    onValueChange = { videoFilePathInput = it },
                    label = { Text("GitHub Video Upload Path") },
                    placeholder = { Text("assets/apex_bg.mp4") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ApexCyanAccent,
                        unfocusedBorderColor = ApexBorderSubtle,
                        focusedLabelColor = ApexCyanAccent,
                        unfocusedLabelColor = ApexTextSecondary,
                        focusedTextColor = ApexTextPrimary,
                        unfocusedTextColor = ApexTextPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_github_video_path_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { viewModel.updateBackgroundVideoConfig(videoUrlInput, videoEnabledInput) },
                        enabled = !isBusy,
                        border = BorderStroke(1.dp, ApexNeonGreen),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("admin_save_video_url_button")
                    ) {
                        Text("APPLY VIDEO URL", color = ApexNeonGreen, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }

                    Button(
                        onClick = {
                            viewModel.pushBackgroundVideoToGitHubRepo(
                                repoInput = repoInput,
                                branch = branchInput,
                                videoFilePath = videoFilePathInput,
                                configFilePath = filePathInput,
                                githubPatToken = patInput
                            )
                        },
                        enabled = !isBusy && repoInput.isNotBlank() && patInput.trim().length >= 10,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ApexNeonGreen,
                            contentColor = Color.Black
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("admin_push_github_video_button")
                    ) {
                        Text("PUSH VIDEO TO GITHUB", fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { viewModel.syncGitHubServerNow() },
                        enabled = !isBusy && globalConfig.githubServerUrl.isNotBlank(),
                        border = BorderStroke(1.dp, ApexCyanAccent),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("admin_sync_github_now_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = null,
                            tint = ApexCyanAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("SYNC NOW", color = ApexCyanAccent, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }

                    OutlinedButton(
                        onClick = {
                            copyToClipboard(
                                context = context,
                                label = "GitHub Server JSON",
                                text = GitHubServerClient.buildGitHubTemplateJson(globalConfig, controlState)
                            )
                        },
                        border = BorderStroke(1.dp, ApexAmberWarning),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("admin_copy_github_template_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = null,
                            tint = ApexAmberWarning,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("COPY 99% JSON", color = ApexAmberWarning, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }
                }
            }
        }

        // 2. Single Common Access Key Update Card
        Surface(
            color = ApexElevatedCard,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, ApexBorderSubtle, RoundedCornerShape(14.dp))
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Key,
                            contentDescription = null,
                            tint = ApexCyanAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "COMMON ACCESS KEY",
                            style = MaterialTheme.typography.labelMedium,
                            color = ApexCyanAccent,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "SINGLE KEY SYSTEM",
                        style = MaterialTheme.typography.labelSmall,
                        color = ApexNeonGreen,
                        fontWeight = FontWeight.Bold
                    )
                }
                HorizontalDivider(color = ApexBorderSubtle)

                Text(
                    text = "All authorized users log in with this single common key. Individual key generation has been removed to minimize Firebase database usage.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ApexTextSecondary,
                    fontSize = 12.sp
                )

                OutlinedTextField(
                    value = newKeyInput,
                    onValueChange = { newKeyInput = it.uppercase() },
                    label = { Text("User Access Key (SHA-256 Stored)") },
                    placeholder = { Text("Enter new User Access Key") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ApexCyanAccent,
                        unfocusedBorderColor = ApexBorderSubtle,
                        focusedLabelColor = ApexCyanAccent,
                        unfocusedLabelColor = ApexTextSecondary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Button(
                    onClick = { viewModel.updateCommonAccessKey(newKeyInput) },
                    enabled = !isBusy && newKeyInput.trim().length >= 8,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ApexCyanAccent,
                        contentColor = Color.Black
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("admin_update_common_key_button")
                ) {
                    Icon(imageVector = Icons.Default.Save, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("UPDATE COMMON ACCESS KEY IN FIREBASE", fontWeight = FontWeight.ExtraBold)
                }
            }
        }

        // 3. App Update Link & Version Management Card
        Surface(
            color = ApexElevatedCard,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, ApexBorderSubtle, RoundedCornerShape(14.dp))
        ) {
            var updateLinkInput by rememberSaveable(globalConfig.updateLink) { mutableStateOf(globalConfig.updateLink) }
            var latestVerInput by rememberSaveable(globalConfig.latestAppVersion) { mutableStateOf(globalConfig.latestAppVersion.toString()) }
            var updateDescInput by rememberSaveable(globalConfig.updateDescription) { mutableStateOf(globalConfig.updateDescription) }

            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.SystemUpdate,
                            contentDescription = null,
                            tint = ApexNeonGreen,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "APP UPDATE LINK & VERSION MANAGEMENT",
                            style = MaterialTheme.typography.labelMedium,
                            color = ApexNeonGreen,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "OTA UPDATE",
                        style = MaterialTheme.typography.labelSmall,
                        color = ApexCyanAccent,
                        fontWeight = FontWeight.Bold
                    )
                }
                HorizontalDivider(color = ApexBorderSubtle)

                Text(
                    text = "Provide the APK download link or update web page URL where users can download the latest version of APEX ID UNBAN.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ApexTextSecondary,
                    fontSize = 12.sp
                )

                OutlinedTextField(
                    value = updateLinkInput,
                    onValueChange = { updateLinkInput = it },
                    label = { Text("App Update Download Link (URL)") },
                    placeholder = { Text("https://example.com/apex_update.apk") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ApexNeonGreen,
                        unfocusedBorderColor = ApexBorderSubtle,
                        focusedLabelColor = ApexNeonGreen,
                        unfocusedLabelColor = ApexTextSecondary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = latestVerInput,
                        onValueChange = { latestVerInput = it },
                        label = { Text("Latest Version Code") },
                        placeholder = { Text("2") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ApexNeonGreen,
                            unfocusedBorderColor = ApexBorderSubtle,
                            focusedLabelColor = ApexNeonGreen,
                            unfocusedLabelColor = ApexTextSecondary
                        ),
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = updateDescInput,
                    onValueChange = { updateDescInput = it },
                    label = { Text("Update Release Notes / Description") },
                    placeholder = { Text("Bug fixes and performance improvements.") },
                    singleLine = false,
                    maxLines = 3,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ApexNeonGreen,
                        unfocusedBorderColor = ApexBorderSubtle,
                        focusedLabelColor = ApexNeonGreen,
                        unfocusedLabelColor = ApexTextSecondary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Button(
                    onClick = {
                        val targetVersion = latestVerInput.toIntOrNull() ?: (globalConfig.latestAppVersion + 1)
                        viewModel.saveAdminGlobalAppConfig(
                            serverUrl = globalConfig.serverUrl,
                            configContent = globalConfig.configContent,
                            destinationPath = globalConfig.destinationPath,
                            configVersion = globalConfig.configVersion + 1,
                            deploymentEnabled = globalConfig.deploymentEnabled,
                            overlayEnabled = globalConfig.overlayEnabled,
                            autoDeleteEnabled = globalConfig.autoDeleteEnabled,
                            minimumAppVersion = targetVersion,
                            latestAppVersion = targetVersion,
                            updateDescription = updateDescInput,
                            maintenanceMode = globalConfig.maintenanceMode,
                            updateLink = updateLinkInput
                        )
                    },
                    enabled = !isBusy && updateLinkInput.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ApexNeonGreen,
                        contentColor = Color.Black
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Icon(imageVector = Icons.Default.Download, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("PUBLISH UPDATE LINK TO FIREBASE", fontWeight = FontWeight.ExtraBold)
                }
            }
        }

        // 3. Device Verification & Authorized Devices Management Card
        Surface(
            color = ApexElevatedCard,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, ApexBorderSubtle, RoundedCornerShape(14.dp))
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "AUTHORIZED DEVICE MANAGEMENT",
                        style = MaterialTheme.typography.labelMedium,
                        color = ApexCyanAccent,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${allDevices.size} Devices",
                        style = MaterialTheme.typography.labelSmall,
                        color = ApexNeonGreen,
                        fontWeight = FontWeight.Bold
                    )
                }
                HorizontalDivider(color = ApexBorderSubtle)

                Text(
                    text = "Each device is registered once during initial login and verified without repeated writes. Administrators can revoke access for any specific device below.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ApexTextSecondary,
                    fontSize = 11.sp
                )

                OutlinedButton(
                    onClick = { viewModel.refreshManagedDevicesList() },
                    enabled = !isBusy,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(imageVector = Icons.Default.Refresh, contentDescription = null, tint = ApexCyanAccent)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("REFRESH AUTHORIZED DEVICES", color = ApexCyanAccent, fontWeight = FontWeight.Bold)
                }

                if (allDevices.isEmpty()) {
                    Text(
                        text = "No devices registered yet. Devices register once upon login.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ApexTextMuted
                    )
                } else {
                    allDevices.take(15).forEach { device ->
                        Surface(
                            color = ApexSurfaceCard,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, ApexBorderSubtle, RoundedCornerShape(8.dp))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = device.deviceName.ifBlank { "Android Device" },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = ApexTextPrimary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "ID: ${device.deviceId.take(16)}... • Status: ${if (device.isLocked) "REVOKED" else "VERIFIED"}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (device.isLocked) ApexCoralError else ApexNeonGreen,
                                        fontSize = 10.sp
                                    )
                                }
                                OutlinedButton(
                                    onClick = { viewModel.setDeviceLockStatus(device.deviceId, !device.isLocked) },
                                    enabled = !isBusy,
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        contentColor = if (device.isLocked) ApexNeonGreen else ApexCoralError
                                    )
                                ) {
                                    Text(
                                        text = if (device.isLocked) "AUTHORIZE" else "REVOKE",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showLockConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showLockConfirmDialog = false },
            title = { Text("Confirm Remote Application Lock", color = ApexCoralError, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    text = "Are you sure you want to lock the application remotely? Ordinary users will be blocked from accessing protected features until unlocked.",
                    color = ApexTextPrimary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showLockConfirmDialog = false
                        viewModel.setRemoteAppLock(true, customLockMessage)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ApexCoralError)
                ) {
                    Text("YES, LOCK APP", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLockConfirmDialog = false }) {
                    Text("CANCEL", color = ApexTextSecondary)
                }
            },
            containerColor = ApexElevatedCard
        )
    }
}

/**
 * 3. DEVICE BINDING & DEVICE MANAGEMENT SYSTEM
 * - View currently registered devices
 * - Device verification status
 * - Device binding date & Last active time
 * - Remove an authorized device / Reset device binding
 * - Block suspicious login attempts / Lock device
 */
@Composable
private fun AdminDeviceManagementSection(
    viewModel: ApexViewModel,
    devicePresenceSummary: DevicePresenceSummary
) {
    val managedDevices by viewModel.allManagedDevices.collectAsStateWithLifecycle()
    var pendingUnbindDevice by remember { mutableStateOf<Pair<String, String>?>(null) }

    if (pendingUnbindDevice != null) {
        val (deviceId, licenseId) = pendingUnbindDevice!!
        AlertDialog(
            onDismissRequest = { pendingUnbindDevice = null },
            containerColor = ApexSurfaceCard,
            titleContentColor = ApexAmberWarning,
            textContentColor = ApexTextPrimary,
            icon = {
                Icon(
                    imageVector = Icons.Default.LinkOff,
                    contentDescription = null,
                    tint = ApexAmberWarning
                )
            },
            title = {
                Text("Reset Device Binding", fontWeight = FontWeight.ExtraBold)
            },
            text = {
                Text("Remove and reset license binding from device ${deviceId.take(16)}? The user will need to re-verify with a valid license key.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.removeAdminDeviceBinding(deviceId, licenseId)
                        pendingUnbindDevice = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ApexAmberWarning,
                        contentColor = Color.Black
                    )
                ) {
                    Text("Reset Binding", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingUnbindDevice = null }) {
                    Text("Cancel", color = ApexTextSecondary)
                }
            }
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "3. DEVICE BINDING & VERIFICATION (${maxOf(managedDevices.size, devicePresenceSummary.totalDevices)})",
            style = MaterialTheme.typography.titleSmall,
            color = ApexCyanAccent,
            fontWeight = FontWeight.ExtraBold
        )

        if (managedDevices.isEmpty() && devicePresenceSummary.devices.isEmpty()) {
            Text(
                text = "Waiting for verified device telemetry from Firebase...",
                style = MaterialTheme.typography.bodySmall,
                color = ApexTextMuted
            )
        }

        managedDevices.forEach { dev ->
            val online = dev.isActivelyOnline()
            val isVerified = dev.deploymentEnabled && !dev.isLocked && dev.licenseId.isNotBlank()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(ApexElevatedCard)
                    .border(
                        1.dp,
                        if (dev.isLocked) ApexCoralError else ApexBorderSubtle,
                        RoundedCornerShape(12.dp)
                    )
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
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
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(if (online) ApexNeonGreen else ApexAmberWarning)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "${dev.deviceName} (${dev.deviceModel})",
                            style = MaterialTheme.typography.titleSmall,
                            color = ApexTextPrimary,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = when {
                            dev.isLocked -> "BLOCKED"
                            isVerified -> "VERIFIED • ${if (online) "ONLINE" else "OFFLINE"}"
                            else -> if (online) "ONLINE" else "OFFLINE"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = when {
                            dev.isLocked -> ApexCoralError
                            online -> ApexNeonGreen
                            else -> ApexAmberWarning
                        },
                        fontWeight = FontWeight.ExtraBold
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "ID: ${dev.deviceId.take(18)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = ApexCyanAccent
                    )
                    Text(
                        text = "License: ${dev.licenseStatus} (${AdminConfig.formatDurationHms(dev.remainingSeconds)})",
                        style = MaterialTheme.typography.labelSmall,
                        color = ApexNeonGreen,
                        fontWeight = FontWeight.Bold
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Bound Date: ${AdminConfig.formatShortDate(dev.boundAtMillis)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = ApexTextSecondary
                    )
                    Text(
                        text = "Last Active: ${AdminConfig.formatShortDate(dev.lastSeenMillis)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = ApexTextSecondary
                    )
                }

                Text(
                    text = "Service: ${dev.deploymentStatus} • Connection: ${dev.shizukuStatus} • Cleanup: ${dev.cleanupStatus}",
                    style = MaterialTheme.typography.labelSmall,
                    color = ApexTextMuted
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedButton(
                        onClick = { viewModel.setAdminDeviceRemoteLock(dev.deviceId, !dev.isLocked) },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = if (dev.isLocked) Icons.Default.LockOpen else Icons.Default.Lock,
                            contentDescription = null,
                            tint = if (dev.isLocked) ApexNeonGreen else ApexCoralError,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (dev.isLocked) "Unblock" else "Block Dev",
                            fontSize = 11.sp,
                            color = if (dev.isLocked) ApexNeonGreen else ApexCoralError
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            viewModel.setAdminDeviceDeploymentAllowed(dev.deviceId, !dev.deploymentEnabled)
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = if (dev.deploymentEnabled) "Revoke Auth" else "Verify Dev",
                            fontSize = 11.sp,
                            color = ApexCyanAccent
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            pendingUnbindDevice = dev.deviceId to dev.licenseId
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "Reset Bind",
                            fontSize = 11.sp,
                            color = ApexAmberWarning
                        )
                    }
                }
            }
        }
    }
}

/**
 * 4. APP MANAGEMENT
 * - App status
 * - Authorized configuration management
 * - Connection settings
 * - Service controls & Emergency Wipe
 */
@Composable
private fun AdminAppManagementSection(
    viewModel: ApexViewModel,
    controlState: AppControlState,
    isBusy: Boolean
) {
    val cfg by viewModel.globalAppConfig.collectAsStateWithLifecycle()
    var serverUrl by rememberSaveable(cfg.serverUrl) { mutableStateOf(cfg.serverUrl) }
    var destinationPath by rememberSaveable(cfg.destinationPath) { mutableStateOf(cfg.destinationPath) }
    var configVersion by rememberSaveable(cfg.configVersion) { mutableStateOf(cfg.configVersion.toString()) }
    var deploymentEnabled by rememberSaveable(cfg.deploymentEnabled) { mutableStateOf(cfg.deploymentEnabled) }
    var overlayEnabled by rememberSaveable(cfg.overlayEnabled) { mutableStateOf(cfg.overlayEnabled) }
    var autoDeleteEnabled by rememberSaveable(cfg.autoDeleteEnabled) { mutableStateOf(cfg.autoDeleteEnabled) }
    var minAppVer by rememberSaveable(cfg.minimumAppVersion) { mutableStateOf(cfg.minimumAppVersion.toString()) }
    var latestAppVer by rememberSaveable(cfg.latestAppVersion) { mutableStateOf(cfg.latestAppVersion.toString()) }
    var updateDesc by rememberSaveable(cfg.updateDescription) { mutableStateOf(cfg.updateDescription) }
    var maintenanceMode by rememberSaveable(cfg.maintenanceMode) { mutableStateOf(cfg.maintenanceMode) }

    var lockTitle by rememberSaveable(controlState.lockTitle) { mutableStateOf(controlState.lockTitle) }
    var lockMessage by rememberSaveable(controlState.lockMessage) { mutableStateOf(controlState.lockMessage) }
    var telegramUrl by rememberSaveable(controlState.telegramUrl) { mutableStateOf(controlState.telegramUrl) }
    var buttonText by rememberSaveable(controlState.telegramButtonText) { mutableStateOf(controlState.telegramButtonText) }

    var confirmEmergencyWipe by remember { mutableStateOf(false) }

    val previewJson = AdminConfig.buildJsonForServerUrl(serverUrl)

    if (confirmEmergencyWipe) {
        AlertDialog(
            onDismissRequest = { confirmEmergencyWipe = false },
            containerColor = ApexSurfaceCard,
            titleContentColor = ApexCoralError,
            textContentColor = ApexTextPrimary,
            icon = {
                Icon(
                    imageVector = Icons.Default.DeleteForever,
                    contentDescription = null,
                    tint = ApexCoralError
                )
            },
            title = {
                Text("Confirm Emergency Global Wipe", fontWeight = FontWeight.ExtraBold)
            },
            text = {
                Text("This will immediately wipe managed data across all connected devices and lock the application with the Telegram redirect screen.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmEmergencyWipe = false
                        viewModel.triggerAdminGlobalWipe(
                            lockTitle = lockTitle,
                            lockMessage = lockMessage,
                            telegramUrl = telegramUrl,
                            telegramButtonText = buttonText
                        )
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ApexCoralError,
                        contentColor = Color.White
                    )
                ) {
                    Text("Execute Global Wipe", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmEmergencyWipe = false }) {
                    Text("Cancel", color = ApexTextSecondary)
                }
            }
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = "4. APP MANAGEMENT & SERVICE CONTROLS",
            style = MaterialTheme.typography.titleSmall,
            color = ApexNeonGreen,
            fontWeight = FontWeight.ExtraBold
        )

        OutlinedTextField(
            value = serverUrl,
            onValueChange = { serverUrl = it },
            label = { Text("Authorized Configuration Server URL") },
            modifier = Modifier.fillMaxWidth()
        )

        AdminEncryptionStatusCard(viewModel = viewModel)

        OutlinedTextField(
            value = destinationPath,
            onValueChange = { destinationPath = it },
            label = { Text("Authorized Destination Path") },
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = configVersion,
                onValueChange = { configVersion = it.filter { ch -> ch.isDigit() } },
                label = { Text("Config Version") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = minAppVer,
                onValueChange = { minAppVer = it.filter { ch -> ch.isDigit() } },
                label = { Text("Min App Ver") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = latestAppVer,
                onValueChange = { latestAppVer = it.filter { ch -> ch.isDigit() } },
                label = { Text("Latest Ver") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f)
            )
        }

        OutlinedTextField(
            value = updateDesc,
            onValueChange = { updateDesc = it },
            label = { Text("Update / Maintenance Notice") },
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Enable Global Service & Deployment", color = ApexTextPrimary)
            Switch(checked = deploymentEnabled, onCheckedChange = { deploymentEnabled = it })
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Enable Floating Overlay Control", color = ApexTextPrimary)
            Switch(checked = overlayEnabled, onCheckedChange = { overlayEnabled = it })
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Auto-Cleanup Managed Data on Expiry / STOP", color = ApexTextPrimary)
            Switch(checked = autoDeleteEnabled, onCheckedChange = { autoDeleteEnabled = it })
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Enable Maintenance Mode", color = ApexTextPrimary)
            Switch(checked = maintenanceMode, onCheckedChange = { maintenanceMode = it })
        }

        Button(
            onClick = {
                val nextVer = (configVersion.toLongOrNull() ?: cfg.configVersion).coerceAtLeast(1L)
                viewModel.saveAdminGlobalAppConfig(
                    serverUrl = serverUrl,
                    configContent = previewJson,
                    destinationPath = destinationPath,
                    configVersion = nextVer,
                    deploymentEnabled = deploymentEnabled,
                    overlayEnabled = overlayEnabled,
                    autoDeleteEnabled = autoDeleteEnabled,
                    minimumAppVersion = minAppVer.toIntOrNull() ?: 1,
                    latestAppVersion = latestAppVer.toIntOrNull() ?: 1,
                    updateDescription = updateDesc,
                    maintenanceMode = maintenanceMode,
                    updateLink = cfg.updateLink
                )
            },
            enabled = !isBusy,
            colors = ButtonDefaults.buttonColors(
                containerColor = ApexNeonGreen,
                contentColor = Color.Black
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("save_global_config_button")
        ) {
            Icon(imageVector = Icons.Default.Save, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("SAVE APP & SERVICE CONFIGURATION", fontWeight = FontWeight.ExtraBold)
        }

        HorizontalDivider(color = ApexBorderSubtle)

        Text(
            text = "FIREBASE APP LOCK & TELEGRAM REDIRECT",
            style = MaterialTheme.typography.titleSmall,
            color = ApexCoralError,
            fontWeight = FontWeight.ExtraBold
        )

        OutlinedTextField(
            value = telegramUrl,
            onValueChange = { telegramUrl = it },
            label = { Text("Telegram Channel Link") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("admin_telegram_url_input")
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = {
                    viewModel.triggerAdminGlobalWipe(
                        lockTitle = lockTitle,
                        lockMessage = lockMessage,
                        telegramUrl = telegramUrl,
                        telegramButtonText = buttonText
                    )
                },
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(
                    containerColor = ApexCoralError,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
                    .testTag("trigger_global_wipe_button")
            ) {
                Icon(imageVector = Icons.Default.Lock, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("LOCK APP", fontWeight = FontWeight.ExtraBold)
            }

            Button(
                onClick = {
                    viewModel.triggerAdminUnlockApp(
                        telegramUrl = telegramUrl,
                        lockTitle = lockTitle,
                        lockMessage = lockMessage,
                        telegramButtonText = buttonText
                    )
                },
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(
                    containerColor = ApexNeonGreen,
                    contentColor = Color.Black
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
                    .testTag("restore_unlock_app_button")
            ) {
                Icon(imageVector = Icons.Default.LockOpen, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("UNLOCK APP", fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}

/**
 * 5. FIREBASE MANAGEMENT
 * - Firebase connection status
 * - Authentication status
 * - Database status
 * - Sync action
 */
@Composable
private fun AdminFirebaseManagementSection(
    viewModel: ApexViewModel,
    isBusy: Boolean
) {
    val isCloudOnline by viewModel.isCloudSyncActive.collectAsStateWithLifecycle()
    val integrityOk by viewModel.isIntegrityVerified.collectAsStateWithLifecycle()
    val verifiedAdminKey by viewModel.verifiedAdminKey.collectAsStateWithLifecycle()
    val allKeys by viewModel.allLicenseKeys.collectAsStateWithLifecycle()
    val allDevices by viewModel.allManagedDevices.collectAsStateWithLifecycle()
    val diag by viewModel.firebaseDiagnostics.collectAsStateWithLifecycle()

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "5. FIREBASE & BACKEND DIAGNOSTICS",
                style = MaterialTheme.typography.titleSmall,
                color = ApexCyanAccent,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = if (diag.isInitialized) "ONLINE" else "DISCONNECTED",
                style = MaterialTheme.typography.labelSmall,
                color = if (diag.isInitialized) ApexNeonGreen else ApexCoralError,
                fontWeight = FontWeight.Bold
            )
        }

        // Action: Run diagnostics button
        Button(
            onClick = { viewModel.runFirebaseDiagnostics() },
            enabled = !isBusy,
            colors = ButtonDefaults.buttonColors(
                containerColor = ApexCyanAccent,
                contentColor = Color.Black
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("run_firebase_diagnostics_button")
        ) {
            Icon(imageVector = Icons.Default.Refresh, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("RUN COMPREHENSIVE DIAGNOSTICS NOW", fontWeight = FontWeight.ExtraBold)
        }

        // Section 1: Firebase Project & Initialization Card
        Surface(
            color = ApexElevatedCard,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, ApexBorderSubtle, RoundedCornerShape(14.dp))
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "FIREBASE INFRASTRUCTURE & PROJECT",
                    style = MaterialTheme.typography.labelMedium,
                    color = ApexCyanAccent,
                    fontWeight = FontWeight.Bold
                )
                HorizontalDivider(color = ApexBorderSubtle)
                FirebaseStatusRow(
                    label = "Firebase Initialization",
                    value = if (diag.isInitialized) "INITIALIZED (READY)" else "NOT INITIALIZED",
                    valueColor = if (diag.isInitialized) ApexNeonGreen else ApexCoralError
                )
                FirebaseStatusRow(
                    label = "Project ID",
                    value = diag.projectId,
                    valueColor = ApexTextPrimary
                )
                FirebaseStatusRow(
                    label = "Database ID",
                    value = diag.databaseId,
                    valueColor = ApexTextPrimary
                )
                FirebaseStatusRow(
                    label = "Firestore Connection",
                    value = if (isCloudOnline) "CONNECTED (REAL-TIME)" else "RECONNECTING...",
                    valueColor = if (isCloudOnline) ApexNeonGreen else ApexAmberWarning
                )
                FirebaseStatusRow(
                    label = "Package Name Validation",
                    value = diag.packageNameValidation,
                    valueColor = ApexNeonGreen
                )
                FirebaseStatusRow(
                    label = "Active Data Records",
                    value = "${allKeys.size} Keys • ${allDevices.size} Managed Devices",
                    valueColor = ApexCyanAccent
                )
            }
        }

        // Section 2: Firebase Authentication & Admin Authorization Card
        Surface(
            color = ApexElevatedCard,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, ApexBorderSubtle, RoundedCornerShape(14.dp))
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "FIREBASE AUTHENTICATION & AUTHORIZATION",
                    style = MaterialTheme.typography.labelMedium,
                    color = ApexCyanAccent,
                    fontWeight = FontWeight.Bold
                )
                HorizontalDivider(color = ApexBorderSubtle)
                FirebaseStatusRow(
                    label = "Authentication Status",
                    value = diag.authStatus,
                    valueColor = if (diag.isUserSignedIn) ApexNeonGreen else ApexAmberWarning
                )
                FirebaseStatusRow(
                    label = "Authenticated UID",
                    value = diag.authenticatedUid.take(24),
                    valueColor = ApexTextPrimary
                )
                FirebaseStatusRow(
                    label = "Auth Provider",
                    value = diag.authProvider,
                    valueColor = ApexTextSecondary
                )
                FirebaseStatusRow(
                    label = "Admin Authorization",
                    value = if (diag.isAdminAuthorized) "AUTHORIZED ADMIN" else "CLIENT DEVICE",
                    valueColor = if (diag.isAdminAuthorized) ApexNeonGreen else ApexTextSecondary
                )
                FirebaseStatusRow(
                    label = "Admin Role Claim",
                    value = diag.adminRoleLabel,
                    valueColor = if (diag.isAdminAuthorized) ApexNeonGreen else ApexAmberWarning
                )
                FirebaseStatusRow(
                    label = "Local Master Admin Key",
                    value = if (!verifiedAdminKey.isNullOrBlank()) "VERIFIED & UNLOCKED" else "LOCKED",
                    valueColor = if (!verifiedAdminKey.isNullOrBlank()) ApexNeonGreen else ApexCoralError
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { viewModel.refreshAuthToken() },
                        enabled = !isBusy,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(imageVector = Icons.Default.Refresh, contentDescription = null, tint = ApexCyanAccent)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("REFRESH TOKEN", fontSize = 11.sp, color = ApexCyanAccent, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = { viewModel.signOutAuth() },
                        enabled = !isBusy,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(imageVector = Icons.Default.Clear, contentDescription = null, tint = ApexAmberWarning)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("SIGN OUT", fontSize = 11.sp, color = ApexAmberWarning, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Section 3: SHA-1 Registration Status & OAuth Analysis Card
        Surface(
            color = ApexElevatedCard,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, ApexBorderSubtle, RoundedCornerShape(14.dp))
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "CERTIFICATE & SHA-1 REGISTRATION STATUS",
                    style = MaterialTheme.typography.labelMedium,
                    color = ApexCyanAccent,
                    fontWeight = FontWeight.Bold
                )
                HorizontalDivider(color = ApexBorderSubtle)
                FirebaseStatusRow(
                    label = "Signing Certificate",
                    value = diag.certificateType,
                    valueColor = ApexTextPrimary
                )
                FirebaseStatusRow(
                    label = "SHA-1 Fingerprint",
                    value = diag.sha1Fingerprint,
                    valueColor = ApexTextPrimary
                )
                FirebaseStatusRow(
                    label = "SHA-256 Fingerprint",
                    value = diag.sha256Fingerprint.take(28) + "...",
                    valueColor = ApexTextSecondary
                )
                FirebaseStatusRow(
                    label = "Collision Status",
                    value = diag.sha1CollisionStatus,
                    valueColor = ApexNeonGreen
                )
                Text(
                    text = diag.sha1Details,
                    style = MaterialTheme.typography.bodySmall,
                    color = ApexTextSecondary,
                    fontSize = 11.sp,
                    lineHeight = 16.sp
                )
            }
        }

        // Section 4: Collection Access Test (All 7 Collections)
        Surface(
            color = ApexElevatedCard,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, ApexBorderSubtle, RoundedCornerShape(14.dp))
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "COLLECTION ACCESS TESTS (9 COLLECTIONS)",
                        style = MaterialTheme.typography.labelMedium,
                        color = ApexCyanAccent,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${diag.collectionResults.size}/9 Tested",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (diag.collectionResults.isNotEmpty()) ApexNeonGreen else ApexTextSecondary,
                        fontWeight = FontWeight.Bold
                    )
                }
                HorizontalDivider(color = ApexBorderSubtle)

                if (diag.collectionResults.isEmpty()) {
                    Text(
                        text = "Testing 9 collections in background... Tap RUN COMPREHENSIVE DIAGNOSTICS to refresh immediately.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ApexTextSecondary
                    )
                } else {
                    diag.collectionResults.forEach { col ->
                        CollectionDiagnosticItemCard(col = col)
                    }
                }
            }
        }

        AdminEncryptionStatusCard(viewModel = viewModel)

        Button(
            onClick = { viewModel.refreshFirebaseConnectionStatus() },
            enabled = !isBusy,
            colors = ButtonDefaults.buttonColors(
                containerColor = ApexCyanAccent,
                contentColor = Color.Black
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("firebase_sync_now_button")
        ) {
            Icon(imageVector = Icons.Default.CloudDone, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("SYNC FIREBASE & TELEMETRY NOW", fontWeight = FontWeight.ExtraBold)
        }

        OutlinedButton(
            onClick = { viewModel.regenerateLocalConfigNow() },
            enabled = !isBusy,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(imageVector = Icons.Default.Refresh, contentDescription = null, tint = ApexNeonGreen)
            Spacer(modifier = Modifier.width(8.dp))
            Text("RE-ENCRYPT & VERIFY LOCAL VAULT", color = ApexNeonGreen, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun CollectionDiagnosticItemCard(col: CollectionDiagnosticResult) {
    Surface(
        color = ApexSurfaceCard,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ApexBorderSubtle, RoundedCornerShape(10.dp))
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = col.collectionName,
                    style = MaterialTheme.typography.bodyMedium,
                    color = ApexCyanAccent,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = col.connectionStatus,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (col.connectionStatus == "ONLINE") ApexNeonGreen else ApexCoralError,
                    fontWeight = FontWeight.Bold
                )
            }
            FirebaseStatusRow(
                label = "Read Test",
                value = col.readStatus,
                valueColor = if (col.readStatus.startsWith("SUCCESS")) ApexNeonGreen else if (col.readStatus.startsWith("PROTECTED")) ApexAmberWarning else ApexCoralError
            )
            FirebaseStatusRow(
                label = "Write Test",
                value = col.writeStatus,
                valueColor = if (col.writeStatus.startsWith("SUCCESS") || col.writeStatus.startsWith("AUTHORIZED")) ApexNeonGreen else if (col.writeStatus.startsWith("PROTECTED")) ApexAmberWarning else ApexCoralError
            )
            FirebaseStatusRow(
                label = "Status / Code",
                value = col.errorCode,
                valueColor = if (col.errorCode.startsWith("200")) ApexNeonGreen else ApexAmberWarning
            )
            Text(
                text = col.errorDescription,
                style = MaterialTheme.typography.labelSmall,
                color = ApexTextSecondary,
                fontSize = 10.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun FirebaseStatusRow(
    label: String,
    value: String,
    valueColor: Color
) {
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
            style = MaterialTheme.typography.labelSmall,
            color = valueColor,
            fontWeight = FontWeight.Bold
        )
    }
}

/**
 * 6. ACTIVITY LOGS
 * - License activity
 * - Device verification history
 * - Service operation history
 * - Error logs
 */
@Composable
private fun AdminActivityLogsSection(
    viewModel: ApexViewModel
) {
    val logs by viewModel.cloudLogs.collectAsStateWithLifecycle()
    val localHistory by viewModel.operationHistory.collectAsStateWithLifecycle()
    var filterMode by rememberSaveable { mutableStateOf("ALL") }

    val filteredCloudLogs = remember(logs, filterMode) {
        when (filterMode) {
            "ERRORS" -> logs.filter {
                it.status.equals("ERROR", ignoreCase = true) ||
                    it.status.equals("FAILED", ignoreCase = true) ||
                    it.errorMessage.isNotBlank()
            }
            "LICENSE" -> logs.filter {
                it.operation.contains("LICENSE", ignoreCase = true) ||
                    it.operation.contains("KEY", ignoreCase = true)
            }
            "SERVICE" -> logs.filter {
                it.operation.contains("DEPLOY", ignoreCase = true) ||
                    it.operation.contains("CLEANUP", ignoreCase = true) ||
                    it.operation.contains("CONFIG", ignoreCase = true)
            }
            else -> logs
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "6. ACTIVITY & DIAGNOSTIC LOGS (${filteredCloudLogs.size})",
            style = MaterialTheme.typography.titleSmall,
            color = ApexCyanAccent,
            fontWeight = FontWeight.ExtraBold
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf("ALL", "LICENSE", "SERVICE", "ERRORS").forEach { mode ->
                FilterChip(
                    selected = filterMode == mode,
                    onClick = { filterMode = mode },
                    label = { Text(mode, fontSize = 11.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ApexCyanAccent,
                        selectedLabelColor = Color.Black,
                        containerColor = ApexObsidianBg,
                        labelColor = ApexTextPrimary
                    )
                )
            }
        }

        if (filteredCloudLogs.isEmpty() && localHistory.isEmpty()) {
            Text(
                text = "No activity logs recorded for the selected filter.",
                style = MaterialTheme.typography.bodySmall,
                color = ApexTextMuted
            )
        } else {
            filteredCloudLogs.take(25).forEach { log ->
                val isErr = log.status.equals("ERROR", ignoreCase = true) ||
                    log.status.equals("FAILED", ignoreCase = true)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(ApexObsidianBg)
                        .border(1.dp, ApexBorderSubtle, RoundedCornerShape(10.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "[${log.operation}] ${log.status}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isErr) ApexCoralError else ApexNeonGreen,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = AdminConfig.formatTimestampDate(log.timestampMillis),
                            style = MaterialTheme.typography.labelSmall,
                            color = ApexTextMuted
                        )
                    }
                    Text(
                        text = "Device: ${log.deviceId.take(14)} • Key: ${log.licenseId.ifBlank { "—" }}",
                        style = MaterialTheme.typography.labelSmall,
                        color = ApexCyanAccent
                    )
                    if (log.errorMessage.isNotBlank()) {
                        Text(
                            text = log.errorMessage,
                            style = MaterialTheme.typography.labelSmall,
                            color = ApexCoralError
                        )
                    }
                }
            }
        }
    }
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    try {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText(label, text))
    } catch (_: Throwable) {
    }
}

private fun exportCsvContent(context: Context, csvContent: String) {
    copyToClipboard(context, "APEX Licenses CSV", csvContent)
    try {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_SUBJECT, "APEX Authorized License Records")
            putExtra(Intent.EXTRA_TEXT, csvContent)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooser = Intent.createChooser(sendIntent, "Export License Records (CSV)").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    } catch (_: Throwable) {
    }
}
