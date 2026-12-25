package com.reelreminder.app.util

import com.reelreminder.app.data.Category
import com.reelreminder.app.data.EndType
import com.reelreminder.app.data.Reel
import com.reelreminder.app.data.RepeatUnit
import com.reelreminder.app.data.ScheduleType
import org.json.JSONArray
import org.json.JSONObject

data class BackupPayload(
    val categories: List<Category>,
    val reels: List<Reel>
)

/**
 * Pure JVM-testable validators used during backup JSON import.
 */
object BackupValidation {
    fun sanitizeCategoryName(raw: String?): String? =
        raw?.trim()?.take(80)?.ifEmpty { null }

    fun sanitizeImportedUrl(raw: String?): String? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return ""
        return LinkParser.parse(trimmed)?.canonicalUrl
    }

    fun sanitizeHexColor(raw: String?, fallback: String): String {
        val candidate = raw?.trim().orEmpty()
        return if (candidate.matches(Regex("^#[0-9a-fA-F]{6}$"))) candidate else fallback
    }
}

/**
 * Local JSON export/import for user backup (ADR-2, Issue 17). No secrets or tokens.
 */
object BackupCodec {
    fun encode(categories: List<Category>, reels: List<Reel>): String {
        val root = JSONObject()
        root.put("version", 1)

        val catsArr = JSONArray()
        categories.forEach { c ->
            catsArr.put(
                JSONObject().apply {
                    put("id", c.id)
                    put("name", c.name)
                    put("gradientStart", c.gradientStart)
                    put("gradientEnd", c.gradientEnd)
                    put("isDefault", c.isDefault)
                }
            )
        }
        root.put("categories", catsArr)

        val reelsArr = JSONArray()
        reels.forEach { r ->
            reelsArr.put(
                JSONObject().apply {
                    put("url", r.url)
                    put("note", r.note)
                    put("categoryId", r.categoryId)
                    put("scheduleType", r.scheduleType.name)
                    put("time", r.time)
                    put("daysOfWeek", r.daysOfWeek)
                    put("nextTriggerAt", r.nextTriggerAt)
                    put("done", r.done)
                    put("paused", r.paused)
                    put("repeatInterval", r.repeatInterval)
                    put("repeatUnit", r.repeatUnit.name)
                    put("endType", r.endType.name)
                    if (r.endDateIso != null) put("endDateIso", r.endDateIso)
                    if (r.endAfterCount != null) put("endAfterCount", r.endAfterCount)
                    put("firedCount", r.firedCount)
                    put("createdAt", r.createdAt)
                    put("remindEnabled", r.remindEnabled)
                    if (r.metaTitle != null) put("metaTitle", r.metaTitle)
                    if (r.metaAuthor != null) put("metaAuthor", r.metaAuthor)
                    if (r.metaDescription != null) put("metaDescription", r.metaDescription)
                    if (r.metaThumbnailUrl != null) put("metaThumbnailUrl", r.metaThumbnailUrl)
                    if (r.metaSource != null) put("metaSource", r.metaSource)
                }
            )
        }
        root.put("reels", reelsArr)
        return root.toString(2)
    }

    fun decode(json: String): BackupPayload? {
        return runCatching {
            val root = JSONObject(json)
            val cats = mutableListOf<Category>()
            val catsArr = root.optJSONArray("categories") ?: JSONArray()
            for (i in 0 until catsArr.length()) {
                val o = catsArr.getJSONObject(i)
                val cleanName = BackupValidation.sanitizeCategoryName(o.optString("name", "")) ?: continue
                cats.add(
                    Category(
                        id = o.optLong("id", 0L),
                        name = cleanName,
                        gradientStart = BackupValidation.sanitizeHexColor(o.optString("gradientStart", ""), "#0f766e"),
                        gradientEnd = BackupValidation.sanitizeHexColor(o.optString("gradientEnd", ""), "#134e4a"),
                        isDefault = o.optBoolean("isDefault", false)
                    )
                )
            }

            val reels = mutableListOf<Reel>()
            val reelsArr = root.optJSONArray("reels") ?: JSONArray()
            for (i in 0 until reelsArr.length()) {
                val o = reelsArr.getJSONObject(i)
                val safeUrl = BackupValidation.sanitizeImportedUrl(o.optString("url", "")) ?: continue
                reels.add(
                    Reel(
                        url = safeUrl,
                        note = o.optString("note", "").trim(),
                        categoryId = o.optLong("categoryId", 1L).coerceAtLeast(1L),
                        scheduleType = ScheduleType.entries.firstOrNull {
                            it.name == o.optString("scheduleType")
                        } ?: ScheduleType.ONCE,
                        time = o.optString("time", "09:00").takeIf { TimeUtils.parseTime(it) != null } ?: "09:00",
                        daysOfWeek = o.optString("daysOfWeek", ""),
                        nextTriggerAt = o.optLong("nextTriggerAt", 0L).coerceAtLeast(0L),
                        done = o.optBoolean("done", false),
                        paused = o.optBoolean("paused", false),
                        createdAt = o.optLong("createdAt", System.currentTimeMillis()).coerceAtLeast(0L),
                        repeatInterval = o.optInt("repeatInterval", 1).coerceAtLeast(1),
                        repeatUnit = RepeatUnit.entries.firstOrNull {
                            it.name == o.optString("repeatUnit")
                        } ?: RepeatUnit.DAYS,
                        endType = EndType.entries.firstOrNull {
                            it.name == o.optString("endType")
                        } ?: EndType.NEVER,
                        endDateIso = o.optString("endDateIso", "").ifBlank { null },
                        endAfterCount = if (o.has("endAfterCount") && !o.isNull("endAfterCount")) {
                            o.optInt("endAfterCount").coerceAtLeast(1)
                        } else {
                            null
                        },
                        firedCount = o.optInt("firedCount", 0).coerceAtLeast(0),
                        remindEnabled = o.optBoolean("remindEnabled", true),
                        metaTitle = o.optString("metaTitle", "").ifBlank { null },
                        metaAuthor = o.optString("metaAuthor", "").ifBlank { null },
                        metaDescription = o.optString("metaDescription", "").ifBlank { null },
                        metaThumbnailUrl = OEmbedParser.sanitizeHttpsUrl(o.optString("metaThumbnailUrl", "")),
                        metaSource = o.optString("metaSource", "").ifBlank { null }
                    )
                )
            }
            BackupPayload(categories = cats, reels = reels)
        }.getOrNull()
    }
}
