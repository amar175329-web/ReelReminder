package com.reelreminder.app.util

import com.reelreminder.app.data.Reel
import com.reelreminder.app.data.ScheduleType
import java.time.Instant
import java.time.ZoneId

data class DoneTransitionResult(
    val newDone: Boolean,
    val newNextTriggerAt: Long,
    val logWatch: Boolean,
    val shouldScheduleAlarm: Boolean,
    val shouldCancelAlarm: Boolean
)

/**
 * Pure state-transition rules for marking reels watched / unwatched across
 * Today, Vault, and notification Done actions.
 * Prevents repeating reminders from dying permanently on Done and ensures
 * unchecking a future ONCE reminder restores its alarm.
 */
object ReelLifecycleLogic {

    fun onNotificationDone(
        reel: Reel,
        now: Instant = Instant.now(),
        zone: ZoneId = ZoneId.systemDefault()
    ): DoneTransitionResult {
        if (!reel.remindEnabled || reel.scheduleType == ScheduleType.ONCE) {
            return DoneTransitionResult(
                newDone = true,
                newNextTriggerAt = 0L,
                logWatch = true,
                shouldScheduleAlarm = false,
                shouldCancelAlarm = true
            )
        }
        val baseMillis = maxOf(now.toEpochMilli(), reel.nextTriggerAt)
        val effectiveZone = com.reelreminder.app.schedule.RecurrenceRule.resolveZone(reel, fallback = zone)
        val rule = com.reelreminder.app.schedule.RecurrenceRule.fromReel(reel, defaultZone = effectiveZone)
        val isIntraday = rule.usesElapsedTime() || rule.calendar.timesOfDay.size > 1
        val after = if (isIntraday) {
            Instant.ofEpochMilli(baseMillis)
        } else {
            val tomorrowStart = Instant.ofEpochMilli(baseMillis)
                .atZone(effectiveZone)
                .toLocalDate()
                .plusDays(1)
                .atStartOfDay(effectiveZone)
                .toInstant()
            maxOf(
                Instant.ofEpochMilli(baseMillis).plusSeconds(1),
                tomorrowStart.minusSeconds(1)
            )
        }
        val next = NextTriggerCalculator.nextAfter(reel = reel, from = after, zone = effectiveZone)
        return if (next > 0L && !reel.paused) {
            DoneTransitionResult(
                newDone = false,
                newNextTriggerAt = next,
                logWatch = true,
                shouldScheduleAlarm = true,
                shouldCancelAlarm = true
            )
        } else {
            DoneTransitionResult(
                newDone = true,
                newNextTriggerAt = 0L,
                logWatch = true,
                shouldScheduleAlarm = false,
                shouldCancelAlarm = true
            )
        }
    }

    fun onToggleDone(
        reel: Reel,
        now: Instant = Instant.now(),
        zone: ZoneId = ZoneId.systemDefault(),
        watchedToday: Boolean = false
    ): DoneTransitionResult {
        if (!reel.done && watchedToday && reel.remindEnabled && reel.scheduleType != ScheduleType.ONCE) {
            return DoneTransitionResult(
                newDone = false,
                newNextTriggerAt = reel.nextTriggerAt,
                logWatch = false,
                shouldScheduleAlarm = false,
                shouldCancelAlarm = false
            )
        }
        if (!reel.done) {
            return onNotificationDone(reel, now, zone)
        }
        if (!reel.remindEnabled || reel.paused) {
            return DoneTransitionResult(
                newDone = false,
                newNextTriggerAt = 0L,
                logWatch = false,
                shouldScheduleAlarm = false,
                shouldCancelAlarm = false
            )
        }
        val effectiveZone = com.reelreminder.app.schedule.RecurrenceRule.resolveZone(reel, fallback = zone)
        val rule = com.reelreminder.app.schedule.RecurrenceRule.fromReel(reel, defaultZone = effectiveZone)
        val after = if (rule.usesElapsedTime()) now else now.plusSeconds(1)
        val next = NextTriggerCalculator.nextAfter(reel = reel, from = after, zone = effectiveZone)
        return if (next > now.toEpochMilli()) {
            DoneTransitionResult(
                newDone = false,
                newNextTriggerAt = next,
                logWatch = false,
                shouldScheduleAlarm = true,
                shouldCancelAlarm = false
            )
        } else {
            DoneTransitionResult(
                newDone = false,
                newNextTriggerAt = 0L,
                logWatch = false,
                shouldScheduleAlarm = false,
                shouldCancelAlarm = false
            )
        }
    }

    fun shouldPreserveMetadataOnEdit(originalCanonicalUrl: String?, newCanonicalUrl: String): Boolean {
        if (originalCanonicalUrl.isNullOrBlank()) return false
        return originalCanonicalUrl.trim() == newCanonicalUrl.trim()
    }
}
