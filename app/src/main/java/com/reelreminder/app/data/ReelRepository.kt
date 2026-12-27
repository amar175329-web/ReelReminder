package com.reelreminder.app.data

import com.reelreminder.app.util.MergePlan
import java.util.UUID
import kotlinx.coroutines.flow.Flow

data class AppliedMergeResult(
    val insertedOrUpdatedReels: List<Reel>,
    val deletedReels: List<Reel>,
    val preview: com.reelreminder.app.util.RestorePreview,
    val coversRestored: Int = 0
)

interface TransactionRunner {
    suspend fun <T> run(block: suspend () -> T): T

    companion object {
        val Direct = object : TransactionRunner {
            override suspend fun <T> run(block: suspend () -> T): T = block()
        }
    }
}

class ReelRepository(
    private val reelDao: ReelDao,
    private val categoryDao: CategoryDao,
    private val watchLogDao: WatchLogDao,
    private val deletedItemDao: DeletedItemDao,
    private val transactionRunner: TransactionRunner = TransactionRunner.Direct
) {
    val reels: Flow<List<Reel>> = reelDao.observeAll()
    val categories: Flow<List<Category>> = categoryDao.observeAll()
    val watchLogs: Flow<List<WatchLog>> = watchLogDao.observeAll()
    val deletedItems: Flow<List<DeletedItem>> = deletedItemDao.observeAll()

    suspend fun get(id: Long): Reel? = reelDao.getById(id)

    suspend fun getAllReels(): List<Reel> = reelDao.getAll()

    suspend fun getAllWatchLogs(): List<WatchLog> = watchLogDao.getAll()

    suspend fun getAllDeletedItems(): List<DeletedItem> = deletedItemDao.getAll()

    suspend fun getActive(): List<Reel> = reelDao.getActive()

    suspend fun getReelsByCategory(categoryId: Long): List<Reel> = reelDao.getByCategory(categoryId)

    fun observeReelsByCategory(categoryId: Long): Flow<List<Reel>> = reelDao.observeByCategory(categoryId)

    suspend fun insert(reel: Reel): Long {
        val normalized = reel.copy(
            syncId = reel.syncId.ifBlank { UUID.randomUUID().toString() },
            updatedAt = if (reel.updatedAt > 0L) reel.updatedAt else System.currentTimeMillis()
        )
        return reelDao.insert(normalized)
    }

    /**
     * Explicit user save: clears any previous tombstone for this canonical URL so
     * intentionally re-saving a previously deleted link works normally.
     */
    suspend fun saveReelByUser(reel: Reel): Long {
        val now = System.currentTimeMillis()
        DeletedItem.normalizeReelKey(reel.url)?.let { urlKey ->
            deletedItemDao.deleteByLegacyKey(DeletedItem.TYPE_REEL, urlKey)
        }
        val normalized = reel.copy(
            syncId = reel.syncId.ifBlank { UUID.randomUUID().toString() },
            updatedAt = now
        )
        deletedItemDao.deleteByKey(DeletedItem.keyFor(DeletedItem.TYPE_REEL, normalized.syncId))
        return reelDao.insert(normalized)
    }

    suspend fun update(reel: Reel) {
        reelDao.update(reel.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun delete(reel: Reel) {
        val now = System.currentTimeMillis()
        upsertTombstone(DeletedItem.forReel(reel, deletedAt = now))
        reelDao.delete(reel)
    }

    /**
     * Undo support: removes the tombstone written by [delete] and re-inserts the reel.
     */
    suspend fun restoreReel(reel: Reel): Long {
        val sid = reel.syncId.ifBlank { UUID.randomUUID().toString() }
        deletedItemDao.deleteByKey(DeletedItem.keyFor(DeletedItem.TYPE_REEL, sid))
        if (reel.syncId.isBlank()) {
            deletedItemDao.deleteByKey(DeletedItem.keyFor(DeletedItem.TYPE_REEL, "reel-id-${reel.id}"))
        }
        DeletedItem.normalizeReelKey(reel.url)?.let { urlKey ->
            deletedItemDao.deleteByLegacyKey(DeletedItem.TYPE_REEL, urlKey)
        }
        return reelDao.insert(reel.copy(syncId = sid, updatedAt = System.currentTimeMillis()))
    }

    suspend fun setPaused(id: Long, paused: Boolean) = reelDao.setPaused(id, paused)

    suspend fun applyDoneTransition(
        id: Long,
        done: Boolean,
        nextTriggerAt: Long,
        logWatch: Boolean,
        clearTodayWatchSince: Long? = null
    ) {
        reelDao.setDone(id, done = done, nextTriggerAt = nextTriggerAt)
        if (logWatch) {
            watchLogDao.insert(WatchLog(reelId = id))
        } else if (clearTodayWatchSince != null) {
            watchLogDao.deleteSince(id, clearTodayWatchSince)
        }
    }

    suspend fun markDone(id: Long) {
        reelDao.setDone(id, done = true, nextTriggerAt = 0L)
        watchLogDao.insert(WatchLog(reelId = id))
    }

    /** Issue 30: A fired one-time reminder is NOT watched; never log to WatchLog. */
    suspend fun markFiredOnce(id: Long) {
        reelDao.setDone(id, done = true, nextTriggerAt = 0L)
    }

    suspend fun toggleDone(id: Long) {
        val reel = reelDao.getById(id) ?: return
        val newDone = !reel.done
        reelDao.setDone(id, done = newDone, nextTriggerAt = if (newDone) 0L else reel.nextTriggerAt)
        if (newDone) {
            watchLogDao.insert(WatchLog(reelId = id))
        }
    }

    suspend fun updateNextTrigger(id: Long, nextTriggerAt: Long) =
        reelDao.updateNextTrigger(id, nextTriggerAt)

    suspend fun recordOccurrenceAndNext(
        id: Long,
        lastOccurrenceAt: Long,
        firedCount: Int,
        nextTriggerAt: Long,
        done: Boolean
    ) = reelDao.recordOccurrenceAndNext(
        id = id,
        lastOccurrenceAt = lastOccurrenceAt,
        firedCount = firedCount,
        nextTriggerAt = nextTriggerAt,
        done = done
    )

    suspend fun updateMetadata(
        id: Long,
        title: String?,
        author: String?,
        description: String?,
        thumbnailUrl: String?,
        source: String?
    ) = reelDao.updateMetadata(id, title, author, description, thumbnailUrl, source)

    suspend fun getCategory(id: Long): Category? = categoryDao.getById(id)

    suspend fun getAllCategories(): List<Category> = categoryDao.getAll()

    suspend fun insertCategory(category: Category): Long {
        val normalized = category.copy(
            syncId = category.syncId.ifBlank { UUID.randomUUID().toString() },
            updatedAt = if (category.updatedAt > 0L) category.updatedAt else System.currentTimeMillis()
        )
        return categoryDao.insert(normalized)
    }

    /**
     * Explicit user creation: clears any tombstone for this category name so the user
     * can deliberately re-create a collection they previously deleted.
     */
    suspend fun createCategoryByUser(category: Category): Long {
        val now = System.currentTimeMillis()
        DeletedItem.normalizeCategoryKey(category.name)?.let { nameKey ->
            deletedItemDao.deleteByLegacyKey(DeletedItem.TYPE_CATEGORY, nameKey)
        }
        val normalized = category.copy(
            syncId = category.syncId.ifBlank { UUID.randomUUID().toString() },
            createdAt = now,
            updatedAt = now
        )
        deletedItemDao.deleteByKey(DeletedItem.keyFor(DeletedItem.TYPE_CATEGORY, normalized.syncId))
        return categoryDao.insert(normalized)
    }

    suspend fun updateCategory(category: Category) {
        categoryDao.update(category.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun renameCategory(categoryId: Long, newName: String): Boolean {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return false
        val existing = categoryDao.getById(categoryId) ?: return false
        DeletedItem.normalizeCategoryKey(trimmed)?.let { nameKey ->
            deletedItemDao.deleteByLegacyKey(DeletedItem.TYPE_CATEGORY, nameKey)
        }
        categoryDao.update(existing.copy(name = trimmed, updatedAt = System.currentTimeMillis()))
        return true
    }

    /**
     * Deletes a category while protecting the last remaining collection and writing
     * tombstones so deleted collections (including defaults) and deleted reels stay deleted
     * across restart, reboot, backup import, and cloud restore.
     */
    suspend fun deleteCategory(category: Category, moveToCategoryId: Long? = null): Boolean {
        return transactionRunner.run {
            val all = categoryDao.getAll()
            if (all.size <= 1) return@run false
            val now = System.currentTimeMillis()
            if (moveToCategoryId != null && moveToCategoryId != category.id) {
                reelDao.reassignCategory(category.id, moveToCategoryId, updatedAt = now)
            } else {
                val reelsToDelete = reelDao.getByCategory(category.id)
                if (reelsToDelete.isNotEmpty()) {
                    reelsToDelete.forEach { r ->
                        upsertTombstone(DeletedItem.forReel(r, deletedAt = now))
                    }
                }
                reelDao.deleteByCategory(category.id)
            }
            upsertTombstone(DeletedItem.forCategory(category, deletedAt = now))
            categoryDao.delete(category)
            true
        }
    }

    suspend fun upsertTombstone(item: DeletedItem) {
        val existing = deletedItemDao.getByKey(item.key)
        if (existing == null || item.deletedAt >= existing.deletedAt) {
            deletedItemDao.upsert(item)
        }
    }

    suspend fun applyMergePlan(plan: MergePlan): AppliedMergeResult {
        return transactionRunner.run {
            deletedItemDao.upsertAll(plan.mergedTombstones)

            val catIdByKey = mutableMapOf<String, Long>()
            categoryDao.getAll().forEach { cat ->
                catIdByKey["local:${cat.id}"] = cat.id
                if (cat.syncId.isNotBlank()) catIdByKey["sync:${cat.syncId}"] = cat.id
                DeletedItem.normalizeCategoryKey(cat.name)?.let { nameKey ->
                    catIdByKey["name:$nameKey"] = cat.id
                }
            }

            plan.categoriesToUpdate.forEach { updated ->
                categoryDao.update(updated)
                catIdByKey["local:${updated.id}"] = updated.id
                catIdByKey["sync:${updated.syncId}"] = updated.id
                DeletedItem.normalizeCategoryKey(updated.name)?.let { nameKey ->
                    catIdByKey["name:$nameKey"] = updated.id
                }
            }

            plan.categoriesToInsert.forEach { cat ->
                val newId = categoryDao.insert(cat)
                catIdByKey["sync:${cat.syncId}"] = newId
                DeletedItem.normalizeCategoryKey(cat.name)?.let { nameKey ->
                    catIdByKey["name:$nameKey"] = newId
                }
            }

            val deletedCatIds = plan.categoriesToDelete.map { it.id }.toSet()
            val survivingFallbackCatId = categoryDao.getAll()
                .firstOrNull { it.id !in deletedCatIds }
                ?.id
                ?: catIdByKey.values.firstOrNull()
                ?: 1L

            val affectedReels = mutableListOf<Reel>()
            plan.reelsToUpdate.forEach { reel ->
                val targetKey = plan.reelTargetCategoryKey[reel.syncId]
                val resolvedCatId = targetKey?.let { catIdByKey[it] } ?: survivingFallbackCatId
                val finalReel = reel.copy(categoryId = resolvedCatId)
                reelDao.update(finalReel)
                reelDao.getById(finalReel.id)?.let(affectedReels::add)
            }

            plan.reelsToInsert.forEach { reel ->
                val targetKey = plan.reelTargetCategoryKey[reel.syncId]
                val resolvedCatId = targetKey?.let { catIdByKey[it] } ?: survivingFallbackCatId
                val newId = reelDao.insert(reel.copy(id = 0L, categoryId = resolvedCatId))
                reelDao.getById(newId)?.let(affectedReels::add)
            }

            plan.reelsToDelete.forEach { reelDao.delete(it) }
            plan.categoriesToDelete.forEach { categoryDao.delete(it) }

            AppliedMergeResult(
                insertedOrUpdatedReels = affectedReels,
                deletedReels = plan.reelsToDelete,
                preview = plan.preview
            )
        }
    }

    suspend fun insertWatchLogs(logs: List<WatchLog>) {
        if (logs.isEmpty()) return
        val existing = watchLogDao.getAll().map { it.reelId to it.watchedAt }.toSet()
        logs.forEach { log ->
            if ((log.reelId to log.watchedAt) !in existing) {
                watchLogDao.insert(log.copy(id = 0L))
            }
        }
    }

    suspend fun deleteAllData() {
        reelDao.deleteAll()
        watchLogDao.deleteAll()
    }
}
