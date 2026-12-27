package com.reelreminder.app.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.reelreminder.app.ReelReminderApplication
import com.reelreminder.app.data.ScheduleType
import com.reelreminder.app.notifications.NotificationHelper
import com.reelreminder.app.schedule.RecurrenceCalculator
import com.reelreminder.app.schedule.RecurrenceRule
import java.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Rebuilds every active alarm after a reboot, app update, manual clock change,
 * timezone change, or exact-alarm permission change. Applies each rule's
 * missed-occurrence policy without flooding notifications.
 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in supportedActions) return

        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val app = context.applicationContext as ReelReminderApplication
                val scheduler = AlarmScheduler(context)
                val now = Instant.now()
                val recomputeAll = intent.action == Intent.ACTION_TIME_CHANGED ||
                    intent.action == Intent.ACTION_TIMEZONE_CHANGED

                app.repository.getActive().forEach { reel ->
                    if (!reel.remindEnabled) return@forEach
                    val zone = RecurrenceRule.resolveZone(reel)
                    val rule = RecurrenceRule.fromReel(reel, defaultZone = zone)
                    val anchor = RecurrenceRule.resolveAnchorInstant(reel, fallback = now, zone = zone)

                    if (!recomputeAll && reel.nextTriggerAt > now.toEpochMilli()) {
                        // Future trigger is still valid — re-register after reboot/update/permission change.
                        scheduler.schedule(reel, reel.nextTriggerAt)
                        return@forEach
                    }

                    // Missed occurrence handling on reboot/update (not on user timezone/clock tweaks).
                    var effectiveFiredCount = reel.firedCount
                    var effectiveLastOccurrence = reel.lastOccurrenceAt
                    if (!recomputeAll && reel.nextTriggerAt in 1L..now.toEpochMilli()) {
                        val lastScheduled = Instant.ofEpochMilli(reel.nextTriggerAt)
                        val missed = RecurrenceCalculator.resolveMissedOccurrences(
                            startAnchor = anchor,
                            scheduleType = reel.scheduleType,
                            rule = rule,
                            lastScheduledAt = lastScheduled,
                            now = now,
                            firedCount = reel.firedCount
                        ).filter { it.toEpochMilli() != reel.lastOccurrenceAt }

                        if (missed.isNotEmpty()) {
                            val collectionName = app.repository.getCategory(reel.categoryId)?.name
                            val latestMissed = missed.last()
                            runCatching {
                                NotificationHelper.showReminder(
                                    context = context,
                                    reel = reel,
                                    collectionName = collectionName,
                                    missedCount = if (reel.scheduleType == ScheduleType.ONCE) 1 else missed.size
                                )
                            }
                            effectiveLastOccurrence = latestMissed.toEpochMilli()
                            effectiveFiredCount += if (reel.scheduleType == ScheduleType.ONCE) 1 else missed.size
                        }
                    }

                    val next = RecurrenceCalculator.nextOccurrence(
                        startAnchor = anchor,
                        scheduleType = reel.scheduleType,
                        rule = rule,
                        after = now,
                        inclusive = false,
                        firedCount = effectiveFiredCount
                    )?.toEpochMilli() ?: 0L

                    if (next > 0L) {
                        app.repository.recordOccurrenceAndNext(
                            id = reel.id,
                            lastOccurrenceAt = effectiveLastOccurrence,
                            firedCount = effectiveFiredCount,
                            nextTriggerAt = next,
                            done = false
                        )
                        scheduler.schedule(
                            reel.copy(
                                nextTriggerAt = next,
                                firedCount = effectiveFiredCount,
                                lastOccurrenceAt = effectiveLastOccurrence
                            ),
                            next
                        )
                    } else {
                        // Expired ONCE or finished repeating reminder: mark done without logging watch.
                        app.repository.recordOccurrenceAndNext(
                            id = reel.id,
                            lastOccurrenceAt = effectiveLastOccurrence,
                            firedCount = effectiveFiredCount,
                            nextTriggerAt = 0L,
                            done = true
                        )
                        scheduler.cancel(reel.id)
                    }
                }
            } catch (throwable: Throwable) {
                Log.e(TAG, "Unable to restore alarms", throwable)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val TAG = "BootReceiver"
        const val ACTION_EXACT_ALARM_PERMISSION_CHANGED =
            "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED"
        private val supportedActions = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            ACTION_EXACT_ALARM_PERMISSION_CHANGED
        )
    }
}
