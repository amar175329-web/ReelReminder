package com.reelreminder.app.ui.settings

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.reelreminder.app.cloud.CloudBackupStatus
import com.reelreminder.app.cloud.CloudRestorePreview
import com.reelreminder.app.cloud.DriveBackupFile
import com.reelreminder.app.ui.theme.DarkB2
import com.reelreminder.app.ui.theme.DarkEdge
import com.reelreminder.app.ui.theme.DarkInk
import com.reelreminder.app.ui.theme.DarkMute
import com.reelreminder.app.ui.theme.LightInk
import com.reelreminder.app.ui.theme.LightMute
import com.reelreminder.app.ui.theme.LocalAppDarkTheme
import com.reelreminder.app.ui.theme.TealDark
import com.reelreminder.app.ui.theme.TealPrimary
import com.reelreminder.app.util.RestoreMode
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun CloudBackupDialog(
    status: CloudBackupStatus,
    busy: Boolean,
    versions: List<DriveBackupFile>,
    showingVersions: Boolean,
    versionsLoadFailed: Boolean = false,
    restorePreview: CloudRestorePreview?,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    onToggleAutoBackup: (Boolean) -> Unit,
    onBackupNow: () -> Unit,
    onLoadVersions: () -> Unit,
    onSelectVersionForPreview: (DriveBackupFile, RestoreMode) -> Unit,
    onConfirmRestore: (CloudRestorePreview, RestoreMode) -> Unit,
    onDismissPreview: () -> Unit,
    onDeleteCloudBackup: () -> Unit,
    onDismiss: () -> Unit
) {
    val isDark = LocalAppDarkTheme.current
    val dialogBg = if (isDark) DarkB2 else Color.White
    val inkColor = if (isDark) DarkInk else LightInk
    val muteColor = if (isDark) DarkMute else LightMute
    val accentInk = if (isDark) TealPrimary else TealDark
    val errorInk = if (isDark) Color(0xFFFF8A80) else Color(0xFFC62828)

    var confirmDeleteCloud by remember { mutableStateOf(false) }
    var confirmDisconnect by remember { mutableStateOf(false) }
    var selectedRestoreMode by remember(restorePreview?.file?.id) {
        mutableStateOf(restorePreview?.preview?.mode ?: RestoreMode.MERGE)
    }

    if (restorePreview != null) {
        AlertDialog(
            onDismissRequest = onDismissPreview,
            containerColor = dialogBg,
            titleContentColor = inkColor,
            textContentColor = inkColor,
            title = { Text("Restore preview", fontWeight = FontWeight.ExtraBold) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Backup from ${formatBackupTime(restorePreview.backupExportedAt)}",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = muteColor
                    )
                    Text(
                        text = "Contains ${restorePreview.totalReelsInBackup} reel(s), " +
                            "${restorePreview.totalCategoriesInBackup} collection(s), " +
                            "${restorePreview.preview.coversIncluded} cover(s).",
                        fontSize = 13.sp,
                        color = inkColor
                    )
                    HorizontalDivider()
                    Text("Restore mode", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Column(modifier = Modifier.selectableGroup()) {
                        RestoreMode.entries.forEach { mode ->
                            val label = when (mode) {
                                RestoreMode.MERGE -> "Merge (keep local items, add missing)"
                                RestoreMode.REPLACE -> "Replace local library with this backup"
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .selectable(
                                        selected = selectedRestoreMode == mode,
                                        role = Role.RadioButton,
                                        onClick = {
                                            selectedRestoreMode = mode
                                            onSelectVersionForPreview(restorePreview.file, mode)
                                        }
                                    )
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = selectedRestoreMode == mode,
                                    onClick = null
                                )
                                Text(label, fontSize = 13.sp, color = inkColor, modifier = Modifier.padding(start = 8.dp))
                            }
                        }
                    }
                    HorizontalDivider()
                    val p = restorePreview.preview
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isDark) Color(0x1FFFFFFF) else Color(0xFFEDF6F5))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("Collections to add: ${p.categoriesToAdd}", fontSize = 12.sp, color = inkColor)
                        Text("Reels to add: ${p.reelsToAdd}", fontSize = 12.sp, color = inkColor)
                        Text("Reels to update: ${p.reelsToUpdate}", fontSize = 12.sp, color = inkColor)
                        if (p.reelsToRemove > 0 || p.categoriesToRemove > 0) {
                            Text(
                                text = "Local items removed: ${p.reelsToRemove} reel(s), ${p.categoriesToRemove} collection(s)",
                                fontSize = 12.sp,
                                color = errorInk,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Text(
                            text = "Duplicates skipped: ${p.duplicatesSkipped}",
                            fontSize = 12.sp,
                            color = muteColor
                        )
                        Text(
                            text = "Deleted items kept deleted: ${p.deletedSkipped}",
                            fontSize = 12.sp,
                            color = muteColor
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !busy,
                    onClick = { onConfirmRestore(restorePreview, selectedRestoreMode) },
                    colors = ButtonDefaults.buttonColors(containerColor = TealDark, contentColor = Color.White)
                ) {
                    Text(if (selectedRestoreMode == RestoreMode.REPLACE) "Replace & restore" else "Merge & restore")
                }
            },
            dismissButton = {
                TextButton(enabled = !busy, onClick = onDismissPreview) {
                    Text("Cancel", color = accentInk)
                }
            }
        )
        return
    }

    if (confirmDeleteCloud) {
        AlertDialog(
            onDismissRequest = { confirmDeleteCloud = false },
            containerColor = dialogBg,
            titleContentColor = inkColor,
            textContentColor = inkColor,
            title = { Text("Delete cloud backup?", fontWeight = FontWeight.ExtraBold) },
            text = {
                Text("This permanently deletes all backup versions stored in your Google Drive appDataFolder. Your local reels stay on this phone.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDeleteCloud = false
                        onDeleteCloudBackup()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = errorInk)
                ) {
                    Text("Delete cloud backup", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteCloud = false }) {
                    Text("Cancel", color = accentInk)
                }
            }
        )
        return
    }

    if (confirmDisconnect) {
        AlertDialog(
            onDismissRequest = { confirmDisconnect = false },
            containerColor = dialogBg,
            titleContentColor = inkColor,
            textContentColor = inkColor,
            title = { Text("Disconnect Google Drive?", fontWeight = FontWeight.ExtraBold) },
            text = {
                Text("Stops automatic cloud backups and revokes ReelReminder's access token. Your local reels and existing cloud backups remain safe unless you delete them.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDisconnect = false
                        onDisconnect()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = errorInk)
                ) {
                    Text("Disconnect", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDisconnect = false }) {
                    Text("Cancel", color = accentInk)
                }
            }
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = dialogBg,
        titleContentColor = inkColor,
        textContentColor = inkColor,
        title = { Text("Private cloud backup", fontWeight = FontWeight.ExtraBold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Uses the hidden appDataFolder inside your own Google Drive (scope: drive.appdata). No developer server, no public links, no access to your other Drive files. Note: per Google Drive rules, uninstalling this app deletes appDataFolder — keep a local JSON export before uninstalling.",
                    fontSize = 12.sp,
                    color = muteColor,
                    lineHeight = 17.sp
                )

                // Status summary box
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (isDark) Color(0x1FFFFFFF) else Color(0xFFEDF6F5))
                        .border(1.dp, if (isDark) DarkEdge else Color(0xFFCFE3E1), RoundedCornerShape(14.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = if (status.connected) "Status: Connected to Google Drive" else "Status: Not connected",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (status.connected) accentInk else inkColor
                    )
                    Text(
                        text = if (status.lastBackupAt > 0L) {
                            "Last backup: ${formatBackupTime(status.lastBackupAt)}"
                        } else {
                            "Last backup: Never"
                        },
                        fontSize = 12.sp,
                        color = muteColor
                    )
                    Text(
                        text = "Versions kept: ${status.versionCount} / 5 (with covers)",
                        fontSize = 12.sp,
                        color = muteColor
                    )
                    if (!status.lastError.isNullOrBlank()) {
                        Text(
                            text = status.lastError,
                            fontSize = 12.sp,
                            color = errorInk,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                if (busy) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), color = accentInk, strokeWidth = 2.dp)
                        Spacer(Modifier.size(8.dp))
                        Text("Working…", fontSize = 13.sp, color = muteColor)
                    }
                }

                if (!status.connected) {
                    Button(
                        enabled = !busy,
                        onClick = onConnect,
                        colors = ButtonDefaults.buttonColors(containerColor = TealDark, contentColor = Color.White),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Connect Google Drive", fontWeight = FontWeight.Bold)
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Auto backup after changes", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = inkColor)
                            Text("Runs in background when online (WorkManager)", fontSize = 11.sp, color = muteColor)
                        }
                        Switch(
                            checked = status.autoBackupEnabled,
                            onCheckedChange = onToggleAutoBackup,
                            enabled = !busy
                        )
                    }

                    Button(
                        enabled = !busy,
                        onClick = onBackupNow,
                        colors = ButtonDefaults.buttonColors(containerColor = TealDark, contentColor = Color.White),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Back up now", fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        enabled = !busy,
                        onClick = onLoadVersions,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Restore from backup", color = inkColor, fontWeight = FontWeight.SemiBold)
                    }

                    if (showingVersions) {
                        HorizontalDivider()
                        if (versionsLoadFailed) {
                            Text(
                                text = "Could not load backup versions. Check connection or tap Connect again.",
                                fontSize = 12.sp,
                                color = errorInk,
                                fontWeight = FontWeight.Medium
                            )
                        } else if (versions.isEmpty()) {
                            Text("No cloud backup versions found yet.", fontSize = 12.sp, color = muteColor)
                        } else {
                            Text("Choose a version to preview:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = inkColor)
                            versions.forEach { file ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable(enabled = !busy, role = Role.Button) {
                                            onSelectVersionForPreview(file, RestoreMode.MERGE)
                                        }
                                        .border(1.dp, if (isDark) DarkEdge else Color(0xFFCFE3E1), RoundedCornerShape(10.dp))
                                        .padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = formatBackupTime(file.createdTimeMillis),
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = inkColor
                                        )
                                        Text(
                                            text = formatSize(file.sizeBytes),
                                            fontSize = 11.sp,
                                            color = muteColor
                                        )
                                    }
                                    Text("Preview", fontSize = 12.sp, color = accentInk, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    HorizontalDivider()
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            enabled = !busy,
                            onClick = { confirmDisconnect = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Text("Disconnect", fontSize = 13.sp, color = inkColor, fontWeight = FontWeight.SemiBold)
                        }
                        OutlinedButton(
                            enabled = !busy,
                            onClick = { confirmDeleteCloud = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Text("Delete cloud backup", fontSize = 13.sp, color = errorInk, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done", color = accentInk, fontWeight = FontWeight.Bold)
            }
        }
    )
}

private fun formatBackupTime(epochMillis: Long): String {
    if (epochMillis <= 0L) return "Unknown time"
    return runCatching {
        Instant.ofEpochMilli(epochMillis)
            .atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("d MMM yyyy, h:mm a", Locale.getDefault()))
    }.getOrDefault("Unknown time")
}

private fun formatSize(bytes: Long): String = when {
    bytes <= 0L -> "size unknown"
    bytes < 1024L -> "$bytes B"
    bytes < 1024L * 1024L -> "${bytes / 1024L} KB"
    else -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
}
