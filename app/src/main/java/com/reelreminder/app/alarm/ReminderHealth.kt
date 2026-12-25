package com.reelreminder.app.alarm

import android.app.ActivityManager
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.os.PowerManager
import androidx.core.app.NotificationManagerCompat
import com.reelreminder.app.notifications.NotificationHelper

enum class HealthStatus {
    OK,
    WARN,
    FAIL
}

enum class HealthAction {
    NOTIFICATIONS,
    CHANNEL,
    EXACT_ALARM,
    BATTERY,
    BACKGROUND
}

data class HealthCheckItem(
    val title: String,
    val detail: String,
    val status: HealthStatus,
    val action: HealthAction
) {
    val ok: Boolean get() = status == HealthStatus.OK
}

data class ReminderHealthInput(
    val notificationsEnabled: Boolean,
    val channelEnabled: Boolean,
    val exactAlarmsAllowed: Boolean,
    val ignoringBatteryOptimizations: Boolean,
    val backgroundRestricted: Boolean,
    val activeScheduledCount: Int
)

data class ReminderHealthReport(
    val checks: List<HealthCheckItem>,
    val activeScheduledCount: Int
) {
    val issueCount: Int get() = checks.count { !it.ok }
    val allHealthy: Boolean get() = issueCount == 0
}

object ReminderHealthEvaluator {
    fun evaluate(input: ReminderHealthInput): ReminderHealthReport {
        val checks = listOf(
            HealthCheckItem(
                title = "Notifications",
                detail = if (input.notificationsEnabled) {
                    "Allowed for ReelReminder."
                } else {
                    "Turn on notifications so reminders can appear."
                },
                status = if (input.notificationsEnabled) HealthStatus.OK else HealthStatus.FAIL,
                action = HealthAction.NOTIFICATIONS
            ),
            HealthCheckItem(
                title = "Reminder channel",
                detail = if (input.channelEnabled) {
                    "High-importance alerts enabled."
                } else {
                    "Channel is muted or low priority; alerts may stay hidden."
                },
                status = if (input.channelEnabled) HealthStatus.OK else HealthStatus.FAIL,
                action = HealthAction.CHANNEL
            ),
            HealthCheckItem(
                title = "Exact alarms",
                detail = if (input.exactAlarmsAllowed) {
                    "Reminders fire on the exact minute."
                } else {
                    "Off — Android may delay reminders in Doze mode."
                },
                status = if (input.exactAlarmsAllowed) HealthStatus.OK else HealthStatus.FAIL,
                action = HealthAction.EXACT_ALARM
            ),
            HealthCheckItem(
                title = "Battery optimization",
                detail = if (input.ignoringBatteryOptimizations) {
                    "Unrestricted so reminders fire when app is closed."
                } else {
                    "Optimized — some phones stop closed apps from firing alarms."
                },
                status = if (input.ignoringBatteryOptimizations) HealthStatus.OK else HealthStatus.WARN,
                action = HealthAction.BATTERY
            ),
            HealthCheckItem(
                title = "Background activity",
                detail = if (!input.backgroundRestricted) {
                    "Background alarms are allowed."
                } else {
                    "Restricted by system battery saver."
                },
                status = if (!input.backgroundRestricted) HealthStatus.OK else HealthStatus.FAIL,
                action = HealthAction.BACKGROUND
            )
        )
        return ReminderHealthReport(
            checks = checks,
            activeScheduledCount = input.activeScheduledCount
        )
    }

    fun inspect(context: Context, activeScheduledCount: Int): ReminderHealthReport {
        NotificationHelper.createChannel(context)
        val notificationsEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
        val channelManager = context.getSystemService(NotificationManager::class.java)
        val channel = channelManager?.getNotificationChannel(NotificationHelper.CHANNEL_ID)
        val channelEnabled = channel != null && channel.importance >= NotificationManager.IMPORTANCE_DEFAULT
        val exactAlarmsAllowed = AlarmScheduler(context).canScheduleExact()
        val pm = context.getSystemService(PowerManager::class.java)
        val ignoringBattery = pm?.isIgnoringBatteryOptimizations(context.packageName) ?: false
        val am = context.getSystemService(ActivityManager::class.java)
        val bgRestricted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            am?.isBackgroundRestricted ?: false
        } else {
            false
        }
        return evaluate(
            ReminderHealthInput(
                notificationsEnabled = notificationsEnabled,
                channelEnabled = channelEnabled,
                exactAlarmsAllowed = exactAlarmsAllowed,
                ignoringBatteryOptimizations = ignoringBattery,
                backgroundRestricted = bgRestricted,
                activeScheduledCount = activeScheduledCount
            )
        )
    }
}
