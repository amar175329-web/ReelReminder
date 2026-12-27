package com.reelreminder.app.schedule

import com.reelreminder.app.data.EndType
import com.reelreminder.app.data.Reel
import com.reelreminder.app.data.RepeatUnit
import com.reelreminder.app.data.ScheduleType
import com.reelreminder.app.util.NextTriggerCalculator
import com.reelreminder.app.util.ReelLifecycleLogic
import com.reelreminder.app.util.TimeUtils
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecurrenceEngineTest {
    private val utc = ZoneId.of("UTC")
    private val ny = ZoneId.of("America/New_York")
    private val kolkata = ZoneId.of("Asia/Kolkata")
    private val baseAnchor = ZonedDateTime.of(2026, 12, 26, 20, 0, 0, 0, utc).toInstant()

    // --- INTERVAL TESTS ---

    @Test
    fun everyOneSecondAdvancesExactlyOneSecond() {
        val rule = RecurrenceRule(
            type = RecurrenceRuleType.INTERVAL,
            intervalValue = 1,
            intervalUnit = RepeatUnit.SECONDS,
            timezone = "UTC"
        )
        val list = RecurrenceCalculator.upcomingOccurrences(baseAnchor, ScheduleType.CUSTOM, rule, baseAnchor, limit = 4)
        assertEquals(
            listOf(
                baseAnchor,
                baseAnchor.plusSeconds(1),
                baseAnchor.plusSeconds(2),
                baseAnchor.plusSeconds(3)
            ),
            list
        )
    }

    @Test
    fun every17SecondsAdvancesAccurately() {
        val rule = RecurrenceRule(
            type = RecurrenceRuleType.INTERVAL,
            intervalValue = 17,
            intervalUnit = RepeatUnit.SECONDS,
            timezone = "UTC"
        )
        val next = RecurrenceCalculator.nextOccurrence(baseAnchor, ScheduleType.CUSTOM, rule, baseAnchor.plusSeconds(18))
        assertEquals(baseAnchor.plusSeconds(34), next)
        assertTrue(RecurrenceCalculator.isValidOccurrence(baseAnchor, ScheduleType.CUSTOM, rule, baseAnchor.plusSeconds(51)))
        assertFalse(RecurrenceCalculator.isValidOccurrence(baseAnchor, ScheduleType.CUSTOM, rule, baseAnchor.plusSeconds(50)))
    }

    @Test
    fun every30MinutesEvery6HoursEvery3Days() {
        val r30m = RecurrenceRule(type = RecurrenceRuleType.INTERVAL, intervalValue = 30, intervalUnit = RepeatUnit.MINUTES, timezone = "UTC")
        assertEquals(baseAnchor.plusSeconds(1800), RecurrenceCalculator.nextOccurrence(baseAnchor, ScheduleType.CUSTOM, r30m, baseAnchor))

        val r6h = RecurrenceRule(type = RecurrenceRuleType.INTERVAL, intervalValue = 6, intervalUnit = RepeatUnit.HOURS, timezone = "UTC")
        assertEquals(baseAnchor.plusSeconds(6 * 3600L), RecurrenceCalculator.nextOccurrence(baseAnchor, ScheduleType.CUSTOM, r6h, baseAnchor))

        val r3d = RecurrenceRule(type = RecurrenceRuleType.CALENDAR, intervalValue = 3, intervalUnit = RepeatUnit.DAYS, timezone = "UTC")
        val list = RecurrenceCalculator.upcomingOccurrences(baseAnchor, ScheduleType.CUSTOM, r3d, baseAnchor, limit = 3)
        assertEquals(
            listOf(
                LocalDate.of(2026, 12, 26),
                LocalDate.of(2026, 12, 29),
                LocalDate.of(2027, 1, 1)
            ),
            list.map { it.atZone(utc).toLocalDate() }
        )
    }

    @Test
    fun every2WeeksEvery3MonthsEvery5YearsEvery2Decades() {
        val r2w = RecurrenceRule(type = RecurrenceRuleType.CALENDAR, intervalValue = 2, intervalUnit = RepeatUnit.WEEKS, timezone = "UTC")
        val wList = RecurrenceCalculator.upcomingOccurrences(baseAnchor, ScheduleType.CUSTOM, r2w, baseAnchor, limit = 3)
        assertEquals(
            listOf(LocalDate.of(2026, 12, 26), LocalDate.of(2027, 1, 9), LocalDate.of(2027, 1, 23)),
            wList.map { it.atZone(utc).toLocalDate() }
        )

        val r3m = RecurrenceRule(type = RecurrenceRuleType.CALENDAR, intervalValue = 3, intervalUnit = RepeatUnit.MONTHS, timezone = "UTC")
        val mList = RecurrenceCalculator.upcomingOccurrences(baseAnchor, ScheduleType.CUSTOM, r3m, baseAnchor, limit = 3)
        assertEquals(
            listOf(LocalDate.of(2026, 12, 26), LocalDate.of(2027, 3, 26), LocalDate.of(2027, 6, 26)),
            mList.map { it.atZone(utc).toLocalDate() }
        )

        val r5y = RecurrenceRule(type = RecurrenceRuleType.CALENDAR, intervalValue = 5, intervalUnit = RepeatUnit.YEARS, timezone = "UTC")
        val yList = RecurrenceCalculator.upcomingOccurrences(baseAnchor, ScheduleType.CUSTOM, r5y, baseAnchor, limit = 3)
        assertEquals(
            listOf(2026, 2031, 2036),
            yList.map { it.atZone(utc).year }
        )

        val r2dec = RecurrenceRule(type = RecurrenceRuleType.CALENDAR, intervalValue = 2, intervalUnit = RepeatUnit.DECADES, timezone = "UTC")
        val decList = RecurrenceCalculator.upcomingOccurrences(baseAnchor, ScheduleType.CUSTOM, r2dec, baseAnchor, limit = 4)
        assertEquals(listOf(2026, 2046, 2066, 2086), decList.map { it.atZone(utc).year })
    }

    @Test
    fun compoundIntervalOneHourThirtyMinutes() {
        val rule = RecurrenceRule(
            type = RecurrenceRuleType.INTERVAL,
            compoundInterval = CompoundInterval(hours = 1, minutes = 30, seconds = 0),
            timezone = "UTC"
        )
        val list = RecurrenceCalculator.upcomingOccurrences(baseAnchor, ScheduleType.CUSTOM, rule, baseAnchor, limit = 3)
        assertEquals(
            listOf(baseAnchor, baseAnchor.plusSeconds(5400), baseAnchor.plusSeconds(10800)),
            list
        )
    }

    // --- CALENDAR TESTS ---

    @Test
    fun weeklyWednesdayMondayFridayWeekdaysWeekends() {
        val wedRule = RecurrenceRule(
            type = RecurrenceRuleType.CALENDAR,
            intervalValue = 1,
            intervalUnit = RepeatUnit.WEEKS,
            calendar = CalendarRule(weekdays = listOf(3)),
            timezone = "UTC"
        )
        val firstWed = RecurrenceCalculator.nextOccurrence(baseAnchor, ScheduleType.WEEKLY, wedRule, baseAnchor, inclusive = true)
        assertEquals(LocalDate.of(2026, 12, 30), firstWed!!.atZone(utc).toLocalDate())

        val mfRule = RecurrenceRule(
            type = RecurrenceRuleType.CALENDAR,
            intervalValue = 2,
            intervalUnit = RepeatUnit.WEEKS,
            calendar = CalendarRule(weekdays = listOf(1, 5)),
            timezone = "UTC"
        )
        val mfAnchor = ZonedDateTime.of(2026, 12, 28, 9, 0, 0, 0, utc).toInstant() // Monday
        val mfList = RecurrenceCalculator.upcomingOccurrences(mfAnchor, ScheduleType.CUSTOM, mfRule, mfAnchor, limit = 4)
        assertEquals(
            listOf(
                LocalDate.of(2026, 12, 28), // Mon wk 0
                LocalDate.of(2027, 1, 1),   // Fri wk 0
                LocalDate.of(2027, 1, 11),  // Mon wk 2
                LocalDate.of(2027, 1, 15)   // Fri wk 2
            ),
            mfList.map { it.atZone(utc).toLocalDate() }
        )

        val weekdaysRule = RecurrenceRule(
            type = RecurrenceRuleType.CALENDAR,
            intervalValue = 1,
            intervalUnit = RepeatUnit.WEEKS,
            calendar = CalendarRule(weekdays = listOf(1, 2, 3, 4, 5)),
            timezone = "UTC"
        )
        val wdList = RecurrenceCalculator.upcomingOccurrences(baseAnchor, ScheduleType.WEEKLY, weekdaysRule, baseAnchor, limit = 3)
        assertEquals(
            listOf(LocalDate.of(2026, 12, 28), LocalDate.of(2026, 12, 29), LocalDate.of(2026, 12, 30)),
            wdList.map { it.atZone(utc).toLocalDate() }
        )

        val weekendsRule = RecurrenceRule(
            type = RecurrenceRuleType.CALENDAR,
            intervalValue = 1,
            intervalUnit = RepeatUnit.WEEKS,
            calendar = CalendarRule(weekdays = listOf(6, 7)),
            timezone = "UTC"
        )
        val weList = RecurrenceCalculator.upcomingOccurrences(baseAnchor, ScheduleType.WEEKLY, weekendsRule, baseAnchor, limit = 3)
        assertEquals(
            listOf(LocalDate.of(2026, 12, 26), LocalDate.of(2026, 12, 27), LocalDate.of(2027, 1, 2)),
            weList.map { it.atZone(utc).toLocalDate() }
        )
    }

    @Test
    fun monthlyOrdinalFirstMondayLastFridayAndFifthWeekday() {
        val anchor = ZonedDateTime.of(2026, 1, 1, 9, 0, 0, 0, utc).toInstant()
        val firstMon = RecurrenceRule(
            type = RecurrenceRuleType.CALENDAR,
            intervalValue = 1,
            intervalUnit = RepeatUnit.MONTHS,
            calendar = CalendarRule(
                monthlyPattern = MonthlyPatternType.ORDINAL_WEEKDAY,
                ordinalWeekdays = listOf(OrdinalWeekday(1, 1))
            ),
            timezone = "UTC"
        )
        val list1 = RecurrenceCalculator.upcomingOccurrences(anchor, ScheduleType.CUSTOM, firstMon, anchor, limit = 3)
        assertEquals(
            listOf(LocalDate.of(2026, 1, 5), LocalDate.of(2026, 2, 2), LocalDate.of(2026, 3, 2)),
            list1.map { it.atZone(utc).toLocalDate() }
        )

        val lastFri = RecurrenceRule(
            type = RecurrenceRuleType.CALENDAR,
            intervalValue = 1,
            intervalUnit = RepeatUnit.MONTHS,
            calendar = CalendarRule(
                monthlyPattern = MonthlyPatternType.ORDINAL_WEEKDAY,
                ordinalWeekdays = listOf(OrdinalWeekday(OrdinalWeekday.LAST, 5))
            ),
            timezone = "UTC"
        )
        val list2 = RecurrenceCalculator.upcomingOccurrences(anchor, ScheduleType.CUSTOM, lastFri, anchor, limit = 3)
        assertEquals(
            listOf(LocalDate.of(2026, 1, 30), LocalDate.of(2026, 2, 27), LocalDate.of(2026, 3, 27)),
            list2.map { it.atZone(utc).toLocalDate() }
        )

        // 5th Monday exists in March 2026 (Mar 30), NOT in Feb 2026 or Apr 2026
        val fifthMon = RecurrenceRule(
            type = RecurrenceRuleType.CALENDAR,
            intervalValue = 1,
            intervalUnit = RepeatUnit.MONTHS,
            calendar = CalendarRule(
                monthlyPattern = MonthlyPatternType.ORDINAL_WEEKDAY,
                ordinalWeekdays = listOf(OrdinalWeekday(5, 1))
            ),
            timezone = "UTC"
        )
        val list5 = RecurrenceCalculator.upcomingOccurrences(anchor, ScheduleType.CUSTOM, fifthMon, anchor, limit = 2)
        assertEquals(
            listOf(LocalDate.of(2026, 3, 30), LocalDate.of(2026, 6, 29)),
            list5.map { it.atZone(utc).toLocalDate() }
        )
    }

    @Test
    fun monthly31stRespectsMissingDayPolicyAndNeverDriftsAnchor() {
        val anchor = ZonedDateTime.of(2026, 1, 31, 9, 0, 0, 0, utc).toInstant()
        val lastDayRule = RecurrenceRule(
            type = RecurrenceRuleType.CALENDAR,
            intervalValue = 1,
            intervalUnit = RepeatUnit.MONTHS,
            calendar = CalendarRule(
                monthlyPattern = MonthlyPatternType.SPECIFIC_DAYS,
                monthDays = listOf(31),
                missingDayPolicy = MissingDayPolicy.LAST_DAY
            ),
            timezone = "UTC"
        )
        val listClamp = RecurrenceCalculator.upcomingOccurrences(anchor, ScheduleType.MONTHLY, lastDayRule, anchor, limit = 4)
        assertEquals(
            listOf(
                LocalDate.of(2026, 1, 31),
                LocalDate.of(2026, 2, 28),
                LocalDate.of(2026, 3, 31), // anchor MUST NOT drift to 28!
                LocalDate.of(2026, 4, 30)
            ),
            listClamp.map { it.atZone(utc).toLocalDate() }
        )

        // Verify Reel anchor persistence regression fix via NextTriggerCalculator.nextAfter
        val febTrigger = ZonedDateTime.of(2026, 2, 28, 9, 0, 0, 0, utc).toInstant().toEpochMilli()
        val reel = Reel(
            id = 7L,
            url = "https://www.instagram.com/reel/AnchorTest1/",
            scheduleType = ScheduleType.MONTHLY,
            time = "09:00",
            nextTriggerAt = febTrigger,
            startAnchorAt = anchor.toEpochMilli(),
            startZoneId = "UTC",
            recurrenceRuleJson = RecurrenceCodec.encode(lastDayRule)
        )
        val afterFeb = NextTriggerCalculator.nextAfter(reel, from = Instant.ofEpochMilli(febTrigger), zone = utc)
        assertEquals(LocalDate.of(2026, 3, 31), Instant.ofEpochMilli(afterFeb).atZone(utc).toLocalDate())

        val skipRule = lastDayRule.copy(calendar = lastDayRule.calendar.copy(missingDayPolicy = MissingDayPolicy.SKIP))
        val listSkip = RecurrenceCalculator.upcomingOccurrences(anchor, ScheduleType.CUSTOM, skipRule, anchor, limit = 3)
        assertEquals(
            listOf(
                LocalDate.of(2026, 1, 31),
                LocalDate.of(2026, 3, 31),
                LocalDate.of(2026, 5, 31)
            ),
            listSkip.map { it.atZone(utc).toLocalDate() }
        )
    }

    @Test
    fun yearlyDec26AndFeb29ExplicitLeapDayPolicies() {
        val decRule = RecurrenceRule(
            type = RecurrenceRuleType.CALENDAR,
            intervalValue = 1,
            intervalUnit = RepeatUnit.YEARS,
            calendar = CalendarRule(months = listOf(12), monthDays = listOf(26)),
            timezone = "UTC"
        )
        val decList = RecurrenceCalculator.upcomingOccurrences(baseAnchor, ScheduleType.YEARLY, decRule, baseAnchor, limit = 3)
        assertEquals(
            listOf(LocalDate.of(2026, 12, 26), LocalDate.of(2027, 12, 26), LocalDate.of(2028, 12, 26)),
            decList.map { it.atZone(utc).toLocalDate() }
        )

        val leapAnchor = ZonedDateTime.of(2024, 2, 29, 9, 0, 0, 0, utc).toInstant()
        val leapSkip = RecurrenceRule(
            type = RecurrenceRuleType.CALENDAR,
            intervalValue = 1,
            intervalUnit = RepeatUnit.YEARS,
            calendar = CalendarRule(months = listOf(2), monthDays = listOf(29), leapDayPolicy = LeapDayPolicy.SKIP),
            timezone = "UTC"
        )
        assertEquals(
            listOf(LocalDate.of(2024, 2, 29), LocalDate.of(2028, 2, 29)),
            RecurrenceCalculator.upcomingOccurrences(leapAnchor, ScheduleType.YEARLY, leapSkip, leapAnchor, limit = 2)
                .map { it.atZone(utc).toLocalDate() }
        )

        val leapFeb28 = leapSkip.copy(calendar = leapSkip.calendar.copy(leapDayPolicy = LeapDayPolicy.FEB_28))
        assertEquals(
            listOf(LocalDate.of(2024, 2, 29), LocalDate.of(2025, 2, 28), LocalDate.of(2028, 2, 29)),
            RecurrenceCalculator.upcomingOccurrences(leapAnchor, ScheduleType.YEARLY, leapFeb28, leapAnchor, limit = 5)
                .map { it.atZone(utc).toLocalDate() }
                .let { listOf(it[0], it[1], it[4]) }
        )

        // First Monday of September yearly
        val laborAnchor = ZonedDateTime.of(2026, 1, 1, 10, 0, 0, 0, utc).toInstant()
        val laborRule = RecurrenceRule(
            type = RecurrenceRuleType.CALENDAR,
            intervalValue = 1,
            intervalUnit = RepeatUnit.YEARS,
            calendar = CalendarRule(
                months = listOf(9),
                monthlyPattern = MonthlyPatternType.ORDINAL_WEEKDAY,
                ordinalWeekdays = listOf(OrdinalWeekday(1, 1))
            ),
            timezone = "UTC"
        )
        assertEquals(
            listOf(LocalDate.of(2026, 9, 7), LocalDate.of(2027, 9, 6)),
            RecurrenceCalculator.upcomingOccurrences(laborAnchor, ScheduleType.CUSTOM, laborRule, laborAnchor, limit = 2)
                .map { it.atZone(utc).toLocalDate() }
        )
    }

    @Test
    fun specificDatesAndMultipleTimesOfDay() {
        val rule = RecurrenceRule(
            type = RecurrenceRuleType.CALENDAR,
            intervalValue = 1,
            intervalUnit = RepeatUnit.DAYS,
            calendar = CalendarRule(
                specificDates = listOf("2026-12-26", "2027-01-01", "2027-08-15"),
                timesOfDay = listOf("09:00", "17:00")
            ),
            timezone = "UTC"
        )
        val anchor = ZonedDateTime.of(2026, 12, 26, 0, 0, 0, 0, utc).toInstant()
        val list = RecurrenceCalculator.upcomingOccurrences(anchor, ScheduleType.CUSTOM, rule, anchor, limit = 6)
        assertEquals(6, list.size)
        assertEquals(LocalDate.of(2026, 12, 26), list[0].atZone(utc).toLocalDate())
        assertEquals(LocalTime.of(9, 0), list[0].atZone(utc).toLocalTime())
        assertEquals(LocalTime.of(17, 0), list[1].atZone(utc).toLocalTime())
        assertEquals(LocalDate.of(2027, 8, 15), list[5].atZone(utc).toLocalDate())
    }

    // --- ENDING TESTS ---

    @Test
    fun endConditionsNeverOnDateInclusiveAfter1AndAfter10() {
        val dailyRule = RecurrenceRule(type = RecurrenceRuleType.CALENDAR, intervalValue = 1, intervalUnit = RepeatUnit.DAYS, timezone = "UTC")

        // Never
        assertFalse(RecurrenceCalculator.hasEnded(baseAnchor, ScheduleType.DAILY, dailyRule, baseAnchor.plusSeconds(86400 * 100L)))

        // On date (inclusive)
        val untilRule = dailyRule.copy(end = RecurrenceEnd(EndType.ON_DATE, untilDateIso = "2026-12-28"))
        val untilList = RecurrenceCalculator.upcomingOccurrences(baseAnchor, ScheduleType.DAILY, untilRule, baseAnchor, limit = 10)
        assertEquals(
            listOf(LocalDate.of(2026, 12, 26), LocalDate.of(2026, 12, 27), LocalDate.of(2026, 12, 28)),
            untilList.map { it.atZone(utc).toLocalDate() }
        )

        // After 1 occurrence (start counts as #1)
        val after1 = dailyRule.copy(end = RecurrenceEnd(EndType.AFTER_COUNT, count = 1))
        val list1 = RecurrenceCalculator.upcomingOccurrences(baseAnchor, ScheduleType.DAILY, after1, baseAnchor, limit = 5)
        assertEquals(1, list1.size)
        assertEquals(baseAnchor, list1[0])
        assertTrue(RecurrenceCalculator.hasEnded(baseAnchor, ScheduleType.DAILY, after1, baseAnchor, firedCount = 1))

        // After 10 occurrences
        val after10 = dailyRule.copy(end = RecurrenceEnd(EndType.AFTER_COUNT, count = 10))
        val list10 = RecurrenceCalculator.upcomingOccurrences(baseAnchor, ScheduleType.DAILY, after10, baseAnchor, limit = 20)
        assertEquals(10, list10.size)
        assertEquals(LocalDate.of(2027, 1, 4), list10.last().atZone(utc).toLocalDate())
    }

    // --- DST, TIMEZONE, WINDOWS, EXCLUSIONS, MISSED OCCURRENCES ---

    @Test
    fun dstPreservesLocalWallClockForCalendarAndExactDurationForElapsed() {
        // US spring-forward: 2026-03-08 02:00 -> 03:00 in America/New_York
        val anchorNy = ZonedDateTime.of(2026, 3, 7, 9, 0, 0, 0, ny).toInstant()
        val calDaily = RecurrenceRule(
            type = RecurrenceRuleType.CALENDAR,
            intervalValue = 1,
            intervalUnit = RepeatUnit.DAYS,
            timezone = "America/New_York"
        )
        val nextCal = RecurrenceCalculator.nextOccurrence(anchorNy, ScheduleType.DAILY, calDaily, anchorNy)!!
        assertEquals(LocalTime.of(9, 0), nextCal.atZone(ny).toLocalTime())
        assertEquals(23 * 3600L, nextCal.epochSecond - anchorNy.epochSecond)

        val elapsed24h = RecurrenceRule(
            type = RecurrenceRuleType.INTERVAL,
            intervalValue = 24,
            intervalUnit = RepeatUnit.HOURS,
            timezone = "America/New_York"
        )
        val nextElapsed = RecurrenceCalculator.nextOccurrence(anchorNy, ScheduleType.CUSTOM, elapsed24h, anchorNy)!!
        assertEquals(24 * 3600L, nextElapsed.epochSecond - anchorNy.epochSecond)
        assertEquals(LocalTime.of(10, 0), nextElapsed.atZone(ny).toLocalTime())
    }

    @Test
    fun fixedTimezoneDoesNotShiftAcrossDeviceZones() {
        val anchorIst = ZonedDateTime.of(2026, 12, 26, 20, 0, 0, 0, kolkata).toInstant()
        val rule = RecurrenceRule(
            type = RecurrenceRuleType.CALENDAR,
            intervalValue = 1,
            intervalUnit = RepeatUnit.DAYS,
            timezone = "Asia/Kolkata"
        )
        val next = RecurrenceCalculator.nextOccurrence(anchorIst, ScheduleType.DAILY, rule, anchorIst)!!
        assertEquals(LocalTime.of(20, 0), next.atZone(kolkata).toLocalTime())
        assertEquals(LocalDate.of(2026, 12, 27), next.atZone(kolkata).toLocalDate())
    }

    @Test
    fun timeWindowAnchorVsRestartAndExclusions() {
        val start = ZonedDateTime.of(2026, 12, 26, 16, 45, 0, 0, utc).toInstant()
        val anchorMode = RecurrenceRule(
            type = RecurrenceRuleType.INTERVAL,
            intervalValue = 30,
            intervalUnit = RepeatUnit.MINUTES,
            timezone = "UTC",
            timeWindow = TimeWindow("09:00", "17:00", TimeWindowMode.ANCHOR)
        )
        // 16:45 -> 17:15 (outside) -> jumps overnight -> 09:15 (preserving :15/:45 phase!)
        val nextAnchor = RecurrenceCalculator.nextOccurrence(start, ScheduleType.CUSTOM, anchorMode, start)!!
        assertEquals(ZonedDateTime.of(2026, 12, 27, 9, 15, 0, 0, utc).toInstant(), nextAnchor)

        val restartMode = anchorMode.copy(timeWindow = TimeWindow("09:00", "17:00", TimeWindowMode.RESTART_WINDOW))
        val firstRestart = RecurrenceCalculator.nextOccurrence(start, ScheduleType.CUSTOM, restartMode, start)!!
        assertEquals(ZonedDateTime.of(2026, 12, 26, 17, 0, 0, 0, utc).toInstant(), firstRestart)
        val nextDayRestart = RecurrenceCalculator.nextOccurrence(start, ScheduleType.CUSTOM, restartMode, firstRestart)!!
        assertEquals(ZonedDateTime.of(2026, 12, 27, 9, 0, 0, 0, utc).toInstant(), nextDayRestart)

        // Exclusions: skip specific date, range, and weekday
        val exRule = RecurrenceRule(
            type = RecurrenceRuleType.CALENDAR,
            intervalValue = 1,
            intervalUnit = RepeatUnit.DAYS,
            timezone = "UTC",
            excludedDates = listOf("2026-12-27"),
            excludedDateRanges = listOf(DateRange("2026-12-28", "2026-12-29")),
            excludedWeekdays = listOf(3) // Wednesday 2026-12-30
        )
        val afterEx = RecurrenceCalculator.nextOccurrence(baseAnchor, ScheduleType.DAILY, exRule, baseAnchor)!!
        assertEquals(LocalDate.of(2026, 12, 31), afterEx.atZone(utc).toLocalDate())
    }

    @Test
    fun missedOccurrencePoliciesAndPreviousOccurrence() {
        val dailyRule = RecurrenceRule(
            type = RecurrenceRuleType.CALENDAR,
            intervalValue = 1,
            intervalUnit = RepeatUnit.DAYS,
            timezone = "UTC"
        )
        val lastScheduled = baseAnchor
        val now = baseAnchor.plusSeconds(86400L * 10L + 60L)

        assertTrue(
            RecurrenceCalculator.resolveMissedOccurrences(
                baseAnchor, ScheduleType.DAILY, dailyRule.copy(missedPolicy = MissedOccurrencePolicy.SKIP),
                lastScheduled, now
            ).isEmpty()
        )
        val catchOne = RecurrenceCalculator.resolveMissedOccurrences(
            baseAnchor, ScheduleType.DAILY, dailyRule.copy(missedPolicy = MissedOccurrencePolicy.CATCH_UP_ONE),
            lastScheduled, now
        )
        assertEquals(1, catchOne.size)
        val catchSafe = RecurrenceCalculator.resolveMissedOccurrences(
            baseAnchor, ScheduleType.DAILY, dailyRule.copy(missedPolicy = MissedOccurrencePolicy.CATCH_UP_ALL_SAFE),
            lastScheduled, now, maxSafeCatchUp = 5
        )
        assertEquals(5, catchSafe.size)

        val prev = RecurrenceCalculator.previousOccurrence(baseAnchor, ScheduleType.DAILY, dailyRule, baseAnchor.plusSeconds(86400L * 3L + 5L))
        assertEquals(baseAnchor.plusSeconds(86400L * 3L), prev)
    }

    // --- VALIDATION, CODEC, PREVIEW, CAPABILITIES, LIFECYCLE ---

    @Test
    fun validatorRejectsInvalidInputsAndUnreachableSchedules() {
        val now = baseAnchor.minusSeconds(3600)

        assertFalse(ScheduleValidator.parseAndValidateInterval("", RepeatUnit.DAYS).second == null)
        assertFalse(ScheduleValidator.parseAndValidateInterval("0", RepeatUnit.SECONDS).second == null)
        assertFalse(ScheduleValidator.parseAndValidateInterval("-4", RepeatUnit.MINUTES).second == null)
        assertFalse(ScheduleValidator.parseAndValidateInterval("99999", RepeatUnit.DECADES).second == null)
        assertEquals(17, ScheduleValidator.parseAndValidateInterval("17", RepeatUnit.SECONDS).first)

        // End date before start date
        val badEnd = RecurrenceRule(
            type = RecurrenceRuleType.CALENDAR,
            intervalValue = 1,
            intervalUnit = RepeatUnit.DAYS,
            timezone = "UTC",
            end = RecurrenceEnd(EndType.ON_DATE, untilDateIso = "2026-12-20")
        )
        assertFalse(ScheduleValidator.validate(baseAnchor, ScheduleType.DAILY, badEnd, now).isValid)

        // Weekly with no days selected
        val noDays = RecurrenceRule(type = RecurrenceRuleType.CALENDAR, intervalValue = 1, intervalUnit = RepeatUnit.WEEKS, timezone = "UTC")
        assertNotNull(ScheduleValidator.validate(baseAnchor, ScheduleType.WEEKLY, noDays, now).messageFor(ValidationField.WEEKDAYS))

        // All selected weekdays excluded
        val allExcluded = RecurrenceRule(
            type = RecurrenceRuleType.CALENDAR,
            intervalValue = 1,
            intervalUnit = RepeatUnit.WEEKS,
            calendar = CalendarRule(weekdays = listOf(1, 5)),
            excludedWeekdays = listOf(1, 5),
            timezone = "UTC"
        )
        assertFalse(ScheduleValidator.validate(baseAnchor, ScheduleType.WEEKLY, allExcluded, now).isValid)

        // Same start/end time window
        val badWindow = RecurrenceRule(
            type = RecurrenceRuleType.INTERVAL,
            intervalValue = 10,
            intervalUnit = RepeatUnit.MINUTES,
            timeWindow = TimeWindow("09:00", "09:00"),
            timezone = "UTC"
        )
        assertNotNull(ScheduleValidator.validate(baseAnchor, ScheduleType.CUSTOM, badWindow, now).messageFor(ValidationField.TIME_WINDOW))
    }

    @Test
    fun codecRoundTripsFullRuleAndRejectsCorruptJson() {
        val original = RecurrenceRule(
            type = RecurrenceRuleType.INTERVAL,
            intervalValue = 17,
            intervalUnit = RepeatUnit.SECONDS,
            compoundInterval = CompoundInterval(1, 30, 15),
            calendar = CalendarRule(
                weekdays = listOf(1, 3, 5),
                monthlyPattern = MonthlyPatternType.ORDINAL_WEEKDAY,
                monthDays = listOf(1, 15, 31),
                months = listOf(1, 9),
                ordinalWeekdays = listOf(OrdinalWeekday(OrdinalWeekday.LAST, 5)),
                specificDates = listOf("2026-12-26"),
                timesOfDay = listOf("09:00", "17:30:15"),
                weekStart = 7,
                missingDayPolicy = MissingDayPolicy.SKIP,
                leapDayPolicy = LeapDayPolicy.SKIP
            ),
            timezone = "Asia/Kolkata",
            timeWindow = TimeWindow("09:00", "17:00", TimeWindowMode.RESTART_WINDOW),
            excludedDates = listOf("2026-12-25"),
            excludedDateRanges = listOf(DateRange("2027-01-01", "2027-01-05")),
            excludedWeekdays = listOf(7),
            missedPolicy = MissedOccurrencePolicy.CATCH_UP_ALL_SAFE,
            end = RecurrenceEnd(EndType.AFTER_COUNT, count = 10)
        )
        val encoded = RecurrenceCodec.encode(original)
        val decoded = RecurrenceCodec.decode(encoded)
        assertEquals(original, decoded)

        assertNull(RecurrenceCodec.decode(null))
        assertNull(RecurrenceCodec.decode("{not-json"))
        assertNull(RecurrenceCodec.decode("""{"type":"INTERVAL","intervalValue":0,"intervalUnit":"DAYS"}"""))
    }

    @Test
    fun previewSummaryAndCapabilityCheckerAreAccurateAndHonest() {
        val rule = RecurrenceRule(
            type = RecurrenceRuleType.CALENDAR,
            intervalValue = 2,
            intervalUnit = RepeatUnit.WEEKS,
            calendar = CalendarRule(weekdays = listOf(1, 5)),
            timezone = "UTC"
        )
        val summary = SchedulePreviewGenerator.formatSummary(baseAnchor, ScheduleType.CUSTOM, rule, Locale.ENGLISH)
        assertTrue(summary.contains("Sat, 26 Dec 2026"))
        assertTrue(summary.contains("8:00 pm"))
        assertTrue(summary.contains("every 2 weeks on Monday and Friday"))
        assertTrue(summary.contains("Never ends."))

        val subMinRule = RecurrenceRule(type = RecurrenceRuleType.INTERVAL, intervalValue = 17, intervalUnit = RepeatUnit.SECONDS, timezone = "UTC")
        val reportSub = PlatformCapabilityChecker.evaluate(
            PlatformCapabilityInput(true, true, true, true, false),
            ScheduleType.CUSTOM,
            subMinRule
        )
        assertEquals(DeliveryTier.EXACT_FOREGROUND_ONLY, reportSub.tier)

        val reportBlocked = PlatformCapabilityChecker.evaluate(
            PlatformCapabilityInput(false, true, true, true, false),
            ScheduleType.DAILY,
            rule
        )
        assertEquals(DeliveryTier.NOTIFICATIONS_BLOCKED, reportBlocked.tier)

        val reportInexact = PlatformCapabilityChecker.evaluate(
            PlatformCapabilityInput(true, true, false, false, false),
            ScheduleType.DAILY,
            rule
        )
        assertEquals(DeliveryTier.INEXACT_BEST_EFFORT, reportInexact.tier)
        assertTrue(reportInexact.warnings.isNotEmpty())
    }

    @Test
    fun notificationDoneAdvancesIntradayReminderToNextSameDaySlot() {
        val anchor = ZonedDateTime.of(2026, 12, 26, 9, 0, 0, 0, utc).toInstant()
        val multiRule = RecurrenceRule(
            type = RecurrenceRuleType.CALENDAR,
            intervalValue = 1,
            intervalUnit = RepeatUnit.DAYS,
            calendar = CalendarRule(timesOfDay = listOf("09:00", "13:00", "17:00")),
            timezone = "UTC"
        )
        val reel = Reel(
            id = 55L,
            url = "https://www.instagram.com/reel/MultiTime1/",
            scheduleType = ScheduleType.CUSTOM,
            time = "09:00",
            nextTriggerAt = anchor.toEpochMilli(),
            startAnchorAt = anchor.toEpochMilli(),
            startZoneId = "UTC",
            recurrenceRuleJson = RecurrenceCodec.encode(multiRule)
        )
        val result = ReelLifecycleLogic.onNotificationDone(reel, now = anchor.plusSeconds(5), zone = utc)
        assertFalse(result.newDone)
        assertTrue(result.shouldScheduleAlarm)
        assertEquals(
            ZonedDateTime.of(2026, 12, 26, 13, 0, 0, 0, utc).toInstant().toEpochMilli(),
            result.newNextTriggerAt
        )
    }

    @Test
    fun timeUtilsParsesSecondsAndEverySecondWithWindowJumpsFast() {
        assertEquals(LocalTime.of(20, 15, 42), TimeUtils.parseTime("20:15:42"))
        assertEquals(LocalTime.of(9, 5), TimeUtils.parseTime("09:05"))
        assertNull(TimeUtils.parseTime("25:00:00"))

        val rule = RecurrenceRule(
            type = RecurrenceRuleType.INTERVAL,
            intervalValue = 1,
            intervalUnit = RepeatUnit.SECONDS,
            timezone = "UTC",
            timeWindow = TimeWindow("09:00", "17:00", TimeWindowMode.ANCHOR)
        )
        val t0 = Instant.now()
        val start = ZonedDateTime.of(2026, 12, 26, 17, 0, 0, 0, utc).toInstant()
        val next = RecurrenceCalculator.nextOccurrence(start, ScheduleType.CUSTOM, rule, start)!!
        assertEquals(ZonedDateTime.of(2026, 12, 27, 9, 0, 0, 0, utc).toInstant(), next)
        assertTrue("Expected fast O(1) window jump", java.time.Duration.between(t0, Instant.now()).toMillis() < 500)
    }

    @Test
    fun overnightWindowExcludedDateDoesNotSkipNextDayEarlyMorningTail() {
        // Window 22:00 -> 06:00, every 1 hour, exclude 2026-12-26 (Saturday).
        // Anchor is 2026-12-25 23:00 -> next valid slot should be 2026-12-27 00:00 (NOT 2026-12-27 22:00!).
        val anchor = ZonedDateTime.of(2026, 12, 25, 23, 0, 0, 0, utc).toInstant()
        val rule = RecurrenceRule(
            type = RecurrenceRuleType.INTERVAL,
            intervalValue = 1,
            intervalUnit = RepeatUnit.HOURS,
            timezone = "UTC",
            timeWindow = TimeWindow("22:00", "06:00", TimeWindowMode.ANCHOR),
            excludedDates = listOf("2026-12-26")
        )
        val next = RecurrenceCalculator.nextOccurrence(anchor, ScheduleType.CUSTOM, rule, anchor)!!
        assertEquals(ZonedDateTime.of(2026, 12, 27, 0, 0, 0, 0, utc).toInstant(), next)
    }

    @Test
    fun codecDropsZeroLengthTimeWindowEvenWithMixedSecondFormatting() {
        val raw = """
            {
              "version": 1,
              "type": "INTERVAL",
              "intervalValue": 30,
              "intervalUnit": "MINUTES",
              "timezone": "UTC",
              "timeWindow": {
                "startTime": "09:00",
                "endTime": "09:00:00",
                "mode": "ANCHOR"
              },
              "end": { "type": "NEVER" }
            }
        """.trimIndent()
        val decoded = RecurrenceCodec.decode(raw)
        assertNotNull(decoded)
        assertNull(decoded!!.timeWindow)
    }
}
