package com.reelreminder.app.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

enum class ScheduleType {
    ONCE,
    DAILY,
    WEEKLY,
    MONTHLY,
    YEARLY,
    CUSTOM
}

enum class RepeatUnit(val label: String, val singular: String, val isElapsedTime: Boolean) {
    SECONDS("Seconds", "second", true),
    MINUTES("Minutes", "minute", true),
    HOURS("Hours", "hour", true),
    DAYS("Days", "day", false),
    WEEKS("Weeks", "week", false),
    MONTHS("Months", "month", false),
    YEARS("Years", "year", false),
    DECADES("Decades", "decade", false)
}

enum class EndType(val label: String) {
    NEVER("Never"),
    ON_DATE("On date"),
    AFTER_COUNT("After N times")
}

@Entity(
    tableName = "reels",
    indices = [Index(value = ["categoryId"])]
)
data class Reel(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val url: String,
    val note: String = "",
    val categoryId: Long = 1L,
    val scheduleType: ScheduleType = ScheduleType.ONCE,
    /** Local wall-clock time in HH:mm or HH:mm:ss form. */
    val time: String = "09:00",
    /** Comma separated ISO weekday numbers, Monday = 1 ... Sunday = 7. Empty for non-weekly. */
    val daysOfWeek: String = "",
    /** Epoch millis of the next alarm. Zero once the reminder is done. */
    val nextTriggerAt: Long = 0L,
    val done: Boolean = false,
    /** Paused reminders keep their data but have no alarm scheduled. */
    val paused: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val repeatInterval: Int = 1,
    val repeatUnit: RepeatUnit = RepeatUnit.DAYS,
    val endType: EndType = EndType.NEVER,
    /** ISO-8601 local date (yyyy-MM-dd) when endType == ON_DATE. */
    val endDateIso: String? = null,
    val endAfterCount: Int? = null,
    val firedCount: Int = 0,
    /** Optional app-internal file path for owner-picked cover image (Issue 12). */
    val coverUri: String? = null,
    /** Issue 36: When false, reel is saved to collection with NO alarm scheduled. */
    val remindEnabled: Boolean = true,
    /** Issue 37: Optional metadata fetched from official public oEmbed APIs only. */
    val metaTitle: String? = null,
    val metaAuthor: String? = null,
    val metaDescription: String? = null,
    val metaThumbnailUrl: String? = null,
    val metaSource: String? = null,
    val syncId: String = UUID.randomUUID().toString(),
    val updatedAt: Long = System.currentTimeMillis(),
    /** Universal Repeat Scheduler (DB v7): structured RFC-5545-aligned recurrence rule JSON. */
    val recurrenceRuleJson: String? = null,
    /** Universal Repeat Scheduler (DB v7): original start anchor epoch millis (prevents drift). */
    val startAnchorAt: Long = 0L,
    /** Universal Repeat Scheduler (DB v7): IANA ZoneId string for schedule interpretation. */
    val startZoneId: String? = null,
    /** Universal Repeat Scheduler (DB v7): last delivered/confirmed occurrence epoch millis (dedupe). */
    val lastOccurrenceAt: Long = 0L
)

fun Reel.daySet(): Set<Int> =
    daysOfWeek.split(',')
        .mapNotNull { it.trim().toIntOrNull() }
        .filter { it in 1..7 }
        .toSet()
