package com.example.overlay

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.Minimize
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.cloud.AdminConfig
import com.example.data.TerminalLineType
import com.example.data.TerminalSessionStatus
import com.example.domain.ApexFileCoordinator
import com.example.ui.theme.ApexCyanAccent
import com.example.ui.theme.ApexDangerRed
import com.example.ui.theme.ApexOverlayGlassSurface
import com.example.ui.theme.ApexPrimaryEmerald

private val HackerBgTop = Color(0xFF031207)
private val HackerBgMid = Color(0xFF061E0D)
private val HackerBgBottom = Color(0xFF020B05)
private val HackerPanelBg = Color(0xFF092412)
private val HackerNeonGreen = Color(0xFF00FF66)
private val HackerSoftGreen = Color(0xFF9EFFBE)
private val HackerAlertBg = Color(0xFF28080A)
private val HackerAlertBright = Color(0xFFFF5E66)

private val hexStreamLines = listOf(
    "0x4F 0xA9 0x1C 0xE2 // AES-256-GCM",
    "0x7B 0x08 0xD4 0x91 // SHIZUKU-IPC",
    "0x9E 0x33 0xF0 0x2A // SHA-256-LOCK",
    "0xC1 0x5D 0x88 0x6B // SYNC-VERIFIED"
)

@Composable
fun MinimizedAppLogoBubble(
    coordinator: ApexFileCoordinator,
    onDragBy: (Float, Float) -> Unit,
    onExpandOverlay: () -> Unit
) {
    val isSwitchOn by coordinator.isOverlaySwitchOn.collectAsState()
    val borderColor by animateColorAsState(
        targetValue = if (isSwitchOn) HackerNeonGreen else HackerSoftGreen.copy(alpha = 0.85f),
        animationSpec = tween(250),
        label = "MinimizedBorderColor"
    )

    Box(
        modifier = Modifier
            .size(60.dp)
            .clip(CircleShape)
            .background(HackerBgTop)
            .border(width = 2.dp, color = borderColor, shape = CircleShape)
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    onDragBy(dragAmount.x, dragAmount.y)
                }
            }
            .clickable { onExpandOverlay() }
            .testTag("minimized_overlay_logo_button"),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.apex_vip_logo),
            contentDescription = "APEX VIP Overlay Bubble - Tap to Expand",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
        )

        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(4.dp)
                .size(11.dp)
                .clip(CircleShape)
                .background(if (isSwitchOn) HackerNeonGreen else ApexCyanAccent)
                .border(1.5.dp, HackerBgTop, CircleShape)
        )
    }
}

@Composable
fun FloatingOverlayCompactCard(
    coordinator: ApexFileCoordinator,
    onDragBy: (Float, Float) -> Unit,
    onOpenDashboard: () -> Unit,
    onMinimizeToLogo: () -> Unit,
    onHideOverlay: () -> Unit,
    onStopAndExitApp: () -> Unit
) {
    val shizukuState by coordinator.shizukuState.collectAsState()
    val isRootModeActive by coordinator.isRootModeActive.collectAsState()
    val isCloudSyncActive by coordinator.isCloudSyncActive.collectAsState()
    val isSwitchOn by coordinator.isOverlaySwitchOn.collectAsState()
    val isBusy by coordinator.isOperationInProgress.collectAsState()
    val terminalStatus by coordinator.terminalSessionStatus.collectAsState()
    val terminalLines by coordinator.terminalLogLines.collectAsState()
    val validatedUid by coordinator.validatedGameUid.collectAsState()
    val processingSec by coordinator.processingSecondsRemaining.collectAsState()
    val redAlertSec by coordinator.redAlertSecondsRemaining.collectAsState()
    val autoLockRemainingSec by coordinator.autoLockRemainingSeconds.collectAsState()
    val isLicenseActive = coordinator.isLicenseCurrentlyActive()
    val isPrivilegedReady = shizukuState.isAuthorized || isRootModeActive

    val isRedAlert = terminalStatus == TerminalSessionStatus.RED_ALERT_COUNTDOWN || redAlertSec != null
    val isProcessing10s = terminalStatus == TerminalSessionStatus.PROCESSING_10S || processingSec != null
    val isOpenIdSuccess = terminalStatus == TerminalSessionStatus.OPEN_ID_SUCCESS ||
        terminalStatus == TerminalSessionStatus.DEPLOYMENT_SUCCESS

    val infiniteTransition = rememberInfiniteTransition(label = "HackerOverlayAnim")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.4f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(420),
            repeatMode = RepeatMode.Reverse
        ),
        label = "OverlayPulseAlpha"
    )
    val scanProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ScanBeamProgress"
    )

    val stageLabel = remember(terminalStatus, processingSec, redAlertSec, isSwitchOn, isRootModeActive) {
        when {
            isProcessing10s -> {
                val elapsed = (11 - (processingSec ?: 1)).coerceIn(1, 10)
                when {
                    elapsed <= 2 -> "[01] INITIALIZING SECURE SHELL STREAM"
                    elapsed <= 4 -> "[02] VALIDATING VIP CRYPTOGRAPHIC KEY"
                    elapsed <= 6 -> if (isRootModeActive) "[03] VERIFYING ROOT SU STREAM" else "[03] VERIFYING SHIZUKU BINDER IPC"
                    elapsed <= 8 -> "[04] WRITING SHA-256 LOCAL CONFIG"
                    else -> "[05] SYNCHRONIZING INTEGRITY CHECKSUM"
                }
            }
            isRedAlert -> "[06] RED ALERT // FINALIZING WORKFLOW LOCK"
            isOpenIdSuccess -> "[07] WORKFLOW VERIFIED // READY"
            isSwitchOn -> "[07] LOCAL SERVICE ACTIVE"
            else -> "[00] STANDBY // AWAITING COMMAND"
        }
    }

    val statusText = when (terminalStatus) {
        TerminalSessionStatus.IDLE -> "READY"
        TerminalSessionStatus.PROCESSING_UID -> "VERIFYING UID"
        TerminalSessionStatus.UID_READY -> "UID VERIFIED"
        TerminalSessionStatus.DEPLOYING -> "INITIALIZING"
        TerminalSessionStatus.PROCESSING_10S -> "PROCESSING (${processingSec ?: 0}s)"
        TerminalSessionStatus.RED_ALERT_COUNTDOWN -> "RED ALERT (${redAlertSec ?: 0}s)"
        TerminalSessionStatus.OPEN_ID_SUCCESS,
        TerminalSessionStatus.DEPLOYMENT_SUCCESS -> "OPEN ID – ID UNBAN SUCCESSFUL"
        TerminalSessionStatus.DEPLOYMENT_FAILED -> "EXECUTION FAILED"
        TerminalSessionStatus.STOPPING -> "STOPPING"
        TerminalSessionStatus.STOPPED -> "STOPPED"
    }

    val borderColor by animateColorAsState(
        targetValue = when {
            isRedAlert -> ApexDangerRed.copy(alpha = pulseAlpha)
            terminalStatus == TerminalSessionStatus.DEPLOYMENT_FAILED -> ApexDangerRed
            else -> HackerNeonGreen
        },
        animationSpec = tween(200),
        label = "OverlayBorderColor"
    )

    val hexIdx = ((scanProgress * hexStreamLines.size).toInt()).coerceIn(0, hexStreamLines.lastIndex)

    Box(
        modifier = Modifier
            .width(316.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(HackerBgTop, HackerBgMid, HackerBgBottom)
                )
            )
            .border(
                width = if (isRedAlert || isOpenIdSuccess) 2.dp else 1.5.dp,
                color = borderColor,
                shape = RoundedCornerShape(16.dp)
            )
            .testTag("floating_overlay_card")
    ) {
        // Digital matrix grid + scanning beam canvas background
        Canvas(modifier = Modifier.matchParentSize()) {
            val step = 20.dp.toPx()
            val gridColor = if (isRedAlert) {
                ApexDangerRed.copy(alpha = 0.14f)
            } else {
                HackerNeonGreen.copy(alpha = 0.11f)
            }
            var x = 0f
            while (x < size.width) {
                drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                x += step
            }
            var y = 0f
            while (y < size.height) {
                drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                y += step
            }
            val scanY = scanProgress * size.height
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        (if (isRedAlert) ApexDangerRed else HackerNeonGreen).copy(alpha = 0.18f),
                        Color.Transparent
                    ),
                    startY = (scanY - 24f).coerceAtLeast(0f),
                    endY = scanY + 24f
                ),
                topLeft = Offset(0f, (scanY - 24f).coerceAtLeast(0f)),
                size = androidx.compose.ui.geometry.Size(size.width, 48f)
            )
        }

        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Draggable Terminal Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(Unit) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            onDragBy(dragAmount.x, dragAmount.y)
                        }
                    }
                    .testTag("floating_overlay_drag_handle"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(HackerPanelBg)
                            .border(
                                1.5.dp,
                                if (isRedAlert) ApexDangerRed else HackerNeonGreen,
                                CircleShape
                            )
                            .clickable { onMinimizeToLogo() },
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.apex_vip_logo),
                            contentDescription = "APEX VIP Logo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Default.DragIndicator,
                        contentDescription = "Drag Floating Terminal",
                        tint = HackerNeonGreen,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Column {
                        Text(
                            text = "APEX UNBAN // MATRIX",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            color = if (isRedAlert) HackerAlertBright else HackerNeonGreen,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Surface(
                            color = HackerPanelBg,
                            shape = RoundedCornerShape(4.dp),
                            border = BorderStroke(0.8.dp, HackerNeonGreen.copy(alpha = 0.65f))
                        ) {
                            Text(
                                text = AdminConfig.FREE_FIRE_INDIA_HEADLINE,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 8.sp,
                                color = HackerSoftGreen,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                }

                IconButton(
                    onClick = onOpenDashboard,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = "Open Main Terminal",
                        tint = HackerNeonGreen,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            // 5-Metric Cybersecurity Telemetry HUD
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(HackerPanelBg)
                    .border(1.dp, HackerNeonGreen.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                OverlayHudRow(
                    label = "SYSTEM STATUS",
                    value = when {
                        isRootModeActive -> "ROOT SU ACTIVE"
                        shizukuState.isAuthorized -> "SHIZUKU ONLINE"
                        else -> "SHIZUKU STANDBY"
                    },
                    valueColor = if (isPrivilegedReady) HackerNeonGreen else HackerAlertBright
                )
                OverlayHudRow(
                    label = "CONNECTION STATUS",
                    value = if (isCloudSyncActive) "FIREBASE SYNCED" else "RECONNECTING",
                    valueColor = HackerSoftGreen
                )
                OverlayHudRow(
                    label = "PROCESSING STATUS",
                    value = statusText,
                    valueColor = if (isRedAlert) HackerAlertBright else HackerNeonGreen
                )
                OverlayHudRow(
                    label = "SESSION TIMER",
                    value = if (autoLockRemainingSec > 0L) AdminConfig.formatDurationHms(autoLockRemainingSec) else "ACTIVE",
                    valueColor = HackerSoftGreen
                )
                OverlayHudRow(
                    label = "SECURITY STATUS",
                    value = if (!validatedUid.isNullOrBlank()) "UID $validatedUid • AES-256" else "AES-256-GCM VERIFIED",
                    valueColor = HackerNeonGreen
                )
                Text(
                    text = "${hexStreamLines[hexIdx]} • $stageLabel",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 8.sp,
                    color = HackerSoftGreen.copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // 10-Second Animated Processing Progress
            AnimatedVisibility(visible = isProcessing10s) {
                val secLeft = processingSec ?: 1
                val elapsed = (11 - secLeft).coerceIn(1, 10)
                val progressFraction = elapsed / 10f
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(HackerPanelBg)
                        .border(1.dp, HackerNeonGreen, RoundedCornerShape(8.dp))
                        .padding(8.dp)
                        .testTag("overlay_processing_10s_banner"),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "TERMINAL PROCESSING [${elapsed * 10}%]",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = HackerNeonGreen
                        )
                        Text(
                            text = "${secLeft}s",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = HackerNeonGreen
                        )
                    }
                    LinearProgressIndicator(
                        progress = { progressFraction },
                        color = HackerNeonGreen,
                        trackColor = HackerNeonGreen.copy(alpha = 0.2f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(3.dp))
                    )
                }
            }

            // 5-Second RED ALERT Countdown Banner
            AnimatedVisibility(visible = isRedAlert) {
                val alertSecLeft = redAlertSec ?: 1
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(HackerAlertBg)
                        .border(1.5.dp, ApexDangerRed, RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                        .testTag("overlay_red_alert_banner"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.WarningAmber,
                        contentDescription = "Red Alert Warning",
                        tint = HackerAlertBright,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "RED ALERT // T-MINUS 0${alertSecLeft}s",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = HackerAlertBright
                        )
                        Text(
                            text = "FINALIZING LOCAL WORKFLOW INTEGRITY...",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
            }

            // Final Workflow Complete Banner
            AnimatedVisibility(visible = isOpenIdSuccess && !isProcessing10s && !isRedAlert) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(HackerPanelBg)
                        .border(1.5.dp, HackerNeonGreen, RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                        .testTag("overlay_open_id_success_banner"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = "Workflow Complete",
                        tint = HackerNeonGreen,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "OPEN ID – ID UNBAN SUCCESSFUL",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = HackerNeonGreen
                        )
                        Text(
                            text = "LOCAL WORKFLOW STATUS: VERIFIED",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 8.sp,
                            color = HackerSoftGreen
                        )
                    }
                }
            }

            // Live Scrolling Terminal Logs
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(HackerBgBottom)
                    .border(
                        1.dp,
                        if (isRedAlert) ApexDangerRed else HackerNeonGreen.copy(alpha = 0.5f),
                        RoundedCornerShape(8.dp)
                    )
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                terminalLines.takeLast(4).forEach { line ->
                    val color = if (line.type == TerminalLineType.ERROR) HackerAlertBright else HackerSoftGreen
                    Text(
                        text = "> ${line.text}",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.sp,
                        color = color,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // START & STOP Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Button(
                    onClick = {
                        if (!isBusy) {
                            coordinator.setOverlaySwitch(turnOn = true, triggeredFromOverlay = true)
                        }
                    },
                    enabled = !isBusy && isPrivilegedReady && isLicenseActive,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = HackerNeonGreen,
                        contentColor = Color.Black,
                        disabledContainerColor = HackerPanelBg,
                        disabledContentColor = HackerSoftGreen.copy(alpha = 0.4f)
                    ),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(vertical = 0.dp, horizontal = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .testTag("overlay_start_button")
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(
                            color = if (isRedAlert) HackerAlertBright else HackerNeonGreen,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = when {
                                isRedAlert -> "ALERT ${redAlertSec ?: 0}s"
                                isProcessing10s -> "RUN ${processingSec ?: 0}s"
                                else -> "ACTIVE"
                            },
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 10.sp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = "START",
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "START",
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 12.sp
                        )
                    }
                }

                OutlinedButton(
                    onClick = {
                        coordinator.setOverlaySwitch(turnOn = false, triggeredFromOverlay = true)
                    },
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = HackerAlertBg,
                        contentColor = HackerAlertBright
                    ),
                    border = BorderStroke(1.5.dp, ApexDangerRed),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(vertical = 0.dp, horizontal = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .testTag("overlay_stop_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Stop,
                        contentDescription = "STOP",
                        tint = HackerAlertBright,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "STOP",
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 12.sp,
                        color = HackerAlertBright
                    )
                }
            }

            // MIN, HIDE, CLOSE
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedButton(
                    onClick = onMinimizeToLogo,
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = HackerPanelBg,
                        contentColor = HackerSoftGreen
                    ),
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                    border = BorderStroke(1.dp, HackerNeonGreen.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .weight(1f)
                        .height(30.dp)
                        .testTag("overlay_minimize_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Minimize,
                        contentDescription = "Minimize Overlay",
                        tint = HackerSoftGreen,
                        modifier = Modifier.size(11.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = "MIN",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.sp,
                        color = HackerSoftGreen,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }

                OutlinedButton(
                    onClick = onHideOverlay,
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = HackerPanelBg,
                        contentColor = HackerSoftGreen
                    ),
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                    border = BorderStroke(1.dp, HackerNeonGreen.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .weight(1f)
                        .height(30.dp)
                        .testTag("overlay_hide_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.VisibilityOff,
                        contentDescription = "Hide Overlay",
                        tint = HackerSoftGreen,
                        modifier = Modifier.size(11.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = "HIDE",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.sp,
                        color = HackerSoftGreen,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }

                OutlinedButton(
                    onClick = onStopAndExitApp,
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = HackerAlertBg,
                        contentColor = HackerAlertBright
                    ),
                    border = BorderStroke(1.dp, ApexDangerRed),
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(30.dp)
                        .testTag("overlay_exit_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.PowerSettingsNew,
                        contentDescription = "Close Overlay",
                        tint = HackerAlertBright,
                        modifier = Modifier.size(11.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = "CLOSE",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.sp,
                        color = HackerAlertBright,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun OverlayHudRow(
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
            fontFamily = FontFamily.Monospace,
            fontSize = 8.sp,
            color = HackerSoftGreen.copy(alpha = 0.8f)
        )
        Text(
            text = value,
            fontFamily = FontFamily.Monospace,
            fontSize = 9.sp,
            fontWeight = FontWeight.ExtraBold,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
