package com.reelreminder.app.schedule

import com.reelreminder.app.data.EndType
import com.reelreminder.app.data.Reel
import com.reelreminder.app.data.RepeatUnit
import com.reelreminder.app.data.ScheduleType
import com.reelreminder.app.data.daySet
import com.reelreminder.app.util.TimeUtils
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

enum class RecurrenceRuleType {
    INTERVAL,
    CALENDAR
}

enum class MonthlyPatternType(val label: String) {
    SPECIFIC_DAYS("Specific day(s)"),
    ORDINAL_WEEKDAY("Ordinal weekday"),
    LAST_DAY_OF_MONTH("Last day of month")
}

enum class MissingDayPolicy(val label: String) {
    LAST_DAY("Use last day"),
    SKIP("Skip month")
}

enum class LeapDayPolicy(val label: String) {
    FEB_28("Use Feb 28"),
    SKIP("Skip non-leap years")
}

enum class TimeWindowMode(val label: String) {
    ANCHOR("Continue from anchor"),
    RESTART_WINDOW("Restart at window start")
}

enum class MissedOccurrencePolicy(val label: String) {
    CATCH_UP_ONE("Deliver 1 catch-up"),
    SKIP("Skip missed"),
    CATCH_UP_ALL_SAFE("Deliver missed (max 5)")
}

/**
 * ISO weekday (Monday = 1 ... Sunday = 7) with ordinal in 1..5 or -1 for "last".
 */
data class OrdinalWeekday(
    val ordinal: Int,
    val weekday: Int
) {
    val isLast: Boolean get() = ordinal == LAST

    companion object {
        const val LAST = -1
    }
}

/** Inclusive local date exclusion range (ISO-8601 yyyy-MM-dd). */
data class DateRange(
    val startDateIso: String,
    val endDateIso: String
)

/** Optional compound elapsed-time interval, e.g. 1 hour and 30 minutes. */
data class CompoundInterval(
    val hours: Int = 0,
    val minutes: Int = 0,
    val seconds: Int = 0
) {
    fun totalSeconds(): Long {
        if (hours < 0 || minutes < 0 || seconds < 0) return -1L
        return runCatching {
            val hSec = Math.multiplyExact(hours.toLong(), 3600L)
            val mSec = Math.multiplyExact(minutes.toLong(), 60L)
            Math.addExact(Math.addExact(hSec, mSec), seconds.toLong())
        }.getOrDefault(-1L)
    }

    val isActive: Boolean get() = totalSeconds() > 0L
}

data class TimeWindow(
    /** Local time HH:mm or HH:mm:ss. */
    val startTime: String,
    /** Local time HH:mm or HH:mm:ss. */
    val endTime: String,
    val mode: TimeWindowMode = TimeWindowMode.ANCHOR
)

data class CalendarRule(
    /** ISO weekdays Mon = 1 ... Sun = 7. */
    val weekdays: List<Int> = emptyList(),
    val monthlyPattern: MonthlyPatternType? = null,
    /** Month days 1..31. */
    val monthDays: List<Int> = emptyList(),
    /** Months 1..12 (January = 1 ... December = 12). */
    val months: List<Int> = emptyList(),
    val ordinalWeekdays: List<OrdinalWeekday> = emptyList(),
    /** Explicit calendar dates in ISO-8601 yyyy-MM-dd. */
    val specificDates: List<String> = emptyList(),
    /** Multiple local times of day (HH:mm or HH:mm:ss). Empty means use anchor time. */
    val timesOfDay: List<String> = emptyList(),
    /** First day of week (ISO Mon = 1 ... Sun = 7). */
    val weekStart: Int = 1,
    val missingDayPolicy: MissingDayPolicy = MissingDayPolicy.LAST_DAY,
    val leapDayPolicy: LeapDayPolicy = LeapDayPolicy.FEB_28
)

data class RecurrenceEnd(
    val type: EndType = EndType.NEVER,
    /** Inclusive end date in yyyy-MM-dd in the rule timezone. */
    val untilDateIso: String? = null,
    /** Total occurrences including start occurrence as #1. */
    val count: Int? = null
)

/**
 * Structured, RFC-5545-aligned recurrence rule supporting seconds through decades,
 * elapsed-time and calendar semantics, timezone preservation, exclusions, windows,
 * missed-occurrence policy, and single-source-of-truth end conditions.
 */
data class RecurrenceRule(
    val version: Int = CURRENT_VERSION,
    val type: RecurrenceRuleType = RecurrenceRuleType.CALENDAR,
    val intervalValue: Int = 1,
    val intervalUnit: RepeatUnit = RepeatUnit.DAYS,
    val compoundInterval: CompoundInterval? = null,
    val calendar: CalendarRule = CalendarRule(),
    val timezone: String = ZoneId.systemDefault().id,
    val timeWindow: TimeWindow? = null,
    val excludedDates: List<String> = emptyList(),
    val excludedDateRanges: List<DateRange> = emptyList(),
    val excludedWeekdays: List<Int> = emptyList(),
    val missedPolicy: MissedOccurrencePolicy = MissedOccurrencePolicy.CATCH_UP_ONE,
    val end: RecurrenceEnd = RecurrenceEnd()
) {
    fun effectiveZoneId(fallback: ZoneId = ZoneId.systemDefault()): ZoneId =
        TimeUtils.safeZoneId(timezone, fallback)

    fun usesElapsedTime(): Boolean =
        compoundInterval?.isActive == true ||
            (type == RecurrenceRuleType.INTERVAL && intervalUnit.isElapsedTime) ||
            intervalUnit.isElapsedTime

    fun requiresSecondsPrecision(): Boolean =
        (intervalUnit == RepeatUnit.SECONDS && compoundInterval?.isActive != true) ||
            ((compoundInterval?.seconds ?: 0) > 0) ||
            calendar.timesOfDay.any { (TimeUtils.parseTime(it)?.second ?: 0) != 0 }

    /**
     * Approximate minimum gap between consecutive occurrences in seconds, or null if not fixed.
     * Used by PlatformCapabilityChecker to communicate OS limits honestly.
     */
    fun approxMinIntervalSeconds(): Long? {
        val compound = compoundInterval
        if (compound != null && compound.isActive) return compound.totalSeconds()
        if (calendar.specificDates.isNotEmpty() && calendar.timesOfDay.size <= 1) return 86_400L
        return when (intervalUnit) {
            RepeatUnit.SECONDS -> intervalValue.coerceAtLeast(1).toLong()
            RepeatUnit.MINUTES -> runCatching { Math.multiplyExact(intervalValue.coerceAtLeast(1).toLong(), 60L) }.getOrNull()
            RepeatUnit.HOURS -> runCatching { Math.multiplyExact(intervalValue.coerceAtLeast(1).toLong(), 3_600L) }.getOrNull()
            RepeatUnit.DAYS -> 86_400L
            RepeatUnit.WEEKS -> 86_400L
            RepeatUnit.MONTHS -> 86_400L * 28L
            RepeatUnit.YEARS -> 86_400L * 365L
            RepeatUnit.DECADES -> 86_400L * 3650L
        }
    }

    fun isSubMinute(): Boolean {
        val approx = approxMinIntervalSeconds() ?: return false
        return approx < 60L
    }

    companion object {
        const val CURRENT_VERSION = 1
        const val MAX_SAFE_CATCH_UP = 5

        fun maxIntervalFor(unit: RepeatUnit): Int = when (unit) {
            RepeatUnit.SECONDS -> 10_000_000
            RepeatUnit.MINUTES -> 1_000_000
            RepeatUnit.HOURS -> 100_000
            RepeatUnit.DAYS -> 365_000
            RepeatUnit.WEEKS -> 52_000
            RepeatUnit.MONTHS -> 12_000
            RepeatUnit.YEARS -> 1_000
            RepeatUnit.DECADES -> 100
        }

        /**
         * Builds the canonical RecurrenceRule for any preset or legacy Reel without a JSON rule.
         */
        fun forPreset(
            scheduleType: ScheduleType,
            intervalValue: Int = 1,
            intervalUnit: RepeatUnit = RepeatUnit.DAYS,
            weekdays: Set<Int> = emptySet(),
            endType: EndType = EndType.NEVER,
            endDateIso: String? = null,
            endAfterCount: Int? = null,
            zoneId: String = ZoneId.systemDefault().id,
            anchorDate: LocalDate? = null,
            anchorTime: LocalTime? = null
        ): RecurrenceRule {
            val end = RecurrenceEnd(
                type = if (scheduleType == ScheduleType.ONCE) EndType.AFTER_COUNT else endType,
                untilDateIso = if (endType == EndType.ON_DATE) endDateIso else null,
                count = when {
                    scheduleType == ScheduleType.ONCE -> 1
                    endType == EndType.AFTER_COUNT -> (endAfterCount ?: 1).coerceAtLeast(1)
                    else -> null
                }
            )
            val timeList = anchorTime?.let { listOf(TimeUtils.formatTimeValue(it)) }.orEmpty()
            return when (scheduleType) {
                ScheduleType.ONCE -> RecurrenceRule(
                    type = RecurrenceRuleType.CALENDAR,
                    intervalValue = 1,
                    intervalUnit = RepeatUnit.DAYS,
                    calendar = CalendarRule(timesOfDay = timeList),
                    timezone = zoneId,
                    end = end
                )

                ScheduleType.DAILY -> RecurrenceRule(
                    type = RecurrenceRuleType.CALENDAR,
                    intervalValue = 1,
                    intervalUnit = RepeatUnit.DAYS,
                    calendar = CalendarRule(timesOfDay = timeList),
                    timezone = zoneId,
                    end = end
                )

                ScheduleType.WEEKLY -> RecurrenceRule(
                    type = RecurrenceRuleType.CALENDAR,
                    intervalValue = 1,
                    intervalUnit = RepeatUnit.WEEKS,
                    calendar = CalendarRule(
                        weekdays = weekdays.filter { it in 1..7 }.sorted(),
                        timesOfDay = timeList
                    ),
                    timezone = zoneId,
                    end = end
                )

                ScheduleType.MONTHLY -> RecurrenceRule(
                    type = RecurrenceRuleType.CALENDAR,
                    intervalValue = 1,
                    intervalUnit = RepeatUnit.MONTHS,
                    calendar = CalendarRule(
                        monthlyPattern = MonthlyPatternType.SPECIFIC_DAYS,
                        monthDays = anchorDate?.let { listOf(it.dayOfMonth) }.orEmpty(),
                        timesOfDay = timeList,
                        missingDayPolicy = MissingDayPolicy.LAST_DAY
                    ),
                    timezone = zoneId,
                    end = end
                )

                ScheduleType.YEARLY -> RecurrenceRule(
                    type = RecurrenceRuleType.CALENDAR,
                    intervalValue = 1,
                    intervalUnit = RepeatUnit.YEARS,
                    calendar = CalendarRule(
                        months = anchorDate?.let { listOf(it.monthValue) }.orEmpty(),
                        monthDays = anchorDate?.let { listOf(it.dayOfMonth) }.orEmpty(),
                        timesOfDay = timeList,
                        missingDayPolicy = MissingDayPolicy.LAST_DAY,
                        leapDayPolicy = LeapDayPolicy.FEB_28
                    ),
                    timezone = zoneId,
                    end = end
                )

                ScheduleType.CUSTOM -> {
                    val isElapsed = intervalUnit.isElapsedTime
                    RecurrenceRule(
                        type = if (isElapsed) RecurrenceRuleType.INTERVAL else RecurrenceRuleType.CALENDAR,
                        intervalValue = intervalValue.coerceAtLeast(1),
                        intervalUnit = intervalUnit,
                        calendar = CalendarRule(
                            weekdays = if (intervalUnit == RepeatUnit.WEEKS) {
                                weekdays.filter { it in 1..7 }.sorted()
                            } else {
                                emptyList()
                            },
                            timesOfDay = if (isElapsed) emptyList() else timeList
                        ),
                        timezone = zoneId,
                        end = end
                    )
                }
            }
        }

        fun resolveZone(reel: Reel, fallback: ZoneId = ZoneId.systemDefault()): ZoneId =
            TimeUtils.safeZoneId(reel.startZoneId, fallback)

        fun resolveAnchorInstant(
            reel: Reel,
            fallback: Instant = Instant.now(),
            zone: ZoneId = resolveZone(reel)
        ): Instant {
            val anchorTime = TimeUtils.parseTime(reel.time) ?: LocalTime.of(9, 0)
            return when {
                reel.startAnchorAt > 0L -> Instant.ofEpochMilli(reel.startAnchorAt)
                reel.nextTriggerAt > 0L -> Instant.ofEpochMilli(reel.nextTriggerAt)
                else -> fallback.atZone(zone).toLocalDate().atTime(anchorTime).atZone(zone).toInstant()
            }
        }

        fun fromReel(reel: Reel, defaultZone: ZoneId = ZoneId.systemDefault()): RecurrenceRule {
            val decoded = RecurrenceCodec.decode(reel.recurrenceRuleJson)
            if (decoded != null) return decoded

            val zone = TimeUtils.safeZoneId(reel.startZoneId, defaultZone)
            val anchorInstant = resolveAnchorInstant(reel, zone = zone)
            val anchorZoned = anchorInstant.atZone(zone)
            val parsedTime = TimeUtils.parseTime(reel.time) ?: anchorZoned.toLocalTime()

            return forPreset(
                scheduleType = reel.scheduleType,
                intervalValue = reel.repeatInterval,
                intervalUnit = reel.repeatUnit,
                weekdays = reel.daySet(),
                endType = reel.endType,
                endDateIso = reel.endDateIso,
                endAfterCount = reel.endAfterCount,
                zoneId = zone.id,
                anchorDate = anchorZoned.toLocalDate(),
                anchorTime = parsedTime
            )
        }
    }
}
