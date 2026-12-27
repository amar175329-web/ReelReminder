package com.reelreminder.app.util

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

object TimeUtils {
    private val minuteFormatter = DateTimeFormatter.ofPattern("HH:mm")
    private val secondFormatter = DateTimeFormatter.ofPattern("HH:mm:ss")

    /**
     * Parses HH:mm or HH:mm:ss strictly (hours 0..23, minutes 0..59, seconds 0..59).
     */
    fun parseTime(value: String): LocalTime? {
        val trimmed = value.trim()
        if (trimmed.isEmpty()) return null
        return when {
            Regex("^\\d{2}:\\d{2}$").matches(trimmed) ->
                runCatching { LocalTime.parse(trimmed, minuteFormatter) }.getOrNull()
            Regex("^\\d{2}:\\d{2}:\\d{2}$").matches(trimmed) ->
                runCatching { LocalTime.parse(trimmed, secondFormatter) }.getOrNull()
            else -> null
        }
    }

    fun formatTimeValue(hour: Int, minute: Int): String =
        "%02d:%02d".format(hour, minute)

    fun formatTimeValue(hour: Int, minute: Int, second: Int, includeSeconds: Boolean): String =
        if (includeSeconds || second != 0) {
            "%02d:%02d:%02d".format(hour, minute, second)
        } else {
            "%02d:%02d".format(hour, minute)
        }

    fun formatTimeValue(time: LocalTime): String =
        if (time.second != 0) time.format(secondFormatter) else time.format(minuteFormatter)

    fun formatTimeValueWithSeconds(time: LocalTime): String =
        time.format(secondFormatter)

    /**
     * Material 3 date pickers work with UTC midnight millis. Our stored date is
     * always a UTC midnight so there is no timezone drift while picking.
     */
    fun localDateToUtcMillis(date: LocalDate): Long =
        date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    fun utcMillisToLocalDate(millis: Long): LocalDate =
        Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()

    fun localDateFromEpoch(millis: Long, zone: ZoneId = ZoneId.systemDefault()): LocalDate =
        Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()

    fun safeZoneId(id: String?, fallback: ZoneId = ZoneId.systemDefault()): ZoneId {
        val trimmed = id?.trim().orEmpty()
        if (trimmed.isEmpty()) return fallback
        return runCatching { ZoneId.of(trimmed) }.getOrDefault(fallback)
    }
}
