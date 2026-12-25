package com.reelreminder.app.ui.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.reelreminder.app.alarm.HealthAction
import com.reelreminder.app.alarm.HealthStatus
import com.reelreminder.app.alarm.ReminderHealthEvaluator
import com.reelreminder.app.notifications.NotificationHelper
import com.reelreminder.app.ui.theme.LightInk
import com.reelreminder.app.ui.theme.LightMute
import com.reelreminder.app.ui.theme.LocalAppDarkTheme
import com.reelreminder.app.ui.theme.TealDark

/**
 * Issue 35: Checks why reminders might fail when the app is closed and lets the owner fix
 * each setting or schedule a real 10-second AlarmManager test notification.
 */
@Composable
fun ReminderHealthDialog(
    activeScheduledCount: Int,
    onScheduleTestAlarm: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val isDark = LocalAppDarkTheme.current
    val surfaceColor = if (isDark) MaterialTheme.colorScheme.surface else Color.White
    val inkColor = if (isDark) MaterialTheme.colorScheme.onSurface else LightInk
    val muteColor = if (isDark) MaterialTheme.colorScheme.onSurfaceVariant else LightMute

    var report by remember {
        mutableStateOf(ReminderHealthEvaluator.inspect(context, activeScheduledCount))
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, activeScheduledCount) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                report = ReminderHealthEvaluator.inspect(context, activeScheduledCount)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = surfaceColor,
        titleContentColor = inkColor,
        textContentColor = inkColor,
        title = {
            Text(
                text = "Reminder health check",
                fontWeight = FontWeight.ExtraBold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (report.allHealthy) {
                        "All checks pass. ${report.activeScheduledCount} active reminder(s) scheduled."
                    } else {
                        "${report.issueCount} setting(s) need attention so reminders fire when the app is closed."
                    },
                    fontSize = 13.sp,
                    color = muteColor
                )

                report.checks.forEach { item ->
                    val dotColor = when (item.status) {
                        HealthStatus.OK -> Color(0xFF0A7F86)
                        HealthStatus.WARN -> Color(0xFFB45309)
                        HealthStatus.FAIL -> Color(0xFFC62828)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(dotColor)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = inkColor
                            )
                            Text(
                                text = item.detail,
                                fontSize = 12.sp,
                                color = muteColor
                            )
                        }
                        if (!item.ok) {
                            TextButton(
                                onClick = { openHealthSetting(context, item.action) }
                            ) {
                                Text(
                                    text = "Fix",
                                    fontWeight = FontWeight.Bold,
                                    color = TealDark
                                )
                            }
                        }
                    }
                }

                HorizontalDivider()

                Text(
                    text = "Tip for Xiaomi, Realme, Oppo, Vivo, OnePlus, and Samsung phones: allow Autostart / Unrestricted battery in App Info so reminders fire after swiping the app away.",
                    fontSize = 12.sp,
                    color = muteColor
                )

                Spacer(modifier = Modifier.height(2.dp))

                Button(
                    onClick = onScheduleTestAlarm,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TealDark,
                        contentColor = Color.White
                    )
                ) {
                    Text(
                        text = "Test reminder in 10 seconds",
                        fontWeight = FontWeight.Bold
                    )
                }

                OutlinedButton(
                    onClick = { openAppDetails(context) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text("Open app info settings", color = inkColor)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = TealDark, fontWeight = FontWeight.Bold)
            }
        }
    )
}

private fun openHealthSetting(context: Context, action: HealthAction) {
    val intent = when (action) {
        HealthAction.NOTIFICATIONS -> Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        }
        HealthAction.CHANNEL -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).apply {
                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                    putExtra(Settings.EXTRA_CHANNEL_ID, NotificationHelper.CHANNEL_ID)
                }
            } else {
                appDetailsIntent(context)
            }
        }
        HealthAction.EXACT_ALARM -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Intent(
                    Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                    Uri.parse("package:${context.packageName}")
                )
            } else {
                appDetailsIntent(context)
            }
        }
        HealthAction.BATTERY -> Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
        HealthAction.BACKGROUND -> appDetailsIntent(context)
    }
    runCatching { context.startActivity(intent) }
        .onFailure { openAppDetails(context) }
}

private fun openAppDetails(context: Context) {
    runCatching { context.startActivity(appDetailsIntent(context)) }
}

private fun appDetailsIntent(context: Context): Intent =
    Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.parse("package:${context.packageName}")
    )
