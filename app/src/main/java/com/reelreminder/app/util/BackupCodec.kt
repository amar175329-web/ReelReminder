package com.reelreminder.app.util

import com.reelreminder.app.data.Category
import com.reelreminder.app.data.DeletedItem
import com.reelreminder.app.data.EndType
import com.reelreminder.app.data.Reel
import com.reelreminder.app.data.RepeatUnit
import com.reelreminder.app.data.ScheduleType
import org.json.JSONArray
import org.json.JSONObject

data class BackupPayload(
    val categories: List<Category>,
    val reels: List<Reel>,
    val deletedItems: List<DeletedItem> = emptyList(),
    val watchLogs: List<BackupWatchLog> = emptyList(),
    val coverRefs: Map<String, String> = emptyMap(),
    val exportedAt: Long = 0L,
    val formatVersion: Int = 1
)

data class BackupWatchLog(
    val reelSyncId: String,
    val watchedAt: Long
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
    fun encode(
        categories: List<Category>,
        reels: List<Reel>,
        deletedItems: List<DeletedItem> = emptyList(),
        watchLogs: List<BackupWatchLog> = emptyList(),
        coverRefs: Map<String, String> = emptyMap(),
        exportedAt: Long = System.currentTimeMillis()
    ): String {
        val root = JSONObject()
        root.put("version", 2)
        root.put("exportedAt", exportedAt)

        val catsArr = JSONArray()
        categories.forEach { c ->
            catsArr.put(
                JSONObject().apply {
                    put("id", c.id)
                    put("syncId", c.syncId)
                    put("name", c.name)
                    put("gradientStart", c.gradientStart)
                    put("gradientEnd", c.gradientEnd)
                    put("isDefault", c.isDefault)
                    put("createdAt", c.createdAt)
                    put("updatedAt", c.updatedAt)
                }
            )
        }
        root.put("categories", catsArr)

        val reelsArr = JSONArray()
        reels.forEach { r ->
            reelsArr.put(
                JSONObject().apply {
                    put("syncId", r.syncId)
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
                    put("updatedAt", r.updatedAt)
                    if (r.recurrenceRuleJson != null) put("recurrenceRuleJson", r.recurrenceRuleJson)
                    put("startAnchorAt", r.startAnchorAt)
                    if (r.startZoneId != null) put("startZoneId", r.startZoneId)
                    put("lastOccurrenceAt", r.lastOccurrenceAt)
                    put("remindEnabled", r.remindEnabled)
                    if (r.metaTitle != null) put("metaTitle", r.metaTitle)
                    if (r.metaAuthor != null) put("metaAuthor", r.metaAuthor)
                    if (r.metaDescription != null) put("metaDescription", r.metaDescription)
                    if (r.metaThumbnailUrl != null) put("metaThumbnailUrl", r.metaThumbnailUrl)
                    if (r.metaSource != null) put("metaSource", r.metaSource)
                    coverRefs[r.syncId]?.let { put("coverEntry", it) }
                }
            )
        }
        root.put("reels", reelsArr)

        val deletedArr = JSONArray()
        deletedItems.forEach { d ->
            deletedArr.put(
                JSONObject().apply {
                    put("key", d.key)
                    put("entityType", d.entityType)
                    put("syncId", d.syncId)
                    if (d.legacyKey != null) put("legacyKey", d.legacyKey)
                    put("deletedAt", d.deletedAt)
                }
            )
        }
        root.put("deletedItems", deletedArr)

        val watchArr = JSONArray()
        watchLogs.forEach { w ->
            watchArr.put(
                JSONObject().apply {
                    put("reelSyncId", w.reelSyncId)
                    put("watchedAt", w.watchedAt)
                }
            )
        }
        root.put("watchLogs", watchArr)
        return root.toString(2)
    }

    fun decode(json: String): BackupPayload? {
        return runCatching {
            val root = JSONObject(json)
            val version = root.optInt("version", 1)
            val exportedAt = root.optLong("exportedAt", 0L).coerceAtLeast(0L)
            val cats = mutableListOf<Category>()
            val catsArr = root.optJSONArray("categories") ?: JSONArray()
            for (i in 0 until catsArr.length()) {
                val o = catsArr.getJSONObject(i)
                val cleanName = BackupValidation.sanitizeCategoryName(o.optString("name", "")) ?: continue
                val id = o.optLong("id", 0L)
                val isDefault = o.optBoolean("isDefault", false)
                val rawSyncId = o.optString("syncId", "").trim()
                val syncId = if (rawSyncId.isNotEmpty()) {
                    rawSyncId
                } else if (isDefault && id in 1L..4L) {
                    "default-cat-$id"
                } else {
                    ""
                }
                cats.add(
                    Category(
                        id = id,
                        name = cleanName,
                        gradientStart = BackupValidation.sanitizeHexColor(o.optString("gradientStart", ""), "#0f766e"),
                        gradientEnd = BackupValidation.sanitizeHexColor(o.optString("gradientEnd", ""), "#134e4a"),
                        isDefault = isDefault,
                        createdAt = o.optLong("createdAt", 0L).coerceAtLeast(0L),
                        syncId = syncId,
                        updatedAt = o.optLong("updatedAt", 0L).coerceAtLeast(0L)
                    )
                )
            }

            val reels = mutableListOf<Reel>()
            val coverRefs = mutableMapOf<String, String>()
            val reelsArr = root.optJSONArray("reels") ?: JSONArray()
            for (i in 0 until reelsArr.length()) {
                val o = reelsArr.getJSONObject(i)
                val safeUrl = BackupValidation.sanitizeImportedUrl(o.optString("url", "")) ?: continue
                val syncId = o.optString("syncId", "").trim()
                val coverEntry = o.optString("coverEntry", "").trim().takeIf {
                    it.isNotEmpty() && !it.contains("..") && !it.contains('/') && !it.contains('\\')
                }
                if (syncId.isNotEmpty() && coverEntry != null) {
                    coverRefs[syncId] = coverEntry
                }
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
                        metaSource = o.optString("metaSource", "").ifBlank { null },
                        syncId = syncId,
                        updatedAt = o.optLong("updatedAt", 0L).coerceAtLeast(0L),
                        recurrenceRuleJson = o.optString("recurrenceRuleJson", "").ifBlank { null }?.let { raw ->
                            com.reelreminder.app.schedule.RecurrenceCodec.decode(raw)?.let {
                                com.reelreminder.app.schedule.RecurrenceCodec.encode(it)
                            }
                        },
                        startAnchorAt = o.optLong("startAnchorAt", 0L).coerceAtLeast(0L),
                        startZoneId = o.optString("startZoneId", "").trim().takeIf {
                            it.isNotEmpty() && runCatching { java.time.ZoneId.of(it) }.isSuccess
                        },
                        lastOccurrenceAt = o.optLong("lastOccurrenceAt", 0L).coerceAtLeast(0L)
                    )
                )
            }

            val deletedItems = mutableListOf<DeletedItem>()
            val deletedArr = root.optJSONArray("deletedItems") ?: JSONArray()
            for (i in 0 until deletedArr.length()) {
                val o = deletedArr.getJSONObject(i)
                val entityType = o.optString("entityType", "").trim()
                if (entityType != DeletedItem.TYPE_CATEGORY && entityType != DeletedItem.TYPE_REEL) continue
                val syncId = o.optString("syncId", "").trim()
                if (syncId.isEmpty()) continue
                val key = DeletedItem.keyFor(entityType, syncId)
                val legacyKey = o.optString("legacyKey", "").trim().ifEmpty { null }
                val deletedAt = o.optLong("deletedAt", 0L).coerceAtLeast(0L)
                deletedItems.add(DeletedItem(key = key, entityType = entityType, syncId = syncId, legacyKey = legacyKey, deletedAt = deletedAt))
            }

            val watchLogs = mutableListOf<BackupWatchLog>()
            val watchArr = root.optJSONArray("watchLogs") ?: JSONArray()
            for (i in 0 until watchArr.length()) {
                val o = watchArr.getJSONObject(i)
                val reelSyncId = o.optString("reelSyncId", "").trim()
                if (reelSyncId.isEmpty()) continue
                val watchedAt = o.optLong("watchedAt", 0L).coerceAtLeast(0L)
                if (watchedAt <= 0L) continue
                watchLogs.add(BackupWatchLog(reelSyncId = reelSyncId, watchedAt = watchedAt))
            }

            BackupPayload(
                categories = cats,
                reels = reels,
                deletedItems = deletedItems,
                watchLogs = watchLogs,
                coverRefs = coverRefs,
                exportedAt = exportedAt,
                formatVersion = version
            )
        }.getOrNull()
    }
}
