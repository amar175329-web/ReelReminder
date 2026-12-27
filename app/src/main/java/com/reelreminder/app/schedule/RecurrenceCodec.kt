package com.reelreminder.app.schedule

import com.reelreminder.app.data.EndType
import com.reelreminder.app.data.RepeatUnit
import com.reelreminder.app.util.TimeUtils
import java.time.LocalDate
import java.time.ZoneId
import org.json.JSONArray
import org.json.JSONObject

/**
 * Strict, non-throwing JSON serializer/deserializer for persisted RecurrenceRule records.
 */
object RecurrenceCodec {

    fun encode(rule: RecurrenceRule): String {
        val root = JSONObject()
        root.put("version", rule.version)
        root.put("type", rule.type.name)
        root.put("intervalValue", rule.intervalValue)
        root.put("intervalUnit", rule.intervalUnit.name)

        rule.compoundInterval?.takeIf { it.isActive }?.let { c ->
            root.put(
                "compoundInterval",
                JSONObject().apply {
                    put("hours", c.hours)
                    put("minutes", c.minutes)
                    put("seconds", c.seconds)
                }
            )
        }

        val cal = rule.calendar
        val calObj = JSONObject().apply {
            if (cal.weekdays.isNotEmpty()) put("weekdays", JSONArray(cal.weekdays.distinct().sorted()))
            cal.monthlyPattern?.let { put("monthlyPattern", it.name) }
            if (cal.monthDays.isNotEmpty()) put("monthDays", JSONArray(cal.monthDays.distinct().sorted()))
            if (cal.months.isNotEmpty()) put("months", JSONArray(cal.months.distinct().sorted()))
            if (cal.ordinalWeekdays.isNotEmpty()) {
                val arr = JSONArray()
                cal.ordinalWeekdays.forEach { ow ->
                    arr.put(
                        JSONObject().apply {
                            put("ordinal", if (ow.isLast) "last" else ow.ordinal)
                            put("weekday", ow.weekday)
                        }
                    )
                }
                put("ordinalWeekdays", arr)
            }
            if (cal.specificDates.isNotEmpty()) {
                put("specificDates", JSONArray(cal.specificDates.distinct().sorted()))
            }
            if (cal.timesOfDay.isNotEmpty()) {
                put("timesOfDay", JSONArray(cal.timesOfDay.distinct()))
            }
            put("weekStart", cal.weekStart.coerceIn(1, 7))
            put("missingDayPolicy", cal.missingDayPolicy.name)
            put("leapDayPolicy", cal.leapDayPolicy.name)
        }
        root.put("calendar", calObj)

        root.put("timezone", TimeUtils.safeZoneId(rule.timezone).id)

        rule.timeWindow?.let { w ->
            root.put(
                "timeWindow",
                JSONObject().apply {
                    put("startTime", w.startTime)
                    put("endTime", w.endTime)
                    put("mode", w.mode.name)
                }
            )
        }

        if (rule.excludedDates.isNotEmpty()) {
            root.put("excludedDates", JSONArray(rule.excludedDates.distinct().sorted()))
        }
        if (rule.excludedDateRanges.isNotEmpty()) {
            val arr = JSONArray()
            rule.excludedDateRanges.forEach { r ->
                arr.put(
                    JSONObject().apply {
                        put("startDateIso", r.startDateIso)
                        put("endDateIso", r.endDateIso)
                    }
                )
            }
            root.put("excludedDateRanges", arr)
        }
        if (rule.excludedWeekdays.isNotEmpty()) {
            root.put("excludedWeekdays", JSONArray(rule.excludedWeekdays.distinct().sorted()))
        }

        root.put("missedPolicy", rule.missedPolicy.name)

        root.put(
            "end",
            JSONObject().apply {
                put("type", rule.end.type.name)
                if (rule.end.untilDateIso != null) put("until", rule.end.untilDateIso)
                if (rule.end.count != null) put("count", rule.end.count)
            }
        )
        return root.toString()
    }

    /**
     * Decodes and validates JSON into a RecurrenceRule. Returns null on null, blank,
     * corrupt, or semantically invalid persisted JSON so callers can fall back safely.
     */
    fun decode(json: String?): RecurrenceRule? {
        if (json.isNullOrBlank()) return null
        return runCatching {
            val root = JSONObject(json)
            val version = root.optInt("version", 1).coerceAtLeast(1)
            val type = RecurrenceRuleType.entries.firstOrNull {
                it.name == root.optString("type")
            } ?: return@runCatching null

            val intervalUnit = RepeatUnit.entries.firstOrNull {
                it.name == root.optString("intervalUnit")
            } ?: RepeatUnit.DAYS

            val rawInterval = root.optInt("intervalValue", 1)
            if (rawInterval <= 0 || rawInterval > RecurrenceRule.maxIntervalFor(intervalUnit)) {
                return@runCatching null
            }

            val compound = root.optJSONObject("compoundInterval")?.let { co ->
                val h = co.optInt("hours", 0)
                val m = co.optInt("minutes", 0)
                val s = co.optInt("seconds", 0)
                val parsed = CompoundInterval(h, m, s)
                if (parsed.isActive) parsed else null
            }

            val calObj = root.optJSONObject("calendar") ?: JSONObject()
            val weekdays = parseIntList(calObj.optJSONArray("weekdays"), 1, 7)
            val monthDays = parseIntList(calObj.optJSONArray("monthDays"), 1, 31)
            val months = parseIntList(calObj.optJSONArray("months"), 1, 12)
            val monthlyPattern = calObj.optString("monthlyPattern", "").takeIf { it.isNotBlank() }?.let { raw ->
                MonthlyPatternType.entries.firstOrNull { it.name == raw }
            }
            val ordinalWeekdays = buildList {
                val arr = calObj.optJSONArray("ordinalWeekdays") ?: return@buildList
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val rawOrd = o.opt("ordinal")
                    val ord = when {
                        rawOrd is String && rawOrd.equals("last", ignoreCase = true) -> OrdinalWeekday.LAST
                        rawOrd is Number -> rawOrd.toInt()
                        else -> continue
                    }
                    val wd = o.optInt("weekday", 0)
                    if ((ord in 1..5 || ord == OrdinalWeekday.LAST) && wd in 1..7) {
                        add(OrdinalWeekday(ord, wd))
                    }
                }
            }.distinct()

            val specificDates = parseIsoDateList(calObj.optJSONArray("specificDates"))
            val timesOfDay = parseTimeList(calObj.optJSONArray("timesOfDay"))
            val weekStart = calObj.optInt("weekStart", 1).takeIf { it in 1..7 } ?: 1
            val missingDayPolicy = MissingDayPolicy.entries.firstOrNull {
                it.name == calObj.optString("missingDayPolicy")
            } ?: MissingDayPolicy.LAST_DAY
            val leapDayPolicy = LeapDayPolicy.entries.firstOrNull {
                it.name == calObj.optString("leapDayPolicy")
            } ?: LeapDayPolicy.FEB_28

            val rawTz = root.optString("timezone", "").trim()
            val tz = if (rawTz.isNotEmpty() && runCatching { ZoneId.of(rawTz) }.isSuccess) {
                rawTz
            } else {
                ZoneId.systemDefault().id
            }

            val timeWindow = root.optJSONObject("timeWindow")?.let { wo ->
                val startRaw = wo.optString("startTime", "")
                val endRaw = wo.optString("endTime", "")
                val startParsed = TimeUtils.parseTime(startRaw)
                val endParsed = TimeUtils.parseTime(endRaw)
                if (startParsed != null && endParsed != null && startParsed != endParsed) {
                    val mode = TimeWindowMode.entries.firstOrNull {
                        it.name == wo.optString("mode")
                    } ?: TimeWindowMode.ANCHOR
                    TimeWindow(
                        startTime = TimeUtils.formatTimeValue(startParsed),
                        endTime = TimeUtils.formatTimeValue(endParsed),
                        mode = mode
                    )
                } else {
                    null
                }
            }

            val excludedDates = parseIsoDateList(root.optJSONArray("excludedDates"))
            val excludedRanges = buildList {
                val arr = root.optJSONArray("excludedDateRanges") ?: return@buildList
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val startStr = o.optString("startDateIso", "").trim()
                    val endStr = o.optString("endDateIso", "").trim()
                    val start = runCatching { LocalDate.parse(startStr) }.getOrNull() ?: continue
                    val end = runCatching { LocalDate.parse(endStr) }.getOrNull() ?: continue
                    if (!end.isBefore(start)) {
                        add(DateRange(start.toString(), end.toString()))
                    }
                }
            }.distinct()
            val excludedWeekdays = parseIntList(root.optJSONArray("excludedWeekdays"), 1, 7)

            val missedPolicy = MissedOccurrencePolicy.entries.firstOrNull {
                it.name == root.optString("missedPolicy")
            } ?: MissedOccurrencePolicy.CATCH_UP_ONE

            val endObj = root.optJSONObject("end") ?: JSONObject()
            val endType = EndType.entries.firstOrNull {
                it.name == endObj.optString("type")
            } ?: EndType.NEVER
            val until = endObj.optString("until", "").trim().takeIf {
                it.isNotEmpty() && runCatching { LocalDate.parse(it) }.isSuccess
            }
            val count = if (endObj.has("count") && !endObj.isNull("count")) {
                endObj.optInt("count", 0).takeIf { it > 0 }
            } else {
                null
            }

            RecurrenceRule(
                version = version,
                type = type,
                intervalValue = rawInterval,
                intervalUnit = intervalUnit,
                compoundInterval = compound,
                calendar = CalendarRule(
                    weekdays = weekdays,
                    monthlyPattern = monthlyPattern,
                    monthDays = monthDays,
                    months = months,
                    ordinalWeekdays = ordinalWeekdays,
                    specificDates = specificDates,
                    timesOfDay = timesOfDay,
                    weekStart = weekStart,
                    missingDayPolicy = missingDayPolicy,
                    leapDayPolicy = leapDayPolicy
                ),
                timezone = tz,
                timeWindow = timeWindow,
                excludedDates = excludedDates,
                excludedDateRanges = excludedRanges,
                excludedWeekdays = excludedWeekdays,
                missedPolicy = missedPolicy,
                end = RecurrenceEnd(
                    type = endType,
                    untilDateIso = until,
                    count = count
                )
            )
        }.getOrNull()
    }

    private fun parseIntList(arr: JSONArray?, min: Int, max: Int): List<Int> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val value = arr.optInt(i, Int.MIN_VALUE)
                if (value in min..max) add(value)
            }
        }.distinct().sorted()
    }

    private fun parseIsoDateList(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val raw = arr.optString(i, "").trim()
                val parsed = runCatching { LocalDate.parse(raw) }.getOrNull() ?: continue
                add(parsed.toString())
            }
        }.distinct().sorted()
    }

    private fun parseTimeList(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val raw = arr.optString(i, "").trim()
                val parsed = TimeUtils.parseTime(raw) ?: continue
                add(TimeUtils.formatTimeValue(parsed))
            }
        }.distinct().sorted()
    }
}
