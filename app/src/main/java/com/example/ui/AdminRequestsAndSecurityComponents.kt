package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.cloud.AdminConfig
import com.example.cloud.UidRequestStatus
import com.example.ui.theme.ApexBorder
import com.example.ui.theme.ApexCardBg
import com.example.ui.theme.ApexChampagneGold
import com.example.ui.theme.ApexCyanAccent
import com.example.ui.theme.ApexDangerRed
import com.example.ui.theme.ApexElevatedBg
import com.example.ui.theme.ApexGoldBorder
import com.example.ui.theme.ApexLuxuryGold
import com.example.ui.theme.ApexMainBg
import com.example.ui.theme.ApexPrimaryEmerald
import com.example.ui.theme.ApexTextMuted
import com.example.ui.theme.ApexTextPrimary
import com.example.ui.theme.ApexTextSecondary

@Composable
fun AdminUidRequestsSection(
    viewModel: ApexViewModel,
    isBusy: Boolean
) {
    val requests by viewModel.allUidRequests.collectAsStateWithLifecycle()
    var filterStatus by rememberSaveable { mutableStateOf("ALL") }
    var noteInput by rememberSaveable { mutableStateOf("") }

    val filtered = remember(requests, filterStatus) {
        if (filterStatus == "ALL") requests
        else requests.filter { it.status.equals(filterStatus, ignoreCase = true) }
    }

    Column(
        modifier = Modifier.testTag("admin_uid_requests_section"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "UID REQUEST MANAGEMENT (${filtered.size})",
            style = MaterialTheme.typography.titleSmall,
            color = Color.Black,
            fontWeight = FontWeight.ExtraBold
        )

        OutlinedTextField(
            value = noteInput,
            onValueChange = { noteInput = it },
            label = { Text("Optional Admin Note for Status Updates") },
            placeholder = { Text("e.g. Verified in queue / Invalid UID") },
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Color.Black,
                unfocusedBorderColor = Color.Black.copy(alpha = 0.45f),
                focusedTextColor = Color.Black,
                unfocusedTextColor = Color.Black,
                focusedLabelColor = Color.Black,
                unfocusedLabelColor = Color.Black.copy(alpha = 0.72f),
                focusedContainerColor = Color.Transparent,
                unfocusedContainerColor = Color.Transparent
            ),
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf("ALL", "PENDING", "PROCESSING", "COMPLETED", "REJECTED").forEach { mode ->
                FilterChip(
                    selected = filterStatus == mode,
                    onClick = { filterStatus = mode },
                    label = { Text(mode, fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = filterStatus == mode,
                        borderColor = Color.Black.copy(alpha = 0.45f),
                        selectedBorderColor = Color.Black
                    ),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = Color.Black.copy(alpha = 0.14f),
                        selectedLabelColor = Color.Black,
                        containerColor = Color.Transparent,
                        labelColor = Color.Black
                    )
                )
            }
        }

        if (filtered.isEmpty()) {
            Surface(
                color = Color.Transparent,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, Color.Black.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
            ) {
                Text(
                    text = "No UID requests match filter '$filterStatus'.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.Black.copy(alpha = 0.8f),
                    modifier = Modifier.padding(14.dp)
                )
            }
        } else {
            filtered.forEach { req ->
                val isRejected = req.statusEnum == UidRequestStatus.REJECTED
                val borderAccent = if (isRejected) ApexDangerRed else Color.Black.copy(alpha = 0.6f)

                Surface(
                    color = Color.Transparent,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, borderAccent, RoundedCornerShape(14.dp))
                        .testTag("admin_uid_card_${req.requestId}")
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
                                text = "UID: ${req.uid}",
                                style = MaterialTheme.typography.titleSmall,
                                fontFamily = FontFamily.Monospace,
                                color = Color.Black,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = req.statusEnum.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                color = if (isRejected) ApexDangerRed else Color.Black,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                        Text(
                            text = "Device: ${req.deviceId.take(14)} • Req: ${req.requestId}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.Black.copy(alpha = 0.8f)
                        )
                        Text(
                            text = "Submitted: ${AdminConfig.formatTimestampDate(req.createdAtMillis)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.Black.copy(alpha = 0.72f)
                        )
                        if (req.note.isNotBlank()) {
                            Text(
                                text = "Note: ${req.note}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.Black,
                                fontWeight = FontWeight.Medium
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            UidRequestStatus.entries.forEach { target ->
                                val isCurrent = req.statusEnum == target
                                val btnBorderColor = if (target == UidRequestStatus.REJECTED) {
                                    ApexDangerRed
                                } else {
                                    Color.Black
                                }
                                if (isCurrent) {
                                    OutlinedButton(
                                        onClick = {},
                                        enabled = false,
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            containerColor = Color.Black.copy(alpha = 0.10f),
                                            disabledContainerColor = Color.Black.copy(alpha = 0.10f),
                                            disabledContentColor = Color.Black
                                        ),
                                        border = BorderStroke(1.5.dp, btnBorderColor),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                        modifier = Modifier.height(40.dp)
                                    ) {
                                        Text(
                                            text = target.label,
                                            color = if (target == UidRequestStatus.REJECTED) ApexDangerRed else Color.Black,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                    }
                                } else {
                                    OutlinedButton(
                                        onClick = {
                                            viewModel.updateAdminUidRequestStatus(
                                                requestId = req.requestId,
                                                status = target,
                                                note = noteInput.trim()
                                            )
                                        },
                                        enabled = !isBusy,
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            containerColor = Color.Transparent,
                                            contentColor = Color.Black
                                        ),
                                        border = BorderStroke(
                                            1.dp,
                                            if (target == UidRequestStatus.REJECTED) ApexDangerRed else Color.Black.copy(alpha = 0.6f)
                                        ),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                        modifier = Modifier
                                            .height(40.dp)
                                            .testTag("uid_status_btn_${req.requestId}_${target.name.lowercase()}")
                                    ) {
                                        Text(
                                            text = target.label,
                                            color = if (target == UidRequestStatus.REJECTED) ApexDangerRed else Color.Black,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AdminSecurityLogsSection(
    viewModel: ApexViewModel
) {
    val securityLogs by viewModel.securityLogs.collectAsStateWithLifecycle()
    val cloudLogs by viewModel.cloudLogs.collectAsStateWithLifecycle()
    var logSourceFilter by rememberSaveable { mutableStateOf("SECURITY") }

    Column(
        modifier = Modifier.testTag("admin_security_logs_section"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "SECURITY & DEPLOYMENT AUDIT LOGS",
            style = MaterialTheme.typography.titleSmall,
            color = Color.Black,
            fontWeight = FontWeight.ExtraBold
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("SECURITY" to "Security (${securityLogs.size})", "DEPLOYMENT" to "Deployments (${cloudLogs.size})").forEach { (key, label) ->
                FilterChip(
                    selected = logSourceFilter == key,
                    onClick = { logSourceFilter = key },
                    label = { Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = logSourceFilter == key,
                        borderColor = Color.Black.copy(alpha = 0.45f),
                        selectedBorderColor = Color.Black
                    ),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = Color.Black.copy(alpha = 0.14f),
                        selectedLabelColor = Color.Black,
                        containerColor = Color.Transparent,
                        labelColor = Color.Black
                    )
                )
            }
        }

        if (logSourceFilter == "SECURITY") {
            if (securityLogs.isEmpty()) {
                Text(
                    text = "No security audit events recorded yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.Black.copy(alpha = 0.72f)
                )
            } else {
                securityLogs.take(40).forEach { log ->
                    val isCritical = log.severity.equals("CRITICAL", ignoreCase = true)
                    val borderStrokeColor = if (isCritical) ApexDangerRed else Color.Black.copy(alpha = 0.45f)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.Transparent)
                            .border(1.dp, borderStrokeColor, RoundedCornerShape(10.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "[${log.severity}] ${log.eventType}",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                color = if (isCritical) ApexDangerRed else Color.Black,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = AdminConfig.formatTimestampDate(log.timestampMillis),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.Black.copy(alpha = 0.72f)
                            )
                        }
                        Text(
                            text = log.summary,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.Black
                        )
                        if (log.deviceId.isNotBlank()) {
                            Text(
                                text = "Device: ${log.deviceId.take(16)}",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                color = Color.Black.copy(alpha = 0.8f)
                            )
                        }
                    }
                }
            }
        } else {
            if (cloudLogs.isEmpty()) {
                Text(
                    text = "No cloud deployment logs recorded yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.Black.copy(alpha = 0.72f)
                )
            } else {
                cloudLogs.take(40).forEach { log ->
                    val isErr = log.status.equals("ERROR", ignoreCase = true) ||
                        log.status.equals("FAILED", ignoreCase = true)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.Transparent)
                            .border(
                                1.dp,
                                if (isErr) ApexDangerRed.copy(alpha = 0.7f) else Color.Black.copy(alpha = 0.45f),
                                RoundedCornerShape(10.dp)
                            )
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
                                color = if (isErr) ApexDangerRed else Color.Black,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = AdminConfig.formatTimestampDate(log.timestampMillis),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.Black.copy(alpha = 0.72f)
                            )
                        }
                        Text(
                            text = "Device: ${log.deviceId.take(14)} • Key: ${log.licenseId.ifBlank { "—" }}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.Black.copy(alpha = 0.8f)
                        )
                        if (log.errorMessage.isNotBlank()) {
                            Text(
                                text = log.errorMessage,
                                style = MaterialTheme.typography.labelSmall,
                                color = ApexDangerRed
                            )
                        }
                    }
                }
            }
        }
    }
}
