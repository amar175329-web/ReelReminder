package com.reelreminder.app.schedule

import com.reelreminder.app.data.EndType
import com.reelreminder.app.data.RepeatUnit
import com.reelreminder.app.data.ScheduleType
import com.reelreminder.app.util.TimeUtils
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * Unified, pure, deterministic recurrence calculation engine.
 *
 * Key guarantees:
 * - Elapsed-time rules (Seconds, Minutes, Hours, compound) anchor to the exact start Instant.
 * - Calendar rules (Days, Weeks, Months, Years, Decades) preserve local wall-clock time
 *   in the rule's selected ZoneId across DST and timezone changes.
 * - Never generates or persists unbounded future occurrence lists.
 * - Never shifts the anchor date after month-end clamping or late alarm delivery.
 */
object RecurrenceCalculator {
    private const val MAX_SCAN_STEPS = 20_000
    private const val MAX_YEAR = 9_999

    fun stepDurationSeconds(rule: RecurrenceRule): Long? {
        val compound = rule.compoundInterval
        if (compound != null && compound.isActive) {
            return compound.totalSeconds().takeIf { it > 0L }
        }
        val value = rule.intervalValue.toLong()
        if (value <= 0L) return null
        return runCatching {
            when (rule.intervalUnit) {
                RepeatUnit.SECONDS -> value
                RepeatUnit.MINUTES -> Math.multiplyExact(value, 60L)
                RepeatUnit.HOURS -> Math.multiplyExact(value, 3_600L)
                else -> null
            }
        }.getOrNull()
    }

    fun isExcluded(instant: Instant, rule: RecurrenceRule): Boolean {
        val zone = rule.effectiveZoneId()
        val zdt = instant.atZone(zone)
        if (CalendarRuleEvaluator.isDateExcluded(zdt.toLocalDate(), rule)) return true
        if (!CalendarRuleEvaluator.isInTimeWindow(zdt.toLocalTime(), rule.timeWindow)) return true
        return false
    }

    fun hasEnded(
        startAnchor: Instant,
        scheduleType: ScheduleType,
        rule: RecurrenceRule,
        after: Instant,
        firedCount: Int = 0
    ): Boolean = nextOccurrence(
        startAnchor = startAnchor,
        scheduleType = scheduleType,
        rule = rule,
        after = after,
        inclusive = false,
        firedCount = firedCount
    ) == null

    fun isValidOccurrence(
        startAnchor: Instant,
        scheduleType: ScheduleType,
        rule: RecurrenceRule,
        candidate: Instant
    ): Boolean {
        val found = nextOccurrence(
            startAnchor = startAnchor,
            scheduleType = scheduleType,
            rule = rule,
            after = candidate,
            inclusive = true,
            firedCount = 0
        ) ?: return false
        return found == candidate
    }

    /**
     * Computes the next valid occurrence after (or at, if [inclusive]) [after].
     * Respects end conditions (NEVER, inclusive ON_DATE in rule timezone, AFTER_COUNT with start = #1).
     */
    fun nextOccurrence(
        startAnchor: Instant,
        scheduleType: ScheduleType,
        rule: RecurrenceRule,
        after: Instant,
        inclusive: Boolean = false,
        firedCount: Int = 0
    ): Instant? {
        if (scheduleType == ScheduleType.ONCE) {
            if (firedCount >= 1) return null
            val ok = if (inclusive) !startAnchor.isBefore(after) else startAnchor.isAfter(after)
            return if (ok) startAnchor else null
        }

        if (rule.end.type == EndType.AFTER_COUNT) {
            val maxCount = rule.end.count ?: 1
            if (maxCount <= 0 || firedCount >= maxCount) return null
        }

        val zone = rule.effectiveZoneId()
        val endDate = if (rule.end.type == EndType.ON_DATE) {
            CalendarRuleEvaluator.parseEndDate(rule) ?: return null
        } else {
            null
        }
        val anchorZoned = startAnchor.atZone(zone)
        if (endDate != null && anchorZoned.toLocalDate().isAfter(endDate)) return null

        val lowerBound = if (startAnchor.isAfter(after)) startAnchor else after
        val lowerInclusive = if (startAnchor.isAfter(after)) true else inclusive

        val candidate = when {
            rule.calendar.specificDates.isNotEmpty() -> nextFromSpecificDates(
                startAnchor = startAnchor,
                rule = rule,
                zone = zone,
                lowerBound = lowerBound,
                lowerInclusive = lowerInclusive,
                endDate = endDate
            )

            rule.usesElapsedTime() -> nextElapsed(
                startAnchor = startAnchor,
                rule = rule,
                zone = zone,
                lowerBound = lowerBound,
                lowerInclusive = lowerInclusive,
                endDate = endDate
            )

            else -> nextCalendar(
                startAnchor = startAnchor,
                scheduleType = scheduleType,
                rule = rule,
                zone = zone,
                lowerBound = lowerBound,
                lowerInclusive = lowerInclusive,
                endDate = endDate
            )
        } ?: return null

        val candidateDate = candidate.atZone(zone).toLocalDate()
        if (candidateDate.year > MAX_YEAR) return null
        if (endDate != null && candidateDate.isAfter(endDate)) return null
        return candidate
    }

    /**
     * Returns up to [limit] upcoming occurrences starting at/after [from].
     * Stops strictly at end date or end count (start occurrence counts as #1).
     */
    fun upcomingOccurrences(
        startAnchor: Instant,
        scheduleType: ScheduleType,
        rule: RecurrenceRule,
        from: Instant = startAnchor,
        limit: Int = 10,
        firedCount: Int = 0
    ): List<Instant> {
        val safeLimit = limit.coerceIn(0, 100)
        if (safeLimit == 0) return emptyList()

        val result = mutableListOf<Instant>()
        var cursor = from
        var inclusive = true
        var count = firedCount.coerceAtLeast(0)

        while (result.size < safeLimit) {
            val next = nextOccurrence(
                startAnchor = startAnchor,
                scheduleType = scheduleType,
                rule = rule,
                after = cursor,
                inclusive = inclusive,
                firedCount = count
            ) ?: break
            result.add(next)
            count++
            cursor = next
            inclusive = false
        }
        return result
    }

    /**
     * Finds the latest valid occurrence strictly before [before], if one exists at/after [startAnchor].
     */
    fun previousOccurrence(
        startAnchor: Instant,
        scheduleType: ScheduleType,
        rule: RecurrenceRule,
        before: Instant
    ): Instant? {
        if (!before.isAfter(startAnchor)) return null
        if (scheduleType == ScheduleType.ONCE) {
            return if (startAnchor.isBefore(before)) startAnchor else null
        }

        val zone = rule.effectiveZoneId()
        val endDate = if (rule.end.type == EndType.ON_DATE) {
            CalendarRuleEvaluator.parseEndDate(rule) ?: return null
        } else {
            null
        }
        val maxCount = if (rule.end.type == EndType.AFTER_COUNT) {
            rule.end.count ?: 1
        } else {
            null
        }

        val beforeDate = before.atZone(zone).toLocalDate()

        if (rule.calendar.specificDates.isNotEmpty()) {
            val anchorTime = startAnchor.atZone(zone).toLocalTime()
            val times = CalendarRuleEvaluator.resolveEffectiveTimes(rule, anchorTime)
            val dates = CalendarRuleEvaluator.parseSpecificDates(rule).asReversed()
            for (d in dates) {
                if (d.isAfter(beforeDate)) continue
                if (endDate != null && d.isAfter(endDate)) continue
                if (CalendarRuleEvaluator.isDateExcluded(d, rule)) continue
                for (t in times.asReversed()) {
                    if (!CalendarRuleEvaluator.isInTimeWindow(t, rule.timeWindow)) continue
                    val inst = d.atTime(t).atZone(zone).toInstant()
                    if (!inst.isBefore(startAnchor) && inst.isBefore(before)) {
                        return enforceMaxCountBefore(startAnchor, scheduleType, rule, inst, maxCount)
                    }
                }
            }
            return null
        }

        if (rule.usesElapsedTime()) {
            val stepSec = stepDurationSeconds(rule) ?: return null
            val window = rule.timeWindow
            if (window != null && window.mode == TimeWindowMode.RESTART_WINDOW) {
                val winStart = TimeUtils.parseTime(window.startTime) ?: return null
                val winEnd = TimeUtils.parseTime(window.endTime) ?: return null
                if (winStart == winEnd) return null
                val anchorDate = startAnchor.atZone(zone).toLocalDate()
                val allowedWeekdays = rule.calendar.weekdays.toSet()
                var d = if (endDate != null && beforeDate.isAfter(endDate)) endDate else beforeDate
                var guard = 0
                while (!d.isBefore(anchorDate) && guard++ < MAX_SCAN_STEPS) {
                    val dayAllowed = !CalendarRuleEvaluator.isDateExcluded(d, rule) &&
                        (allowedWeekdays.isEmpty() || d.dayOfWeek.value in allowedWeekdays)
                    if (dayAllowed) {
                        val wStartInst = d.atTime(winStart).atZone(zone).toInstant()
                        val wEndInst = if (winStart.isBefore(winEnd)) {
                            d.atTime(winEnd).atZone(zone).toInstant()
                        } else {
                            d.plusDays(1).atTime(winEnd).atZone(zone).toInstant()
                        }
                        val upper = if (wEndInst.isBefore(before)) wEndInst else before.minusNanos(1)
                        if (!upper.isBefore(wStartInst)) {
                            val diffSec = ChronoUnit.SECONDS.between(wStartInst, upper)
                            if (diffSec >= 0L) {
                                val slot = wStartInst.plusSeconds((diffSec / stepSec) * stepSec)
                                val slotDate = slot.atZone(zone).toLocalDate()
                                if (!slot.isBefore(startAnchor) &&
                                    slot.isBefore(before) &&
                                    (endDate == null || !slotDate.isAfter(endDate))
                                ) {
                                    return enforceMaxCountBefore(startAnchor, scheduleType, rule, slot, maxCount)
                                }
                            }
                        }
                    }
                    d = d.minusDays(1)
                }
                return null
            }

            val diffSec = ChronoUnit.SECONDS.between(startAnchor, before.minusNanos(1))
            if (diffSec < 0L) return null
            var k = diffSec / stepSec
            var guard = 0
            while (k >= 0L && guard++ < MAX_SCAN_STEPS) {
                val cand = runCatching {
                    startAnchor.plusSeconds(Math.multiplyExact(k, stepSec))
                }.getOrNull() ?: return null
                val zdt = cand.atZone(zone)
                val date = zdt.toLocalDate()
                if (cand.isBefore(before) &&
                    !cand.isBefore(startAnchor) &&
                    (endDate == null || !date.isAfter(endDate)) &&
                    !CalendarRuleEvaluator.isDateExcluded(date, rule) &&
                    (rule.calendar.weekdays.isEmpty() || date.dayOfWeek.value in rule.calendar.weekdays) &&
                    CalendarRuleEvaluator.isInTimeWindow(zdt.toLocalTime(), window)
                ) {
                    return enforceMaxCountBefore(startAnchor, scheduleType, rule, cand, maxCount)
                }
                k--
            }
            return null
        }

        // Calendar previous occurrence
        val anchorZoned = startAnchor.atZone(zone)
        val anchorDate = anchorZoned.toLocalDate()
        val anchorTime = anchorZoned.toLocalTime()
        val times = CalendarRuleEvaluator.resolveEffectiveTimes(rule, anchorTime).asReversed()
        val interval = rule.intervalValue.coerceAtLeast(1).toLong()

        var guard = 0
        when (rule.intervalUnit) {
            RepeatUnit.DAYS -> {
                val allowedWeekdays = rule.calendar.weekdays.toSet()
                val estDays = ChronoUnit.DAYS.between(anchorDate, beforeDate)
                if (estDays < 0L) return null
                var k = estDays / interval
                while (k >= 0L && guard++ < MAX_SCAN_STEPS) {
                    val d = runCatching { anchorDate.plusDays(Math.multiplyExact(k, interval)) }.getOrNull() ?: return null
                    if (isCalendarDateAllowed(d, endDate, rule) &&
                        (allowedWeekdays.isEmpty() || d.dayOfWeek.value in allowedWeekdays)
                    ) {
                        findLatestTimeBefore(d, times, rule, zone, startAnchor, before)?.let {
                            return enforceMaxCountBefore(startAnchor, scheduleType, rule, it, maxCount)
                        }
                    }
                    k--
                }
            }

            RepeatUnit.WEEKS -> {
                val weekStart = rule.calendar.weekStart.coerceIn(1, 7)
                val anchorWeek = CalendarRuleEvaluator.weekStartOf(anchorDate, weekStart)
                val beforeWeek = CalendarRuleEvaluator.weekStartOf(beforeDate, weekStart)
                val estWeeks = ChronoUnit.WEEKS.between(anchorWeek, beforeWeek)
                if (estWeeks < 0L) return null
                val weekdays = rule.calendar.weekdays.ifEmpty { listOf(anchorDate.dayOfWeek.value) }.toSet()
                var k = estWeeks / interval
                while (k >= 0L && guard++ < MAX_SCAN_STEPS) {
                    val wStart = runCatching { anchorWeek.plusWeeks(Math.multiplyExact(k, interval)) }.getOrNull() ?: return null
                    for (offset in 6 downTo 0) {
                        val d = wStart.plusDays(offset.toLong())
                        if (d.isBefore(anchorDate) || d.isAfter(beforeDate)) continue
                        if (d.dayOfWeek.value !in weekdays) continue
                        if (!isCalendarDateAllowed(d, endDate, rule)) continue
                        findLatestTimeBefore(d, times, rule, zone, startAnchor, before)?.let {
                            return enforceMaxCountBefore(startAnchor, scheduleType, rule, it, maxCount)
                        }
                    }
                    k--
                }
            }

            RepeatUnit.MONTHS -> {
                val ymAnchor = YearMonth.from(anchorDate)
                val ymBefore = YearMonth.from(beforeDate)
                val estMonths = ChronoUnit.MONTHS.between(ymAnchor, ymBefore)
                if (estMonths < 0L) return null
                var k = estMonths / interval
                while (k >= 0L && guard++ < MAX_SCAN_STEPS) {
                    val ym = runCatching { ymAnchor.plusMonths(Math.multiplyExact(k, interval)) }.getOrNull() ?: return null
                    if (rule.calendar.months.isEmpty() || ym.monthValue in rule.calendar.months) {
                        val dates = CalendarRuleEvaluator.resolveMonthDates(ym, rule, anchorDate.dayOfMonth).asReversed()
                        for (d in dates) {
                            if (d.isBefore(anchorDate) || d.isAfter(beforeDate)) continue
                            if (!isCalendarDateAllowed(d, endDate, rule)) continue
                            findLatestTimeBefore(d, times, rule, zone, startAnchor, before)?.let {
                                return enforceMaxCountBefore(startAnchor, scheduleType, rule, it, maxCount)
                            }
                        }
                    }
                    k--
                }
            }

            RepeatUnit.YEARS, RepeatUnit.DECADES -> {
                val stepYears = if (rule.intervalUnit == RepeatUnit.DECADES) {
                    runCatching { Math.multiplyExact(interval, 10L) }.getOrNull() ?: return null
                } else {
                    interval
                }
                val diffYears = (beforeDate.year - anchorDate.year).toLong()
                if (diffYears < 0L) return null
                var k = diffYears / stepYears
                while (k >= 0L && guard++ < MAX_SCAN_STEPS) {
                    val yearLong = runCatching { Math.addExact(anchorDate.year.toLong(), Math.multiplyExact(k, stepYears)) }.getOrNull() ?: return null
                    if (yearLong in 1L..MAX_YEAR.toLong()) {
                        val dates = CalendarRuleEvaluator.resolveYearDates(yearLong.toInt(), rule, anchorDate).asReversed()
                        for (d in dates) {
                            if (d.isBefore(anchorDate) || d.isAfter(beforeDate)) continue
                            if (!isCalendarDateAllowed(d, endDate, rule)) continue
                            findLatestTimeBefore(d, times, rule, zone, startAnchor, before)?.let {
                                return enforceMaxCountBefore(startAnchor, scheduleType, rule, it, maxCount)
                            }
                        }
                    }
                    k--
                }
            }

            else -> return null
        }
        return null
    }

    /**
     * Resolves missed occurrences strictly in [lastScheduledAt, now] according to rule.missedPolicy.
     * Always bounded to prevent notification floods after long device shutdowns.
     */
    fun resolveMissedOccurrences(
        startAnchor: Instant,
        scheduleType: ScheduleType,
        rule: RecurrenceRule,
        lastScheduledAt: Instant,
        now: Instant,
        firedCount: Int = 0,
        maxSafeCatchUp: Int = RecurrenceRule.MAX_SAFE_CATCH_UP
    ): List<Instant> {
        if (lastScheduledAt.isAfter(now)) return emptyList()
        if (rule.missedPolicy == MissedOccurrencePolicy.SKIP) return emptyList()
        if (scheduleType == ScheduleType.ONCE) {
            return if (firedCount < 1 && !lastScheduledAt.isAfter(now)) listOf(lastScheduledAt) else emptyList()
        }

        val cap = when (rule.missedPolicy) {
            MissedOccurrencePolicy.SKIP -> return emptyList()
            MissedOccurrencePolicy.CATCH_UP_ONE -> 1
            MissedOccurrencePolicy.CATCH_UP_ALL_SAFE -> maxSafeCatchUp.coerceIn(1, 20)
        }

        val remainingCount = if (rule.end.type == EndType.AFTER_COUNT) {
            ((rule.end.count ?: 1) - firedCount).coerceAtLeast(0)
        } else {
            Int.MAX_VALUE
        }
        if (remainingCount == 0) return emptyList()

        // Walk forward up to a generous bound only for checking if any missed exist; keep latest `cap`.
        val effectiveCap = minOf(cap, remainingCount)
        val ring = ArrayDeque<Instant>(effectiveCap + 1)
        var cursor = lastScheduledAt
        var inclusive = true
        var count = firedCount
        var guard = 0
        val maxWalk = 1_000
        while (guard++ < maxWalk) {
            val next = nextOccurrence(
                startAnchor = startAnchor,
                scheduleType = scheduleType,
                rule = rule,
                after = cursor,
                inclusive = inclusive,
                firedCount = count
            ) ?: break
            if (next.isAfter(now)) break
            if (ring.size == effectiveCap) ring.removeFirst()
            ring.addLast(next)
            count++
            cursor = next
            inclusive = false
        }
        return ring.toList()
    }

    private fun enforceMaxCountBefore(
        startAnchor: Instant,
        scheduleType: ScheduleType,
        rule: RecurrenceRule,
        candidate: Instant,
        maxCount: Int?
    ): Instant? {
        if (maxCount == null) return candidate
        if (maxCount <= 0) return null
        // Walk forward up to `maxCount` (without upcomingOccurrences' 100-item UI preview cap).
        var cursor = startAnchor
        var inclusive = true
        var lastAllowed: Instant? = null
        var produced = 0
        val limit = minOf(maxCount, MAX_SCAN_STEPS)
        while (produced < limit) {
            val next = nextOccurrence(
                startAnchor = startAnchor,
                scheduleType = scheduleType,
                rule = rule,
                after = cursor,
                inclusive = inclusive,
                firedCount = produced
            ) ?: break
            if (next.isAfter(candidate)) break
            lastAllowed = next
            produced++
            cursor = next
            inclusive = false
        }
        return lastAllowed
    }

    private fun nextFromSpecificDates(
        startAnchor: Instant,
        rule: RecurrenceRule,
        zone: ZoneId,
        lowerBound: Instant,
        lowerInclusive: Boolean,
        endDate: LocalDate?
    ): Instant? {
        val anchorTime = startAnchor.atZone(zone).toLocalTime()
        val times = CalendarRuleEvaluator.resolveEffectiveTimes(rule, anchorTime)
        val dates = CalendarRuleEvaluator.parseSpecificDates(rule)
        val lowerDate = lowerBound.atZone(zone).toLocalDate()
        for (d in dates) {
            if (d.isBefore(lowerDate)) continue
            if (endDate != null && d.isAfter(endDate)) return null
            if (CalendarRuleEvaluator.isDateExcluded(d, rule)) continue
            for (t in times) {
                if (!CalendarRuleEvaluator.isInTimeWindow(t, rule.timeWindow)) continue
                val inst = d.atTime(t).atZone(zone).toInstant()
                val ok = if (lowerInclusive) !inst.isBefore(lowerBound) else inst.isAfter(lowerBound)
                if (ok) return inst
            }
        }
        return null
    }

    private fun nextElapsed(
        startAnchor: Instant,
        rule: RecurrenceRule,
        zone: ZoneId,
        lowerBound: Instant,
        lowerInclusive: Boolean,
        endDate: LocalDate?
    ): Instant? {
        val stepSec = stepDurationSeconds(rule) ?: return null
        val window = rule.timeWindow
        val allowedWeekdays = rule.calendar.weekdays.toSet()

        if (window != null && window.mode == TimeWindowMode.RESTART_WINDOW) {
            return nextElapsedRestartWindow(
                startAnchor = startAnchor,
                stepSec = stepSec,
                window = window,
                allowedWeekdays = allowedWeekdays,
                rule = rule,
                zone = zone,
                lowerBound = lowerBound,
                lowerInclusive = lowerInclusive,
                endDate = endDate
            )
        }

        // ANCHOR mode: O(1) modular jump + smart boundary skips for exclusions & time window.
        val diffMillis = runCatching {
            Math.subtractExact(lowerBound.toEpochMilli(), startAnchor.toEpochMilli())
        }.getOrNull() ?: return null
        val stepMillis = runCatching { Math.multiplyExact(stepSec, 1_000L) }.getOrNull() ?: return null

        var k = if (diffMillis <= 0L) {
            0L
        } else {
            val base = diffMillis / stepMillis
            val rem = diffMillis % stepMillis
            when {
                rem == 0L && lowerInclusive -> base
                rem == 0L && !lowerInclusive -> base + 1L
                else -> base + 1L
            }
        }

        val winStart = window?.let { TimeUtils.parseTime(it.startTime) }
        val winEnd = window?.let { TimeUtils.parseTime(it.endTime) }
        if (window != null && (winStart == null || winEnd == null || winStart == winEnd)) return null

        var guard = 0
        while (guard++ < MAX_SCAN_STEPS) {
            val cand = runCatching {
                startAnchor.plusSeconds(Math.multiplyExact(k, stepSec))
            }.getOrNull() ?: return null
            val zdt = cand.atZone(zone)
            val date = zdt.toLocalDate()
            if (date.year > MAX_YEAR) return null
            if (endDate != null && date.isAfter(endDate)) return null

            val okLower = if (lowerInclusive) !cand.isBefore(lowerBound) else cand.isAfter(lowerBound)
            if (!okLower) {
                k++
                continue
            }

            val dayBlocked = CalendarRuleEvaluator.isDateExcluded(date, rule) ||
                (allowedWeekdays.isNotEmpty() && date.dayOfWeek.value !in allowedWeekdays)
            if (dayBlocked) {
                val jumpTime = if (winStart != null && winEnd != null && winStart.isBefore(winEnd)) {
                    winStart
                } else {
                    LocalTime.MIDNIGHT
                }
                val jumpTarget = date.plusDays(1).atTime(jumpTime).atZone(zone).toInstant()
                val nextK = ceilStepAtOrAfter(startAnchor, jumpTarget, stepSec) ?: return null
                k = if (nextK > k) nextK else k + 1L
                continue
            }

            if (window != null && winStart != null && winEnd != null &&
                !CalendarRuleEvaluator.isInTimeWindow(zdt.toLocalTime(), window)
            ) {
                val t = zdt.toLocalTime()
                val targetDate = if (winStart.isBefore(winEnd) && t.isAfter(winEnd)) {
                    date.plusDays(1)
                } else {
                    date
                }
                val jumpTarget = targetDate.atTime(winStart).atZone(zone).toInstant()
                val nextK = ceilStepAtOrAfter(startAnchor, jumpTarget, stepSec) ?: return null
                k = if (nextK > k) nextK else k + 1L
                continue
            }

            return cand
        }
        return null
    }

    private fun nextElapsedRestartWindow(
        startAnchor: Instant,
        stepSec: Long,
        window: TimeWindow,
        allowedWeekdays: Set<Int>,
        rule: RecurrenceRule,
        zone: ZoneId,
        lowerBound: Instant,
        lowerInclusive: Boolean,
        endDate: LocalDate?
    ): Instant? {
        val winStart = TimeUtils.parseTime(window.startTime) ?: return null
        val winEnd = TimeUtils.parseTime(window.endTime) ?: return null
        if (winStart == winEnd) return null

        val lowerZdt = lowerBound.atZone(zone)
        val anchorDate = startAnchor.atZone(zone).toLocalDate()
        // For overnight windows, also check previous day's window that spans past midnight.
        var day = if (!winStart.isBefore(winEnd)) {
            maxOf(anchorDate, lowerZdt.toLocalDate().minusDays(1))
        } else {
            maxOf(anchorDate, lowerZdt.toLocalDate())
        }

        var guard = 0
        while (guard++ < MAX_SCAN_STEPS) {
            if (day.year > MAX_YEAR) return null
            if (endDate != null && day.isAfter(endDate)) return null

            val dayBlocked = CalendarRuleEvaluator.isDateExcluded(day, rule) ||
                (allowedWeekdays.isNotEmpty() && day.dayOfWeek.value !in allowedWeekdays)
            if (!dayBlocked) {
                val wStartInst = day.atTime(winStart).atZone(zone).toInstant()
                val wEndInst = if (winStart.isBefore(winEnd)) {
                    day.atTime(winEnd).atZone(zone).toInstant()
                } else {
                    day.plusDays(1).atTime(winEnd).atZone(zone).toInstant()
                }
                if (!wEndInst.isBefore(wStartInst)) {
                    val slotStart = if (wStartInst.isAfter(lowerBound)) wStartInst else lowerBound
                    val slotInc = if (wStartInst.isAfter(lowerBound)) true else lowerInclusive
                    val diffMillis = runCatching {
                        Math.subtractExact(slotStart.toEpochMilli(), wStartInst.toEpochMilli())
                    }.getOrNull() ?: return null
                    val stepMillis = runCatching { Math.multiplyExact(stepSec, 1_000L) }.getOrNull() ?: return null
                    val m = if (diffMillis <= 0L) {
                        0L
                    } else {
                        val base = diffMillis / stepMillis
                        val rem = diffMillis % stepMillis
                        when {
                            rem == 0L && slotInc -> base
                            else -> base + 1L
                        }
                    }
                    val cand = runCatching {
                        wStartInst.plusSeconds(Math.multiplyExact(m, stepSec))
                    }.getOrNull()
                    if (cand != null && !cand.isAfter(wEndInst) && !cand.isBefore(startAnchor)) {
                        val candDate = cand.atZone(zone).toLocalDate()
                        if (endDate != null && candDate.isAfter(endDate)) return null
                        return cand
                    }
                }
            }
            day = day.plusDays(1)
        }
        return null
    }

    private fun nextCalendar(
        startAnchor: Instant,
        scheduleType: ScheduleType,
        rule: RecurrenceRule,
        zone: ZoneId,
        lowerBound: Instant,
        lowerInclusive: Boolean,
        endDate: LocalDate?
    ): Instant? {
        val anchorZoned = startAnchor.atZone(zone)
        val anchorDate = anchorZoned.toLocalDate()
        val anchorTime = anchorZoned.toLocalTime()
        val times = CalendarRuleEvaluator.resolveEffectiveTimes(rule, anchorTime)
        val lowerDate = lowerBound.atZone(zone).toLocalDate()
        val interval = rule.intervalValue.coerceAtLeast(1).toLong()
        val allowedWeekdays = rule.calendar.weekdays.toSet()

        var guard = 0
        when (rule.intervalUnit) {
            RepeatUnit.DAYS -> {
                val est = ChronoUnit.DAYS.between(anchorDate, lowerDate).coerceAtLeast(0L)
                var k = est / interval
                while (guard++ < MAX_SCAN_STEPS) {
                    val d = runCatching { anchorDate.plusDays(Math.multiplyExact(k, interval)) }.getOrNull() ?: return null
                    if (d.year > MAX_YEAR) return null
                    if (endDate != null && d.isAfter(endDate)) return null
                    if (isCalendarDateAllowed(d, endDate, rule) &&
                        (allowedWeekdays.isEmpty() || d.dayOfWeek.value in allowedWeekdays)
                    ) {
                        findEarliestTimeAtOrAfter(d, times, rule, zone, lowerBound, lowerInclusive)?.let { return it }
                    }
                    k++
                }
            }

            RepeatUnit.WEEKS -> {
                val weekStart = rule.calendar.weekStart.coerceIn(1, 7)
                val anchorWeek = CalendarRuleEvaluator.weekStartOf(anchorDate, weekStart)
                val lowerWeek = CalendarRuleEvaluator.weekStartOf(lowerDate, weekStart)
                val est = ChronoUnit.WEEKS.between(anchorWeek, lowerWeek).coerceAtLeast(0L)
                if (scheduleType == ScheduleType.WEEKLY && rule.calendar.weekdays.isEmpty()) {
                    return null
                }
                val weekdays = rule.calendar.weekdays.ifEmpty { listOf(anchorDate.dayOfWeek.value) }.toSet()
                var k = est / interval
                while (guard++ < MAX_SCAN_STEPS) {
                    val wStart = runCatching { anchorWeek.plusWeeks(Math.multiplyExact(k, interval)) }.getOrNull() ?: return null
                    if (wStart.year > MAX_YEAR) return null
                    if (endDate != null && wStart.isAfter(endDate)) return null
                    for (offset in 0..6) {
                        val d = wStart.plusDays(offset.toLong())
                        if (d.isBefore(anchorDate) || d.isBefore(lowerDate)) continue
                        if (endDate != null && d.isAfter(endDate)) return null
                        if (d.dayOfWeek.value !in weekdays) continue
                        if (!isCalendarDateAllowed(d, endDate, rule)) continue
                        findEarliestTimeAtOrAfter(d, times, rule, zone, lowerBound, lowerInclusive)?.let { return it }
                    }
                    k++
                }
            }

            RepeatUnit.MONTHS -> {
                val ymAnchor = YearMonth.from(anchorDate)
                val ymLower = YearMonth.from(lowerDate)
                val est = ChronoUnit.MONTHS.between(ymAnchor, ymLower).coerceAtLeast(0L)
                var k = est / interval
                while (guard++ < MAX_SCAN_STEPS) {
                    val ym = runCatching { ymAnchor.plusMonths(Math.multiplyExact(k, interval)) }.getOrNull() ?: return null
                    if (ym.year > MAX_YEAR) return null
                    if (endDate != null && ym.atDay(1).isAfter(endDate)) return null
                    if (rule.calendar.months.isEmpty() || ym.monthValue in rule.calendar.months) {
                        val dates = CalendarRuleEvaluator.resolveMonthDates(ym, rule, anchorDate.dayOfMonth)
                        for (d in dates) {
                            if (d.isBefore(anchorDate) || d.isBefore(lowerDate)) continue
                            if (endDate != null && d.isAfter(endDate)) return null
                            if (!isCalendarDateAllowed(d, endDate, rule)) continue
                            findEarliestTimeAtOrAfter(d, times, rule, zone, lowerBound, lowerInclusive)?.let { return it }
                        }
                    }
                    k++
                }
            }

            RepeatUnit.YEARS, RepeatUnit.DECADES -> {
                val stepYears = if (rule.intervalUnit == RepeatUnit.DECADES) {
                    runCatching { Math.multiplyExact(interval, 10L) }.getOrNull() ?: return null
                } else {
                    interval
                }
                val diffYears = (lowerDate.year - anchorDate.year).toLong().coerceAtLeast(0L)
                var k = diffYears / stepYears
                while (guard++ < MAX_SCAN_STEPS) {
                    val yearLong = runCatching {
                        Math.addExact(anchorDate.year.toLong(), Math.multiplyExact(k, stepYears))
                    }.getOrNull() ?: return null
                    if (yearLong > MAX_YEAR.toLong()) return null
                    if (endDate != null && yearLong > endDate.year.toLong()) return null
                    val dates = CalendarRuleEvaluator.resolveYearDates(yearLong.toInt(), rule, anchorDate)
                    for (d in dates) {
                        if (d.isBefore(anchorDate) || d.isBefore(lowerDate)) continue
                        if (endDate != null && d.isAfter(endDate)) return null
                        if (!isCalendarDateAllowed(d, endDate, rule)) continue
                        findEarliestTimeAtOrAfter(d, times, rule, zone, lowerBound, lowerInclusive)?.let { return it }
                    }
                    k++
                }
            }

            else -> return null
        }
        return null
    }

    private fun isCalendarDateAllowed(
        date: LocalDate,
        endDate: LocalDate?,
        rule: RecurrenceRule
    ): Boolean {
        if (endDate != null && date.isAfter(endDate)) return false
        return !CalendarRuleEvaluator.isDateExcluded(date, rule)
    }

    private fun findEarliestTimeAtOrAfter(
        date: LocalDate,
        times: List<LocalTime>,
        rule: RecurrenceRule,
        zone: ZoneId,
        lowerBound: Instant,
        lowerInclusive: Boolean
    ): Instant? {
        for (t in times) {
            if (!CalendarRuleEvaluator.isInTimeWindow(t, rule.timeWindow)) continue
            val inst = date.atTime(t).atZone(zone).toInstant()
            val ok = if (lowerInclusive) !inst.isBefore(lowerBound) else inst.isAfter(lowerBound)
            if (ok) return inst
        }
        return null
    }

    private fun findLatestTimeBefore(
        date: LocalDate,
        timesDesc: List<LocalTime>,
        rule: RecurrenceRule,
        zone: ZoneId,
        startAnchor: Instant,
        before: Instant
    ): Instant? {
        for (t in timesDesc) {
            if (!CalendarRuleEvaluator.isInTimeWindow(t, rule.timeWindow)) continue
            val inst = date.atTime(t).atZone(zone).toInstant()
            if (!inst.isBefore(startAnchor) && inst.isBefore(before)) return inst
        }
        return null
    }

    private fun ceilStepAtOrAfter(anchor: Instant, target: Instant, stepSec: Long): Long? {
        val diffMillis = runCatching {
            Math.subtractExact(target.toEpochMilli(), anchor.toEpochMilli())
        }.getOrNull() ?: return null
        val stepMillis = runCatching { Math.multiplyExact(stepSec, 1_000L) }.getOrNull() ?: return null
        return CalendarRuleEvaluator.ceilDiv(diffMillis, stepMillis)
    }
}
