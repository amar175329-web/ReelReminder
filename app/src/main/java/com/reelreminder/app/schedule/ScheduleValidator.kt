package com.reelreminder.app.schedule

import com.reelreminder.app.data.EndType
import com.reelreminder.app.data.RepeatUnit
import com.reelreminder.app.data.ScheduleType
import com.reelreminder.app.util.TimeUtils
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

enum class ValidationField {
    INTERVAL,
    COMPOUND,
    WEEKDAYS,
    MONTH_DAYS,
    YEAR_PATTERN,
    SPECIFIC_DATES,
    TIMES_OF_DAY,
    TIME_WINDOW,
    EXCLUSIONS,
    START_TIME,
    END_DATE,
    END_COUNT,
    TIMEZONE,
    NO_OCCURRENCE
}

data class ValidationError(
    val field: ValidationField,
    val message: String
)

data class ScheduleValidationResult(
    val errors: List<ValidationError>
) {
    val isValid: Boolean get() = errors.isEmpty()

    fun messageFor(field: ValidationField): String? =
        errors.firstOrNull { it.field == field }?.message
}

/**
 * Validates raw user inputs and semantic recurrence rules before saving.
 * Never silently modifies the user's entered interval or dates.
 */
object ScheduleValidator {
    const val MAX_END_COUNT = 1_000_000

    fun parseAndValidateInterval(raw: String, unit: RepeatUnit): Pair<Int?, ValidationError?> {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) {
            return null to ValidationError(ValidationField.INTERVAL, "Enter an interval number.")
        }
        if (trimmed.startsWith("-")) {
            return null to ValidationError(ValidationField.INTERVAL, "Interval cannot be negative.")
        }
        val parsed = trimmed.toLongOrNull()
            ?: return null to ValidationError(ValidationField.INTERVAL, "Enter a valid whole number.")
        if (parsed <= 0L) {
            return null to ValidationError(ValidationField.INTERVAL, "Interval must be at least 1.")
        }
        val max = RecurrenceRule.maxIntervalFor(unit).toLong()
        if (parsed > max) {
            return null to ValidationError(
                ValidationField.INTERVAL,
                "Maximum for ${unit.label.lowercase()} is $max."
            )
        }
        return parsed.toInt() to null
    }

    fun parseAndValidateEndCount(raw: String): Pair<Int?, ValidationError?> {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) {
            return null to ValidationError(ValidationField.END_COUNT, "Enter how many times to repeat.")
        }
        val parsed = trimmed.toLongOrNull()
            ?: return null to ValidationError(ValidationField.END_COUNT, "Enter a valid whole number.")
        if (parsed <= 0L) {
            return null to ValidationError(ValidationField.END_COUNT, "Occurrence count must be at least 1.")
        }
        if (parsed > MAX_END_COUNT) {
            return null to ValidationError(ValidationField.END_COUNT, "Maximum count is $MAX_END_COUNT.")
        }
        return parsed.toInt() to null
    }

    fun validate(
        startAnchor: Instant,
        scheduleType: ScheduleType,
        rule: RecurrenceRule,
        now: Instant = Instant.now(),
        rawIntervalText: String? = null,
        rawEndCountText: String? = null
    ): ScheduleValidationResult {
        val errors = mutableListOf<ValidationError>()
        val zone = runCatching { java.time.ZoneId.of(rule.timezone) }.getOrNull()
        if (zone == null) {
            errors.add(ValidationError(ValidationField.TIMEZONE, "Selected timezone is not valid."))
        }
        val effectiveZone = zone ?: rule.effectiveZoneId()
        val startDate = startAnchor.atZone(effectiveZone).toLocalDate()

        if (scheduleType == ScheduleType.ONCE) {
            if (!startAnchor.isAfter(now)) {
                errors.add(
                    ValidationError(
                        ValidationField.START_TIME,
                        "Pick a future date and time for a one-time reminder."
                    )
                )
            }
            return ScheduleValidationResult(errors)
        }

        // Validate raw interval input if supplied (unless specificDates override the interval)
        val usesSpecificDates = rule.calendar.specificDates.isNotEmpty()
        if (!usesSpecificDates) {
            if (rule.compoundInterval != null) {
                val c = rule.compoundInterval
                if (c.hours < 0 || c.minutes < 0 || c.seconds < 0 || c.totalSeconds() <= 0L) {
                    errors.add(
                        ValidationError(
                            ValidationField.COMPOUND,
                            "Compound interval must be at least 1 second with non-negative fields."
                        )
                    )
                }
            } else if (rawIntervalText != null) {
                val (_, err) = parseAndValidateInterval(rawIntervalText, rule.intervalUnit)
                if (err != null) errors.add(err)
            } else {
                val max = RecurrenceRule.maxIntervalFor(rule.intervalUnit)
                if (rule.intervalValue <= 0) {
                    errors.add(ValidationError(ValidationField.INTERVAL, "Interval must be at least 1."))
                } else if (rule.intervalValue > max) {
                    errors.add(
                        ValidationError(
                            ValidationField.INTERVAL,
                            "Maximum for ${rule.intervalUnit.label.lowercase()} is $max."
                        )
                    )
                }
            }
        }

        // Weekly requires at least one selected weekday (and not all excluded)
        if (scheduleType == ScheduleType.WEEKLY ||
            (scheduleType == ScheduleType.CUSTOM && rule.intervalUnit == RepeatUnit.WEEKS && rule.compoundInterval == null && rule.calendar.specificDates.isEmpty())
        ) {
            val days = rule.calendar.weekdays
            if (days.isEmpty()) {
                errors.add(ValidationError(ValidationField.WEEKDAYS, "Select at least one weekday."))
            } else if (days.all { it in rule.excludedWeekdays }) {
                errors.add(
                    ValidationError(
                        ValidationField.EXCLUSIONS,
                        "All selected weekdays are excluded — remove an exclusion or pick another day."
                    )
                )
            }
        }

        // All 7 weekdays excluded prevents any non-specific occurrence
        if (rule.excludedWeekdays.distinct().size >= 7 && rule.calendar.specificDates.isEmpty()) {
            errors.add(
                ValidationError(
                    ValidationField.EXCLUSIONS,
                    "All 7 weekdays are excluded — no reminder can ever fire."
                )
            )
        }

        // Monthly validation
        if (rule.intervalUnit == RepeatUnit.MONTHS && rule.calendar.specificDates.isEmpty()) {
            val pattern = rule.calendar.monthlyPattern
            if (pattern == MonthlyPatternType.SPECIFIC_DAYS && rule.calendar.monthDays.any { it !in 1..31 }) {
                errors.add(ValidationError(ValidationField.MONTH_DAYS, "Month days must be between 1 and 31."))
            }
            if (pattern == MonthlyPatternType.ORDINAL_WEEKDAY && rule.calendar.ordinalWeekdays.isEmpty()) {
                errors.add(ValidationError(ValidationField.MONTH_DAYS, "Choose an ordinal weekday (e.g. 1st Monday)."))
            }
        }

        // Yearly/Decades validation
        if ((rule.intervalUnit == RepeatUnit.YEARS || rule.intervalUnit == RepeatUnit.DECADES) &&
            rule.calendar.specificDates.isEmpty()
        ) {
            if (rule.calendar.months.any { it !in 1..12 }) {
                errors.add(ValidationError(ValidationField.YEAR_PATTERN, "Months must be between 1 and 12."))
            }
            if (rule.calendar.monthlyPattern == MonthlyPatternType.ORDINAL_WEEKDAY &&
                rule.calendar.ordinalWeekdays.isEmpty()
            ) {
                errors.add(ValidationError(ValidationField.YEAR_PATTERN, "Select an ordinal weekday for the yearly pattern."))
            }
        }

        // Times of day validation
        if (rule.calendar.timesOfDay.isNotEmpty() &&
            rule.calendar.timesOfDay.any { TimeUtils.parseTime(it) == null }
        ) {
            errors.add(ValidationError(ValidationField.TIMES_OF_DAY, "One or more times of day are invalid."))
        }

        // Time window validation
        rule.timeWindow?.let { w ->
            val ws: LocalTime? = TimeUtils.parseTime(w.startTime)
            val we: LocalTime? = TimeUtils.parseTime(w.endTime)
            if (ws == null || we == null) {
                errors.add(ValidationError(ValidationField.TIME_WINDOW, "Enter valid start and end times for the time window."))
            } else if (ws == we) {
                errors.add(ValidationError(ValidationField.TIME_WINDOW, "Time window start and end cannot be the same."))
            }
        }

        // Excluded date ranges validation
        rule.excludedDateRanges.forEach { range ->
            val s = runCatching { LocalDate.parse(range.startDateIso) }.getOrNull()
            val e = runCatching { LocalDate.parse(range.endDateIso) }.getOrNull()
            if (s == null || e == null || e.isBefore(s)) {
                errors.add(
                    ValidationError(
                        ValidationField.EXCLUSIONS,
                        "Excluded date range end must be on or after its start date."
                    )
                )
            }
        }

        // End condition validation
        when (rule.end.type) {
            EndType.NEVER -> Unit
            EndType.ON_DATE -> {
                val endDate = CalendarRuleEvaluator.parseEndDate(rule)
                if (endDate == null) {
                    errors.add(ValidationError(ValidationField.END_DATE, "Choose a valid end date."))
                } else if (endDate.isBefore(startDate)) {
                    errors.add(
                        ValidationError(
                            ValidationField.END_DATE,
                            "End date must be on or after the start date."
                        )
                    )
                }
            }
            EndType.AFTER_COUNT -> {
                if (rawEndCountText != null) {
                    val (_, err) = parseAndValidateEndCount(rawEndCountText)
                    if (err != null) errors.add(err)
                } else {
                    val count = rule.end.count
                    if (count == null || count <= 0) {
                        errors.add(ValidationError(ValidationField.END_COUNT, "Occurrence count must be at least 1."))
                    } else if (count > MAX_END_COUNT) {
                        errors.add(ValidationError(ValidationField.END_COUNT, "Maximum count is $MAX_END_COUNT."))
                    }
                }
            }
        }

        // Feasibility check: make sure at least one valid future occurrence exists!
        if (errors.isEmpty()) {
            val next = RecurrenceCalculator.nextOccurrence(
                startAnchor = startAnchor,
                scheduleType = scheduleType,
                rule = rule,
                after = now,
                inclusive = false,
                firedCount = 0
            )
            if (next == null) {
                errors.add(
                    ValidationError(
                        ValidationField.NO_OCCURRENCE,
                        "No future occurrence matches these rules between the start date and end condition. Adjust start date, dates, exclusions, or time window."
                    )
                )
            }
        }

        return ScheduleValidationResult(errors)
    }
}
