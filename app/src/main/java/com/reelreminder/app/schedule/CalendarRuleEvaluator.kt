package com.reelreminder.app.schedule

import com.reelreminder.app.util.TimeUtils
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.Year
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters

/**
 * Pure calendar evaluation helpers for RecurrenceCalculator and ScheduleValidator.
 * All date calculations operate on LocalDate / YearMonth in the caller's chosen ZoneId
 * so month lengths, leap years, and week boundaries never silently overflow.
 */
object CalendarRuleEvaluator {

    fun resolveEffectiveTimes(rule: RecurrenceRule, anchorTime: LocalTime): List<LocalTime> {
        val parsed = rule.calendar.timesOfDay
            .mapNotNull { TimeUtils.parseTime(it) }
            .distinct()
            .sorted()
        return if (parsed.isEmpty()) listOf(anchorTime) else parsed
    }

    fun isDateExcluded(date: LocalDate, rule: RecurrenceRule): Boolean {
        if (date.dayOfWeek.value in rule.excludedWeekdays) return true
        val iso = date.toString()
        if (iso in rule.excludedDates) return true
        for (range in rule.excludedDateRanges) {
            val start = runCatching { LocalDate.parse(range.startDateIso) }.getOrNull() ?: continue
            val end = runCatching { LocalDate.parse(range.endDateIso) }.getOrNull() ?: continue
            if (!date.isBefore(start) && !date.isAfter(end)) return true
        }
        return false
    }

    fun isInTimeWindow(time: LocalTime, window: TimeWindow?): Boolean {
        if (window == null) return true
        val start = TimeUtils.parseTime(window.startTime) ?: return true
        val end = TimeUtils.parseTime(window.endTime) ?: return true
        if (start == end) return false
        return if (start.isBefore(end)) {
            !time.isBefore(start) && !time.isAfter(end)
        } else {
            // Overnight window, e.g. 22:00 -> 06:00
            !time.isBefore(start) || !time.isAfter(end)
        }
    }

    /**
     * Returns the start-of-week LocalDate containing [date], using ISO [weekStartIso] (Mon=1..Sun=7).
     */
    fun weekStartOf(date: LocalDate, weekStartIso: Int): LocalDate {
        val start = weekStartIso.coerceIn(1, 7)
        val diff = (date.dayOfWeek.value - start + 7) % 7
        return date.minusDays(diff.toLong())
    }

    /**
     * Resolves all valid LocalDates inside [yearMonth] for a monthly rule.
     * Never silently overflows into an adjacent month.
     */
    fun resolveMonthDates(
        yearMonth: YearMonth,
        rule: RecurrenceRule,
        anchorDayOfMonth: Int
    ): List<LocalDate> {
        val cal = rule.calendar
        val pattern = cal.monthlyPattern ?: when {
            cal.ordinalWeekdays.isNotEmpty() -> MonthlyPatternType.ORDINAL_WEEKDAY
            else -> MonthlyPatternType.SPECIFIC_DAYS
        }

        val rawDates = when (pattern) {
            MonthlyPatternType.LAST_DAY_OF_MONTH -> listOf(yearMonth.atEndOfMonth())

            MonthlyPatternType.ORDINAL_WEEKDAY -> {
                val ordinals = cal.ordinalWeekdays.ifEmpty {
                    listOf(OrdinalWeekday(1, DayOfWeek.MONDAY.value))
                }
                ordinals.mapNotNull { resolveOrdinalWeekday(yearMonth, it) }
            }

            MonthlyPatternType.SPECIFIC_DAYS -> {
                val days = cal.monthDays.ifEmpty { listOf(anchorDayOfMonth.coerceIn(1, 31)) }
                val length = yearMonth.lengthOfMonth()
                days.mapNotNull { day ->
                    when {
                        day in 1..length -> yearMonth.atDay(day)
                        day > length && cal.missingDayPolicy == MissingDayPolicy.LAST_DAY ->
                            yearMonth.atEndOfMonth()
                        else -> null
                    }
                }
            }
        }
        return rawDates.distinct().sorted()
    }

    /**
     * Resolves a single ordinal weekday (1st..5th or last) inside [yearMonth].
     * Returns null if e.g. the 5th Monday does not exist in [yearMonth].
     */
    fun resolveOrdinalWeekday(yearMonth: YearMonth, spec: OrdinalWeekday): LocalDate? {
        if (spec.weekday !in 1..7) return null
        val dow = DayOfWeek.of(spec.weekday)
        val firstOfMonth = yearMonth.atDay(1)
        return when {
            spec.ordinal == OrdinalWeekday.LAST ->
                firstOfMonth.with(TemporalAdjusters.lastInMonth(dow))
            spec.ordinal in 1..5 -> {
                val candidate = firstOfMonth.with(TemporalAdjusters.dayOfWeekInMonth(spec.ordinal, dow))
                if (YearMonth.from(candidate) == yearMonth) candidate else null
            }
            else -> null
        }
    }

    /**
     * Resolves all valid LocalDates inside calendar [year] for a yearly/decade rule.
     * Explicitly honors LeapDayPolicy (Feb 29) and MissingDayPolicy (e.g. Apr 31).
     */
    fun resolveYearDates(
        year: Int,
        rule: RecurrenceRule,
        anchorDate: LocalDate
    ): List<LocalDate> {
        if (year !in 1..9999) return emptyList()
        val cal = rule.calendar
        val targetMonths = cal.months.ifEmpty { listOf(anchorDate.monthValue) }
            .filter { it in 1..12 }
            .distinct()
            .sorted()

        val dates = mutableListOf<LocalDate>()
        if (cal.ordinalWeekdays.isNotEmpty() || cal.monthlyPattern == MonthlyPatternType.ORDINAL_WEEKDAY) {
            for (m in targetMonths) {
                val ym = YearMonth.of(year, m)
                cal.ordinalWeekdays.forEach { ow ->
                    resolveOrdinalWeekday(ym, ow)?.let(dates::add)
                }
            }
        } else if (cal.monthlyPattern == MonthlyPatternType.LAST_DAY_OF_MONTH) {
            for (m in targetMonths) {
                dates.add(YearMonth.of(year, m).atEndOfMonth())
            }
        } else {
            val targetDays = cal.monthDays.ifEmpty { listOf(anchorDate.dayOfMonth) }
                .filter { it in 1..31 }
                .distinct()
                .sorted()
            val isLeap = Year.isLeap(year.toLong())
            for (m in targetMonths) {
                val ym = YearMonth.of(year, m)
                val length = ym.lengthOfMonth()
                for (d in targetDays) {
                    when {
                        m == 2 && d == 29 -> {
                            if (isLeap) {
                                dates.add(LocalDate.of(year, 2, 29))
                            } else if (cal.leapDayPolicy == LeapDayPolicy.FEB_28) {
                                dates.add(LocalDate.of(year, 2, 28))
                            }
                        }
                        d <= length -> dates.add(ym.atDay(d))
                        cal.missingDayPolicy == MissingDayPolicy.LAST_DAY ->
                            dates.add(ym.atEndOfMonth())
                        else -> Unit
                    }
                }
            }
        }
        return dates.distinct().sorted()
    }

    fun parseSpecificDates(rule: RecurrenceRule): List<LocalDate> =
        rule.calendar.specificDates
            .mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }
            .distinct()
            .sorted()

    fun parseEndDate(rule: RecurrenceRule): LocalDate? =
        rule.end.untilDateIso?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

    /**
     * Integer ceiling division for positive [divisor], safe for all Long values.
     */
    fun ceilDiv(dividend: Long, divisor: Long): Long {
        require(divisor > 0L)
        if (dividend <= 0L) return 0L
        val q = dividend / divisor
        val r = dividend % divisor
        return if (r == 0L) q else q + 1L
    }
}
