package com.reelreminder.app.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.reelreminder.app.ReelReminderApplication
import com.reelreminder.app.cloud.CloudBackupScheduler
import com.reelreminder.app.data.ScheduleType
import com.reelreminder.app.notifications.NotificationHelper
import com.reelreminder.app.util.NextTriggerCalculator
import java.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_FIRE) return

        val isTest = intent.getBooleanExtra(EXTRA_IS_TEST, false)
        if (isTest) {
            runCatching { NotificationHelper.showTestNotification(context) }
            return
        }

        val reelId = intent.getLongExtra(EXTRA_REEL_ID, -1L)
        if (reelId <= 0L) return
        val isSnooze = intent.getBooleanExtra(EXTRA_IS_SNOOZE, false)

        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val app = context.applicationContext as ReelReminderApplication
                val reel = app.repository.get(reelId) ?: return@launch
                if (reel.paused || !reel.remindEnabled) return@launch
                val collectionName = app.repository.getCategory(reel.categoryId)?.name

                if (isSnooze) {
                    // A snooze is a one-off echo of an existing notification.
                    runCatching { NotificationHelper.showReminder(context, reel, collectionName) }
                    return@launch
                }

                if (reel.done) return@launch

                runCatching { NotificationHelper.showReminder(context, reel, collectionName) }

                when (reel.scheduleType) {
                    ScheduleType.ONCE -> {
                        // Issue 30: Firing a one-time reminder does NOT count as watched.
                        app.repository.markFiredOnce(reel.id)
                        CloudBackupScheduler.enqueueIfEnabled(app)
                    }

                    ScheduleType.DAILY,
                    ScheduleType.WEEKLY,
                    ScheduleType.MONTHLY,
                    ScheduleType.YEARLY,
                    ScheduleType.CUSTOM -> {
                        val updatedReel = reel.copy(firedCount = reel.firedCount + 1)
                        val scheduledBase = maxOf(
                            System.currentTimeMillis(),
                            reel.nextTriggerAt
                        )
                        val next = NextTriggerCalculator.nextAfter(
                            reel = updatedReel,
                            from = Instant.ofEpochMilli(scheduledBase).plusSeconds(1)
                        )
                        if (next > 0L) {
                            app.repository.update(updatedReel.copy(nextTriggerAt = next))
                            AlarmScheduler(context).schedule(
                                reel = updatedReel.copy(nextTriggerAt = next),
                                triggerAt = next
                            )
                        } else {
                            app.repository.update(updatedReel.copy(done = true, nextTriggerAt = 0L))
                        }
                        CloudBackupScheduler.enqueueIfEnabled(app)
                    }
                }
            } catch (throwable: Throwable) {
                Log.e(TAG, "Unable to handle reminder alarm", throwable)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val TAG = "AlarmReceiver"
        const val ACTION_FIRE = "com.reelreminder.app.action.FIRE_REMINDER"
        const val EXTRA_REEL_ID = "extra_reel_id"
        const val EXTRA_IS_SNOOZE = "extra_is_snooze"
        const val EXTRA_IS_TEST = "extra_is_test"
    }
}
