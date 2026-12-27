package com.reelreminder.app.schedule

import com.reelreminder.app.data.EndType
import com.reelreminder.app.data.Reel
import com.reelreminder.app.data.RepeatUnit
import com.reelreminder.app.data.ScheduleType
import com.reelreminder.app.util.TimeUtils
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.Month
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

data class OccurrencePreviewItem(
    val number: Int,
    val instant: Instant,
    val formatted: String
)

/**
 * Generates live natural-language schedule summaries, compact card labels,
 * and upcoming occurrence previews directly from the actual RecurrenceRule.
 */
object SchedulePreviewGenerator {

    fun formatIntervalSentence(rule: RecurrenceRule, locale: Locale = Locale.ENGLISH): String {
        val compound = rule.compoundInterval
        if (compound != null && compound.isActive) {
            val parts = buildList {
                if (compound.hours > 0) add("${compound.hours} ${if (compound.hours == 1) "hour" else "hours"}")
                if (compound.minutes > 0) add("${compound.minutes} ${if (compound.minutes == 1) "minute" else "minutes"}")
                if (compound.seconds > 0) add("${compound.seconds} ${if (compound.seconds == 1) "second" else "seconds"}")
            }
            return "Repeats every ${joinWithAnd(parts)}."
        }
        val n = rule.intervalValue.coerceAtLeast(1)
        val unitText = if (n == 1) rule.intervalUnit.singular else rule.intervalUnit.label.lowercase(locale)
        return "Repeats every $n $unitText."
    }

    fun formatSummary(
        startAnchor: Instant,
        scheduleType: ScheduleType,
        rule: RecurrenceRule,
        locale: Locale = Locale.ENGLISH
    ): String {
        val zone = rule.effectiveZoneId()
        val zdt = startAnchor.atZone(zone)
        val startDate = zdt.toLocalDate()
        val startTime = zdt.toLocalTime()
        val showSeconds = rule.requiresSecondsPrecision() || startTime.second != 0

        val dateFmt = DateTimeFormatter.ofPattern("EEE, d MMM yyyy", locale)
        val timeFmt = DateTimeFormatter.ofPattern(
            if (showSeconds) "h:mm:ss a" else "h:mm a",
            locale
        )
        val dateText = startDate.format(dateFmt)
        val timeText = startTime.format(timeFmt).lowercase(locale)

        val repeatClause = buildRepeatClause(startDate, scheduleType, rule, locale, timeFmt)
        val windowClause = rule.timeWindow?.let { w ->
            val modeText = if (w.mode == TimeWindowMode.RESTART_WINDOW) "restarting each window" else "anchored"
            " Only between ${formatDisplayTime(w.startTime, locale)} and ${formatDisplayTime(w.endTime, locale)} ($modeText)."
        }.orEmpty()

        val exclusionParts = buildList {
            if (rule.excludedWeekdays.isNotEmpty()) {
                val names = rule.excludedWeekdays.sorted().map { weekdayName(it, TextStyle.FULL, locale) }
                add("except ${joinWithAnd(names)}")
            }
            if (rule.excludedDates.isNotEmpty()) {
                add("skipping ${rule.excludedDates.size} date${if (rule.excludedDates.size == 1) "" else "s"}")
            }
            if (rule.excludedDateRanges.isNotEmpty()) {
                add("skipping ${rule.excludedDateRanges.size} date range${if (rule.excludedDateRanges.size == 1) "" else "s"}")
            }
        }
        val exclusionClause = if (exclusionParts.isNotEmpty()) {
            " Exclusions: ${exclusionParts.joinToString(", ")}."
        } else {
            ""
        }

        val tzClause = if (zone.id != ZoneId.systemDefault().id) {
            " Timezone: ${zone.id}."
        } else {
            ""
        }

        val endsClause = if (scheduleType == ScheduleType.ONCE) {
            ""
        } else {
            when (rule.end.type) {
                EndType.NEVER -> " Never ends."
                EndType.ON_DATE -> {
                    val d = CalendarRuleEvaluator.parseEndDate(rule)?.format(dateFmt) ?: "selected date"
                    " Ends on $d (inclusive)."
                }
                EndType.AFTER_COUNT -> {
                    val n = (rule.end.count ?: 1).coerceAtLeast(1)
                    " Ends after $n ${if (n == 1) "time" else "times"}."
                }
            }
        }

        return "Starts $dateText at $timeText. $repeatClause$windowClause$exclusionClause$tzClause$endsClause"
    }

    fun generateUpcomingPreview(
        startAnchor: Instant,
        scheduleType: ScheduleType,
        rule: RecurrenceRule,
        from: Instant = startAnchor,
        limit: Int = 10,
        firedCount: Int = 0,
        locale: Locale = Locale.ENGLISH
    ): List<OccurrencePreviewItem> {
        val zone = rule.effectiveZoneId()
        val showSeconds = rule.requiresSecondsPrecision() || startAnchor.atZone(zone).second != 0
        val pattern = if (showSeconds) {
            "EEEE, d MMMM yyyy — h:mm:ss a"
        } else {
            "EEEE, d MMMM yyyy — h:mm a"
        }
        val fmt = DateTimeFormatter.ofPattern(pattern, locale)
        val instants = RecurrenceCalculator.upcomingOccurrences(
            startAnchor = startAnchor,
            scheduleType = scheduleType,
            rule = rule,
            from = from,
            limit = limit,
            firedCount = firedCount
        )
        return instants.mapIndexed { idx, inst ->
            OccurrencePreviewItem(
                number = firedCount + idx + 1,
                instant = inst,
                formatted = inst.atZone(zone).format(fmt)
            )
        }
    }

    fun formatShortRepeatLabel(reel: Reel, locale: Locale = Locale.ENGLISH): String {
        if (!reel.remindEnabled) return "Saved only"
        val rule = RecurrenceRule.fromReel(reel)
        return when (reel.scheduleType) {
            ScheduleType.ONCE -> "Once"
            ScheduleType.DAILY -> if (rule.calendar.timesOfDay.size > 1) {
                "Daily (${rule.calendar.timesOfDay.size}×)"
            } else {
                "Daily"
            }
            ScheduleType.WEEKLY -> {
                val days = rule.calendar.weekdays
                if (days.size == 5 && days.containsAll(listOf(1, 2, 3, 4, 5))) {
                    "Weekdays"
                } else if (days.size == 2 && days.containsAll(listOf(6, 7))) {
                    "Weekends"
                } else if (days.isNotEmpty()) {
                    days.joinToString(", ") { weekdayName(it, TextStyle.SHORT, locale) }
                } else {
                    "Weekly"
                }
            }
            ScheduleType.MONTHLY -> when (rule.calendar.monthlyPattern) {
                MonthlyPatternType.LAST_DAY_OF_MONTH -> "Monthly (last day)"
                MonthlyPatternType.ORDINAL_WEEKDAY -> {
                    val ow = rule.calendar.ordinalWeekdays.firstOrNull()
                    if (ow != null) "Monthly (${ordinalLabel(ow.ordinal)} ${weekdayName(ow.weekday, TextStyle.SHORT, locale)})"
                    else "Monthly"
                }
                else -> "Monthly"
            }
            ScheduleType.YEARLY -> "Yearly"
            ScheduleType.CUSTOM -> {
                val compound = rule.compoundInterval
                if (compound != null && compound.isActive) {
                    val parts = buildList {
                        if (compound.hours > 0) add("${compound.hours}h")
                        if (compound.minutes > 0) add("${compound.minutes}m")
                        if (compound.seconds > 0) add("${compound.seconds}s")
                    }
                    "Every ${parts.joinToString(" ")}"
                } else if (rule.calendar.specificDates.isNotEmpty()) {
                    "${rule.calendar.specificDates.size} date(s)"
                } else {
                    val n = rule.intervalValue.coerceAtLeast(1)
                    val u = if (n == 1) rule.intervalUnit.singular else rule.intervalUnit.label.lowercase(locale)
                    "Every $n $u"
                }
            }
        }
    }

    private fun buildRepeatClause(
        startDate: LocalDate,
        scheduleType: ScheduleType,
        rule: RecurrenceRule,
        locale: Locale,
        timeFmt: DateTimeFormatter
    ): String {
        if (scheduleType == ScheduleType.ONCE) return "One-time reminder."

        val timesSuffix = if (!rule.usesElapsedTime() && rule.calendar.timesOfDay.size > 1) {
            val formatted = rule.calendar.timesOfDay
                .mapNotNull { TimeUtils.parseTime(it) }
                .map { it.format(timeFmt).lowercase(locale) }
            if (formatted.isNotEmpty()) " at ${joinWithAnd(formatted)}" else ""
        } else {
            ""
        }

        if (rule.calendar.specificDates.isNotEmpty()) {
            val fmt = DateTimeFormatter.ofPattern("d MMM yyyy", locale)
            val labels = rule.calendar.specificDates
                .mapNotNull { runCatching { LocalDate.parse(it).format(fmt) }.getOrNull() }
            return "Repeats on ${joinWithAnd(labels)}$timesSuffix."
        }

        val compound = rule.compoundInterval
        if (compound != null && compound.isActive) {
            val baseSentence = formatIntervalSentence(rule, locale).removeSuffix(".")
            val daySuffix = if (rule.calendar.weekdays.isNotEmpty()) {
                " on ${formatWeekdayList(rule.calendar.weekdays, locale)}"
            } else ""
            return "$baseSentence$daySuffix."
        }

        val n = rule.intervalValue.coerceAtLeast(1)
        if (rule.intervalUnit == RepeatUnit.DAYS && n == 1 && rule.calendar.weekdays.isNotEmpty()) {
            return "Repeats on ${formatWeekdayList(rule.calendar.weekdays, locale)}$timesSuffix."
        }
        val unitText = if (n == 1) rule.intervalUnit.singular else rule.intervalUnit.label.lowercase(locale)
        val prefix = if (n == 1) "Repeats every ${rule.intervalUnit.singular}" else "Repeats every $n $unitText"

        val detail = when (rule.intervalUnit) {
            RepeatUnit.DAYS -> if (rule.calendar.weekdays.isNotEmpty()) {
                " on ${formatWeekdayList(rule.calendar.weekdays, locale)}"
            } else ""

            RepeatUnit.WEEKS -> {
                val days = rule.calendar.weekdays.ifEmpty { listOf(startDate.dayOfWeek.value) }
                " on ${formatWeekdayList(days, locale)}"
            }

            RepeatUnit.MONTHS -> when (rule.calendar.monthlyPattern) {
                MonthlyPatternType.LAST_DAY_OF_MONTH -> " on the last day"
                MonthlyPatternType.ORDINAL_WEEKDAY -> {
                    val ows = rule.calendar.ordinalWeekdays.map {
                        "the ${ordinalLabel(it.ordinal)} ${weekdayName(it.weekday, TextStyle.FULL, locale)}"
                    }
                    if (ows.isNotEmpty()) " on ${joinWithAnd(ows)}" else ""
                }
                else -> {
                    val days = rule.calendar.monthDays.ifEmpty { listOf(startDate.dayOfMonth) }
                    val dayText = joinWithAnd(days.map { dayOrdinal(it) })
                    val policy = if (days.any { it >= 29 }) {
                        if (rule.calendar.missingDayPolicy == MissingDayPolicy.SKIP) {
                            " (skipping shorter months)"
                        } else {
                            " (or last day if missing)"
                        }
                    } else ""
                    " on the $dayText$policy"
                }
            }

            RepeatUnit.YEARS, RepeatUnit.DECADES -> {
                val cal = rule.calendar
                val months = cal.months.ifEmpty { listOf(startDate.monthValue) }
                val monthNames = months.map { Month.of(it).getDisplayName(TextStyle.FULL, locale) }
                when {
                    cal.ordinalWeekdays.isNotEmpty() -> {
                        val ows = cal.ordinalWeekdays.map {
                            "the ${ordinalLabel(it.ordinal)} ${weekdayName(it.weekday, TextStyle.FULL, locale)}"
                        }
                        " on ${joinWithAnd(ows)} of ${joinWithAnd(monthNames)}"
                    }
                    cal.monthlyPattern == MonthlyPatternType.LAST_DAY_OF_MONTH ->
                        " on the last day of ${joinWithAnd(monthNames)}"
                    else -> {
                        val days = cal.monthDays.ifEmpty { listOf(startDate.dayOfMonth) }
                        val dayText = joinWithAnd(days.map { it.toString() })
                        val leapNote = if (2 in months && 29 in days) {
                            if (cal.leapDayPolicy == LeapDayPolicy.SKIP) " (skipping non-leap years)"
                            else " (Feb 28 in non-leap years)"
                        } else ""
                        " on $dayText ${joinWithAnd(monthNames)}$leapNote"
                    }
                }
            }

            RepeatUnit.SECONDS, RepeatUnit.MINUTES, RepeatUnit.HOURS -> {
                if (rule.calendar.weekdays.isNotEmpty()) {
                    " on ${formatWeekdayList(rule.calendar.weekdays, locale)}"
                } else ""
            }
        }

        return "$prefix$detail$timesSuffix."
    }

    private fun formatDisplayTime(raw: String, locale: Locale): String {
        val t = TimeUtils.parseTime(raw) ?: return raw
        val fmt = DateTimeFormatter.ofPattern(if (t.second != 0) "h:mm:ss a" else "h:mm a", locale)
        return t.format(fmt).lowercase(locale)
    }

    private fun formatWeekdayList(days: List<Int>, locale: Locale): String {
        val sorted = days.distinct().sorted()
        return when {
            sorted == listOf(1, 2, 3, 4, 5) -> "weekdays"
            sorted == listOf(6, 7) -> "weekends"
            sorted.size == 7 -> "every day"
            else -> joinWithAnd(sorted.map { weekdayName(it, TextStyle.FULL, locale) })
        }
    }

    fun weekdayName(isoDay: Int, style: TextStyle, locale: Locale = Locale.ENGLISH): String =
        DayOfWeek.of(isoDay.coerceIn(1, 7)).getDisplayName(style, locale)

    fun ordinalLabel(ordinal: Int): String = when (ordinal) {
        1 -> "first"
        2 -> "second"
        3 -> "third"
        4 -> "fourth"
        5 -> "fifth"
        OrdinalWeekday.LAST -> "last"
        else -> dayOrdinal(ordinal)
    }

    fun dayOrdinal(day: Int): String {
        val mod100 = day % 100
        val suffix = if (mod100 in 11..13) "th" else when (day % 10) {
            1 -> "st"
            2 -> "nd"
            3 -> "rd"
            else -> "th"
        }
        return "$day$suffix"
    }

    private fun joinWithAnd(items: List<String>): String = when (items.size) {
        0 -> ""
        1 -> items[0]
        2 -> "${items[0]} and ${items[1]}"
        else -> "${items.dropLast(1).joinToString(", ")}, and ${items.last()}"
    }
}
