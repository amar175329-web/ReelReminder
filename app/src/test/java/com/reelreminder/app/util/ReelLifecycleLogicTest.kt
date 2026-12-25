package com.reelreminder.app.util

import com.reelreminder.app.data.Reel
import com.reelreminder.app.data.ScheduleType
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReelLifecycleLogicTest {

    private val utc = ZoneId.of("UTC")

    @Test
    fun repeatingReelDoneLogsWatchAndSchedulesNextDayInsteadOfDying() {
        val today = LocalDate.of(2026, 12, 25)
        val now = today.atTime(20, 5).atZone(utc).toInstant()
        val trigger = today.atTime(20, 0).atZone(utc).toInstant().toEpochMilli()
        val daily = Reel(
            id = 10L,
            url = "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
            scheduleType = ScheduleType.DAILY,
            time = "20:00",
            nextTriggerAt = trigger,
            remindEnabled = true
        )

        val result = ReelLifecycleLogic.onNotificationDone(daily, now, utc)

        assertFalse("Repeating reel must stay active after Done", result.newDone)
        assertTrue(result.logWatch)
        assertTrue(result.shouldScheduleAlarm)
        val nextDate = Instant.ofEpochMilli(result.newNextTriggerAt).atZone(utc).toLocalDate()
        assertEquals(today.plusDays(1), nextDate)
    }

    @Test
    fun onceReelDoneMarksDoneAndUncheckingRestoresFutureAlarm() {
        val today = LocalDate.of(2026, 12, 25)
        val now = today.atTime(10, 0).atZone(utc).toInstant()
        val futureTrigger = today.plusDays(1).atTime(9, 0).atZone(utc).toInstant().toEpochMilli()
        val once = Reel(
            id = 11L,
            url = "https://www.instagram.com/reel/AbCdE12345/",
            scheduleType = ScheduleType.ONCE,
            time = "09:00",
            nextTriggerAt = futureTrigger,
            done = false
        )

        val doneRes = ReelLifecycleLogic.onToggleDone(once, now, utc)
        assertTrue(doneRes.newDone)
        assertTrue(doneRes.logWatch)
        assertTrue(doneRes.shouldCancelAlarm)
        assertEquals(0L, doneRes.newNextTriggerAt)

        // Unchecking a repeating/future ONCE reel with stored trigger restores alarm
        val undoneRes = ReelLifecycleLogic.onToggleDone(
            once.copy(done = true, nextTriggerAt = futureTrigger),
            now,
            utc
        )
        assertFalse(undoneRes.newDone)
        assertFalse(undoneRes.logWatch)
        assertTrue(undoneRes.shouldScheduleAlarm)
        assertEquals(futureTrigger, undoneRes.newNextTriggerAt)
    }

    @Test
    fun editPreservesMetadataOnlyWhenUrlUnchanged() {
        assertTrue(
            ReelLifecycleLogic.shouldPreserveMetadataOnEdit(
                "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
                "https://www.youtube.com/watch?v=dQw4w9WgXcQ"
            )
        )
        assertFalse(
            ReelLifecycleLogic.shouldPreserveMetadataOnEdit(
                "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
                "https://www.youtube.com/watch?v=otherVideo1"
            )
        )
    }

    @Test
    fun repeatingReelWatchedTodayCanBeUncheckedWithoutDroppingNextAlarm() {
        val today = LocalDate.of(2026, 12, 25)
        val now = today.atTime(20, 5).atZone(utc).toInstant()
        val tomorrowTrigger = today.plusDays(1).atTime(20, 0).atZone(utc).toInstant().toEpochMilli()
        val daily = Reel(
            id = 12L,
            url = "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
            scheduleType = ScheduleType.DAILY,
            time = "20:00",
            nextTriggerAt = tomorrowTrigger,
            done = false,
            remindEnabled = true
        )
        val result = ReelLifecycleLogic.onToggleDone(daily, now, utc, watchedToday = true)
        assertFalse(result.newDone)
        assertFalse(result.logWatch)
        assertFalse(result.shouldCancelAlarm)
        assertEquals(tomorrowTrigger, result.newNextTriggerAt)
    }
}
