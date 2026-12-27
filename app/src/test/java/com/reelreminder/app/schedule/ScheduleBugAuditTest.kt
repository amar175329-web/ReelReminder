package com.reelreminder.app.schedule

import com.reelreminder.app.data.EndType
import com.reelreminder.app.data.Reel
import com.reelreminder.app.data.RepeatUnit
import com.reelreminder.app.data.ScheduleType
import com.reelreminder.app.ui.schedule.ScheduleStateLogic
import com.reelreminder.app.ui.schedule.ScheduleUiState
import com.reelreminder.app.util.ReelLifecycleLogic
import com.reelreminder.app.util.TimeUtils
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScheduleBugAuditTest {
    private val utc = ZoneId.of("UTC")

    @Test
    fun previousOccurrenceRespectsWeekdayFilterForDaysRule() {
        // 2026-12-27 is Sunday (7), 2026-12-28 Mon (1), 2026-12-29 Tue (2), 2026-12-30 Wed (3)
        val anchor = ZonedDateTime.of(2026, 12, 28, 9, 0, 0, 0, utc).toInstant() // Monday
        val rule = RecurrenceRule(
            type = RecurrenceRuleType.CALENDAR,
            intervalValue = 1,
            intervalUnit = RepeatUnit.DAYS,
            calendar = CalendarRule(weekdays = listOf(1, 3)), // Mon, Wed only
            timezone = "UTC"
        )
        val before = ZonedDateTime.of(2026, 12, 30, 8, 0, 0, 0, utc).toInstant() // Wed 08:00
        val prev = RecurrenceCalculator.previousOccurrence(anchor, ScheduleType.CUSTOM, rule, before)
        // Must be Monday Dec 28, NOT Tuesday Dec 29!
        assertEquals(anchor, prev)
    }

    @Test
    fun previousOccurrenceRespectsWeekdaysAndEndDateInRestartWindow() {
        val anchor = ZonedDateTime.of(2026, 12, 28, 9, 0, 0, 0, utc).toInstant() // Monday
        val rule = RecurrenceRule(
            type = RecurrenceRuleType.INTERVAL,
            intervalValue = 1,
            intervalUnit = RepeatUnit.HOURS,
            calendar = CalendarRule(weekdays = listOf(1)), // Mondays only
            timeWindow = TimeWindow("09:00", "17:00", TimeWindowMode.RESTART_WINDOW),
            timezone = "UTC",
            end = RecurrenceEnd(type = EndType.ON_DATE, untilDateIso = "2026-12-28")
        )
        val before = ZonedDateTime.of(2026, 12, 30, 12, 0, 0, 0, utc).toInstant() // Wednesday
        val prev = RecurrenceCalculator.previousOccurrence(anchor, ScheduleType.CUSTOM, rule, before)
        // Must stop on Monday Dec 28 at 17:00, NOT return Wednesday Dec 30!
        assertEquals(ZonedDateTime.of(2026, 12, 28, 17, 0, 0, 0, utc).toInstant(), prev)
    }

    @Test
    fun previousOccurrenceDoesNotTruncateAfterCountAbove100() {
        val anchor = ZonedDateTime.of(2026, 1, 1, 9, 0, 0, 0, utc).toInstant()
        val rule = RecurrenceRule(
            type = RecurrenceRuleType.CALENDAR,
            intervalValue = 1,
            intervalUnit = RepeatUnit.DAYS,
            timezone = "UTC",
            end = RecurrenceEnd(type = EndType.AFTER_COUNT, count = 200)
        )
        val before = ZonedDateTime.of(2026, 6, 1, 12, 0, 0, 0, utc).toInstant() // Day #152
        val prev = RecurrenceCalculator.previousOccurrence(anchor, ScheduleType.DAILY, rule, before)
        // Must be 2026-06-01 09:00 (#152), NOT clamped to #100 (2026-04-10)!
        assertEquals(ZonedDateTime.of(2026, 6, 1, 9, 0, 0, 0, utc).toInstant(), prev)
    }

    @Test
    fun validatorAllowsSpecificDatesEvenWhenIntervalTextIsBlank() {
        val anchor = ZonedDateTime.of(2026, 12, 27, 9, 0, 0, 0, utc).toInstant()
        val rule = RecurrenceRule(
            type = RecurrenceRuleType.CALENDAR,
            intervalValue = 1,
            intervalUnit = RepeatUnit.DAYS,
            calendar = CalendarRule(specificDates = listOf("2026-12-30")),
            timezone = "UTC"
        )
        val result = ScheduleValidator.validate(
            startAnchor = anchor,
            scheduleType = ScheduleType.CUSTOM,
            rule = rule,
            now = ZonedDateTime.of(2026, 12, 27, 8, 0, 0, 0, utc).toInstant(),
            rawIntervalText = ""
        )
        assertTrue("Expected valid when specificDates are set, got: ${result.errors}", result.isValid)
    }

    @Test
    fun summaryIncludesWeekdayFilterForCompoundInterval() {
        val anchor = ZonedDateTime.of(2026, 12, 28, 9, 0, 0, 0, utc).toInstant()
        val rule = RecurrenceRule(
            type = RecurrenceRuleType.INTERVAL,
            intervalValue = 1,
            intervalUnit = RepeatUnit.HOURS,
            compoundInterval = CompoundInterval(hours = 1, minutes = 30, seconds = 0),
            calendar = CalendarRule(weekdays = listOf(1, 2, 3, 4, 5)),
            timezone = "UTC"
        )
        val summary = SchedulePreviewGenerator.formatSummary(anchor, ScheduleType.CUSTOM, rule)
        assertTrue("Expected summary to mention weekdays, got: $summary", summary.contains("weekdays"))
    }

    @Test
    fun togglingDoneBackOnForSubMinuteRuleDoesNotSkipImmediateNextSecond() {
        val now = ZonedDateTime.of(2026, 12, 27, 12, 0, 0, 0, utc).toInstant()
        val rule = RecurrenceRule(
            type = RecurrenceRuleType.INTERVAL,
            intervalValue = 1,
            intervalUnit = RepeatUnit.SECONDS,
            timezone = "UTC"
        )
        val reel = Reel(
            id = 1L,
            url = "https://www.instagram.com/reel/ABC123/",
            scheduleType = ScheduleType.CUSTOM,
            time = "12:00:00",
            repeatInterval = 1,
            repeatUnit = RepeatUnit.SECONDS,
            done = true,
            remindEnabled = true,
            startAnchorAt = now.toEpochMilli(),
            startZoneId = "UTC",
            recurrenceRuleJson = RecurrenceCodec.encode(rule)
        )
        val transition = ReelLifecycleLogic.onToggleDone(reel = reel, now = now, zone = utc)
        assertEquals(now.plusSeconds(1).toEpochMilli(), transition.newNextTriggerAt)
    }

    @Test
    fun noOccurrenceValidationMessageMentionsStartDate() {
        val anchor = ZonedDateTime.of(2026, 12, 30, 9, 0, 0, 0, utc).toInstant()
        val rule = RecurrenceRule(
            type = RecurrenceRuleType.CALENDAR,
            intervalValue = 1,
            intervalUnit = RepeatUnit.DAYS,
            calendar = CalendarRule(specificDates = listOf("2026-12-28")),
            timezone = "UTC"
        )
        val result = ScheduleValidator.validate(
            startAnchor = anchor,
            scheduleType = ScheduleType.CUSTOM,
            rule = rule,
            now = ZonedDateTime.of(2026, 12, 27, 8, 0, 0, 0, utc).toInstant()
        )
        assertFalse(result.isValid)
        val msg = result.messageFor(ValidationField.NO_OCCURRENCE)
        assertNotNull(msg)
        assertTrue("Expected message to mention start date, got: $msg", msg!!.contains("start date", ignoreCase = true))
    }

    @Test
    fun customNonWeeklyRuleIgnoresStaleSelectedDaysUnlessFilterExplicitlyEnabled() {
        val state = ScheduleUiState(
            loading = false,
            type = ScheduleType.CUSTOM,
            repeatInterval = 3,
            repeatIntervalText = "3",
            repeatUnit = RepeatUnit.DAYS,
            selectedDays = setOf(7), // stale weekday (e.g. Sunday)
            customWeekdayFilterEnabled = false
        )
        val rule = ScheduleStateLogic.buildRule(state)
        assertTrue("Expected empty weekdays when filter is not enabled, got: ${rule.calendar.weekdays}", rule.calendar.weekdays.isEmpty())

        val filtered = state.copy(customWeekdayFilterEnabled = true, selectedDays = setOf(1, 3, 5))
        assertEquals(listOf(1, 3, 5), ScheduleStateLogic.buildRule(filtered).calendar.weekdays)
    }

    @Test
    fun blankCompoundIntervalFieldsParseAsZeroWhileInvalidFieldsFail() {
        assertEquals(0, ScheduleStateLogic.parseCompoundField(""))
        assertEquals(0, ScheduleStateLogic.parseCompoundField("   "))
        assertEquals(30, ScheduleStateLogic.parseCompoundField("30"))
        assertEquals(-1, ScheduleStateLogic.parseCompoundField("-5"))
        assertEquals(-1, ScheduleStateLogic.parseCompoundField("abc"))
        assertEquals(-1, ScheduleStateLogic.parseCompoundField("999999999999"))

        val state = ScheduleUiState(
            loading = false,
            type = ScheduleType.CUSTOM,
            useCompoundInterval = true,
            compoundHoursText = "",
            compoundMinutesText = "30",
            compoundSecondsText = "",
            dateUtcMillis = TimeUtils.localDateToUtcMillis(LocalDate.of(2026, 12, 27)),
            hour = 12,
            minute = 0
        )
        val rule = ScheduleStateLogic.buildRule(state)
        assertEquals(CompoundInterval(0, 30, 0), rule.compoundInterval)
    }

    @Test
    fun buildRuleDoesNotLeakOrdinalWeekdaysIntoNonMonthlyOrYearlyRules() {
        val state = ScheduleUiState(
            loading = false,
            type = ScheduleType.CUSTOM,
            repeatUnit = RepeatUnit.DAYS,
            monthlyPattern = MonthlyPatternType.ORDINAL_WEEKDAY,
            ordinalValue = 2,
            ordinalWeekday = 1
        )
        val rule = ScheduleStateLogic.buildRule(state)
        assertTrue(rule.calendar.ordinalWeekdays.isEmpty())
    }

    @Test
    fun quickChipsUseSelectedTimezoneInsteadOfDeviceZone() {
        // 2026-12-27 22:30 UTC == 2026-12-28 04:00 Asia/Kolkata == 2026-12-27 17:30 America/New_York
        val now = ZonedDateTime.of(2026, 12, 27, 22, 30, 0, 0, utc).toInstant()
        val kolkataPlus1h = ScheduleStateLogic.quickInOneHour("Asia/Kolkata", now)
        assertEquals(LocalDate.of(2026, 12, 28), kolkataPlus1h.toLocalDate())
        assertEquals(5, kolkataPlus1h.hour)
        assertEquals(0, kolkataPlus1h.minute)

        val nyTonight8 = ScheduleStateLogic.quickTonight8Pm("America/New_York", now)
        assertEquals(LocalDate.of(2026, 12, 27), nyTonight8.toLocalDate())
        assertEquals(20, nyTonight8.hour)

        val kolkataTomorrow7 = ScheduleStateLogic.quickTomorrow7Am("Asia/Kolkata", now)
        assertEquals(LocalDate.of(2026, 12, 29), kolkataTomorrow7)
    }

    @Test
    fun previewUsesPersistedFiredCountForUnchangedEditingSeries() {
        val unchanged = ScheduleUiState(
            loading = false,
            reelId = 42L,
            originalScheduleSignature = "sig-A",
            firedCount = 3
        )
        assertEquals(3, ScheduleStateLogic.effectiveFiredCountForPreview(unchanged, "sig-A"))
        assertEquals(0, ScheduleStateLogic.effectiveFiredCountForPreview(unchanged, "sig-B"))
    }
}
