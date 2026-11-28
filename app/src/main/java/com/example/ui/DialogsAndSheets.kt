package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.InstalledPackageItem
import com.example.data.PendingConfirmationPrompt
import com.example.domain.ApexFileCoordinator
import com.example.ui.theme.ApexBorderDim
import com.example.ui.theme.ApexBorderGlow
import com.example.ui.theme.ApexCrimsonError
import com.example.ui.theme.ApexLightFrostedSurface

/**
 * Overwrite and Auto-Deletion confirmation dialog.
 */
@Composable
fun ApexConfirmationDialog(
    prompt: PendingConfirmationPrompt,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val isOverwrite = prompt is PendingConfirmationPrompt.ConfirmOverwrite
    val title = when (prompt) {
        is PendingConfirmationPrompt.ConfirmOverwrite -> "Confirm File Overwrite"
        is PendingConfirmationPrompt.ConfirmAutoDeleteOnOff -> "Confirm Auto-Removal on OFF"
        is PendingConfirmationPrompt.ConfirmManualDelete -> "Confirm Managed Copy Removal"
    }

    val bodyText = when (prompt) {
        is PendingConfirmationPrompt.ConfirmOverwrite ->
            "A file already exists at:\n${prompt.targetFilePath}\n\n" +
                "Existing file size: ${ApexFileCoordinator.formatBytes(prompt.existingSizeBytes)}\n\n" +
                "Do you want to overwrite this file via Shizuku?"
        is PendingConfirmationPrompt.ConfirmAutoDeleteOnOff ->
            "You turned the switch OFF with 'Auto-remove copied file on OFF' enabled.\n\n" +
                "Target: ${prompt.managedRecord.destinationFilePath}\n" +
                "Verified SHA-256: ${prompt.managedRecord.sha256Checksum.take(16)}…\n\n" +
                "Only this exact APEX-managed destination copy will be deleted. Your original source file is never touched."
        is PendingConfirmationPrompt.ConfirmManualDelete ->
            "Remove the verified destination file managed by APEX?\n\n" +
                "Target: ${prompt.managedRecord.destinationFilePath}\n" +
                "Verified SHA-256: ${prompt.managedRecord.sha256Checksum.take(16)}…"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ApexLightFrostedSurface,
        titleContentColor = Color.Black,
        textContentColor = Color.Black,
        icon = {
            Icon(
                imageVector = if (isOverwrite) Icons.Default.WarningAmber else Icons.Default.DeleteForever,
                contentDescription = null,
                tint = if (isOverwrite) Color.Black else ApexCrimsonError,
                modifier = Modifier.size(32.dp)
            )
        },
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = Color.Black
            )
        },
        text = {
            Text(
                text = bodyText,
                style = MaterialTheme.typography.bodySmall,
                color = Color.Black
            )
        },
        confirmButton = {
            OutlinedButton(
                onClick = onConfirm,
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = Color.Transparent,
                    contentColor = Color.Black
                ),
                border = BorderStroke(1.4.dp, if (isOverwrite) Color.Black else ApexCrimsonError),
                modifier = Modifier.testTag("dialog_confirm_button")
            ) {
                Text(
                    text = if (isOverwrite) "Overwrite File" else "Delete Managed Copy",
                    color = Color.Black,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                border = BorderStroke(1.dp, ApexBorderDim),
                modifier = Modifier.testTag("dialog_cancel_button")
            ) {
                Text(if (isOverwrite) "Cancel" else "Keep File", color = Color.Black)
            }
        }
    )
}

/**
 * Modal bottom sheet allowing the user to pick an installed package and populate its
 * `/storage/emulated/0/Android/data/<package>/files/` or `/Android/obb/<package>/` path.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InstalledPackagePickerSheet(
    packages: List<InstalledPackageItem>,
    onSelectPath: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var searchQuery by remember { mutableStateOf("") }

    val filtered = remember(packages, searchQuery) {
        if (searchQuery.isBlank()) {
            packages
        } else {
            val q = searchQuery.trim().lowercase()
            packages.filter {
                it.appLabel.lowercase().contains(q) || it.packageName.lowercase().contains(q)
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ApexLightFrostedSurface,
        contentColor = Color.Black
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Android,
                        contentDescription = null,
                        tint = Color.Black
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "PICK INSTALLED APP TARGET PATH",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.Black,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close Package Picker",
                        tint = Color.Black
                    )
                }
            }

            Text(
                text = "Select an installed package to populate its Android/data or Android/obb directory:",
                style = MaterialTheme.typography.bodySmall,
                color = Color.Black
            )

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Filter by app name or package ID...", color = Color.Black.copy(alpha = 0.55f)) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                        tint = Color.Black
                    )
                },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color.Black,
                    unfocusedBorderColor = ApexBorderDim,
                    focusedTextColor = Color.Black,
                    unfocusedTextColor = Color.Black,
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    cursorColor = Color.Black
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("package_search_input")
            )

            Spacer(modifier = Modifier.height(10.dp))

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 240.dp, max = 440.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filtered, key = { it.packageName }) { item ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.Transparent)
                            .border(1.dp, ApexBorderDim, RoundedCornerShape(8.dp))
                            .clickable { onSelectPath(item.suggestedFilesPath) }
                            .padding(12.dp)
                    ) {
                        Text(
                            text = item.appLabel,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.Black,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = item.packageName,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.Black
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onSelectPath(item.suggestedFilesPath) },
                                border = BorderStroke(1.dp, ApexBorderDim),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = "/Android/data/…/files/",
                                    color = Color.Black,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            OutlinedButton(
                                onClick = { onSelectPath(item.suggestedObbPath) },
                                border = BorderStroke(1.dp, ApexBorderDim),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = "/Android/obb/…/",
                                    color = Color.Black,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

/**
 * Interactive Shizuku Setup & README Guide Bottom Sheet explaining installation,
 * Wireless Debugging / ADB start, authorization, and verification steps.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShizukuSetupReadmeSheet(
    onOpenShizukuApp: () -> Unit,
    onRequestShizukuAuth: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ApexLightFrostedSurface,
        contentColor = Color.Black
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Terminal,
                        contentDescription = null,
                        tint = Color.Black
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "SHIZUKU SETUP & OPERATIONS GUIDE",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.Black,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close Guide",
                        tint = Color.Black
                    )
                }
            }

            GuideStepCard(
                stepNumber = "01",
                title = "Install Official Shizuku Manager",
                description = "Install the official Shizuku app (moe.shizuku.privileged.api) from Google Play or GitHub Releases. Shizuku provides an authorized Binder bridge to Android's system/ADB shell process without requiring unrestricted root."
            )

            GuideStepCard(
                stepNumber = "02",
                title = "Start the Shizuku Service",
                description = "• Android 11+ (Wireless Debugging — No PC Needed):\n" +
                    "  1. Enable Developer Options & Wireless Debugging in Android Settings.\n" +
                    "  2. Open Shizuku -> tap 'Pairing' -> enter the 6-digit Wi-Fi pairing code.\n" +
                    "  3. Return to Shizuku and tap 'Start'.\n\n" +
                    "• Via PC ADB (All Android Versions):\n" +
                    "  Run: adb shell sh /sdcard/Android/data/moe.shizuku.privileged.api/start.sh\n\n" +
                    "• Rooted Devices:\n" +
                    "  In Shizuku, select 'Start (for rooted devices)' and grant superuser access."
            )

            GuideStepCard(
                stepNumber = "03",
                title = "Authorize APEX File Manager",
                description = "Once Shizuku is running, tap 'Connect Shizuku' on the APEX dashboard and select 'Allow all the time' in the Shizuku permission dialog. APEX binds a dedicated privileged UserService (IApexPrivilegedService) to inspect paths, copy via ParcelFileDescriptor, and verify SHA-256 checksums."
            )

            GuideStepCard(
                stepNumber = "04",
                title = "Safe File Copy & Floating Switch Rules",
                description = "• Switch ON: Validates source file, destination path, and Shizuku access; copies the file into the target path; verifies final byte size & SHA-256 hash.\n" +
                    "• Switch OFF: Stops any active copy. If 'Auto-remove copied file on OFF' is enabled, APEX checks that the file on disk matches the exact path, byte size, and SHA-256 created by APEX before deleting it. Original source files are NEVER deleted."
            )

            HorizontalDivider(color = ApexBorderDim)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenShizukuApp,
                    border = BorderStroke(1.dp, ApexBorderDim),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Open Shizuku App", color = Color.Black)
                }
                OutlinedButton(
                    onClick = {
                        onRequestShizukuAuth()
                        onDismiss()
                    },
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = Color.Transparent,
                        contentColor = Color.Black
                    ),
                    border = BorderStroke(1.4.dp, Color.Black),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = Color.Black,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Authorize Now", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun GuideStepCard(
    stepNumber: String,
    title: String,
    description: String
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(Color.Transparent)
            .border(1.dp, ApexBorderGlow.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color.Transparent)
                    .border(1.dp, ApexBorderDim, RoundedCornerShape(4.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "STEP $stepNumber",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.Black,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = Color.Black,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = description,
            style = MaterialTheme.typography.bodySmall,
            color = Color.Black
        )
    }
}
