package com.reelreminder.app.schedule

import android.app.ActivityManager
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.os.PowerManager
import androidx.core.app.NotificationManagerCompat
import com.reelreminder.app.alarm.AlarmScheduler
import com.reelreminder.app.data.ScheduleType
import com.reelreminder.app.notifications.NotificationHelper

enum class DeliveryTier {
    EXACT_ALARM_SUPPORTED,
    EXACT_FOREGROUND_ONLY,
    INEXACT_BEST_EFFORT,
    NOTIFICATIONS_BLOCKED
}

data class PlatformCapabilityInput(
    val notificationsEnabled: Boolean,
    val channelEnabled: Boolean,
    val exactAlarmsAllowed: Boolean,
    val ignoringBatteryOptimizations: Boolean,
    val backgroundRestricted: Boolean
)

data class DeliveryCapabilityReport(
    val tier: DeliveryTier,
    val headline: String,
    val detail: String,
    val warnings: List<String> = emptyList()
)

/**
 * Honestly reports what Android can deliver for a given recurrence rule without
 * promising impossible background guarantees (e.g. exact every-second alarms while closed).
 */
object PlatformCapabilityChecker {

    fun evaluate(
        input: PlatformCapabilityInput,
        scheduleType: ScheduleType,
        rule: RecurrenceRule
    ): DeliveryCapabilityReport {
        val warnings = mutableListOf<String>()
        if (!input.ignoringBatteryOptimizations) {
            warnings.add("Battery optimization is on — Android or OEM policies may delay background alerts.")
        }
        if (input.backgroundRestricted) {
            warnings.add("Background activity is restricted by battery saver.")
        }

        if (!input.notificationsEnabled || !input.channelEnabled) {
            return DeliveryCapabilityReport(
                tier = DeliveryTier.NOTIFICATIONS_BLOCKED,
                headline = "Notifications are blocked",
                detail = "Your rule will be saved safely, but notifications won't appear until permission and the reminder channel are enabled.",
                warnings = warnings
            )
        }

        if (scheduleType != ScheduleType.ONCE && rule.isSubMinute()) {
            val subNote = "Android throttles background exact alarms at sub-minute intervals and WorkManager requires at least 15 minutes. Your exact rule is preserved: alerts run accurately while the app is open, and background delivery is best-effort only."
            return DeliveryCapabilityReport(
                tier = DeliveryTier.EXACT_FOREGROUND_ONLY,
                headline = "Sub-minute: exact while app is open",
                detail = subNote,
                warnings = warnings
            )
        }

        return if (input.exactAlarmsAllowed) {
            DeliveryCapabilityReport(
                tier = DeliveryTier.EXACT_ALARM_SUPPORTED,
                headline = "Exact alarm delivery enabled",
                detail = "Scheduled via AlarmManager.setExactAndAllowWhileIdle(). OS Doze and OEM battery policies can still affect delivery.",
                warnings = warnings
            )
        } else {
            DeliveryCapabilityReport(
                tier = DeliveryTier.INEXACT_BEST_EFFORT,
                headline = "Best-effort background delivery",
                detail = "Exact alarms permission is off (denied by default on Android 13+). Your rule is preserved, and alerts may be delayed during Doze mode.",
                warnings = warnings
            )
        }
    }

    fun inspect(
        context: Context,
        scheduleType: ScheduleType,
        rule: RecurrenceRule
    ): DeliveryCapabilityReport {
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
            input = PlatformCapabilityInput(
                notificationsEnabled = notificationsEnabled,
                channelEnabled = channelEnabled,
                exactAlarmsAllowed = exactAlarmsAllowed,
                ignoringBatteryOptimizations = ignoringBattery,
                backgroundRestricted = bgRestricted
            ),
            scheduleType = scheduleType,
            rule = rule
        )
    }
}
