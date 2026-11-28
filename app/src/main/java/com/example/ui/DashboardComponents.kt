package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FolderSpecial
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.ListAlt
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Minimize
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SettingsSuggest
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.cloud.AdminConfig
import com.example.cloud.AppControlState
import com.example.cloud.GlobalAppConfig
import com.example.cloud.LicenseKeyRecord
import com.example.data.ApexSettings
import com.example.data.DestinationValidationState
import com.example.data.MainNavTab
import com.example.data.ManagedDeploymentRecord
import com.example.data.OperationHistoryEntity
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import com.example.data.SelectedSourceFile
import com.example.data.ShizukuConnectionState
import com.example.data.TerminalLineType
import com.example.data.TerminalLogLine
import com.example.data.TerminalSessionStatus
import com.example.domain.ApexFileCoordinator
import com.example.domain.OverlayDisplayMode
import com.example.domain.StatusBannerMessage
import com.example.ui.theme.ApexAmberContainer
import com.example.ui.theme.ApexAmberWarning
import com.example.ui.theme.ApexBorderDim
import com.example.ui.theme.ApexBorderGlow
import com.example.ui.theme.ApexCardSurface
import com.example.ui.theme.ApexChampagneGold
import com.example.ui.theme.ApexConsoleSurface
import com.example.ui.theme.ApexCrimsonContainer
import com.example.ui.theme.ApexCrimsonError
import com.example.ui.theme.ApexCyberCyan
import com.example.ui.theme.ApexCyberCyanContainer
import com.example.ui.theme.ApexElevatedSurface
import com.example.ui.theme.ApexGoldBorder
import com.example.ui.theme.ApexGoldContainer
import com.example.ui.theme.ApexLuxuryGold
import com.example.ui.theme.ApexMainBg
import com.example.ui.theme.ApexMatrixContainer
import com.example.ui.theme.ApexNeonGreen
import com.example.ui.theme.ApexObsidianBg
import com.example.ui.theme.ApexOnMatrixContainer
import com.example.ui.theme.ApexPrimaryEmerald
import com.example.ui.theme.ApexTextMuted
import com.example.ui.theme.ApexTextPrimary
import com.example.ui.theme.ApexTextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ApexTerminalHeroHeader(
    shizukuState: ShizukuConnectionState,
    isOverlayRunning: Boolean,
    onOpenSetupGuide: () -> Unit,
    isDeviceVerified: Boolean = true
) {
    Surface(
        color = ApexConsoleSurface,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ApexGoldBorder, RoundedCornerShape(16.dp))
    ) {
        Column(
            modifier = Modifier
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            ApexMatrixContainer.copy(alpha = 0.55f),
                            ApexConsoleSurface
                        )
                    )
                )
                .padding(16.dp)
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
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(ApexMainBg)
                            .border(1.5.dp, ApexChampagneGold, CircleShape)
                            .testTag("hero_apex_logo"),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.apex_vip_logo),
                            contentDescription = "APEX ID UNBAN VIP Emblem",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = AdminConfig.APP_DISPLAY_NAME,
                            style = MaterialTheme.typography.titleLarge,
                            color = ApexChampagneGold,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "VIP Access Verified • Luxury Cybersecurity Terminal",
                            style = MaterialTheme.typography.labelSmall,
                            color = ApexPrimaryEmerald,
                            fontWeight = FontWeight.SemiBold
                        )
                        Surface(
                            color = Color(0x553B1016),
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, ApexChampagneGold)
                        ) {
                            Text(
                                text = AdminConfig.FREE_FIRE_INDIA_HEADLINE,
                                style = MaterialTheme.typography.labelSmall,
                                color = ApexChampagneGold,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.8.sp,
                                modifier = Modifier
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                                    .testTag("hero_free_fire_india_headline")
                            )
                        }
                    }
                }

                IconButton(
                    onClick = onOpenSetupGuide,
                    modifier = Modifier.testTag("open_setup_guide_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.HelpOutline,
                        contentDescription = "Open Connection Guide",
                        tint = ApexChampagneGold
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val connectionColor = if (shizukuState.isAuthorized) ApexNeonGreen else ApexAmberWarning
                val connectionLabel = if (shizukuState.isAuthorized) {
                    "Connection Status: Connected"
                } else {
                    "Connection Status: Required"
                }

                StatusPillBadge(
                    text = connectionLabel,
                    dotColor = connectionColor,
                    modifier = Modifier.weight(1f)
                )

                val deviceColor = if (isDeviceVerified) ApexNeonGreen else ApexCrimsonError
                val deviceLabel = if (isDeviceVerified) {
                    "Device Verification: Verified"
                } else {
                    "DEVICE VERIFICATION FAILED"
                }

                StatusPillBadge(
                    text = deviceLabel,
                    dotColor = deviceColor,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
fun LiveLicenseCountdownBanner(
    licenseRecord: LicenseKeyRecord?,
    remainingSeconds: Long,
    onOpenLicenseTab: () -> Unit,
    onLogoutClick: (() -> Unit)? = null
) {
    val totalDuration = maxOf(1L, licenseRecord?.durationSeconds ?: 86400L)
    val progress = (remainingSeconds.toFloat() / totalDuration.toFloat()).coerceIn(0f, 1f)

    Surface(
        color = ApexCardSurface,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.5.dp, ApexNeonGreen, RoundedCornerShape(16.dp))
            .clickable { onOpenLicenseTab() }
            .testTag("live_license_countdown_banner")
    ) {
        Column(
            modifier = Modifier
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            ApexMatrixContainer.copy(alpha = 0.65f),
                            ApexCardSurface
                        )
                    )
                )
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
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
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(ApexNeonGreen)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Premium License Activated",
                        style = MaterialTheme.typography.labelLarge,
                        color = ApexNeonGreen,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (onLogoutClick != null) {
                    OutlinedButton(
                        onClick = onLogoutClick,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                        modifier = Modifier
                            .height(30.dp)
                            .testTag("user_logout_license_button")
                    ) {
                        Text(
                            text = "LOGOUT",
                            style = MaterialTheme.typography.labelSmall,
                            color = ApexCyberCyan,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Text(
                text = AdminConfig.formatBannerCountdown(remainingSeconds),
                style = MaterialTheme.typography.titleMedium,
                color = ApexTextPrimary,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 17.sp,
                modifier = Modifier.testTag("license_countdown_text")
            )

            LinearProgressIndicator(
                progress = { progress },
                color = ApexNeonGreen,
                trackColor = ApexObsidianBg,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Remaining License Time",
                    style = MaterialTheme.typography.labelSmall,
                    color = ApexTextSecondary
                )
                Text(
                    text = licenseRecord?.durationLabel ?: "Active Plan",
                    style = MaterialTheme.typography.labelSmall,
                    color = ApexNeonGreen,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
fun AutoGeneratedConfigCard(
    generatedFile: SelectedSourceFile?,
    globalConfig: GlobalAppConfig,
    onRefreshConfigClick: () -> Unit
) {
    Surface(
        color = ApexCardSurface,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ApexBorderGlow, RoundedCornerShape(16.dp))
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
                        imageVector = Icons.Default.Code,
                        contentDescription = null,
                        tint = ApexNeonGreen
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "AUTOMATIC CONFIG GENERATOR",
                            style = MaterialTheme.typography.titleMedium,
                            color = ApexTextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Zero-upload automatic localConfig.json engine",
                            style = MaterialTheme.typography.bodySmall,
                            color = ApexTextSecondary
                        )
                    }
                }

                Surface(
                    color = ApexMatrixContainer,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "v${globalConfig.configVersion}",
                        style = MaterialTheme.typography.labelMedium,
                        color = ApexNeonGreen,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(ApexObsidianBg)
                    .border(1.dp, ApexBorderDim, RoundedCornerShape(10.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "File: ${generatedFile?.displayName ?: AdminConfig.DEFAULT_CONFIG_FILE_NAME}",
                        style = MaterialTheme.typography.labelLarge,
                        color = ApexNeonGreen,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = generatedFile?.let { ApexFileCoordinator.formatBytes(it.sizeBytes) } ?: "Ready",
                        style = MaterialTheme.typography.labelSmall,
                        color = ApexCyberCyan
                    )
                }

                Text(
                    text = generatedFile?.jsonContent?.ifBlank { globalConfig.configContent }
                        ?: globalConfig.configContent,
                    style = MaterialTheme.typography.labelSmall,
                    color = ApexTextPrimary,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis
                )

                HorizontalDivider(color = ApexBorderDim)

                Text(
                    text = "SHA-256: ${generatedFile?.sha256Checksum?.ifBlank { "Calculating..." } ?: "Calculating..."}",
                    style = MaterialTheme.typography.labelSmall,
                    color = ApexCyberCyan,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            OutlinedButton(
                onClick = onRefreshConfigClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("refresh_auto_config_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = null,
                    tint = ApexNeonGreen,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "VERIFY & REGENERATE localConfig.json",
                    color = ApexNeonGreen,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun AdminDefinedDestinationDeployCard(
    destinationPath: String,
    globalConfig: GlobalAppConfig,
    validationState: DestinationValidationState,
    managedDeployment: ManagedDeploymentRecord?,
    isBusy: Boolean,
    onValidateClick: () -> Unit,
    onDeployNowClick: () -> Unit,
    onDeleteManagedClick: () -> Unit
) {
    Surface(
        color = ApexCardSurface,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ApexBorderDim, RoundedCornerShape(16.dp))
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.RocketLaunch,
                        contentDescription = null,
                        tint = ApexNeonGreen
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "SHIZUKU AUTO DEPLOYMENT",
                            style = MaterialTheme.typography.titleMedium,
                            color = ApexTextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Destination path is controlled remotely by Admin",
                            style = MaterialTheme.typography.bodySmall,
                            color = ApexTextSecondary
                        )
                    }
                }

                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = "Admin Locked Path",
                    tint = ApexCyberCyan,
                    modifier = Modifier.size(18.dp)
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(ApexObsidianBg)
                    .border(1.dp, ApexBorderGlow.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "ADMIN DESTINATION PATH",
                        style = MaterialTheme.typography.labelSmall,
                        color = ApexCyberCyan,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (globalConfig.deploymentEnabled) "DEPLOY: ENABLED" else "DEPLOY: DISABLED",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (globalConfig.deploymentEnabled) ApexNeonGreen else ApexCrimsonError,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = destinationPath.ifBlank { AdminConfig.DEFAULT_DESTINATION_PATH },
                    style = MaterialTheme.typography.labelMedium,
                    color = ApexTextPrimary,
                    modifier = Modifier.testTag("destination_path_display")
                )
            }

            ValidationResultBadge(validationState = validationState)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onValidateClick,
                    enabled = !isBusy,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("validate_path_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Verified,
                        contentDescription = null,
                        tint = ApexNeonGreen,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Validate Path", color = ApexNeonGreen)
                }

                Button(
                    onClick = onDeployNowClick,
                    enabled = !isBusy && globalConfig.deploymentEnabled,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ApexNeonGreen,
                        contentColor = Color.Black
                    ),
                    modifier = Modifier
                        .weight(1.3f)
                        .testTag("copy_now_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("DEPLOY CONFIG", fontWeight = FontWeight.ExtraBold)
                }
            }

            if (managedDeployment != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(ApexMatrixContainer.copy(alpha = 0.35f))
                        .border(1.dp, ApexBorderGlow, RoundedCornerShape(10.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "VERIFIED DEPLOYMENT RECORD (v${managedDeployment.configVersion})",
                            style = MaterialTheme.typography.labelSmall,
                            color = ApexNeonGreen,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = ApexFileCoordinator.formatBytes(managedDeployment.fileSizeBytes),
                            style = MaterialTheme.typography.labelSmall,
                            color = ApexCyberCyan
                        )
                    }
                    Text(
                        text = managedDeployment.destinationFilePath,
                        style = MaterialTheme.typography.labelSmall,
                        color = ApexTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "SHA-256: ${managedDeployment.sha256Checksum.take(24)}...",
                        style = MaterialTheme.typography.labelSmall,
                        color = ApexTextSecondary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Button(
                        onClick = onDeleteManagedClick,
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ApexCrimsonError,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("delete_managed_copy_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteForever,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "CLEANUP MANAGED localConfig.json",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun LicenseDetailsTabCard(
    licenseRecord: LicenseKeyRecord?,
    remainingSeconds: Long,
    localDeviceId: String,
    cleanupStatus: String,
    onSwitchLicenseKey: () -> Unit
) {
    Surface(
        color = ApexCardSurface,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ApexBorderGlow, RoundedCornerShape(16.dp))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Key,
                    contentDescription = null,
                    tint = ApexNeonGreen
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = "APEX LICENSE DETAILS",
                        style = MaterialTheme.typography.titleMedium,
                        color = ApexTextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Server-validated license & automatic cleanup policy",
                        style = MaterialTheme.typography.bodySmall,
                        color = ApexTextSecondary
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(ApexObsidianBg)
                    .border(1.dp, ApexBorderDim, RoundedCornerShape(10.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LicenseMetadataRow("Masked License ID", licenseRecord?.maskedKey ?: "NONE")
                LicenseMetadataRow("License Status", licenseRecord?.status ?: "UNACTIVATED")
                LicenseMetadataRow("Remaining Duration", AdminConfig.formatDurationHms(remainingSeconds))
                LicenseMetadataRow("Package Duration", licenseRecord?.durationLabel ?: "—")
                LicenseMetadataRow(
                    "Activated At",
                    AdminConfig.formatTimestampDate(licenseRecord?.activatedAtMillis ?: 0L)
                )
                LicenseMetadataRow(
                    "Expires At",
                    AdminConfig.formatTimestampDate(licenseRecord?.expiresAtMillis ?: 0L)
                )
                LicenseMetadataRow("Bound Device ID", localDeviceId.take(20))
                LicenseMetadataRow(
                    "Auto-Delete on Expiry",
                    if (licenseRecord?.autoDeleteEnabled != false) "ENABLED (Verified SHA-256)" else "DISABLED"
                )
                LicenseMetadataRow("Last Cleanup Status", cleanupStatus)
            }

            OutlinedButton(
                onClick = onSwitchLicenseKey,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("switch_license_key_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Key,
                    contentDescription = null,
                    tint = ApexCyberCyan,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "ENTER DIFFERENT LICENSE KEY",
                    color = ApexCyberCyan,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun LicenseMetadataRow(label: String, value: String) {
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

@Composable
fun ApexBottomNavigationBar(
    selectedTab: MainNavTab,
    onSelectTab: (MainNavTab) -> Unit
) {
    NavigationBar(
        containerColor = ApexConsoleSurface,
        contentColor = ApexTextPrimary,
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .border(1.dp, ApexBorderDim)
    ) {
        MainNavTab.entries.forEach { tab ->
            val selected = tab == selectedTab
            val icon = when (tab) {
                MainNavTab.DASHBOARD -> Icons.Default.Dashboard
                MainNavTab.TERMINAL -> Icons.Default.Terminal
                MainNavTab.SHIZUKU -> Icons.Default.Security
                MainNavTab.REQUESTS -> Icons.Default.ListAlt
                MainNavTab.SETTINGS -> Icons.Default.Settings
            }
            NavigationBarItem(
                selected = selected,
                onClick = { onSelectTab(tab) },
                icon = {
                    Icon(
                        imageVector = icon,
                        contentDescription = tab.label
                    )
                },
                label = {
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = ApexMainBg,
                    selectedTextColor = ApexChampagneGold,
                    indicatorColor = ApexPrimaryEmerald,
                    unselectedIconColor = ApexTextSecondary,
                    unselectedTextColor = ApexTextSecondary
                ),
                modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
            )
        }
    }
}

@Composable
fun ApexNavigationRail(
    selectedTab: MainNavTab,
    onSelectTab: (MainNavTab) -> Unit,
    modifier: Modifier = Modifier
) {
    NavigationRail(
        containerColor = ApexConsoleSurface,
        contentColor = ApexTextPrimary,
        modifier = modifier.border(1.dp, ApexBorderDim)
    ) {
        Spacer(modifier = Modifier.height(12.dp))
        MainNavTab.entries.forEach { tab ->
            val selected = tab == selectedTab
            val icon = when (tab) {
                MainNavTab.DASHBOARD -> Icons.Default.Dashboard
                MainNavTab.TERMINAL -> Icons.Default.Terminal
                MainNavTab.SHIZUKU -> Icons.Default.Security
                MainNavTab.REQUESTS -> Icons.Default.ListAlt
                MainNavTab.SETTINGS -> Icons.Default.Settings
            }
            NavigationRailItem(
                selected = selected,
                onClick = { onSelectTab(tab) },
                icon = {
                    Icon(
                        imageVector = icon,
                        contentDescription = tab.label
                    )
                },
                label = {
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                    )
                },
                colors = NavigationRailItemDefaults.colors(
                    selectedIconColor = ApexMainBg,
                    selectedTextColor = ApexChampagneGold,
                    indicatorColor = ApexPrimaryEmerald,
                    unselectedIconColor = ApexTextSecondary,
                    unselectedTextColor = ApexTextSecondary
                ),
                modifier = Modifier.testTag("rail_tab_${tab.name.lowercase()}")
            )
        }
    }
}

@Composable
private fun StatusPillBadge(
    text: String,
    dotColor: Color,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(ApexObsidianBg)
            .border(1.dp, ApexBorderDim, RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = ApexTextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun FirebaseCloudSyncCard(
    isCloudSyncActive: Boolean,
    isAdminKeyVerified: Boolean,
    controlState: AppControlState,
    onOpenAdminPanel: () -> Unit
) {
    Surface(
        color = ApexCardSurface,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = if (isAdminKeyVerified) ApexNeonGreen else ApexCyberCyan.copy(alpha = 0.55f),
                shape = RoundedCornerShape(14.dp)
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Default.CloudDone,
                    contentDescription = null,
                    tint = if (isCloudSyncActive) ApexNeonGreen else ApexAmberWarning,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = if (isAdminKeyVerified) {
                            "APEX CONTROL CENTER (ADMIN UNLOCKED)"
                        } else {
                            "APEX CONTROL CENTER (FIREBASE SYNC)"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isAdminKeyVerified) ApexNeonGreen else ApexTextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Manage License Keys, Config & Remote Lock",
                        style = MaterialTheme.typography.bodySmall,
                        color = ApexTextSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            OutlinedButton(
                onClick = onOpenAdminPanel,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.testTag("open_admin_panel_button")
            ) {
                Icon(
                    imageVector = Icons.Default.AdminPanelSettings,
                    contentDescription = "Open APEX Control Center",
                    tint = if (isAdminKeyVerified) ApexNeonGreen else ApexCyberCyan,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "CONTROL CENTER",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isAdminKeyVerified) ApexNeonGreen else ApexCyberCyan,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun LiveOperationStatusBanner(
    banner: StatusBannerMessage?,
    isBusy: Boolean,
    progressText: String?
) {
    if (banner == null && !isBusy) return

    val containerColor = when {
        isBusy -> ApexCyberCyanContainer
        banner?.isError == true -> ApexCrimsonContainer
        banner?.isWarning == true -> ApexAmberContainer
        else -> ApexMatrixContainer
    }
    val borderColor = when {
        isBusy -> ApexCyberCyan
        banner?.isError == true -> ApexCrimsonError
        banner?.isWarning == true -> ApexAmberWarning
        else -> ApexNeonGreen
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(containerColor.copy(alpha = 0.85f))
            .border(1.dp, borderColor, RoundedCornerShape(12.dp))
            .padding(12.dp)
            .testTag("live_status_banner"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (isBusy) {
            CircularProgressIndicator(
                color = ApexCyberCyan,
                strokeWidth = 2.5.dp,
                modifier = Modifier.size(22.dp)
            )
        } else {
            Icon(
                imageVector = when {
                    banner?.isError == true -> Icons.Default.ErrorOutline
                    banner?.isWarning == true -> Icons.Default.WarningAmber
                    else -> Icons.Default.CheckCircle
                },
                contentDescription = null,
                tint = borderColor,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (isBusy) (progressText ?: "Executing privileged operation...") else (banner?.title ?: ""),
                style = MaterialTheme.typography.titleSmall,
                color = ApexTextPrimary,
                fontWeight = FontWeight.Bold
            )
            if (!isBusy && !banner?.detail.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = banner?.detail ?: "",
                    style = MaterialTheme.typography.bodySmall,
                    color = ApexTextSecondary
                )
            }
        }
    }
}

@Composable
fun ShizukuConnectionCard(
    shizukuState: ShizukuConnectionState,
    isDeviceVerified: Boolean = true,
    onConnectClick: () -> Unit,
    onRefreshClick: () -> Unit,
    onOpenShizukuApp: () -> Unit,
    onOpenGuide: () -> Unit
) {
    Surface(
        color = ApexCardSurface,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ApexBorderDim, RoundedCornerShape(16.dp))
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
                        imageVector = Icons.Default.Security,
                        contentDescription = null,
                        tint = if (shizukuState.isAuthorized) ApexNeonGreen else ApexAmberWarning
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Connection Status",
                        style = MaterialTheme.typography.titleMedium,
                        color = ApexTextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }

                IconButton(
                    onClick = onRefreshClick,
                    modifier = Modifier
                        .size(32.dp)
                        .testTag("refresh_shizuku_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Refresh Connection Status",
                        tint = ApexTextSecondary
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(ApexObsidianBg)
                    .border(1.dp, ApexBorderDim, RoundedCornerShape(10.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Connection Status",
                        style = MaterialTheme.typography.labelSmall,
                        color = ApexTextSecondary
                    )
                    Text(
                        text = when (shizukuState) {
                            is ShizukuConnectionState.Authorized -> "Connected"
                            is ShizukuConnectionState.PermissionRequired -> "Permission Required"
                            is ShizukuConnectionState.ServiceNotRunning -> "Not Running"
                            is ShizukuConnectionState.NotInstalled -> "Connection Required"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (shizukuState.isAuthorized) ApexNeonGreen else ApexAmberWarning,
                        fontWeight = FontWeight.Bold
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Device Verification",
                        style = MaterialTheme.typography.labelSmall,
                        color = ApexTextSecondary
                    )
                    Text(
                        text = if (isDeviceVerified) "Verified" else "DEVICE VERIFICATION FAILED",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isDeviceVerified) ApexCyberCyan else ApexCrimsonError,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onConnectClick,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (shizukuState.isAuthorized) ApexElevatedSurface else ApexNeonGreen,
                        contentColor = if (shizukuState.isAuthorized) ApexNeonGreen else Color.Black
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("connect_shizuku_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Shield,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (shizukuState.isAuthorized) "Re-Verify Connection" else "Connect Now",
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                OutlinedButton(
                    onClick = onOpenShizukuApp,
                    modifier = Modifier.testTag("open_shizuku_app_button")
                ) {
                    Text(
                        text = if (shizukuState is ShizukuConnectionState.NotInstalled) "Setup Guide" else "Open Manager",
                        color = ApexCyberCyan
                    )
                }
            }
        }
    }
}

@Composable
private fun ValidationResultBadge(validationState: DestinationValidationState) {
    val (bg, border, text) = when (validationState) {
        is DestinationValidationState.Idle -> return
        is DestinationValidationState.Validating -> Triple(
            ApexCyberCyanContainer,
            ApexCyberCyan,
            "Validating destination..."
        )
        is DestinationValidationState.Valid -> Triple(
            ApexMatrixContainer,
            ApexNeonGreen,
            validationState.message
        )
        is DestinationValidationState.TargetFileExists -> Triple(
            ApexAmberContainer,
            ApexAmberWarning,
            validationState.message
        )
        is DestinationValidationState.DirectoryMissing -> Triple(
            ApexCyberCyanContainer,
            ApexCyberCyan,
            validationState.message
        )
        is DestinationValidationState.Error -> Triple(
            ApexCrimsonContainer,
            ApexCrimsonError,
            validationState.message
        )
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(bg.copy(alpha = 0.65f))
            .border(1.dp, border, RoundedCornerShape(8.dp))
            .padding(10.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = ApexTextPrimary
        )
    }
}

@Composable
fun FloatingOverlayControlCard(
    isOverlayPermissionGranted: Boolean,
    isOverlayServiceRunning: Boolean,
    overlayDisplayMode: OverlayDisplayMode,
    isOverlaySwitchOn: Boolean,
    isBusy: Boolean,
    onRequestOverlayPermission: () -> Unit,
    onToggleOverlayService: (Boolean) -> Unit,
    onChangeOverlayMode: (OverlayDisplayMode) -> Unit,
    onToggleDeploymentSwitch: (Boolean) -> Unit
) {
    Surface(
        color = ApexCardSurface,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = if (isOverlaySwitchOn) ApexNeonGreen else ApexBorderDim,
                shape = RoundedCornerShape(16.dp)
            )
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Layers,
                        contentDescription = null,
                        tint = ApexNeonGreen
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "APEX CONTROL OVERLAY",
                            style = MaterialTheme.typography.titleMedium,
                            color = ApexTextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Floating Service Control",
                            style = MaterialTheme.typography.bodySmall,
                            color = ApexTextSecondary
                        )
                    }
                }
            }

            if (!isOverlayPermissionGranted) {
                Button(
                    onClick = onRequestOverlayPermission,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ApexAmberWarning,
                        contentColor = Color.Black
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("grant_overlay_permission_button")
                ) {
                    Text(
                        text = "Grant 'Display Over Other Apps' Permission",
                        fontWeight = FontWeight.Bold
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { onToggleOverlayService(!isOverlayServiceRunning) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isOverlayServiceRunning) ApexCrimsonError else ApexCyberCyan,
                            contentColor = if (isOverlayServiceRunning) Color.White else Color.Black
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("toggle_overlay_service_button")
                    ) {
                        Icon(
                            imageVector = if (isOverlayServiceRunning) Icons.Default.Stop else Icons.Default.Layers,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isOverlayServiceRunning) "Stop Floating Overlay" else "Start Floating Overlay",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                AnimatedVisibility(visible = isOverlayServiceRunning) {
                    Row(
                        modifier = Modifier
                            .padding(top = 4.dp)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onChangeOverlayMode(OverlayDisplayMode.EXPANDED) },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("dashboard_expand_overlay_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Visibility,
                                contentDescription = null,
                                tint = if (overlayDisplayMode == OverlayDisplayMode.EXPANDED) ApexNeonGreen else ApexTextSecondary,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Full Overlay",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (overlayDisplayMode == OverlayDisplayMode.EXPANDED) ApexNeonGreen else ApexTextSecondary
                            )
                        }

                        OutlinedButton(
                            onClick = { onChangeOverlayMode(OverlayDisplayMode.MINIMIZED) },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("dashboard_minimize_overlay_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Minimize,
                                contentDescription = null,
                                tint = if (overlayDisplayMode == OverlayDisplayMode.MINIMIZED) ApexNeonGreen else ApexTextSecondary,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Logo Only",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (overlayDisplayMode == OverlayDisplayMode.MINIMIZED) ApexNeonGreen else ApexTextSecondary
                            )
                        }

                        OutlinedButton(
                            onClick = { onChangeOverlayMode(OverlayDisplayMode.HIDDEN) },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("dashboard_hide_overlay_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.VisibilityOff,
                                contentDescription = null,
                                tint = if (overlayDisplayMode == OverlayDisplayMode.HIDDEN) ApexCyberCyan else ApexTextSecondary,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Hide",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (overlayDisplayMode == OverlayDisplayMode.HIDDEN) ApexCyberCyan else ApexTextSecondary
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = ApexBorderDim)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(ApexObsidianBg)
                    .border(
                        width = 1.dp,
                        color = if (isOverlaySwitchOn) ApexNeonGreen else ApexBorderDim,
                        shape = RoundedCornerShape(12.dp)
                    )
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isOverlaySwitchOn) "SERVICE ACTIVE" else "SERVICE STOPPED",
                        style = MaterialTheme.typography.titleSmall,
                        color = if (isOverlaySwitchOn) ApexNeonGreen else ApexTextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isOverlaySwitchOn) {
                            "Authorized service is currently active."
                        } else {
                            "Turn ON to start the authorized service."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = ApexTextSecondary
                    )
                }

                Switch(
                    checked = isOverlaySwitchOn,
                    onCheckedChange = { onToggleDeploymentSwitch(it) },
                    enabled = !isBusy,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.Black,
                        checkedTrackColor = ApexNeonGreen,
                        uncheckedThumbColor = ApexTextSecondary,
                        uncheckedTrackColor = ApexCardSurface
                    ),
                    modifier = Modifier.testTag("dashboard_deployment_switch")
                )
            }
        }
    }
}

@Composable
fun SafetySettingsCard(
    settings: ApexSettings,
    onUpdateSettings: ((ApexSettings) -> ApexSettings) -> Unit
) {
    Surface(
        color = ApexCardSurface,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ApexBorderDim, RoundedCornerShape(16.dp))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = null,
                    tint = ApexNeonGreen
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "SERVICE & CLEANUP SAFETY",
                    style = MaterialTheme.typography.titleMedium,
                    color = ApexTextPrimary,
                    fontWeight = FontWeight.Bold
                )
            }

            SettingToggleRow(
                title = "Automatic Cleanup when Service Stops",
                subtitle = "Safely clean up only app-managed service data when switched OFF",
                checked = settings.autoRemoveOnSwitchOff,
                testTag = "toggle_auto_remove_on_off",
                onCheckedChange = { checked ->
                    onUpdateSettings { it.copy(autoRemoveOnSwitchOff = checked) }
                }
            )

            SettingToggleRow(
                title = "Ask Confirmation Before Overwrite",
                subtitle = "Prompt before replacing existing managed session data",
                checked = settings.askConfirmationBeforeOverwrite,
                testTag = "toggle_confirm_overwrite",
                onCheckedChange = { checked ->
                    onUpdateSettings { it.copy(askConfirmationBeforeOverwrite = checked) }
                }
            )

            SettingToggleRow(
                title = "Auto-Create Missing Directories",
                subtitle = "Automatically prepare required authorized folders if missing",
                checked = settings.autoCreateMissingDirectories,
                testTag = "toggle_create_missing_dirs",
                onCheckedChange = { checked ->
                    onUpdateSettings { it.copy(autoCreateMissingDirectories = checked) }
                }
            )
        }
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = ApexTextPrimary,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = ApexTextSecondary
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.Black,
                checkedTrackColor = ApexNeonGreen,
                uncheckedThumbColor = ApexTextSecondary,
                uncheckedTrackColor = ApexObsidianBg
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
fun OperationHistoryCard(
    history: List<OperationHistoryEntity>,
    onClearHistory: () -> Unit
) {
    val timeFormatter = remember { SimpleDateFormat("HH:mm:ss", Locale.US) }

    Surface(
        color = ApexCardSurface,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ApexBorderDim, RoundedCornerShape(16.dp))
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
                        imageVector = Icons.Default.History,
                        contentDescription = null,
                        tint = ApexNeonGreen
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "OPERATION HISTORY (${history.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = ApexTextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (history.isNotEmpty()) {
                    IconButton(
                        onClick = onClearHistory,
                        modifier = Modifier
                            .size(32.dp)
                            .testTag("clear_history_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteSweep,
                            contentDescription = "Clear Operation History",
                            tint = ApexTextSecondary
                        )
                    }
                }
            }

            if (history.isEmpty()) {
                Text(
                    text = "No operations logged yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ApexTextMuted
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    history.take(25).forEach { item ->
                        val statusColor = when (item.status) {
                            "SUCCESS" -> ApexNeonGreen
                            "ERROR" -> ApexCrimsonError
                            else -> ApexAmberWarning
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(ApexObsidianBg)
                                .border(1.dp, ApexBorderDim, RoundedCornerShape(8.dp))
                                .padding(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "[${item.operationType}] ${item.sourceFileName}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = statusColor,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = timeFormatter.format(Date(item.timestampMillis)),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ApexTextMuted
                                )
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = item.destinationPath,
                                style = MaterialTheme.typography.labelSmall,
                                color = ApexCyberCyan,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = item.details,
                                style = MaterialTheme.typography.bodySmall,
                                color = ApexTextSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ApexPrimaryOnOffControlCard(
    isSwitchOn: Boolean,
    isOverlayRunning: Boolean,
    isBusy: Boolean,
    shizukuAuthorized: Boolean,
    deploymentEnabled: Boolean,
    isDeviceVerified: Boolean = true,
    onPressOn: () -> Unit,
    onPressOff: () -> Unit,
    onPressStartOverlay: () -> Unit,
    onPressStopService: () -> Unit = onPressOff
) {
    val isServiceActive = isSwitchOn || isOverlayRunning

    val operationStatusText = when {
        !isDeviceVerified -> "DEVICE VERIFICATION FAILED"
        isSwitchOn -> "SERVICE ACTIVE"
        else -> "SERVICE STOPPED"
    }

    val operationStatusColor = when {
        !isDeviceVerified -> ApexCrimsonError
        isSwitchOn -> ApexNeonGreen
        else -> ApexTextSecondary
    }

    Surface(
        color = ApexCardSurface,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.5.dp,
                color = if (isSwitchOn) ApexNeonGreen else ApexBorderGlow,
                shape = RoundedCornerShape(16.dp)
            )
            .testTag("primary_on_off_control_card")
    ) {
        Column(
            modifier = Modifier
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            if (isSwitchOn) ApexMatrixContainer.copy(alpha = 0.55f) else ApexConsoleSurface,
                            ApexCardSurface
                        )
                    )
                )
                .padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.RocketLaunch,
                        contentDescription = null,
                        tint = if (isSwitchOn) ApexNeonGreen else ApexCyberCyan
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "APEX CONTROL",
                            style = MaterialTheme.typography.titleMedium,
                            color = ApexTextPrimary,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = operationStatusText,
                            style = MaterialTheme.typography.labelSmall,
                            color = operationStatusColor,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Switch(
                    checked = isSwitchOn,
                    onCheckedChange = { turnOn ->
                        if (turnOn) onPressOn() else onPressOff()
                    },
                    enabled = !isBusy && isDeviceVerified,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.Black,
                        checkedTrackColor = ApexNeonGreen,
                        uncheckedThumbColor = ApexTextSecondary,
                        uncheckedTrackColor = ApexObsidianBg
                    ),
                    modifier = Modifier.testTag("dashboard_master_on_off_switch")
                )
            }

            // Clean Operation Status Indicator Box
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(ApexObsidianBg)
                    .border(
                        width = 1.dp,
                        color = if (isSwitchOn) ApexNeonGreen else ApexBorderDim,
                        shape = RoundedCornerShape(12.dp)
                    )
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Operation Status",
                    style = MaterialTheme.typography.labelMedium,
                    color = ApexTextSecondary
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(operationStatusColor)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = operationStatusText,
                        style = MaterialTheme.typography.labelLarge,
                        color = operationStatusColor,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }

            // Large Functional START / STOP Button
            Button(
                onClick = {
                    if (isServiceActive) {
                        onPressStopService()
                    } else {
                        onPressStartOverlay()
                    }
                },
                enabled = !isBusy && (deploymentEnabled || isServiceActive) && isDeviceVerified,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isServiceActive) ApexCrimsonError else ApexNeonGreen,
                    contentColor = if (isServiceActive) Color.White else Color.Black
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp)
                    .border(
                        width = 1.5.dp,
                        color = if (isServiceActive) ApexCrimsonError else ApexNeonGreen,
                        shape = RoundedCornerShape(14.dp)
                    )
                    .testTag("start_service_button")
            ) {
                Icon(
                    imageVector = if (isServiceActive) Icons.Default.Stop else Icons.Default.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isServiceActive) "STOP" else "START",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }

            Text(
                text = "Actual account unban status depends on the game publisher's decision.",
                style = MaterialTheme.typography.labelSmall,
                color = ApexTextMuted
            )
        }
    }
}

@Composable
fun ApexAppFooter(
    versionName: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp, horizontal = 16.dp)
            .testTag("apex_app_footer"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        HorizontalDivider(
            color = ApexBorderDim,
            modifier = Modifier
                .fillMaxWidth(0.55f)
                .padding(bottom = 6.dp)
        )
        Text(
            text = "APEX ID UNBAN VIP",
            style = MaterialTheme.typography.labelLarge,
            color = ApexChampagneGold,
            fontWeight = FontWeight.ExtraBold
        )
        Text(
            text = "Premium VIP Cybersecurity Terminal",
            style = MaterialTheme.typography.labelSmall,
            color = ApexPrimaryEmerald,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = "AES-256-GCM • Shizuku IPC • SHA-256 Verified",
            style = MaterialTheme.typography.labelSmall,
            color = ApexCyberCyan
        )
        Text(
            text = "Version: v$versionName",
            style = MaterialTheme.typography.labelSmall,
            color = ApexTextSecondary
        )
        Text(
            text = "Copyright © 2026 APEX ID UNBAN VIP",
            style = MaterialTheme.typography.labelSmall,
            color = ApexTextMuted
        )
    }
}

@Composable
fun ApexFullScreenTerminalConsole(
    shizukuState: ShizukuConnectionState,
    terminalSessionStatus: TerminalSessionStatus,
    terminalLogLines: List<TerminalLogLine>,
    enteredGameUid: String,
    validatedGameUid: String?,
    uidValidationError: String?,
    countdownSecondsRemaining: Int?,
    processingSecondsRemaining: Int? = null,
    redAlertSecondsRemaining: Int? = null,
    generatedSimulationCode: String?,
    selectedSourceFile: SelectedSourceFile?,
    destinationPath: String,
    managedDeployment: ManagedDeploymentRecord?,
    isOverlayServiceRunning: Boolean,
    isOverlaySwitchOn: Boolean,
    isBusy: Boolean,
    operationProgressText: String?,
    statusBanner: StatusBannerMessage?,
    settings: ApexSettings,
    operationHistory: List<OperationHistoryEntity>,
    onUidInputChanged: (String) -> Unit,
    onSubmitUid: () -> Unit,
    onConnectShizuku: () -> Unit,
    onOpenShizukuApp: () -> Unit,
    onRefreshShizuku: () -> Unit,
    onOpenSetupGuide: () -> Unit,
    onStartCommand: () -> Unit,
    onStopCommand: () -> Unit,
    onToggleFloatingOverlay: (Boolean) -> Unit,
    onClearTerminalLogs: () -> Unit,
    onUpdateSettings: ((ApexSettings) -> ApexSettings) -> Unit,
    onClearOperationHistory: () -> Unit,
    onLogoutSession: () -> Unit,
    autoLockRemainingSeconds: Long = 0L,
    isAutoLockWarning: Boolean = false,
    versionName: String,
    modifier: Modifier = Modifier
) {
    val timeFormatter = remember { SimpleDateFormat("HH:mm:ss", Locale.US) }
    var showHistoryPanel by remember { mutableStateOf(false) }
    var showSafetyPanel by remember { mutableStateOf(false) }

    val pulseTransition = rememberInfiniteTransition(label = "terminal_red_alert_pulse")
    val alertPulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 360),
            repeatMode = RepeatMode.Reverse
        ),
        label = "terminal_alert_alpha"
    )

    val statusLabel = when (terminalSessionStatus) {
        TerminalSessionStatus.IDLE -> "IDLE // READY"
        TerminalSessionStatus.PROCESSING_UID -> "PROCESSING UID (${countdownSecondsRemaining ?: 0}s)"
        TerminalSessionStatus.UID_READY -> "REQUEST SUBMITTED SUCCESSFULLY"
        TerminalSessionStatus.DEPLOYING -> "INITIALIZING..."
        TerminalSessionStatus.PROCESSING_10S -> "TERMINAL PROCESSING (${processingSecondsRemaining ?: 0}s)"
        TerminalSessionStatus.RED_ALERT_COUNTDOWN -> "RED ALERT // T-0${redAlertSecondsRemaining ?: 0}s"
        TerminalSessionStatus.OPEN_ID_SUCCESS,
        TerminalSessionStatus.DEPLOYMENT_SUCCESS -> "OPEN ID – ID UNBAN SUCCESSFUL"
        TerminalSessionStatus.DEPLOYMENT_FAILED -> "EXECUTION FAILED"
        TerminalSessionStatus.STOPPING -> "STOPPING..."
        TerminalSessionStatus.STOPPED -> "STOPPED"
    }

    val statusColor = when (terminalSessionStatus) {
        TerminalSessionStatus.OPEN_ID_SUCCESS,
        TerminalSessionStatus.DEPLOYMENT_SUCCESS,
        TerminalSessionStatus.UID_READY -> ApexPrimaryEmerald
        TerminalSessionStatus.RED_ALERT_COUNTDOWN,
        TerminalSessionStatus.DEPLOYMENT_FAILED -> ApexCrimsonError
        TerminalSessionStatus.STOPPED,
        TerminalSessionStatus.STOPPING,
        TerminalSessionStatus.PROCESSING_10S,
        TerminalSessionStatus.PROCESSING_UID -> ApexChampagneGold
        else -> ApexCyberCyan
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Transparent)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("full_screen_terminal_console"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. TERMINAL TOP BAR (Shizuku Status + Terminal Session Status + Quick Controls)
        Surface(
            color = ApexConsoleSurface,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, ApexGoldBorder, RoundedCornerShape(14.dp))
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(ApexMainBg)
                                .border(1.5.dp, ApexChampagneGold, CircleShape)
                                .testTag("apex_header_emblem"),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.apex_vip_logo),
                                contentDescription = "APEX VIP Terminal Emblem",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "APEX UNBAN // TERMINAL",
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 13.sp,
                                color = ApexChampagneGold
                            )
                            Text(
                                text = AdminConfig.FREE_FIRE_INDIA_HEADLINE,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 10.sp,
                                color = ApexAmberWarning
                            )
                            Text(
                                text = "STATUS: $statusLabel",
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = statusColor,
                                modifier = Modifier.testTag("terminal_status_label")
                            )
                            if (autoLockRemainingSeconds > 0L) {
                                Text(
                                    text = if (isAutoLockWarning) {
                                        "⚠ SECURITY LOCK IN: ${AdminConfig.formatDurationHms(autoLockRemainingSeconds)}"
                                    } else {
                                        "90H DEVICE TIMER: ${AdminConfig.formatDurationHms(autoLockRemainingSeconds)}"
                                    },
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    color = if (isAutoLockWarning) ApexCrimsonError else ApexLuxuryGold,
                                    modifier = Modifier.testTag("terminal_auto_lock_countdown")
                                )
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(
                            onClick = { showHistoryPanel = !showHistoryPanel },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("toggle_history_panel_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.History,
                                contentDescription = "Toggle Local Operation History",
                                tint = if (showHistoryPanel) ApexPrimaryEmerald else ApexTextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(
                            onClick = { showSafetyPanel = !showSafetyPanel },
                            modifier = Modifier
                                .size(34.dp)
                                .testTag("toggle_safety_panel_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = "Toggle Safety Settings",
                                tint = if (showSafetyPanel) ApexNeonGreen else ApexTextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(
                            onClick = onOpenSetupGuide,
                            modifier = Modifier
                                .size(34.dp)
                                .testTag("open_setup_guide_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.HelpOutline,
                                contentDescription = "Shizuku Setup Guide",
                                tint = ApexNeonGreen,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                // Shizuku Live Connection Status Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF030604))
                        .border(
                            width = 1.dp,
                            color = if (shizukuState.isAuthorized) ApexNeonGreen.copy(alpha = 0.6f) else ApexAmberWarning,
                            shape = RoundedCornerShape(8.dp)
                        )
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(if (shizukuState.isAuthorized) ApexNeonGreen else ApexAmberWarning)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (shizukuState.isAuthorized) {
                                "SHIZUKU: CONNECTED & AUTHORIZED"
                            } else {
                                "SHIZUKU: DISCONNECTED (${shizukuState.statusTitle.uppercase(Locale.US)})"
                            },
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (shizukuState.isAuthorized) ApexNeonGreen else ApexAmberWarning,
                            modifier = Modifier.testTag("terminal_shizuku_status_text")
                        )
                    }

                    Text(
                        text = if (isOverlayServiceRunning) "FLOAT: ON" else "FLOAT: OFF",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isOverlayServiceRunning) ApexNeonGreen else ApexTextSecondary,
                        modifier = Modifier
                            .clickable { onToggleFloatingOverlay(!isOverlayServiceRunning) }
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                            .testTag("terminal_toggle_floating_button")
                    )
                }

                // Authorization Prompt when Shizuku is Disconnected / Unauthorized
                AnimatedVisibility(visible = !shizukuState.isAuthorized) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(ApexAmberContainer.copy(alpha = 0.25f))
                            .border(1.dp, ApexAmberWarning, RoundedCornerShape(8.dp))
                            .padding(10.dp)
                            .testTag("shizuku_authorization_prompt_card"),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "[!] SHIZUKU AUTHORIZATION PROMPT: Privileged file deployment is locked until Shizuku is connected and authorized.",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            color = ApexAmberWarning,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = shizukuState.statusDetail,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            color = ApexTextSecondary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = onConnectShizuku,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ApexNeonGreen,
                                    contentColor = Color.Black
                                ),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(36.dp)
                                    .testTag("connect_shizuku_button")
                            ) {
                                Text(
                                    text = "AUTHORIZE SHIZUKU",
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 11.sp
                                )
                            }
                            OutlinedButton(
                                onClick = onOpenShizukuApp,
                                border = BorderStroke(1.dp, ApexCyberCyan),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(36.dp)
                                    .testTag("open_shizuku_app_button")
                            ) {
                                Text(
                                    text = "OPEN SHIZUKU",
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = ApexCyberCyan
                                )
                            }
                            IconButton(
                                onClick = onRefreshShizuku,
                                modifier = Modifier
                                    .size(36.dp)
                                    .testTag("refresh_shizuku_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = "Refresh Shizuku",
                                    tint = ApexNeonGreen,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. UID INPUT + SESSION TOKEN + SYNCHRONIZED WORKFLOW BANNERS
        Surface(
            color = Color(0xFF070D09),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, ApexBorderDim, RoundedCornerShape(12.dp))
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
                        text = "ENTER GAME UID:",
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.sp,
                        color = ApexNeonGreen,
                        modifier = Modifier.testTag("enter_game_uid_label")
                    )
                    if (!validatedGameUid.isNullOrBlank()) {
                        Text(
                            text = "ACTIVE UID: $validatedGameUid",
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = ApexCyberCyan,
                            modifier = Modifier.testTag("active_uid_session_badge")
                        )
                    }
                }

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
                                text = "Numeric UID (6-15 digits)",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp,
                                color = ApexTextMuted
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(onDone = { onSubmitUid() }),
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = FontFamily.Monospace,
                            color = ApexNeonGreen,
                            fontWeight = FontWeight.Bold
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ApexNeonGreen,
                            unfocusedBorderColor = ApexBorderDim,
                            focusedContainerColor = Color(0xFF030604),
                            unfocusedContainerColor = Color(0xFF030604),
                            cursorColor = ApexNeonGreen
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("uid_input_field")
                    )

                    Button(
                        onClick = onSubmitUid,
                        enabled = countdownSecondsRemaining == null,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ApexNeonGreen,
                            contentColor = Color.Black
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .height(54.dp)
                            .testTag("submit_uid_button")
                    ) {
                        Text(
                            text = if (countdownSecondsRemaining != null) {
                                "${countdownSecondsRemaining}s..."
                            } else {
                                "SUBMIT UID"
                            },
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 12.sp
                        )
                    }
                }

                if (!uidValidationError.isNullOrBlank()) {
                    Text(
                        text = "[!] $uidValidationError",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        color = ApexCrimsonError,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.testTag("uid_validation_error_text")
                    )
                }

                // 3-Second UID Verification Countdown Indicator
                AnimatedVisibility(visible = countdownSecondsRemaining != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF0A1910))
                            .border(1.dp, ApexNeonGreen, RoundedCornerShape(8.dp))
                            .padding(10.dp)
                            .testTag("uid_countdown_banner"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            color = ApexNeonGreen,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                        Column {
                            Text(
                                text = "PROCESSING UID ${enteredGameUid} — COUNTDOWN: ${countdownSecondsRemaining ?: 0}s (*BEEP*)",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = ApexNeonGreen
                            )
                            Text(
                                text = "Verifying local session descriptor & cryptographic binding...",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                color = ApexTextSecondary
                            )
                        }
                    }
                }

                // Session Token Output
                AnimatedVisibility(visible = !generatedSimulationCode.isNullOrBlank()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF09140E))
                            .border(1.dp, ApexCyberCyan, RoundedCornerShape(8.dp))
                            .padding(10.dp)
                            .testTag("session_token_banner"),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = "ACTIVE SESSION TOKEN [LOCAL WORKFLOW DESCRIPTOR]:",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = ApexCyberCyan
                        )
                        Text(
                            text = generatedSimulationCode ?: "",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = ApexNeonGreen
                        )
                    }
                }

                // 10-Second Animated Terminal Processing Banner (Synchronized with Floating Overlay)
                AnimatedVisibility(
                    visible = terminalSessionStatus == TerminalSessionStatus.PROCESSING_10S || processingSecondsRemaining != null
                ) {
                    val remaining = processingSecondsRemaining ?: 1
                    val progressFraction = ((11 - remaining).coerceIn(1, 10)) / 10f
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF07150D))
                            .border(1.2.dp, ApexNeonGreen, RoundedCornerShape(8.dp))
                            .padding(10.dp)
                            .testTag("terminal_processing_10s_banner"),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "TERMINAL PROCESSING // ${(progressFraction * 100).toInt()}%",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = ApexNeonGreen
                            )
                            Text(
                                text = "${remaining}s REMAINING",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = ApexCyberCyan
                            )
                        }
                        LinearProgressIndicator(
                            progress = { progressFraction },
                            color = ApexNeonGreen,
                            trackColor = Color(0xFF020604),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )
                    }
                }

                // 5-Second RED ALERT Countdown Banner with Warning Animation
                AnimatedVisibility(
                    visible = terminalSessionStatus == TerminalSessionStatus.RED_ALERT_COUNTDOWN || redAlertSecondsRemaining != null
                ) {
                    val alertSec = redAlertSecondsRemaining ?: 1
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF28040A).copy(alpha = alertPulseAlpha))
                            .border(1.8.dp, ApexCrimsonError.copy(alpha = alertPulseAlpha), RoundedCornerShape(8.dp))
                            .padding(12.dp)
                            .testTag("terminal_red_alert_banner"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "⚠ RED ALERT // FINAL VERIFICATION SEQUENCE ⚠",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = ApexCrimsonError
                        )
                        Text(
                            text = "T-MINUS 0${alertSec}s",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                        Text(
                            text = "SYNCHRONIZING KERNEL STREAM & INTEGRITY LOCK (*ALERT BEEP*)",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.sp,
                            color = ApexAmberWarning
                        )
                    }
                }

                // Final Workflow Status Screen: OPEN ID – ID UNBAN SUCCESSFUL
                AnimatedVisibility(
                    visible = terminalSessionStatus == TerminalSessionStatus.OPEN_ID_SUCCESS ||
                        terminalSessionStatus == TerminalSessionStatus.DEPLOYMENT_SUCCESS
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF082212))
                            .border(1.8.dp, ApexNeonGreen, RoundedCornerShape(8.dp))
                            .padding(12.dp)
                            .testTag("terminal_open_id_success_banner"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "OPEN ID – ID UNBAN SUCCESSFUL",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = ApexNeonGreen
                        )
                        Text(
                            text = "LOCAL WORKFLOW STATUS: VERIFIED (SHA-256 INTEGRITY CONFIRMED)",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = ApexCyberCyan
                        )
                    }
                }
            }
        }

        // 3. LIVE GREEN MONOSPACE COMMAND OUTPUT TERMINAL
        Surface(
            color = Color(0xFF020403),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .border(1.2.dp, ApexNeonGreen.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                .testTag("terminal_output_box")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "root@apex-terminal:~# live_output (${terminalLogLines.size} lines)",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = ApexNeonGreen
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "[CLEAR]",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = ApexCyberCyan,
                            modifier = Modifier
                                .clickable { onClearTerminalLogs() }
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                                .testTag("clear_terminal_button")
                        )
                        Text(
                            text = "[LOGOUT]",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = ApexTextSecondary,
                            modifier = Modifier
                                .clickable { onLogoutSession() }
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                                .testTag("logout_license_button")
                        )
                    }
                }

                HorizontalDivider(color = ApexBorderDim)

                // File & Destination summary line inside terminal
                Text(
                    text = "SOURCE: ${selectedSourceFile?.displayName ?: "localConfig.json"} (${selectedSourceFile?.sizeBytes ?: 0L} B) | DEST: $destinationPath",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    color = ApexCyberCyan,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                val scrollState = rememberScrollState()
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(scrollState),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    terminalLogLines.forEach { line ->
                        val lineColor = when (line.type) {
                            TerminalLineType.COMMAND -> ApexNeonGreen
                            TerminalLineType.INFO -> Color(0xFF7BFF9E)
                            TerminalLineType.SUCCESS -> ApexNeonGreen
                            TerminalLineType.WARNING -> ApexAmberWarning
                            TerminalLineType.ERROR -> ApexCrimsonError
                            TerminalLineType.DIAGNOSTIC -> ApexCyberCyan
                        }
                        Text(
                            text = "[${timeFormatter.format(Date(line.timestampMillis))}] ${line.text}",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            color = lineColor,
                            fontWeight = if (line.type == TerminalLineType.COMMAND || line.type == TerminalLineType.SUCCESS) {
                                FontWeight.Bold
                            } else {
                                FontWeight.Normal
                            }
                        )
                    }
                    if (isBusy && !operationProgressText.isNullOrBlank()) {
                        Text(
                            text = "> $operationProgressText",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            color = ApexNeonGreen,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Optional Expandable Local History or Safety Settings Panel
        AnimatedVisibility(visible = showHistoryPanel) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                OperationHistoryCard(
                    history = operationHistory,
                    onClearHistory = onClearOperationHistory
                )
            }
        }

        AnimatedVisibility(visible = showSafetyPanel) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                SafetySettingsCard(
                    settings = settings,
                    onUpdateSettings = onUpdateSettings
                )
            }
        }

        // 4. PROMINENT START & STOP COMMAND BAR
        Surface(
            color = Color(0xFF070D09),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, ApexBorderGlow, RoundedCornerShape(12.dp))
        ) {
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // START COMMAND BUTTON
                    Button(
                        onClick = onStartCommand,
                        enabled = shizukuState.isAuthorized && !isBusy,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ApexNeonGreen,
                            contentColor = Color.Black,
                            disabledContainerColor = Color(0xFF142419),
                            disabledContentColor = ApexTextMuted
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .border(
                                width = 1.5.dp,
                                color = if (shizukuState.isAuthorized) ApexNeonGreen else ApexBorderDim,
                                shape = RoundedCornerShape(10.dp)
                            )
                            .testTag("start_service_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = "START Command",
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "START",
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 16.sp
                        )
                    }

                    // PROMINENT STOP COMMAND BUTTON
                    Button(
                        onClick = onStopCommand,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ApexCrimsonError,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .border(
                                width = 1.5.dp,
                                color = ApexCrimsonError,
                                shape = RoundedCornerShape(10.dp)
                            )
                            .testTag("stop_service_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Stop,
                            contentDescription = "STOP Command",
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "STOP",
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 16.sp
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (!shizukuState.isAuthorized) {
                            "LOCKED: Authorize Shizuku to enable START execution."
                        } else if (managedDeployment != null && isOverlaySwitchOn) {
                            "ACTIVE: ${managedDeployment.sourceFileName} (SHA-256 Verified)"
                        } else {
                            "READY: START executes SHA-256 verified stream | STOP removes only APEX target."
                        },
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        color = if (!shizukuState.isAuthorized) ApexAmberWarning else ApexTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "v$versionName",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        color = ApexTextMuted
                    )
                }
            }
        }
    }
}



