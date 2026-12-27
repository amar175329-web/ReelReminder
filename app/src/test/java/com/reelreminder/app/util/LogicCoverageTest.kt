package com.reelreminder.app.util

import com.reelreminder.app.data.EndType
import com.reelreminder.app.data.Reel
import com.reelreminder.app.data.RepeatUnit
import com.reelreminder.app.data.ScheduleType
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.Locale
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LogicCoverageTest {

    private val utc = ZoneId.of("UTC")
    private val ny = ZoneId.of("America/New_York")

    @Test
    fun nextTriggerCoversDailyWeeklyCustomUnitsAndNextAfter() {
        val start = LocalDate.of(2026, 3, 7)
        val now = start.atTime(10, 0).atZone(ny).toInstant()

        // DST spring-forward day (2026-03-08 in America/New_York)
        val daily = NextTriggerCalculator.nextTriggerFor(
            type = ScheduleType.DAILY,
            time = LocalTime.of(9, 0),
            days = emptySet(),
            onceDate = start,
            now = now,
            zone = ny
        )
        assertEquals(LocalDate.of(2026, 3, 8), Instant.ofEpochMilli(daily!!).atZone(ny).toLocalDate())
        assertEquals(LocalTime.of(9, 0), Instant.ofEpochMilli(daily).atZone(ny).toLocalTime())

        // Weekly empty days -> null; valid days -> next match
        assertNull(NextTriggerCalculator.nextTriggerFor(ScheduleType.WEEKLY, LocalTime.of(8, 0), emptySet(), start, now, utc))
        val weekly = NextTriggerCalculator.nextTriggerFor(ScheduleType.WEEKLY, LocalTime.of(8, 0), setOf(1, 3), start, now, utc)
        assertEquals(1, Instant.ofEpochMilli(weekly!!).atZone(utc).dayOfWeek.value)

        // Custom DAYS, WEEKS, MONTHS, YEARS
        val cDays = NextTriggerCalculator.nextTriggerFor(ScheduleType.CUSTOM, LocalTime.of(8, 0), emptySet(), start, now, utc, 3, RepeatUnit.DAYS)
        val cWeeks = NextTriggerCalculator.nextTriggerFor(ScheduleType.CUSTOM, LocalTime.of(8, 0), emptySet(), start, now, utc, 2, RepeatUnit.WEEKS)
        val cMonths = NextTriggerCalculator.nextTriggerFor(ScheduleType.CUSTOM, LocalTime.of(8, 0), emptySet(), start, now, utc, 3, RepeatUnit.MONTHS)
        val cYears = NextTriggerCalculator.nextTriggerFor(ScheduleType.CUSTOM, LocalTime.of(8, 0), emptySet(), start, now, utc, 10, RepeatUnit.YEARS)
        assertEquals(LocalDate.of(2026, 3, 10), Instant.ofEpochMilli(cDays!!).atZone(utc).toLocalDate())
        assertEquals(LocalDate.of(2026, 3, 21), Instant.ofEpochMilli(cWeeks!!).atZone(utc).toLocalDate())
        assertEquals(LocalDate.of(2026, 6, 7), Instant.ofEpochMilli(cMonths!!).atZone(utc).toLocalDate())
        assertEquals(LocalDate.of(2036, 3, 7), Instant.ofEpochMilli(cYears!!).atZone(utc).toLocalDate())

        // Once returns exact requested instant (even if in the past, so UI validates it)
        val oncePast = NextTriggerCalculator.nextTriggerFor(ScheduleType.ONCE, LocalTime.of(7, 0), emptySet(), start, now, utc)
        assertTrue(oncePast!! < now.toEpochMilli())

        // nextAfter for ONCE future, ONCE past, and recurring
        val onceFuture = Reel(url = "https://www.instagram.com/reel/A12345/", nextTriggerAt = now.toEpochMilli() + 60_000L)
        assertEquals(onceFuture.nextTriggerAt, NextTriggerCalculator.nextAfter(onceFuture, now, utc))
        val onceLate = Reel(url = "https://www.instagram.com/reel/A12345/", nextTriggerAt = now.toEpochMilli() - 60_000L)
        // Phase B-r1: expired ONCE reminders return 0L so they do not re-fire on boot/reschedule.
        assertEquals(0L, NextTriggerCalculator.nextAfter(onceLate, now, utc))

        val recurring = Reel(
            url = "https://www.instagram.com/reel/A12345/",
            scheduleType = ScheduleType.DAILY,
            time = "08:00",
            nextTriggerAt = 0L,
            endType = EndType.ON_DATE,
            endDateIso = "2026-03-07"
        )
        assertEquals(0L, NextTriggerCalculator.nextAfter(recurring, now, utc))
    }

    @Test
    fun formatSummaryCoversAllScheduleAndEndTypes() {
        val d = LocalDate.of(2026, 11, 27)
        val t = LocalTime.of(8, 30)
        assertTrue(NextTriggerCalculator.formatSummary(d, t, ScheduleType.ONCE, emptySet(), 1, RepeatUnit.DAYS, EndType.NEVER, null, null, Locale.ENGLISH).contains("One-time reminder", ignoreCase = true))
        assertTrue(NextTriggerCalculator.formatSummary(d, t, ScheduleType.DAILY, emptySet(), 1, RepeatUnit.DAYS, EndType.ON_DATE, d.plusDays(10), null, Locale.ENGLISH).contains("Ends on"))
        assertTrue(NextTriggerCalculator.formatSummary(d, t, ScheduleType.WEEKLY, setOf(1, 5), 1, RepeatUnit.WEEKS, EndType.AFTER_COUNT, null, 1, Locale.ENGLISH).contains("1 time."))
        assertTrue(NextTriggerCalculator.formatSummary(d, t, ScheduleType.WEEKLY, emptySet(), 1, RepeatUnit.WEEKS, EndType.AFTER_COUNT, null, 3, Locale.ENGLISH).contains("3 times."))
        assertTrue(NextTriggerCalculator.formatSummary(d, t, ScheduleType.MONTHLY, emptySet(), 1, RepeatUnit.MONTHS, EndType.NEVER, null, null, Locale.ENGLISH).contains("repeats every month", ignoreCase = true))
        assertTrue(NextTriggerCalculator.formatSummary(d, t, ScheduleType.YEARLY, emptySet(), 1, RepeatUnit.YEARS, EndType.NEVER, null, null, Locale.ENGLISH).contains("repeats every year", ignoreCase = true))
        assertTrue(NextTriggerCalculator.formatSummary(d, t, ScheduleType.CUSTOM, emptySet(), 1, RepeatUnit.MONTHS, EndType.NEVER, null, null, Locale.ENGLISH).contains("every month", ignoreCase = true))
    }

    @Test
    fun timeUtilsRoundTripsUtcAndEpochDates() {
        assertEquals(LocalTime.of(21, 5), TimeUtils.parseTime("21:05"))
        assertNull(TimeUtils.parseTime("bad"))
        assertEquals("07:09", TimeUtils.formatTimeValue(7, 9))
        assertEquals("07:09", TimeUtils.formatTimeValue(LocalTime.of(7, 9)))

        val date = LocalDate.of(2026, 12, 25)
        val utcMs = TimeUtils.localDateToUtcMillis(date)
        assertEquals(date, TimeUtils.utcMillisToLocalDate(utcMs))
        assertEquals(date, TimeUtils.localDateFromEpoch(utcMs, utc))
    }

    @Test
    fun reelOpenerHandlesNotFoundAndLaunchFailureAndPlayModes() = runBlocking {
        val reel = Reel(id = 5L, url = "https://www.instagram.com/reel/PlayCode5/", note = "Test")
        val seen = mutableListOf<OpenMethod>()

        val failingOpener = ReelOpener(
            loadReelById = { id -> if (id == 5L) reel else null },
            getOpenMethod = { OpenMethod.IN_APP_PLAYER },
            launcher = object : ReelLaunchDelegate {
                override fun launch(method: OpenMethod, reelId: Long, shortcode: String, uri: String): Boolean {
                    seen.add(method)
                    return false
                }
            },
            logger = {}
        )

        assertTrue(failingOpener.open(999L) is OpenResult.NotFound)
        assertTrue(failingOpener.open(5L) is OpenResult.LaunchFailed)
        // openDirectExternal maps IN_APP_PLAYER -> M2_INSTAGRAM_HTTPS
        failingOpener.openDirectExternal(5L)
        assertEquals(OpenMethod.M2_INSTAGRAM_HTTPS, seen.last())
        // openForPlay respects TapAction
        failingOpener.openForPlay(5L, TapAction.IN_APP_PREVIEW)
        assertEquals(OpenMethod.IN_APP_PLAYER, seen.last())
        failingOpener.openForPlay(5L, TapAction.INSTAGRAM)
        assertEquals(OpenMethod.M2_INSTAGRAM_HTTPS, seen.last())
    }

    @Test
    fun mediaIdCodecZeroAndStreakBrokenByTwoDayGap() {
        assertEquals("A", MediaIdCodec.mediaIdToShortcode("0"))
        assertEquals("0", MediaIdCodec.shortcodeToMediaId("A"))

        val today = LocalDate.of(2026, 11, 28)
        val logs = listOf(today.minusDays(2).atTime(12, 0).atZone(utc).toInstant().toEpochMilli())
        val stats = StreakCalculator.compute(logs, today, utc)
        assertEquals(0, stats.currentStreakDays)
        assertTrue(stats.last7Days[4])
        assertFalse(stats.last7Days[5])
        assertFalse(stats.last7Days[6])
    }

    @Test
    fun shareCaptureHandlesNullAndEmptyAndUrlExtractorHelper() {
        val snap = ShareCaptureParser.parse(null, null, emptyList())
        assertEquals("none", snap.mimeType)
        assertNull(snap.extractedUrl)
        assertNotNull(UrlExtractor.validHttpUrlOrNull("https://www.instagram.com/reel/ValidCode1/"))
        assertNull(UrlExtractor.validHttpUrlOrNull("https://example.com/reel/ValidCode1/"))
    }
}
