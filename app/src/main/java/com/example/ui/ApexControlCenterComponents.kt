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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.credentials.CredentialManager
import com.example.cloud.AdminConfig
import com.example.cloud.ApexGoogleSignInButton
import com.example.cloud.AppControlState
import com.example.cloud.CollectionDiagnosticResult
import com.example.cloud.CustomDurationUnit
import com.example.cloud.DestinationPathMode
import com.example.cloud.DevicePresenceSummary
import com.example.cloud.FirebaseDiagnosticsState
import com.example.cloud.FirebaseUsageStats
import com.example.cloud.GitHubServerClient
import com.example.cloud.GoogleAuthHelper
import com.example.cloud.LicenseDurationPreset
import com.example.cloud.LicenseKeyRecord
import com.example.data.AdminNavTab
import com.example.shizuku.PrivilegedShellExecutor
import com.example.ui.theme.ApexAmberWarning
import com.example.ui.theme.ApexBorderSubtle
import com.example.ui.theme.ApexCoralError
import com.example.ui.theme.ApexLightFrostedSurface
import com.example.ui.theme.ApexNeonGreen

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
        containerColor = ApexLightFrostedSurface,
        contentColor = Color.Black,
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
    var selectedTab by rememberSaveable { mutableStateOf(AdminNavTab.DASHBOARD) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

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
                    tint = Color.Black,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "APEX CONTROL CENTER",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.Black,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = if (isUnlocked) {
                            "Authorized Admin (${AdminConfig.AUTHORIZED_ADMIN_EMAIL}) • ${AdminConfig.formatDurationHms(adminSessionRemainingSec)}"
                        } else {
                            "Sign in with Google (${AdminConfig.AUTHORIZED_ADMIN_EMAIL}) — No key required"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.Black
                    )
                }
            }

            if (isUnlocked) {
                TextButton(
                    onClick = {
                        viewModel.lockAdminPanelSession()
                        GoogleAuthHelper.signOutGoogleAuth(
                            credentialManager = credentialManager,
                            scope = scope
                        )
                    },
                    modifier = Modifier.testTag("lock_admin_session_button")
                ) {
                    Text("LOGOUT", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            }
        }

        if (!adminStatusMessage.isNullOrBlank()) {
            Surface(
                color = Color.Transparent,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, Color.Black.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
            ) {
                Text(
                    text = adminStatusMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.Black,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        if (!isUnlocked) {
            if (adminAuthLockoutRemainingSec > 0L) {
                Text(
                    text = "Too many failed attempts. Retry in ${adminAuthLockoutRemainingSec}s.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ApexCoralError,
                    fontWeight = FontWeight.Bold
                )
            } else {
                ApexGoogleSignInButton(
                    onAuthSuccess = {
                        viewModel.completeAdminGoogleSignIn(
                            onUnauthorized = {
                                GoogleAuthHelper.signOutGoogleAuth(
                                    credentialManager = credentialManager,
                                    scope = scope
                                )
                            }
                        )
                    },
                    onAuthError = { err -> viewModel.onAdminSignInError(err) },
                    label = "LOGIN WITH GOOGLE ADMIN"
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
                                color = Color.Black,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color.Black.copy(alpha = 0.14f),
                            selectedLabelColor = Color.Black,
                            containerColor = Color.Transparent,
                            labelColor = Color.Black
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = Color.Black.copy(alpha = 0.45f),
                            selectedBorderColor = Color.Black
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
                Text("Close", color = Color.Black)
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
        color = Color.Transparent,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.5.dp,
                color = if (isLocked) ApexCoralError else Color.Black.copy(alpha = 0.65f),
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
                        tint = if (isLocked) ApexCoralError else Color.Black,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "FIREBASE APP LOCK CONTROL",
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.Black,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                Text(
                    text = if (isLocked) "LOCKED" else "UNLOCKED",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isLocked) ApexCoralError else Color.Black,
                    fontWeight = FontWeight.ExtraBold
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onLockAppClick,
                    enabled = !isBusy,
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = Color.Transparent,
                        contentColor = Color.Black
                    ),
                    border = BorderStroke(1.5.dp, ApexCoralError),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("admin_quick_firebase_lock_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "Lock App",
                        tint = Color.Black,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "LOCK APP",
                        color = Color.Black,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.sp
                    )
                }

                OutlinedButton(
                    onClick = onUnlockAppClick,
                    enabled = !isBusy,
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = Color.Transparent,
                        contentColor = Color.Black
                    ),
                    border = BorderStroke(1.5.dp, Color.Black),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("admin_quick_firebase_unlock_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.LockOpen,
                        contentDescription = "Unlock App",
                        tint = Color.Black,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "UNLOCK APP",
                        color = Color.Black,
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
            color = Color.Black,
            fontWeight = FontWeight.ExtraBold
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AdminMetricTile(
                value = stats.totalGeneratedKeys.toString(),
                label = "Total Generated Keys",
                accent = Color.Black,
                modifier = Modifier.weight(1f)
            )
            AdminMetricTile(
                value = stats.activeKeysCount.toString(),
                label = "Active Keys",
                accent = Color.Black,
                modifier = Modifier.weight(1f)
            )
            AdminMetricTile(
                value = stats.expiredKeysCount.toString(),
                label = "Expired Keys",
                accent = Color.Black,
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
                accent = Color.Black,
                modifier = Modifier.weight(1f)
            )
            AdminMetricTile(
                value = stats.currentlyActiveOnlineDevices.toString(),
                label = "Active Users",
                accent = Color.Black,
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
                accent = Color.Black,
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
                    Color.Black
                } else {
                    ApexCoralError
                },
                modifier = Modifier.weight(1f)
            )
            AdminMetricTile(
                value = if (isOverlaySwitchOn) "ON" else "OFF",
                label = "Local Service",
                accent = Color.Black,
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
                accent = Color.Black,
                modifier = Modifier.weight(1f)
            )
            AdminMetricTile(
                value = stats.pendingUidRequests.toString(),
                label = "Pending UID",
                accent = Color.Black,
                modifier = Modifier.weight(1f)
            )
            AdminMetricTile(
                value = stats.completedUidRequests.toString(),
                label = "Completed UID",
                accent = Color.Black,
                modifier = Modifier.weight(1f)
            )
        }

        val total = maxOf(1, stats.totalRegisteredUsers)
        val onlineFraction = (stats.currentlyActiveOnlineDevices.toFloat() / total.toFloat()).coerceIn(0f, 1f)
        Surface(
            color = Color.Transparent,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, Color.Black.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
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
                        color = Color.Black
                    )
                    Text(
                        text = "${stats.currentlyActiveOnlineDevices} Active / ${stats.totalRegisteredUsers} Total Devices",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.Black,
                        fontWeight = FontWeight.Bold
                    )
                }
                LinearProgressIndicator(
                    progress = { onlineFraction },
                    color = ApexNeonGreen,
                    trackColor = Color.Black.copy(alpha = 0.16f),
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
            color = Color.Transparent,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, Color.Black.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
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
                        color = Color.Black,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "${cloudLogs.size} Audit Records",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.Black
                    )
                }
                if (cloudLogs.isEmpty()) {
                    Text(
                        text = "No recent admin activities recorded yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.Black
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
                                .background(Color.Transparent)
                                .border(1.dp, Color.Black.copy(alpha = 0.25f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${log.operation} • ${log.status}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isErr) ApexCoralError else Color.Black,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Key: ${log.licenseId.ifBlank { "—" }} • Dev: ${log.deviceId.take(12)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.Black,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = AdminConfig.formatTimestampDate(log.timestampMillis),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.Black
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
    val activeColor = if (encStatus.isEncryptionActive) Color.Black else ApexCoralError
    val lastVerifiedLabel = if (encStatus.lastSuccessfulVerificationMillis > 0L) {
        AdminConfig.formatTimestampDate(encStatus.lastSuccessfulVerificationMillis)
    } else {
        "Pending Verification"
    }

    Surface(
        color = Color.Transparent,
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
                        color = Color.Black,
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
                valueColor = Color.Black
            )
            FirebaseStatusRow(
                label = "Last Successful Verification",
                value = lastVerifiedLabel,
                valueColor = Color.Black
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
    val borderColor = if (accent == ApexCoralError) ApexCoralError else Color.Black.copy(alpha = 0.5f)
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color.Transparent)
            .border(1.dp, borderColor, RoundedCornerShape(10.dp))
            .padding(vertical = 10.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            color = if (accent == ApexCoralError) ApexCoralError else Color.Black,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.Black,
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
        color = Color.Transparent,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, Color.Black.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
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
                        tint = Color.Black,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "FIREBASE USAGE",
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.Black,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                Text(
                    text = "CURRENT PLAN: FREE",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.Black,
                    fontWeight = FontWeight.Bold
                )
            }
            HorizontalDivider(color = Color.Black.copy(alpha = 0.25f))

            FirebaseStatusRow(
                label = "TODAY'S USAGE",
                value = "${usageStats.todayReads} Reads • ${usageStats.todayWrites} Writes • ${usageStats.todayDeletes} Deletes",
                valueColor = Color.Black
            )
            FirebaseStatusRow(
                label = "DAILY FREE LIMITS",
                value = "50,000 Reads / 20,000 Writes / 20,000 Deletes",
                valueColor = Color.Black
            )
            FirebaseStatusRow(
                label = "MONTHLY USAGE",
                value = "USAGE DATA AVAILABLE IN FIREBASE CONSOLE",
                valueColor = Color.Black
            )
            FirebaseStatusRow(
                label = "USAGE STATUS",
                value = usageStats.usageStatus,
                valueColor = Color.Black
            )
            FirebaseStatusRow(
                label = "STORED DATA USAGE",
                value = usageStats.storedDataStatus,
                valueColor = Color.Black
            )
            FirebaseStatusRow(
                label = "AUTHENTICATION ACTIVITY",
                value = usageStats.authActivityStatus,
                valueColor = Color.Black
            )
            FirebaseStatusRow(
                label = "CLOUD FUNCTION INVOCATIONS",
                value = usageStats.cloudFunctionsStatus,
                valueColor = Color.Black
            )

            Text(
                text = "Note: Continuous collection listeners have been eliminated to protect your free plan quota. Metrics reflect operations executed in this session.",
                style = MaterialTheme.typography.labelSmall,
                color = Color.Black,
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
            color = Color.Black,
            fontWeight = FontWeight.ExtraBold
        )

        // 1. Application Lock / Unlock Card
        Surface(
            color = Color.Transparent,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 1.5.dp,
                    color = if (isLocked) ApexCoralError else Color.Black.copy(alpha = 0.6f),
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
                            tint = if (isLocked) ApexCoralError else Color.Black,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "APPLICATION LOCK STATUS",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.Black,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    Text(
                        text = if (isLocked) "LOCKED" else "UNLOCKED / ACTIVE",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isLocked) ApexCoralError else Color.Black,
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
                    color = Color.Black,
                    fontSize = 12.sp
                )

                OutlinedTextField(
                    value = customLockMessage,
                    onValueChange = { customLockMessage = it },
                    label = { Text("Remote Lock / Maintenance Notice", color = Color.Black) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = false,
                    maxLines = 3,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color.Black,
                        unfocusedBorderColor = Color.Black.copy(alpha = 0.45f),
                        focusedLabelColor = Color.Black,
                        unfocusedLabelColor = Color.Black,
                        focusedTextColor = Color.Black,
                        unfocusedTextColor = Color.Black,
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent
                    )
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            if (isLocked) {
                                viewModel.setRemoteAppLock(false, customLockMessage)
                            } else {
                                showLockConfirmDialog = true
                            }
                        },
                        enabled = !isBusy,
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = Color.Transparent,
                            contentColor = Color.Black
                        ),
                        border = BorderStroke(1.5.dp, if (isLocked) Color.Black else ApexCoralError),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("admin_toggle_app_lock_button")
                    ) {
                        Icon(
                            imageVector = if (isLocked) Icons.Default.LockOpen else Icons.Default.Lock,
                            contentDescription = null,
                            tint = Color.Black
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isLocked) "UNLOCK APPLICATION (RESTORE ACCESS)" else "LOCK APPLICATION NOW",
                            color = Color.Black,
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
            color = Color.Transparent,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 1.5.dp,
                    color = if (isAutoLockExpired) ApexCoralError else Color.Black.copy(alpha = 0.55f),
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
                        text = "3-DAY (72H) PER-DEVICE UPDATE TIMER",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.Black,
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
                        color = if (isAutoLockExpired) ApexCoralError else Color.Black,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                HorizontalDivider(color = Color.Black.copy(alpha = 0.25f))
                Text(
                    text = "Each device runs its own independent 3-day (72-hour) window (other phones stay unaffected). When expired, that device remains locked—even across reinstalls of the same APK—and redirects to Telegram (${globalConfig.updateLink}) until a new APK is installed.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.Black,
                    fontSize = 12.sp
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { viewModel.reactivate90HourSession() },
                        enabled = !isBusy,
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = Color.Transparent,
                            contentColor = Color.Black
                        ),
                        border = BorderStroke(1.3.dp, Color.Black),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("admin_reset_15h_timer_button")
                    ) {
                        Text(
                            text = "REACTIVATE 3D (72H)",
                            color = Color.Black,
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
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = Color.Transparent,
                            contentColor = Color.Black
                        ),
                        border = BorderStroke(1.3.dp, Color.Black),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("admin_disable_15h_timer_button")
                    ) {
                        Text(
                            text = "DISABLE & UNLOCK",
                            color = Color.Black,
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
            color = Color.Transparent,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.5.dp, Color.Black.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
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
                            tint = Color.Black,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "REMOTE FILE PATH CONTROL",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.Black,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    Text(
                        text = "ANY PATH ALLOWED",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.Black,
                        fontWeight = FontWeight.Bold
                    )
                }
                HorizontalDivider(color = Color.Black.copy(alpha = 0.25f))

                Text(
                    text = "Admin can enter ANY absolute, /sdcard, relative (e.g. Download/my.cfg), custom extension, or folder path. All user devices deploy the protected payload to that exact target.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.Black,
                    fontSize = 12.sp
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.Transparent)
                        .border(1.dp, Color.Black.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = "CURRENT SYNCED PATH (ALL USERS):",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.Black,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp
                    )
                    Text(
                        text = globalConfig.destinationPath.ifBlank { AdminConfig.DEFAULT_DESTINATION_PATH },
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = Color.Black,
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
                            Text("FF INDIA", color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color.Black.copy(alpha = 0.14f),
                            selectedLabelColor = Color.Black,
                            containerColor = Color.Transparent,
                            labelColor = Color.Black
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = normalizedPath == AdminConfig.PRESET_FF_INDIA_PATH,
                            borderColor = Color.Black.copy(alpha = 0.45f),
                            selectedBorderColor = Color.Black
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
                            Text("FF MAX", color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color.Black.copy(alpha = 0.14f),
                            selectedLabelColor = Color.Black,
                            containerColor = Color.Transparent,
                            labelColor = Color.Black
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = normalizedPath == AdminConfig.PRESET_FF_MAX_PATH,
                            borderColor = Color.Black.copy(alpha = 0.45f),
                            selectedBorderColor = Color.Black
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
                            Text("FF NORMAL", color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color.Black.copy(alpha = 0.14f),
                            selectedLabelColor = Color.Black,
                            containerColor = Color.Transparent,
                            labelColor = Color.Black
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = normalizedPath == AdminConfig.PRESET_FF_NORMAL_PATH,
                            borderColor = Color.Black.copy(alpha = 0.45f),
                            selectedBorderColor = Color.Black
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
                            Text("DOWNLOADS", color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color.Black.copy(alpha = 0.14f),
                            selectedLabelColor = Color.Black,
                            containerColor = Color.Transparent,
                            labelColor = Color.Black
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = normalizedPath == AdminConfig.PRESET_DOWNLOAD_PATH,
                            borderColor = Color.Black.copy(alpha = 0.45f),
                            selectedBorderColor = Color.Black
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
                                Text(mode.label, color = Color.Black, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Color.Black.copy(alpha = 0.14f),
                                selectedLabelColor = Color.Black,
                                containerColor = Color.Transparent,
                                labelColor = Color.Black
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = pathMode == mode,
                                borderColor = Color.Black.copy(alpha = 0.45f),
                                selectedBorderColor = Color.Black
                            ),
                            modifier = Modifier.testTag("admin_path_mode_${mode.name.lowercase()}")
                        )
                    }
                }

                OutlinedTextField(
                    value = destinationPathInput,
                    onValueChange = { destinationPathInput = it },
                    label = { Text("Any Custom File or Folder Path", color = Color.Black) },
                    placeholder = { Text(AdminConfig.PRESET_FF_INDIA_PATH, color = Color.Black.copy(alpha = 0.6f)) },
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
                                    tint = Color.Black
                                )
                            }
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color.Black,
                        unfocusedBorderColor = Color.Black.copy(alpha = 0.45f),
                        focusedLabelColor = Color.Black,
                        unfocusedLabelColor = Color.Black,
                        focusedTextColor = Color.Black,
                        unfocusedTextColor = Color.Black,
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_destination_path_input")
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.Transparent)
                        .border(1.dp, Color.Black.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "RESOLVED TARGET ON USER DEVICES:",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.Black,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp
                    )
                    Text(
                        text = previewResolvedPath,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = Color.Black,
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

                OutlinedButton(
                    onClick = {
                        viewModel.updateAdminDestinationPath(
                            newPath = finalPathToSave,
                            exactFilePathMode = pathMode == DestinationPathMode.EXACT_FILE
                        )
                    },
                    enabled = !isBusy && isValidCustomPath,
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = Color.Transparent,
                        contentColor = Color.Black
                    ),
                    border = BorderStroke(1.5.dp, Color.Black),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("admin_save_destination_path_button")
                ) {
                    Icon(imageVector = Icons.Default.Save, contentDescription = null, tint = Color.Black)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("SAVE FILE PATH TO FIREBASE", color = Color.Black, fontWeight = FontWeight.ExtraBold)
                }
            }
        }

        // 2B. GitHub Remote Server Control Card (99% Storage & Control / 1% Firebase Pointer)
        Surface(
            color = Color.Transparent,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.5.dp, Color.Black.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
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
                            tint = Color.Black,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "GITHUB REMOTE SERVER (99% CTRL)",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.Black,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    Text(
                        text = githubSyncStatus,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.Black,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                HorizontalDivider(color = Color.Black.copy(alpha = 0.25f))

                Text(
                    text = "Store 99% of app controls, paths, serverUrl, locks, 3-day (72h) timer & APK update links on GitHub so Firebase stores only a ~1% footprint.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.Black,
                    fontSize = 12.sp
                )

                OutlinedTextField(
                    value = githubUrlInput,
                    onValueChange = { githubUrlInput = it },
                    label = { Text("GitHub Raw / Blob Config JSON URL", color = Color.Black) },
                    placeholder = { Text("https://raw.githubusercontent.com/<user>/<repo>/main/config.json", color = Color.Black.copy(alpha = 0.6f)) },
                    singleLine = false,
                    maxLines = 2,
                    trailingIcon = {
                        if (githubUrlInput.isNotEmpty()) {
                            IconButton(onClick = { githubUrlInput = "" }) {
                                Icon(
                                    imageVector = Icons.Default.Clear,
                                    contentDescription = "Clear GitHub URL",
                                    tint = Color.Black
                                )
                            }
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color.Black,
                        unfocusedBorderColor = Color.Black.copy(alpha = 0.45f),
                        focusedLabelColor = Color.Black,
                        unfocusedLabelColor = Color.Black,
                        focusedTextColor = Color.Black,
                        unfocusedTextColor = Color.Black,
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_github_server_url_input")
                )

                OutlinedButton(
                    onClick = { viewModel.saveAndSyncGitHubServerUrl(githubUrlInput) },
                    enabled = !isBusy,
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = Color.Transparent,
                        contentColor = Color.Black
                    ),
                    border = BorderStroke(1.5.dp, Color.Black),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("admin_save_github_server_button")
                ) {
                    Icon(imageVector = Icons.Default.CloudDone, contentDescription = null, tint = Color.Black)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("SAVE & SYNC GITHUB SERVER", color = Color.Black, fontWeight = FontWeight.ExtraBold)
                }

                HorizontalDivider(color = Color.Black.copy(alpha = 0.25f))

                Text(
                    text = "DIRECT PUSH TO GITHUB REPOSITORY",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.Black,
                    fontWeight = FontWeight.Bold
                )

                OutlinedTextField(
                    value = repoInput,
                    onValueChange = { repoInput = it },
                    label = { Text("GitHub Repository (owner/repo)", color = Color.Black) },
                    placeholder = { Text("username/apex-config", color = Color.Black.copy(alpha = 0.6f)) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color.Black,
                        unfocusedBorderColor = Color.Black.copy(alpha = 0.45f),
                        focusedLabelColor = Color.Black,
                        unfocusedLabelColor = Color.Black,
                        focusedTextColor = Color.Black,
                        unfocusedTextColor = Color.Black,
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent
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
                        label = { Text("Branch", color = Color.Black) },
                        placeholder = { Text("main", color = Color.Black.copy(alpha = 0.6f)) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color.Black,
                            unfocusedBorderColor = Color.Black.copy(alpha = 0.45f),
                            focusedLabelColor = Color.Black,
                            unfocusedLabelColor = Color.Black,
                            focusedTextColor = Color.Black,
                            unfocusedTextColor = Color.Black,
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent
                        ),
                        modifier = Modifier
                            .weight(0.42f)
                            .testTag("admin_github_branch_input")
                    )
                    OutlinedTextField(
                        value = filePathInput,
                        onValueChange = { filePathInput = it },
                        label = { Text("File Path", color = Color.Black) },
                        placeholder = { Text("config.json", color = Color.Black.copy(alpha = 0.6f)) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color.Black,
                            unfocusedBorderColor = Color.Black.copy(alpha = 0.45f),
                            focusedLabelColor = Color.Black,
                            unfocusedLabelColor = Color.Black,
                            focusedTextColor = Color.Black,
                            unfocusedTextColor = Color.Black,
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent
                        ),
                        modifier = Modifier
                            .weight(0.58f)
                            .testTag("admin_github_filepath_input")
                    )
                }

                OutlinedTextField(
                    value = patInput,
                    onValueChange = { patInput = it },
                    label = { Text("GitHub PAT Token (Session Only)", color = Color.Black) },
                    placeholder = { Text("github_pat_... (never stored)", color = Color.Black.copy(alpha = 0.6f)) },
                    singleLine = true,
                    visualTransformation = if (showPat) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showPat = !showPat }) {
                            Icon(
                                imageVector = if (showPat) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (showPat) "Hide token" else "Show token",
                                tint = Color.Black
                            )
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color.Black,
                        unfocusedBorderColor = Color.Black.copy(alpha = 0.45f),
                        focusedLabelColor = Color.Black,
                        unfocusedLabelColor = Color.Black,
                        focusedTextColor = Color.Black,
                        unfocusedTextColor = Color.Black,
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_github_pat_input")
                )

                OutlinedButton(
                    onClick = {
                        viewModel.pushConfigToGitHubRepo(
                            repoInput = repoInput,
                            branch = branchInput,
                            filePath = filePathInput,
                            githubPatToken = patInput
                        )
                    },
                    enabled = !isBusy && repoInput.isNotBlank() && patInput.trim().length >= 10,
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = Color.Transparent,
                        contentColor = Color.Black
                    ),
                    border = BorderStroke(1.5.dp, Color.Black),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("admin_push_github_config_button")
                ) {
                    Icon(imageVector = Icons.Default.Save, contentDescription = null, tint = Color.Black)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("PUSH 99% CONFIG TO GITHUB", color = Color.Black, fontWeight = FontWeight.ExtraBold)
                }

                HorizontalDivider(color = Color.Black.copy(alpha = 0.25f))

                Text(
                    text = "GITHUB BACKGROUND VIDEO (MP4)",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.Black,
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
                        color = Color.Black,
                        fontWeight = FontWeight.SemiBold
                    )
                    Switch(
                        checked = videoEnabledInput,
                        onCheckedChange = { checked ->
                            videoEnabledInput = checked
                            viewModel.updateBackgroundVideoConfig(videoUrlInput, checked)
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = ApexNeonGreen,
                            uncheckedTrackColor = Color.Black.copy(alpha = 0.14f)
                        ),
                        modifier = Modifier.testTag("admin_github_video_switch")
                    )
                }

                OutlinedTextField(
                    value = videoUrlInput,
                    onValueChange = { videoUrlInput = it },
                    label = { Text("GitHub Video Raw / Blob URL (MP4)", color = Color.Black) },
                    placeholder = { Text("https://raw.githubusercontent.com/<user>/<repo>/main/assets/apex_bg.mp4", color = Color.Black.copy(alpha = 0.6f)) },
                    singleLine = false,
                    maxLines = 2,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color.Black,
                        unfocusedBorderColor = Color.Black.copy(alpha = 0.45f),
                        focusedLabelColor = Color.Black,
                        unfocusedLabelColor = Color.Black,
                        focusedTextColor = Color.Black,
                        unfocusedTextColor = Color.Black,
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_github_video_url_input")
                )

                OutlinedTextField(
                    value = videoFilePathInput,
                    onValueChange = { videoFilePathInput = it },
                    label = { Text("GitHub Video Upload Path", color = Color.Black) },
                    placeholder = { Text("assets/apex_bg.mp4", color = Color.Black.copy(alpha = 0.6f)) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color.Black,
                        unfocusedBorderColor = Color.Black.copy(alpha = 0.45f),
                        focusedLabelColor = Color.Black,
                        unfocusedLabelColor = Color.Black,
                        focusedTextColor = Color.Black,
                        unfocusedTextColor = Color.Black,
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent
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
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = Color.Transparent,
                            contentColor = Color.Black
                        ),
                        border = BorderStroke(1.3.dp, Color.Black),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("admin_save_video_url_button")
                    ) {
                        Text("APPLY VIDEO URL", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }

                    OutlinedButton(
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
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = Color.Transparent,
                            contentColor = Color.Black
                        ),
                        border = BorderStroke(1.3.dp, Color.Black),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("admin_push_github_video_button")
                    ) {
                        Text("PUSH VIDEO TO GITHUB", color = Color.Black, fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { viewModel.syncGitHubServerNow() },
                        enabled = !isBusy && globalConfig.githubServerUrl.isNotBlank(),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = Color.Transparent,
                            contentColor = Color.Black
                        ),
                        border = BorderStroke(1.dp, Color.Black),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("admin_sync_github_now_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = null,
                            tint = Color.Black,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("SYNC NOW", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }

                    OutlinedButton(
                        onClick = {
                            copyToClipboard(
                                context = context,
                                label = "GitHub Server JSON",
                                text = GitHubServerClient.buildGitHubTemplateJson(globalConfig, controlState)
                            )
                        },
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = Color.Transparent,
                            contentColor = Color.Black
                        ),
                        border = BorderStroke(1.dp, Color.Black),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("admin_copy_github_template_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = null,
                            tint = Color.Black,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("COPY 99% JSON", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }
                }
            }
        }

        // 2. Single Common Access Key Update Card
        Surface(
            color = Color.Transparent,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, Color.Black.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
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
                            tint = Color.Black,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "COMMON ACCESS KEY",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.Black,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "SINGLE KEY SYSTEM",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.Black,
                        fontWeight = FontWeight.Bold
                    )
                }
                HorizontalDivider(color = Color.Black.copy(alpha = 0.25f))

                Text(
                    text = "All authorized users log in with this single common key. Individual key generation has been removed to minimize Firebase database usage.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.Black,
                    fontSize = 12.sp
                )

                OutlinedTextField(
                    value = newKeyInput,
                    onValueChange = { newKeyInput = it.uppercase() },
                    label = { Text("User Access Key (SHA-256 Stored)", color = Color.Black) },
                    placeholder = { Text("Enter new User Access Key", color = Color.Black.copy(alpha = 0.6f)) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color.Black,
                        unfocusedBorderColor = Color.Black.copy(alpha = 0.45f),
                        focusedLabelColor = Color.Black,
                        unfocusedLabelColor = Color.Black,
                        focusedTextColor = Color.Black,
                        unfocusedTextColor = Color.Black,
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedButton(
                    onClick = { viewModel.updateCommonAccessKey(newKeyInput) },
                    enabled = !isBusy && newKeyInput.trim().length >= 8,
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = Color.Transparent,
                        contentColor = Color.Black
                    ),
                    border = BorderStroke(1.5.dp, Color.Black),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("admin_update_common_key_button")
                ) {
                    Icon(imageVector = Icons.Default.Save, contentDescription = null, tint = Color.Black)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("UPDATE COMMON ACCESS KEY IN FIREBASE", color = Color.Black, fontWeight = FontWeight.ExtraBold)
                }
            }
        }

        // 3. App Update Link & Version Management Card
        Surface(
            color = Color.Transparent,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, Color.Black.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
        ) {
            var updateLinkInput by rememberSaveable(globalConfig.updateLink) {
                mutableStateOf(globalConfig.updateLink.ifBlank { AdminConfig.DEFAULT_TELEGRAM_URL })
            }
            var appVerNameInput by rememberSaveable(globalConfig.appVersionName) {
                mutableStateOf(globalConfig.appVersionName.ifBlank { AdminConfig.CURRENT_APP_VERSION_NAME })
            }
            var updateDescInput by rememberSaveable(globalConfig.updateDescription) {
                mutableStateOf(globalConfig.updateDescription)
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
                            imageVector = Icons.Default.SystemUpdate,
                            contentDescription = null,
                            tint = Color.Black,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "ONLINE GITHUB & CHANNEL APP UPDATE (v1.0 -> v1.1)",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.Black,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "v${globalConfig.appVersionName.ifBlank { "1.0" }}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.Black,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                HorizontalDivider(color = Color.Black.copy(alpha = 0.25f))

                Text(
                    text = "Installed App Version is v1.0. Change Version from 1.0 to 1.1 (on GitHub config.json or below) and set your Channel Update Link — the app will immediately require an update and open your channel link.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.Black,
                    fontSize = 12.sp
                )

                OutlinedTextField(
                    value = appVerNameInput,
                    onValueChange = {
                        appVerNameInput = it
                        viewModel.updateLocalVersionAndChannelLinkForGitHub(it, updateLinkInput)
                    },
                    label = { Text("Online App Version (e.g. 1.0 or 1.1)", color = Color.Black) },
                    placeholder = { Text("1.1", color = Color.Black.copy(alpha = 0.6f)) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color.Black,
                        unfocusedBorderColor = Color.Black.copy(alpha = 0.45f),
                        focusedLabelColor = Color.Black,
                        unfocusedLabelColor = Color.Black,
                        focusedTextColor = Color.Black,
                        unfocusedTextColor = Color.Black,
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_app_version_name_input")
                )

                OutlinedTextField(
                    value = updateLinkInput,
                    onValueChange = {
                        updateLinkInput = it
                        viewModel.updateLocalVersionAndChannelLinkForGitHub(appVerNameInput, it)
                    },
                    label = { Text("Channel / App Update Link (URL)", color = Color.Black) },
                    placeholder = { Text(AdminConfig.DEFAULT_TELEGRAM_URL, color = Color.Black.copy(alpha = 0.6f)) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color.Black,
                        unfocusedBorderColor = Color.Black.copy(alpha = 0.45f),
                        focusedLabelColor = Color.Black,
                        unfocusedLabelColor = Color.Black,
                        focusedTextColor = Color.Black,
                        unfocusedTextColor = Color.Black,
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_channel_update_link_input")
                )

                OutlinedTextField(
                    value = updateDescInput,
                    onValueChange = { updateDescInput = it },
                    label = { Text("Update Release Notes / Description", color = Color.Black) },
                    placeholder = { Text("New v1.1 update available on official channel.", color = Color.Black.copy(alpha = 0.6f)) },
                    singleLine = false,
                    maxLines = 3,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color.Black,
                        unfocusedBorderColor = Color.Black.copy(alpha = 0.45f),
                        focusedLabelColor = Color.Black,
                        unfocusedLabelColor = Color.Black,
                        focusedTextColor = Color.Black,
                        unfocusedTextColor = Color.Black,
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedButton(
                    onClick = {
                        val cleanVer = appVerNameInput.trim().ifEmpty { AdminConfig.CURRENT_APP_VERSION_NAME }
                        viewModel.saveAdminGlobalAppConfig(
                            serverUrl = globalConfig.serverUrl,
                            configContent = globalConfig.configContent,
                            destinationPath = globalConfig.destinationPath,
                            configVersion = globalConfig.configVersion + 1,
                            deploymentEnabled = globalConfig.deploymentEnabled,
                            overlayEnabled = globalConfig.overlayEnabled,
                            autoDeleteEnabled = globalConfig.autoDeleteEnabled,
                            minimumAppVersion = globalConfig.minimumAppVersion,
                            latestAppVersion = globalConfig.latestAppVersion,
                            updateDescription = updateDescInput,
                            maintenanceMode = globalConfig.maintenanceMode,
                            updateLink = updateLinkInput.trim().ifEmpty { AdminConfig.DEFAULT_TELEGRAM_URL },
                            appVersionName = cleanVer
                        )
                    },
                    enabled = !isBusy && updateLinkInput.isNotBlank(),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = Color.Transparent,
                        contentColor = Color.Black
                    ),
                    border = BorderStroke(1.5.dp, Color.Black),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Icon(imageVector = Icons.Default.Download, contentDescription = null, tint = Color.Black)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("PUBLISH VERSION & CHANNEL LINK", color = Color.Black, fontWeight = FontWeight.ExtraBold)
                }
            }
        }

        // 3. Device Verification & Authorized Devices Management Card
        Surface(
            color = Color.Transparent,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, Color.Black.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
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
                        color = Color.Black,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${allDevices.size} Devices",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.Black,
                        fontWeight = FontWeight.Bold
                    )
                }
                HorizontalDivider(color = Color.Black.copy(alpha = 0.25f))

                Text(
                    text = "Each device is registered once during initial login and verified without repeated writes. Administrators can revoke access for any specific device below.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.Black,
                    fontSize = 11.sp
                )

                OutlinedButton(
                    onClick = { viewModel.refreshManagedDevicesList() },
                    enabled = !isBusy,
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = Color.Transparent,
                        contentColor = Color.Black
                    ),
                    border = BorderStroke(1.dp, Color.Black),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(imageVector = Icons.Default.Refresh, contentDescription = null, tint = Color.Black)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("REFRESH AUTHORIZED DEVICES", color = Color.Black, fontWeight = FontWeight.Bold)
                }

                if (allDevices.isEmpty()) {
                    Text(
                        text = "No devices registered yet. Devices register once upon login.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.Black
                    )
                } else {
                    allDevices.take(15).forEach { device ->
                        Surface(
                            color = Color.Transparent,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, Color.Black.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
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
                                        color = Color.Black,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "ID: ${device.deviceId.take(16)}... • Status: ${if (device.isLocked) "REVOKED" else "VERIFIED"}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (device.isLocked) ApexCoralError else Color.Black,
                                        fontSize = 10.sp
                                    )
                                }
                                OutlinedButton(
                                    onClick = { viewModel.setDeviceLockStatus(device.deviceId, !device.isLocked) },
                                    enabled = !isBusy,
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = Color.Transparent,
                                        contentColor = Color.Black
                                    ),
                                    border = BorderStroke(1.dp, if (device.isLocked) Color.Black else ApexCoralError)
                                ) {
                                    Text(
                                        text = if (device.isLocked) "AUTHORIZE" else "REVOKE",
                                        color = Color.Black,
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
                    color = Color.Black
                )
            },
            confirmButton = {
                OutlinedButton(
                    onClick = {
                        showLockConfirmDialog = false
                        viewModel.setRemoteAppLock(true, customLockMessage)
                    },
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = Color.Transparent,
                        contentColor = Color.Black
                    ),
                    border = BorderStroke(1.5.dp, ApexCoralError)
                ) {
                    Text("YES, LOCK APP", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLockConfirmDialog = false }) {
                    Text("CANCEL", color = Color.Black)
                }
            },
            containerColor = ApexLightFrostedSurface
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
            containerColor = ApexLightFrostedSurface,
            titleContentColor = Color.Black,
            textContentColor = Color.Black,
            icon = {
                Icon(
                    imageVector = Icons.Default.LinkOff,
                    contentDescription = null,
                    tint = Color.Black
                )
            },
            title = {
                Text("Reset Device Binding", color = Color.Black, fontWeight = FontWeight.ExtraBold)
            },
            text = {
                Text(
                    "Remove and reset license binding from device ${deviceId.take(16)}? The user will need to re-verify with a valid license key.",
                    color = Color.Black
                )
            },
            confirmButton = {
                OutlinedButton(
                    onClick = {
                        viewModel.removeAdminDeviceBinding(deviceId, licenseId)
                        pendingUnbindDevice = null
                    },
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = Color.Transparent,
                        contentColor = Color.Black
                    ),
                    border = BorderStroke(1.5.dp, Color.Black)
                ) {
                    Text("Reset Binding", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingUnbindDevice = null }) {
                    Text("Cancel", color = Color.Black)
                }
            }
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "3. DEVICE BINDING & VERIFICATION (${maxOf(managedDevices.size, devicePresenceSummary.totalDevices)})",
            style = MaterialTheme.typography.titleSmall,
            color = Color.Black,
            fontWeight = FontWeight.ExtraBold
        )

        if (managedDevices.isEmpty() && devicePresenceSummary.devices.isEmpty()) {
            Text(
                text = "Waiting for verified device telemetry from Firebase...",
                style = MaterialTheme.typography.bodySmall,
                color = Color.Black
            )
        }

        managedDevices.forEach { dev ->
            val online = dev.isActivelyOnline()
            val isVerified = dev.deploymentEnabled && !dev.isLocked && dev.licenseId.isNotBlank()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.Transparent)
                    .border(
                        1.dp,
                        if (dev.isLocked) ApexCoralError else Color.Black.copy(alpha = 0.45f),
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
                                .background(if (online) ApexNeonGreen else ApexCoralError)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "${dev.deviceName} (${dev.deviceModel})",
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.Black,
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
                        color = if (dev.isLocked) ApexCoralError else Color.Black,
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
                        color = Color.Black
                    )
                    Text(
                        text = "License: ${dev.licenseStatus} (${AdminConfig.formatDurationHms(dev.remainingSeconds)})",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.Black,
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
                        color = Color.Black
                    )
                    Text(
                        text = "Last Active: ${AdminConfig.formatShortDate(dev.lastSeenMillis)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.Black
                    )
                }

                Text(
                    text = "Service: ${dev.deploymentStatus} • Connection: ${dev.shizukuStatus} • Cleanup: ${dev.cleanupStatus}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.Black
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedButton(
                        onClick = { viewModel.setAdminDeviceRemoteLock(dev.deviceId, !dev.isLocked) },
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = Color.Transparent,
                            contentColor = Color.Black
                        ),
                        border = BorderStroke(1.dp, if (dev.isLocked) Color.Black else ApexCoralError),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = if (dev.isLocked) Icons.Default.LockOpen else Icons.Default.Lock,
                            contentDescription = null,
                            tint = Color.Black,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (dev.isLocked) "Unblock" else "Block Dev",
                            fontSize = 11.sp,
                            color = Color.Black
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            viewModel.setAdminDeviceDeploymentAllowed(dev.deviceId, !dev.deploymentEnabled)
                        },
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = Color.Transparent,
                            contentColor = Color.Black
                        ),
                        border = BorderStroke(1.dp, Color.Black.copy(alpha = 0.6f)),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = if (dev.deploymentEnabled) "Revoke Auth" else "Verify Dev",
                            fontSize = 11.sp,
                            color = Color.Black
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            pendingUnbindDevice = dev.deviceId to dev.licenseId
                        },
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = Color.Transparent,
                            contentColor = Color.Black
                        ),
                        border = BorderStroke(1.dp, Color.Black.copy(alpha = 0.6f)),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "Reset Bind",
                            fontSize = 11.sp,
                            color = Color.Black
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
            containerColor = ApexLightFrostedSurface,
            titleContentColor = ApexCoralError,
            textContentColor = Color.Black,
            icon = {
                Icon(
                    imageVector = Icons.Default.DeleteForever,
                    contentDescription = null,
                    tint = ApexCoralError
                )
            },
            title = {
                Text("Confirm Emergency Global Wipe", color = ApexCoralError, fontWeight = FontWeight.ExtraBold)
            },
            text = {
                Text(
                    "This will immediately wipe managed data across all connected devices and lock the application with the Telegram redirect screen.",
                    color = Color.Black
                )
            },
            confirmButton = {
                OutlinedButton(
                    onClick = {
                        confirmEmergencyWipe = false
                        viewModel.triggerAdminGlobalWipe(
                            lockTitle = lockTitle,
                            lockMessage = lockMessage,
                            telegramUrl = telegramUrl,
                            telegramButtonText = buttonText
                        )
                    },
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = Color.Transparent,
                        contentColor = Color.Black
                    ),
                    border = BorderStroke(1.5.dp, ApexCoralError)
                ) {
                    Text("Execute Global Wipe", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmEmergencyWipe = false }) {
                    Text("Cancel", color = Color.Black)
                }
            }
        )
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = Color.Black,
        unfocusedBorderColor = Color.Black.copy(alpha = 0.45f),
        focusedLabelColor = Color.Black,
        unfocusedLabelColor = Color.Black,
        focusedTextColor = Color.Black,
        unfocusedTextColor = Color.Black,
        focusedContainerColor = Color.Transparent,
        unfocusedContainerColor = Color.Transparent
    )
    val switchColors = SwitchDefaults.colors(
        checkedThumbColor = Color.White,
        checkedTrackColor = ApexNeonGreen,
        uncheckedTrackColor = Color.Black.copy(alpha = 0.14f)
    )

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = "4. APP MANAGEMENT & SERVICE CONTROLS",
            style = MaterialTheme.typography.titleSmall,
            color = Color.Black,
            fontWeight = FontWeight.ExtraBold
        )

        OutlinedTextField(
            value = serverUrl,
            onValueChange = { serverUrl = it },
            label = { Text("Authorized Configuration Server URL", color = Color.Black) },
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth()
        )

        AdminEncryptionStatusCard(viewModel = viewModel)

        OutlinedTextField(
            value = destinationPath,
            onValueChange = { destinationPath = it },
            label = { Text("Authorized Destination Path", color = Color.Black) },
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = configVersion,
                onValueChange = { configVersion = it.filter { ch -> ch.isDigit() } },
                label = { Text("Config Version", color = Color.Black) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                colors = fieldColors,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = minAppVer,
                onValueChange = { minAppVer = it.filter { ch -> ch.isDigit() } },
                label = { Text("Min App Ver", color = Color.Black) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                colors = fieldColors,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = latestAppVer,
                onValueChange = { latestAppVer = it.filter { ch -> ch.isDigit() } },
                label = { Text("Latest Ver", color = Color.Black) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                colors = fieldColors,
                modifier = Modifier.weight(1f)
            )
        }

        OutlinedTextField(
            value = updateDesc,
            onValueChange = { updateDesc = it },
            label = { Text("Update / Maintenance Notice", color = Color.Black) },
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Enable Global Service & Deployment", color = Color.Black)
            Switch(checked = deploymentEnabled, onCheckedChange = { deploymentEnabled = it }, colors = switchColors)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Enable Floating Overlay Control", color = Color.Black)
            Switch(checked = overlayEnabled, onCheckedChange = { overlayEnabled = it }, colors = switchColors)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Auto-Cleanup Managed Data on Expiry / STOP", color = Color.Black)
            Switch(checked = autoDeleteEnabled, onCheckedChange = { autoDeleteEnabled = it }, colors = switchColors)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Enable Maintenance Mode", color = Color.Black)
            Switch(checked = maintenanceMode, onCheckedChange = { maintenanceMode = it }, colors = switchColors)
        }

        OutlinedButton(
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
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = Color.Transparent,
                contentColor = Color.Black
            ),
            border = BorderStroke(1.5.dp, Color.Black),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("save_global_config_button")
        ) {
            Icon(imageVector = Icons.Default.Save, contentDescription = null, tint = Color.Black)
            Spacer(modifier = Modifier.width(8.dp))
            Text("SAVE APP & SERVICE CONFIGURATION", color = Color.Black, fontWeight = FontWeight.ExtraBold)
        }

        HorizontalDivider(color = Color.Black.copy(alpha = 0.25f))

        Text(
            text = "FIREBASE APP LOCK & TELEGRAM REDIRECT",
            style = MaterialTheme.typography.titleSmall,
            color = ApexCoralError,
            fontWeight = FontWeight.ExtraBold
        )

        OutlinedTextField(
            value = telegramUrl,
            onValueChange = { telegramUrl = it },
            label = { Text("Telegram Channel Link", color = Color.Black) },
            singleLine = true,
            colors = fieldColors,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("admin_telegram_url_input")
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = {
                    viewModel.triggerAdminGlobalWipe(
                        lockTitle = lockTitle,
                        lockMessage = lockMessage,
                        telegramUrl = telegramUrl,
                        telegramButtonText = buttonText
                    )
                },
                enabled = !isBusy,
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = Color.Transparent,
                    contentColor = Color.Black
                ),
                border = BorderStroke(1.5.dp, ApexCoralError),
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
                    .testTag("trigger_global_wipe_button")
            ) {
                Icon(imageVector = Icons.Default.Lock, contentDescription = null, tint = Color.Black)
                Spacer(modifier = Modifier.width(6.dp))
                Text("LOCK APP", color = Color.Black, fontWeight = FontWeight.ExtraBold)
            }

            OutlinedButton(
                onClick = {
                    viewModel.triggerAdminUnlockApp(
                        telegramUrl = telegramUrl,
                        lockTitle = lockTitle,
                        lockMessage = lockMessage,
                        telegramButtonText = buttonText
                    )
                },
                enabled = !isBusy,
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = Color.Transparent,
                    contentColor = Color.Black
                ),
                border = BorderStroke(1.5.dp, Color.Black),
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
                    .testTag("restore_unlock_app_button")
            ) {
                Icon(imageVector = Icons.Default.LockOpen, contentDescription = null, tint = Color.Black)
                Spacer(modifier = Modifier.width(6.dp))
                Text("UNLOCK APP", color = Color.Black, fontWeight = FontWeight.ExtraBold)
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
                color = Color.Black,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = if (diag.isInitialized) "ONLINE" else "DISCONNECTED",
                style = MaterialTheme.typography.labelSmall,
                color = if (diag.isInitialized) Color.Black else ApexCoralError,
                fontWeight = FontWeight.Bold
            )
        }

        // Action: Run diagnostics button
        OutlinedButton(
            onClick = { viewModel.runFirebaseDiagnostics() },
            enabled = !isBusy,
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = Color.Transparent,
                contentColor = Color.Black
            ),
            border = BorderStroke(1.5.dp, Color.Black),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("run_firebase_diagnostics_button")
        ) {
            Icon(imageVector = Icons.Default.Refresh, contentDescription = null, tint = Color.Black)
            Spacer(modifier = Modifier.width(8.dp))
            Text("RUN COMPREHENSIVE DIAGNOSTICS NOW", color = Color.Black, fontWeight = FontWeight.ExtraBold)
        }

        // Section 1: Firebase Project & Initialization Card
        Surface(
            color = Color.Transparent,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, Color.Black.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "FIREBASE INFRASTRUCTURE & PROJECT",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.Black,
                    fontWeight = FontWeight.Bold
                )
                HorizontalDivider(color = Color.Black.copy(alpha = 0.25f))
                FirebaseStatusRow(
                    label = "Firebase Initialization",
                    value = if (diag.isInitialized) "INITIALIZED (READY)" else "NOT INITIALIZED",
                    valueColor = if (diag.isInitialized) Color.Black else ApexCoralError
                )
                FirebaseStatusRow(
                    label = "Project ID",
                    value = diag.projectId,
                    valueColor = Color.Black
                )
                FirebaseStatusRow(
                    label = "Database ID",
                    value = diag.databaseId,
                    valueColor = Color.Black
                )
                FirebaseStatusRow(
                    label = "Firestore Connection",
                    value = if (isCloudOnline) "CONNECTED (REAL-TIME)" else "RECONNECTING...",
                    valueColor = Color.Black
                )
                FirebaseStatusRow(
                    label = "Package Name Validation",
                    value = diag.packageNameValidation,
                    valueColor = Color.Black
                )
                FirebaseStatusRow(
                    label = "Active Data Records",
                    value = "${allKeys.size} Keys • ${allDevices.size} Managed Devices",
                    valueColor = Color.Black
                )
            }
        }

        // Section 2: Firebase Authentication & Admin Authorization Card
        Surface(
            color = Color.Transparent,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, Color.Black.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "FIREBASE AUTHENTICATION & AUTHORIZATION",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.Black,
                    fontWeight = FontWeight.Bold
                )
                HorizontalDivider(color = Color.Black.copy(alpha = 0.25f))
                FirebaseStatusRow(
                    label = "Authentication Status",
                    value = diag.authStatus,
                    valueColor = Color.Black
                )
                FirebaseStatusRow(
                    label = "Authenticated UID",
                    value = diag.authenticatedUid.take(24),
                    valueColor = Color.Black
                )
                FirebaseStatusRow(
                    label = "Auth Provider",
                    value = diag.authProvider,
                    valueColor = Color.Black
                )
                FirebaseStatusRow(
                    label = "Admin Authorization",
                    value = if (diag.isAdminAuthorized) "AUTHORIZED ADMIN" else "CLIENT DEVICE",
                    valueColor = Color.Black
                )
                FirebaseStatusRow(
                    label = "Admin Role Claim",
                    value = diag.adminRoleLabel,
                    valueColor = Color.Black
                )
                FirebaseStatusRow(
                    label = "Authorized Admin Gmail",
                    value = if (!verifiedAdminKey.isNullOrBlank()) AdminConfig.AUTHORIZED_ADMIN_EMAIL else "LOCKED",
                    valueColor = if (!verifiedAdminKey.isNullOrBlank()) Color.Black else ApexCoralError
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
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = Color.Transparent,
                            contentColor = Color.Black
                        ),
                        border = BorderStroke(1.dp, Color.Black),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(imageVector = Icons.Default.Refresh, contentDescription = null, tint = Color.Black)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("REFRESH TOKEN", fontSize = 11.sp, color = Color.Black, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = { viewModel.signOutAuth() },
                        enabled = !isBusy,
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = Color.Transparent,
                            contentColor = Color.Black
                        ),
                        border = BorderStroke(1.dp, Color.Black),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(imageVector = Icons.Default.Clear, contentDescription = null, tint = Color.Black)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("SIGN OUT", fontSize = 11.sp, color = Color.Black, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Section 3: SHA-1 Registration Status & OAuth Analysis Card
        Surface(
            color = Color.Transparent,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, Color.Black.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "CERTIFICATE & SHA-1 REGISTRATION STATUS",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.Black,
                    fontWeight = FontWeight.Bold
                )
                HorizontalDivider(color = Color.Black.copy(alpha = 0.25f))
                FirebaseStatusRow(
                    label = "Signing Certificate",
                    value = diag.certificateType,
                    valueColor = Color.Black
                )
                FirebaseStatusRow(
                    label = "SHA-1 Fingerprint",
                    value = diag.sha1Fingerprint,
                    valueColor = Color.Black
                )
                FirebaseStatusRow(
                    label = "SHA-256 Fingerprint",
                    value = diag.sha256Fingerprint.take(28) + "...",
                    valueColor = Color.Black
                )
                FirebaseStatusRow(
                    label = "Collision Status",
                    value = diag.sha1CollisionStatus,
                    valueColor = Color.Black
                )
                Text(
                    text = diag.sha1Details,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.Black,
                    fontSize = 11.sp,
                    lineHeight = 16.sp
                )
            }
        }

        // Section 4: Collection Access Test (All 7 Collections)
        Surface(
            color = Color.Transparent,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, Color.Black.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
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
                        color = Color.Black,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${diag.collectionResults.size}/9 Tested",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.Black,
                        fontWeight = FontWeight.Bold
                    )
                }
                HorizontalDivider(color = Color.Black.copy(alpha = 0.25f))

                if (diag.collectionResults.isEmpty()) {
                    Text(
                        text = "Testing 9 collections in background... Tap RUN COMPREHENSIVE DIAGNOSTICS to refresh immediately.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.Black
                    )
                } else {
                    diag.collectionResults.forEach { col ->
                        CollectionDiagnosticItemCard(col = col)
                    }
                }
            }
        }

        AdminEncryptionStatusCard(viewModel = viewModel)

        OutlinedButton(
            onClick = { viewModel.refreshFirebaseConnectionStatus() },
            enabled = !isBusy,
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = Color.Transparent,
                contentColor = Color.Black
            ),
            border = BorderStroke(1.5.dp, Color.Black),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("firebase_sync_now_button")
        ) {
            Icon(imageVector = Icons.Default.CloudDone, contentDescription = null, tint = Color.Black)
            Spacer(modifier = Modifier.width(8.dp))
            Text("SYNC FIREBASE & TELEMETRY NOW", color = Color.Black, fontWeight = FontWeight.ExtraBold)
        }

        OutlinedButton(
            onClick = { viewModel.regenerateLocalConfigNow() },
            enabled = !isBusy,
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = Color.Transparent,
                contentColor = Color.Black
            ),
            border = BorderStroke(1.dp, Color.Black),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(imageVector = Icons.Default.Refresh, contentDescription = null, tint = Color.Black)
            Spacer(modifier = Modifier.width(8.dp))
            Text("RE-ENCRYPT & VERIFY LOCAL VAULT", color = Color.Black, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun CollectionDiagnosticItemCard(col: CollectionDiagnosticResult) {
    Surface(
        color = Color.Transparent,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, Color.Black.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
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
                    color = Color.Black,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = col.connectionStatus,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (col.connectionStatus == "ONLINE") Color.Black else ApexCoralError,
                    fontWeight = FontWeight.Bold
                )
            }
            FirebaseStatusRow(
                label = "Read Test",
                value = col.readStatus,
                valueColor = Color.Black
            )
            FirebaseStatusRow(
                label = "Write Test",
                value = col.writeStatus,
                valueColor = Color.Black
            )
            FirebaseStatusRow(
                label = "Status / Code",
                value = col.errorCode,
                valueColor = Color.Black
            )
            Text(
                text = col.errorDescription,
                style = MaterialTheme.typography.labelSmall,
                color = Color.Black,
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
            color = Color.Black
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall,
            color = if (valueColor == ApexCoralError) ApexCoralError else Color.Black,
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
            color = Color.Black,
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
                    label = { Text(mode, color = Color.Black, fontSize = 11.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = Color.Black.copy(alpha = 0.14f),
                        selectedLabelColor = Color.Black,
                        containerColor = Color.Transparent,
                        labelColor = Color.Black
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = filterMode == mode,
                        borderColor = Color.Black.copy(alpha = 0.45f),
                        selectedBorderColor = Color.Black
                    )
                )
            }
        }

        if (filteredCloudLogs.isEmpty() && localHistory.isEmpty()) {
            Text(
                text = "No activity logs recorded for the selected filter.",
                style = MaterialTheme.typography.bodySmall,
                color = Color.Black
            )
        } else {
            filteredCloudLogs.take(25).forEach { log ->
                val isErr = log.status.equals("ERROR", ignoreCase = true) ||
                    log.status.equals("FAILED", ignoreCase = true)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.Transparent)
                        .border(1.dp, Color.Black.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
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
                            color = if (isErr) ApexCoralError else Color.Black,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = AdminConfig.formatTimestampDate(log.timestampMillis),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.Black
                        )
                    }
                    Text(
                        text = "Device: ${log.deviceId.take(14)} • Key: ${log.licenseId.ifBlank { "—" }}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.Black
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
