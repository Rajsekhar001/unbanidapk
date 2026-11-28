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
            color = ApexChampagneGold,
            fontWeight = FontWeight.ExtraBold
        )

        OutlinedTextField(
            value = noteInput,
            onValueChange = { noteInput = it },
            label = { Text("Optional Admin Note for Status Updates") },
            placeholder = { Text("e.g. Verified in queue / Invalid UID") },
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = ApexPrimaryEmerald,
                unfocusedBorderColor = ApexBorder,
                focusedTextColor = ApexTextPrimary,
                unfocusedTextColor = ApexTextPrimary,
                focusedContainerColor = ApexMainBg,
                unfocusedContainerColor = ApexMainBg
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
                    label = { Text(mode, fontSize = 11.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ApexPrimaryEmerald,
                        selectedLabelColor = ApexMainBg,
                        containerColor = ApexElevatedBg,
                        labelColor = ApexTextPrimary
                    )
                )
            }
        }

        if (filtered.isEmpty()) {
            Surface(
                color = ApexElevatedBg,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, ApexBorder, RoundedCornerShape(12.dp))
            ) {
                Text(
                    text = "No UID requests match filter '$filterStatus'.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ApexTextSecondary,
                    modifier = Modifier.padding(14.dp)
                )
            }
        } else {
            filtered.forEach { req ->
                val accent = when (req.statusEnum) {
                    UidRequestStatus.PENDING -> ApexLuxuryGold
                    UidRequestStatus.PROCESSING -> ApexCyanAccent
                    UidRequestStatus.COMPLETED -> ApexPrimaryEmerald
                    UidRequestStatus.REJECTED -> ApexDangerRed
                }

                Surface(
                    color = ApexCardBg,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, accent.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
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
                                color = ApexTextPrimary,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = req.statusEnum.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                color = accent,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                        Text(
                            text = "Device: ${req.deviceId.take(14)} • Req: ${req.requestId}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ApexTextSecondary
                        )
                        Text(
                            text = "Submitted: ${AdminConfig.formatTimestampDate(req.createdAtMillis)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ApexTextMuted
                        )
                        if (req.note.isNotBlank()) {
                            Text(
                                text = "Note: ${req.note}",
                                style = MaterialTheme.typography.bodySmall,
                                color = ApexChampagneGold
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
                                val btnColor = when (target) {
                                    UidRequestStatus.PENDING -> ApexLuxuryGold
                                    UidRequestStatus.PROCESSING -> ApexCyanAccent
                                    UidRequestStatus.COMPLETED -> ApexPrimaryEmerald
                                    UidRequestStatus.REJECTED -> ApexDangerRed
                                }
                                if (isCurrent) {
                                    Button(
                                        onClick = {},
                                        enabled = false,
                                        colors = ButtonDefaults.buttonColors(
                                            disabledContainerColor = btnColor.copy(alpha = 0.25f),
                                            disabledContentColor = btnColor
                                        ),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                        modifier = Modifier.height(40.dp)
                                    ) {
                                        Text(target.label, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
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
                                        border = BorderStroke(1.dp, btnColor),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                        modifier = Modifier
                                            .height(40.dp)
                                            .testTag("uid_status_btn_${req.requestId}_${target.name.lowercase()}")
                                    ) {
                                        Text(
                                            text = target.label,
                                            color = btnColor,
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
            color = ApexChampagneGold,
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
                    label = { Text(label, fontSize = 11.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ApexChampagneGold,
                        selectedLabelColor = ApexMainBg,
                        containerColor = ApexElevatedBg,
                        labelColor = ApexTextPrimary
                    )
                )
            }
        }

        if (logSourceFilter == "SECURITY") {
            if (securityLogs.isEmpty()) {
                Text(
                    text = "No security audit events recorded yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ApexTextMuted
                )
            } else {
                securityLogs.take(40).forEach { log ->
                    val severityColor = when (log.severity.uppercase()) {
                        "CRITICAL" -> ApexDangerRed
                        "WARNING" -> ApexLuxuryGold
                        else -> ApexPrimaryEmerald
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(ApexMainBg)
                            .border(1.dp, severityColor.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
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
                                color = severityColor,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = AdminConfig.formatTimestampDate(log.timestampMillis),
                                style = MaterialTheme.typography.labelSmall,
                                color = ApexTextMuted
                            )
                        }
                        Text(
                            text = log.summary,
                            style = MaterialTheme.typography.bodySmall,
                            color = ApexTextPrimary
                        )
                        if (log.deviceId.isNotBlank()) {
                            Text(
                                text = "Device: ${log.deviceId.take(16)}",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                color = ApexCyanAccent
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
                    color = ApexTextMuted
                )
            } else {
                cloudLogs.take(40).forEach { log ->
                    val isErr = log.status.equals("ERROR", ignoreCase = true) ||
                        log.status.equals("FAILED", ignoreCase = true)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(ApexMainBg)
                            .border(1.dp, ApexGoldBorder.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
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
                                color = if (isErr) ApexDangerRed else ApexPrimaryEmerald,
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
                                color = ApexDangerRed
                            )
                        }
                    }
                }
            }
        }
    }
}
