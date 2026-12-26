package com.reelreminder.app.ui.settings

import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.reelreminder.app.BuildConfig
import com.reelreminder.app.CrashLogActivity
import com.reelreminder.app.ui.theme.DarkB2
import com.reelreminder.app.ui.theme.DarkInk
import com.reelreminder.app.ui.theme.LightInk
import com.reelreminder.app.ui.theme.LocalAppDarkTheme
import com.reelreminder.app.ui.theme.TealDark
import com.reelreminder.app.ui.theme.ThemeMode
import com.reelreminder.app.util.DebugVisibilityPolicy
import com.reelreminder.app.util.OpenMethod
import com.reelreminder.app.util.ShareDiagnosticSnapshot
import com.reelreminder.app.util.TapAction

@Composable
fun SettingsDialog(
    themeMode: ThemeMode,
    onSelectThemeMode: (ThemeMode) -> Unit,
    tapAction: TapAction,
    onSelectTapAction: (TapAction) -> Unit,
    selectedMethod: OpenMethod,
    lastShared: ShareDiagnosticSnapshot?,
    debugToolsVisible: Boolean,
    onSetDebugToolsVisible: (Boolean) -> Unit,
    onSelectMethod: (OpenMethod) -> Unit,
    onCreateReelWithoutLink: () -> Unit,
    onOpenReminderHealth: () -> Unit,
    onOpenCloudBackup: () -> Unit,
    onExportBackup: () -> Unit,
    onExportHtmlBookmarks: () -> Unit,
    onImportBackup: () -> Unit,
    onDeleteAllData: () -> Unit,
    onDismiss: () -> Unit
) {
    val isDark = LocalAppDarkTheme.current
    val context = LocalContext.current
    val accentInk = if (isDark) MaterialTheme.colorScheme.primary else TealDark
    var versionTaps by remember { mutableIntStateOf(0) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = if (isDark) DarkB2 else Color.White,
        titleContentColor = if (isDark) DarkInk else LightInk,
        textContentColor = if (isDark) DarkInk else LightInk,
        title = {
            Text(
                text = "Settings",
                fontWeight = FontWeight.ExtraBold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Theme",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Column(modifier = Modifier.selectableGroup()) {
                    ThemeMode.entries.forEach { mode ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .selectable(
                                    selected = mode == themeMode,
                                    role = Role.RadioButton,
                                    onClick = { onSelectThemeMode(mode) }
                                )
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = mode == themeMode,
                                onClick = null
                            )
                            Text(
                                text = mode.label,
                                fontWeight = FontWeight.Medium,
                                fontSize = 14.sp,
                                modifier = Modifier.padding(start = 10.dp)
                            )
                        }
                    }
                }
                HorizontalDivider()
                Text(
                    text = "Tap action",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Column(modifier = Modifier.selectableGroup()) {
                    TapAction.entries.forEach { action ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .selectable(
                                    selected = action == tapAction,
                                    role = Role.RadioButton,
                                    onClick = { onSelectTapAction(action) }
                                )
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = action == tapAction,
                                onClick = null
                            )
                            Text(
                                text = action.label,
                                fontWeight = FontWeight.Medium,
                                fontSize = 14.sp,
                                modifier = Modifier.padding(start = 10.dp)
                            )
                        }
                    }
                }
                HorizontalDivider()
                OutlinedButton(
                    onClick = onOpenReminderHealth,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Reminder health check", color = MaterialTheme.colorScheme.onSurface)
                }
                HorizontalDivider()
                Text(
                    text = "Data & Privacy",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Your reels, notes, and covers stay on this device. Optional Google Drive backup uses only the hidden appDataFolder in your own account (no developer server, no public links). Optional oEmbed previews fetch public metadata from YouTube/X/Pinterest only.",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 15.sp
                )
                OutlinedButton(
                    onClick = onOpenCloudBackup,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Private cloud backup (Google Drive)",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = accentInk
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onExportBackup,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Export JSON", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface)
                    }
                    OutlinedButton(
                        onClick = onImportBackup,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Import JSON", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
                OutlinedButton(
                    onClick = onExportHtmlBookmarks,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Export HTML bookmarks (Chrome/Firefox)",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                OutlinedButton(
                    onClick = onDeleteAllData,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Delete all my data",
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                // Issue 44: Debug items stay hidden until deliberately unlocked via 7 taps on the version footer.
                if (debugToolsVisible) {
                    Spacer(modifier = Modifier.height(6.dp))
                    HorizontalDivider()
                    Text(
                        text = "Debug tools",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = accentInk
                    )
                    Text(
                        text = "Open method",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Column(modifier = Modifier.selectableGroup()) {
                        OpenMethod.entries.forEach { method ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .selectable(
                                        selected = method == selectedMethod,
                                        role = Role.RadioButton,
                                        onClick = { onSelectMethod(method) }
                                    )
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = method == selectedMethod,
                                    onClick = null
                                )
                                Column(modifier = Modifier.padding(start = 10.dp)) {
                                    Text(
                                        text = method.label,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp
                                    )
                                    Text(
                                        text = method.description,
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = onCreateReelWithoutLink,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Create reel without link", color = MaterialTheme.colorScheme.onSurface)
                    }
                    OutlinedButton(
                        onClick = {
                            context.startActivity(Intent(context, CrashLogActivity::class.java))
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("View last crash log", color = MaterialTheme.colorScheme.onSurface)
                    }
                    Text(
                        text = "Last shared (diagnostics)",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (lastShared == null) {
                        Text(
                            text = "No share received yet.",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Text(
                            text = "MIME: ${lastShared.mimeType}\n" +
                                "Link: ${lastShared.extractedUrl ?: "none"}\n" +
                                "Shortcode: ${lastShared.shortcode ?: "none"}\n" +
                                "Stream extra: ${if (lastShared.hasStreamExtra) "YES" else "NO"}\n" +
                                "Extra keys: ${lastShared.extraKeys.joinToString(", ").ifBlank { "none" }}",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(
                        onClick = { onSetDebugToolsVisible(false) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Hide debug tools", color = accentInk)
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "ReelReminder v${BuildConfig.VERSION_NAME}",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            val step = DebugVisibilityPolicy.onVersionTap(
                                currentTaps = versionTaps,
                                currentlyUnlocked = debugToolsVisible
                            )
                            versionTaps = step.tapCount
                            if (step.justUnlocked) {
                                onSetDebugToolsVisible(true)
                            }
                        }
                        .padding(vertical = 6.dp)
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done", color = accentInk, fontWeight = FontWeight.Bold)
            }
        }
    )
}
