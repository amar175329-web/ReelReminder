package com.reelreminder.app.util

import com.reelreminder.app.data.Reel
import com.reelreminder.app.data.ScheduleType
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SaveWithoutReminderTest {

    private val utc = ZoneId.of("UTC")

    @Test
    fun savedWithoutReminderExcludedFromCarouselTodaysPlanAndComingUp() {
        val today = LocalDate.of(2026, 12, 25)
        val todayMs = today.atTime(18, 0).atZone(utc).toInstant().toEpochMilli()
        val tomorrowMs = today.plusDays(1).atTime(9, 0).atZone(utc).toInstant().toEpochMilli()

        val savedOnly = Reel(
            id = 1L,
            url = "https://www.instagram.com/reel/SavedOnly1/",
            note = "Keep for later",
            scheduleType = ScheduleType.ONCE,
            remindEnabled = false,
            nextTriggerAt = 0L
        )
        val savedWithStaleTrigger = Reel(
            id = 2L,
            url = "https://www.instagram.com/reel/SavedOnly2/",
            note = "Muted reminder",
            remindEnabled = false,
            nextTriggerAt = tomorrowMs
        )
        val activeToday = Reel(
            id = 3L,
            url = "https://www.instagram.com/reel/ActiveToday3/",
            note = "Watch today",
            remindEnabled = true,
            nextTriggerAt = todayMs
        )

        val grouped = TodayGrouping.group(listOf(savedOnly, savedWithStaleTrigger, activeToday), today, utc)
        assertEquals(listOf(3L), grouped.carousel.map { it.id })
        assertEquals(listOf(3L), grouped.todaysPlan.map { it.id })
        assertTrue(grouped.comingUp.isEmpty())
    }
}
