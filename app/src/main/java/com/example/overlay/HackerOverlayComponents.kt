package com.example.overlay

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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Minimize
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.TerminalSessionStatus
import com.example.domain.ApexFileCoordinator
import com.example.ui.theme.ApexCyanAccent
import com.example.ui.theme.ApexDangerRed
import kotlinx.coroutines.delay

private val HackerBgTop = Color(0xFF031207)
private val HackerBgMid = Color(0xFF061E0D)
private val HackerBgBottom = Color(0xFF020B05)
private val HackerPanelBg = Color(0xFF092412)
private val HackerNeonGreen = Color(0xFF00FF66)
private val HackerSoftGreen = Color(0xFF9EFFBE)
private val HackerAlertBg = Color(0xFF28080A)
private val HackerAlertBright = Color(0xFFFF5E66)

private val shortCodeSnippets = listOf(
    "> 0x7F_UID_HOOK [OK]" to "> AES256_PATCH_SYNC...",
    "> 0x9A_BYPASS_LOCK" to "> KERNEL_STREAM_OK...",
    "> 0xC4_HASH_VERIFY" to "> SHIZUKU_IPC_READY...",
    "> 0xE1_CLEAN_TRACE" to "> FINALIZING_UNBAN..."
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
            .size(48.dp)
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
                .padding(3.dp)
                .size(9.dp)
                .clip(CircleShape)
                .background(if (isSwitchOn) HackerNeonGreen else ApexCyanAccent)
                .border(1.2.dp, HackerBgTop, CircleShape)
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
    val terminalStatus by coordinator.terminalSessionStatus.collectAsState()
    val processingSec by coordinator.processingSecondsRemaining.collectAsState()
    val redAlertSec by coordinator.redAlertSecondsRemaining.collectAsState()
    val countdownSec by coordinator.countdownSecondsRemaining.collectAsState()

    val isCoordinatorSuccess = terminalStatus == TerminalSessionStatus.OPEN_ID_SUCCESS ||
        terminalStatus == TerminalSessionStatus.DEPLOYMENT_SUCCESS

    // Local fallback timer so the compact floating window always counts down and completes cleanly
    var localTimerSec by remember { mutableIntStateOf(15) }

    LaunchedEffect(Unit) {
        if (!isCoordinatorSuccess &&
            terminalStatus != TerminalSessionStatus.PROCESSING_10S &&
            terminalStatus != TerminalSessionStatus.RED_ALERT_COUNTDOWN
        ) {
            coordinator.setOverlaySwitch(turnOn = true, triggeredFromOverlay = true)
        }
        while (localTimerSec > 0) {
            delay(1000L)
            localTimerSec -= 1
        }
    }

    val activeRemainingSec = when {
        isCoordinatorSuccess -> 0
        processingSec != null -> (processingSec ?: 0) + 5
        redAlertSec != null -> redAlertSec ?: 0
        countdownSec != null -> countdownSec ?: 0
        else -> localTimerSec
    }.coerceAtLeast(0)

    val isUnbanComplete = isCoordinatorSuccess || activeRemainingSec == 0

    val infiniteTransition = rememberInfiniteTransition(label = "CompactHackerOverlayAnim")
    val scanProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "CompactScanBeam"
    )

    val snippetIndex = ((15 - activeRemainingSec.coerceIn(0, 15)) % shortCodeSnippets.size)
        .coerceIn(0, shortCodeSnippets.lastIndex)
    val (codeLine1, codeLine2) = shortCodeSnippets[snippetIndex]
    val timerProgress = ((15 - activeRemainingSec.coerceIn(0, 15)) / 15f).coerceIn(0.08f, 1f)

    Box(
        modifier = Modifier
            .width(206.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(HackerBgTop, HackerBgMid, HackerBgBottom)
                )
            )
            .border(
                width = 1.5.dp,
                color = HackerNeonGreen,
                shape = RoundedCornerShape(12.dp)
            )
            .testTag("floating_overlay_card")
    ) {
        // Subtle green matrix grid background
        Canvas(modifier = Modifier.matchParentSize()) {
            val step = 16.dp.toPx()
            val gridColor = HackerNeonGreen.copy(alpha = 0.09f)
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
                        HackerNeonGreen.copy(alpha = 0.14f),
                        Color.Transparent
                    ),
                    startY = (scanY - 16f).coerceAtLeast(0f),
                    endY = scanY + 16f
                ),
                topLeft = Offset(0f, (scanY - 16f).coerceAtLeast(0f)),
                size = androidx.compose.ui.geometry.Size(size.width, 32f)
            )
        }

        Column(
            modifier = Modifier.padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // 1. Compact Draggable Top Bar (Logo + Title + Live Timer Badge)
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        painter = painterResource(id = R.drawable.apex_vip_logo),
                        contentDescription = "APEX Logo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .border(1.dp, HackerNeonGreen, CircleShape)
                            .clickable { onMinimizeToLogo() }
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "APEX X DX BOSS",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        color = HackerNeonGreen,
                        fontWeight = FontWeight.ExtraBold
                    )
                }

                Text(
                    text = if (isUnbanComplete) {
                        "00:00s"
                    } else {
                        "00:${activeRemainingSec.toString().padStart(2, '0')}s"
                    },
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    color = HackerNeonGreen,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.testTag("overlay_timer_text")
                )
            }

            // 2. Timer + Short Code OR Final Unban Complete Message
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(HackerPanelBg)
                    .border(1.dp, HackerNeonGreen.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 7.dp)
                    .testTag(
                        if (isUnbanComplete) {
                            "overlay_open_id_success_banner"
                        } else {
                            "overlay_processing_10s_banner"
                        }
                    ),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (!isUnbanComplete) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "TIMER",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.sp,
                            color = HackerSoftGreen,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${activeRemainingSec}s",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            color = HackerNeonGreen,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    LinearProgressIndicator(
                        progress = { timerProgress },
                        color = HackerNeonGreen,
                        trackColor = HackerNeonGreen.copy(alpha = 0.2f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                    )
                    Text(
                        text = codeLine1,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 8.5.sp,
                        color = HackerNeonGreen,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = codeLine2,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 8.5.sp,
                        color = HackerSoftGreen,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else {
                    Text(
                        text = "> 0x00_PATCH_OK [100%]",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 8.sp,
                        color = HackerSoftGreen,
                        maxLines = 1
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = "Unban Complete",
                            tint = HackerNeonGreen,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "UNBAN SUCCESSFUL COMPLETE",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = HackerNeonGreen
                        )
                    }
                    Text(
                        text = "OPEN YOUR GAME ID",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // 3. Bottom Action Row: ONLY MIN, HIDE, STOP
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                OutlinedButton(
                    onClick = onMinimizeToLogo,
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = HackerPanelBg,
                        contentColor = HackerSoftGreen
                    ),
                    contentPadding = PaddingValues(horizontal = 2.dp, vertical = 0.dp),
                    border = BorderStroke(1.dp, HackerNeonGreen.copy(alpha = 0.7f)),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(28.dp)
                        .testTag("overlay_minimize_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Minimize,
                        contentDescription = "MIN",
                        tint = HackerSoftGreen,
                        modifier = Modifier.size(10.dp)
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    Text(
                        text = "MIN",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 8.5.sp,
                        color = HackerSoftGreen,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1
                    )
                }

                OutlinedButton(
                    onClick = onHideOverlay,
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = HackerPanelBg,
                        contentColor = HackerSoftGreen
                    ),
                    contentPadding = PaddingValues(horizontal = 2.dp, vertical = 0.dp),
                    border = BorderStroke(1.dp, HackerNeonGreen.copy(alpha = 0.7f)),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(28.dp)
                        .testTag("overlay_hide_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.VisibilityOff,
                        contentDescription = "HIDE",
                        tint = HackerSoftGreen,
                        modifier = Modifier.size(10.dp)
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    Text(
                        text = "HIDE",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 8.5.sp,
                        color = HackerSoftGreen,
                        fontWeight = FontWeight.ExtraBold,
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
                    contentPadding = PaddingValues(horizontal = 2.dp, vertical = 0.dp),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(28.dp)
                        .testTag("overlay_stop_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Stop,
                        contentDescription = "STOP",
                        tint = HackerAlertBright,
                        modifier = Modifier.size(10.dp)
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    Text(
                        text = "STOP",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 8.5.sp,
                        color = HackerAlertBright,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
