package com.reelreminder.app.util

import com.reelreminder.app.data.EndType
import com.reelreminder.app.data.Reel
import com.reelreminder.app.data.RepeatUnit
import com.reelreminder.app.data.ScheduleType
import com.reelreminder.app.schedule.RecurrenceCalculator
import com.reelreminder.app.schedule.RecurrenceRule
import com.reelreminder.app.schedule.SchedulePreviewGenerator
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.Locale

/**
 * Facade delegating all scheduling math to the unified [RecurrenceCalculator] engine
 * so presets, custom rules, alarms, boot recovery, and previews share one implementation.
 */
object NextTriggerCalculator {

    fun nextTriggerFor(
        type: ScheduleType,
        time: LocalTime,
        days: Set<Int>,
        onceDate: LocalDate?,
        now: Instant = Instant.now(),
        zone: ZoneId = ZoneId.systemDefault(),
        repeatInterval: Int = 1,
        repeatUnit: RepeatUnit = RepeatUnit.DAYS,
        endType: EndType = EndType.NEVER,
        endDate: LocalDate? = null,
        endAfterCount: Int? = null,
        firedCount: Int = 0
    ): Long? {
        if (type == ScheduleType.ONCE) {
            val date = onceDate ?: return null
            if (firedCount >= 1) return null
            return date.atTime(time).atZone(zone).toInstant().toEpochMilli()
        }
        val anchorDate = onceDate ?: now.atZone(zone).toLocalDate()
        val anchorInstant = anchorDate.atTime(time).atZone(zone).toInstant()
        val rule = RecurrenceRule.forPreset(
            scheduleType = type,
            intervalValue = repeatInterval.coerceAtLeast(1),
            intervalUnit = repeatUnit,
            weekdays = days,
            endType = endType,
            endDateIso = endDate?.toString(),
            endAfterCount = endAfterCount,
            zoneId = zone.id,
            anchorDate = anchorDate,
            anchorTime = time
        )
        return RecurrenceCalculator.nextOccurrence(
            startAnchor = anchorInstant,
            scheduleType = type,
            rule = rule,
            after = now,
            inclusive = false,
            firedCount = firedCount
        )?.toEpochMilli()
    }

    fun nextAfter(
        reel: Reel,
        from: Instant = Instant.now(),
        zone: ZoneId = ZoneId.systemDefault()
    ): Long {
        if (reel.scheduleType == ScheduleType.ONCE) {
            return if (reel.nextTriggerAt > from.toEpochMilli() && reel.firedCount < 1) {
                reel.nextTriggerAt
            } else {
                0L
            }
        }
        val effectiveZone = RecurrenceRule.resolveZone(reel, fallback = zone)
        val rule = RecurrenceRule.fromReel(reel, defaultZone = effectiveZone)
        val anchor = RecurrenceRule.resolveAnchorInstant(reel, fallback = from, zone = effectiveZone)
        return RecurrenceCalculator.nextOccurrence(
            startAnchor = anchor,
            scheduleType = reel.scheduleType,
            rule = rule,
            after = from,
            inclusive = false,
            firedCount = reel.firedCount
        )?.toEpochMilli() ?: 0L
    }

    fun formatSummary(
        startDate: LocalDate,
        time: LocalTime,
        type: ScheduleType,
        days: Set<Int>,
        repeatInterval: Int,
        repeatUnit: RepeatUnit,
        endType: EndType,
        endDate: LocalDate?,
        endAfterCount: Int?,
        locale: Locale = Locale.ENGLISH,
        zone: ZoneId = ZoneId.systemDefault()
    ): String {
        val anchor = startDate.atTime(time).atZone(zone).toInstant()
        val rule = RecurrenceRule.forPreset(
            scheduleType = type,
            intervalValue = repeatInterval,
            intervalUnit = repeatUnit,
            weekdays = days,
            endType = endType,
            endDateIso = endDate?.toString(),
            endAfterCount = endAfterCount,
            zoneId = zone.id,
            anchorDate = startDate,
            anchorTime = time
        )
        return SchedulePreviewGenerator.formatSummary(
            startAnchor = anchor,
            scheduleType = type,
            rule = rule,
            locale = locale
        )
    }
}
