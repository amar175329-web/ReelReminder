package com.reelreminder.app.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.reelreminder.app.util.LinkParser

/**
 * Tombstone record for deleted collections and reels.
 * Prevents deleted items (including default collections) from reappearing on
 * app restart, reboot, backup import, or cloud restore.
 */
@Entity(
    tableName = "deleted_items",
    indices = [Index(value = ["entityType", "legacyKey"])]
)
data class DeletedItem(
    @PrimaryKey
    val key: String,
    val entityType: String,
    val syncId: String,
    val legacyKey: String? = null,
    val deletedAt: Long = System.currentTimeMillis()
) {
    companion object {
        const val TYPE_CATEGORY = "CATEGORY"
        const val TYPE_REEL = "REEL"

        fun keyFor(entityType: String, syncId: String): String = "$entityType:$syncId"

        fun normalizeCategoryKey(name: String?): String? =
            name?.trim()?.lowercase()?.ifEmpty { null }

        fun normalizeReelKey(url: String?): String? =
            LinkParser.parse(url)?.canonicalUrl

        fun forCategory(category: Category, deletedAt: Long = System.currentTimeMillis()): DeletedItem {
            val sid = category.syncId.ifBlank { "cat-id-${category.id}" }
            return DeletedItem(
                key = keyFor(TYPE_CATEGORY, sid),
                entityType = TYPE_CATEGORY,
                syncId = sid,
                legacyKey = normalizeCategoryKey(category.name),
                deletedAt = deletedAt
            )
        }

        fun forReel(reel: Reel, deletedAt: Long = System.currentTimeMillis()): DeletedItem {
            val sid = reel.syncId.ifBlank { "reel-id-${reel.id}" }
            return DeletedItem(
                key = keyFor(TYPE_REEL, sid),
                entityType = TYPE_REEL,
                syncId = sid,
                legacyKey = normalizeReelKey(reel.url),
                deletedAt = deletedAt
            )
        }
    }
}
