package com.reelreminder.app.util

import com.reelreminder.app.data.Category
import com.reelreminder.app.data.DeletedItem
import com.reelreminder.app.data.Reel

enum class RestoreMode {
    MERGE,
    REPLACE
}

data class RestorePreview(
    val mode: RestoreMode,
    val categoriesToAdd: Int,
    val categoriesToUpdate: Int,
    val categoriesToRemove: Int,
    val reelsToAdd: Int,
    val reelsToUpdate: Int,
    val reelsToRemove: Int,
    val duplicatesSkipped: Int,
    val deletedSkipped: Int,
    val coversIncluded: Int
)

data class MergePlan(
    val categoriesToInsert: List<Category>,
    val categoriesToUpdate: List<Category>,
    val categoriesToDelete: List<Category>,
    val reelsToInsert: List<Reel>,
    val reelsToUpdate: List<Reel>,
    val reelsToDelete: List<Reel>,
    /** Category key ("sync:<sid>" or "legacy:<id>") for each reel in reelsToInsert / reelsToUpdate. */
    val reelTargetCategoryKey: Map<String, String>,
    val mergedTombstones: List<DeletedItem>,
    val preview: RestorePreview
)

/**
 * Pure JVM-testable merge and restore engine shared by local JSON import and
 * Google Drive appDataFolder restore.
 *
 * Guarantees:
 * - No duplicate collections or reels (matches by syncId, then name / canonical URL).
 * - Deleted items stay deleted: tombstones beat items with updatedAt <= deletedAt
 *   in BOTH merge and replace modes.
 * - Never leaves zero categories locally if at least one local category exists.
 */
object SyncMergeEngine {

    fun mergeTombstones(
        local: List<DeletedItem>,
        incoming: List<DeletedItem>
    ): List<DeletedItem> {
        val byKey = LinkedHashMap<String, DeletedItem>()
        (local + incoming).forEach { item ->
            val existing = byKey[item.key]
            if (existing == null || item.deletedAt >= existing.deletedAt) {
                byKey[item.key] = item
            }
        }
        return byKey.values.toList()
    }

    fun isCategoryTombstoned(
        category: Category,
        tombstones: List<DeletedItem>
    ): Boolean {
        val nameKey = DeletedItem.normalizeCategoryKey(category.name)
        return tombstones.any { t ->
            if (t.entityType != DeletedItem.TYPE_CATEGORY) return@any false
            val matchesSyncId = category.syncId.isNotBlank() && t.syncId == category.syncId
            val matchesLegacyName = nameKey != null && t.legacyKey == nameKey
            (matchesSyncId || matchesLegacyName) && t.deletedAt >= category.updatedAt
        }
    }

    fun isReelTombstoned(
        reel: Reel,
        tombstones: List<DeletedItem>
    ): Boolean {
        val urlKey = DeletedItem.normalizeReelKey(reel.url)
        return tombstones.any { t ->
            if (t.entityType != DeletedItem.TYPE_REEL) return@any false
            val matchesSyncId = reel.syncId.isNotBlank() && t.syncId == reel.syncId
            val matchesLegacyUrl = urlKey != null && t.legacyKey == urlKey
            (matchesSyncId || matchesLegacyUrl) && t.deletedAt >= reel.updatedAt
        }
    }

    fun plan(
        mode: RestoreMode,
        localCategories: List<Category>,
        localReels: List<Reel>,
        localTombstones: List<DeletedItem>,
        incomingCategories: List<Category>,
        incomingReels: List<Reel>,
        incomingTombstones: List<DeletedItem>,
        coversIncluded: Int = 0
    ): MergePlan {
        val mergedTombstones = mergeTombstones(localTombstones, incomingTombstones)
        var deletedSkipped = 0
        var duplicatesSkipped = 0

        val survivingIncomingCategories = incomingCategories.filter { cat ->
            if (isCategoryTombstoned(cat, mergedTombstones)) {
                deletedSkipped++
                false
            } else {
                true
            }
        }

        // Map incoming category IDs -> resolved sync/name key for reel remapping.
        val incomingCatKeyById = mutableMapOf<Long, String>()
        val categoriesToInsert = mutableListOf<Category>()
        val categoriesToUpdate = mutableListOf<Category>()
        val matchedLocalCatIds = mutableSetOf<Long>()
        val seenIncomingCatNames = mutableSetOf<String>()
        val seenIncomingCatSyncIds = mutableSetOf<String>()
        val resolvedKeyBySyncId = mutableMapOf<String, String>()
        val resolvedKeyByName = mutableMapOf<String, String>()

        survivingIncomingCategories.forEach { incoming ->
            val normName = DeletedItem.normalizeCategoryKey(incoming.name).orEmpty()
            val sid = incoming.syncId.ifBlank { "import-cat-${normName.ifEmpty { incoming.id.toString() }}" }
            if (sid in seenIncomingCatSyncIds || (normName.isNotEmpty() && normName in seenIncomingCatNames)) {
                duplicatesSkipped++
                val existingKey = resolvedKeyBySyncId[sid]
                    ?: resolvedKeyByName[normName]
                    ?: "name:${normName.ifEmpty { sid }}"
                incomingCatKeyById[incoming.id] = existingKey
                return@forEach
            }
            seenIncomingCatSyncIds.add(sid)
            if (normName.isNotEmpty()) seenIncomingCatNames.add(normName)

            val localMatch = localCategories.firstOrNull {
                incoming.syncId.isNotBlank() && it.syncId == incoming.syncId
            } ?: localCategories.firstOrNull {
                normName.isNotEmpty() && DeletedItem.normalizeCategoryKey(it.name) == normName
            }

            if (localMatch != null) {
                matchedLocalCatIds.add(localMatch.id)
                val targetKey = "local:${localMatch.id}"
                incomingCatKeyById[incoming.id] = targetKey
                resolvedKeyBySyncId[sid] = targetKey
                if (normName.isNotEmpty()) resolvedKeyByName[normName] = targetKey
                if (incoming.updatedAt > localMatch.updatedAt) {
                    categoriesToUpdate.add(
                        localMatch.copy(
                            name = incoming.name,
                            gradientStart = incoming.gradientStart,
                            gradientEnd = incoming.gradientEnd,
                            isDefault = incoming.isDefault || localMatch.isDefault,
                            updatedAt = incoming.updatedAt
                        )
                    )
                }
            } else {
                val prepared = incoming.copy(
                    id = 0L,
                    syncId = sid
                )
                categoriesToInsert.add(prepared)
                val targetKey = "sync:$sid"
                incomingCatKeyById[incoming.id] = targetKey
                resolvedKeyBySyncId[sid] = targetKey
                if (normName.isNotEmpty()) resolvedKeyByName[normName] = targetKey
            }
        }

        val categoriesToDelete = when (mode) {
            RestoreMode.MERGE -> localCategories.filter { local ->
                local.id !in matchedLocalCatIds && isCategoryTombstoned(local, mergedTombstones)
            }
            RestoreMode.REPLACE -> {
                val wouldDelete = localCategories.filter { it.id !in matchedLocalCatIds }
                val remainingCount = (localCategories.size - wouldDelete.size) + categoriesToInsert.size
                if (remainingCount == 0 && localCategories.isNotEmpty()) {
                    wouldDelete.drop(1) // Never wipe out the last collection
                } else {
                    wouldDelete
                }
            }
        }

        val deletedCatIds = categoriesToDelete.map { it.id }.toSet()
        val survivingLocalCategories = localCategories.filter { it.id !in deletedCatIds }
        val fallbackCategoryKey = when {
            survivingLocalCategories.isNotEmpty() -> "local:${survivingLocalCategories.first().id}"
            categoriesToInsert.isNotEmpty() -> "sync:${categoriesToInsert.first().syncId}"
            else -> "local:${localCategories.firstOrNull()?.id ?: 1L}"
        }

        val survivingIncomingReels = incomingReels.filter { reel ->
            if (isReelTombstoned(reel, mergedTombstones)) {
                deletedSkipped++
                false
            } else {
                true
            }
        }

        val reelsToInsert = mutableListOf<Reel>()
        val reelsToUpdate = mutableListOf<Reel>()
        val reelTargetCategoryKey = mutableMapOf<String, String>()
        val matchedLocalReelIds = mutableSetOf<Long>()
        val seenIncomingReelSyncIds = mutableSetOf<String>()
        val seenUrlKeys = mutableSetOf<String>()
        // In MERGE mode, existing local canonical URLs also prevent duplicates.
        if (mode == RestoreMode.MERGE) {
            localReels.forEach { local ->
                DuplicateDetector.canonicalKey(local.url)?.let { seenUrlKeys.add(it) }
            }
        }

        survivingIncomingReels.forEachIndexed { idx, incoming ->
            val urlKey = DuplicateDetector.canonicalKey(incoming.url)
            val hasExplicitSyncId = incoming.syncId.isNotBlank()
            val targetSyncId = if (hasExplicitSyncId) incoming.syncId else "legacy-reel-$idx-${incoming.createdAt}"
            val resolvedCatKey = incomingCatKeyById[incoming.categoryId] ?: fallbackCategoryKey

            val localMatchBySyncId = if (hasExplicitSyncId) {
                localReels.firstOrNull { it.syncId == incoming.syncId }
            } else {
                null
            }
            val localMatchByUrl = if (localMatchBySyncId == null && urlKey != null) {
                localReels.firstOrNull { DuplicateDetector.canonicalKey(it.url) == urlKey }
            } else {
                null
            }

            // Duplicate inside the incoming payload itself
            if ((hasExplicitSyncId && targetSyncId in seenIncomingReelSyncIds) ||
                (urlKey != null && localMatchBySyncId == null && localMatchByUrl == null && urlKey in seenUrlKeys)
            ) {
                duplicatesSkipped++
                return@forEachIndexed
            }

            when {
                localMatchBySyncId != null -> {
                    seenIncomingReelSyncIds.add(targetSyncId)
                    if (urlKey != null) seenUrlKeys.add(urlKey)
                    matchedLocalReelIds.add(localMatchBySyncId.id)
                    if (incoming.updatedAt > localMatchBySyncId.updatedAt) {
                        val updated = incoming.copy(
                            id = localMatchBySyncId.id,
                            syncId = localMatchBySyncId.syncId,
                            coverUri = incoming.coverUri ?: localMatchBySyncId.coverUri
                        )
                        reelsToUpdate.add(updated)
                        reelTargetCategoryKey[updated.syncId] = resolvedCatKey
                    } else {
                        duplicatesSkipped++
                    }
                }
                localMatchByUrl != null -> {
                    if (urlKey != null) seenUrlKeys.add(urlKey)
                    matchedLocalReelIds.add(localMatchByUrl.id)
                    if (mode == RestoreMode.REPLACE && incoming.updatedAt > localMatchByUrl.updatedAt) {
                        val updated = incoming.copy(
                            id = localMatchByUrl.id,
                            syncId = localMatchByUrl.syncId,
                            coverUri = incoming.coverUri ?: localMatchByUrl.coverUri
                        )
                        reelsToUpdate.add(updated)
                        reelTargetCategoryKey[updated.syncId] = resolvedCatKey
                    } else {
                        duplicatesSkipped++
                    }
                }
                else -> {
                    if (hasExplicitSyncId) seenIncomingReelSyncIds.add(targetSyncId)
                    if (urlKey != null) seenUrlKeys.add(urlKey)
                    val newSyncId = if (hasExplicitSyncId) incoming.syncId else java.util.UUID.randomUUID().toString()
                    val prepared = incoming.copy(
                        id = 0L,
                        syncId = newSyncId
                    )
                    reelsToInsert.add(prepared)
                    reelTargetCategoryKey[newSyncId] = resolvedCatKey
                }
            }
        }

        val reelsToDelete = when (mode) {
            RestoreMode.MERGE -> localReels.filter { local ->
                local.id !in matchedLocalReelIds && isReelTombstoned(local, mergedTombstones)
            }
            RestoreMode.REPLACE -> localReels.filter { it.id !in matchedLocalReelIds }
        }
        val deletedReelIds = reelsToDelete.map { it.id }.toSet()
        val alreadyUpdatedReelIds = reelsToUpdate.map { it.id }.toSet()

        // Never leave a surviving local reel pointing at a deleted category
        // (e.g., newer local reel in REPLACE mode or after a remote category tombstone).
        if (deletedCatIds.isNotEmpty()) {
            localReels.forEach { local ->
                if (local.id !in deletedReelIds &&
                    local.id !in alreadyUpdatedReelIds &&
                    local.categoryId in deletedCatIds
                ) {
                    reelsToUpdate.add(local)
                    reelTargetCategoryKey[local.syncId] = fallbackCategoryKey
                }
            }
        }

        val preview = RestorePreview(
            mode = mode,
            categoriesToAdd = categoriesToInsert.size,
            categoriesToUpdate = categoriesToUpdate.size,
            categoriesToRemove = categoriesToDelete.size,
            reelsToAdd = reelsToInsert.size,
            reelsToUpdate = reelsToUpdate.size,
            reelsToRemove = reelsToDelete.size,
            duplicatesSkipped = duplicatesSkipped,
            deletedSkipped = deletedSkipped,
            coversIncluded = coversIncluded
        )

        return MergePlan(
            categoriesToInsert = categoriesToInsert,
            categoriesToUpdate = categoriesToUpdate,
            categoriesToDelete = categoriesToDelete,
            reelsToInsert = reelsToInsert,
            reelsToUpdate = reelsToUpdate,
            reelsToDelete = reelsToDelete,
            reelTargetCategoryKey = reelTargetCategoryKey,
            mergedTombstones = mergedTombstones,
            preview = preview
        )
    }
}
