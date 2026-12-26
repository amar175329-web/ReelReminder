package com.reelreminder.app.cloud

import com.reelreminder.app.ReelReminderApplication
import com.reelreminder.app.alarm.AlarmScheduler
import com.reelreminder.app.data.AppliedMergeResult
import com.reelreminder.app.data.WatchLog
import com.reelreminder.app.notifications.NotificationHelper
import com.reelreminder.app.util.BackupWatchLog
import com.reelreminder.app.util.CoverStorage
import com.reelreminder.app.util.MergePlan
import java.io.File
import java.util.UUID

/**
 * Android bridge connecting [CloudBackupManager] to local Room storage,
 * internal cover image files, and AlarmManager scheduling.
 */
class CloudBackupAndroidDataSource(
    private val app: ReelReminderApplication
) : CloudLocalDataSource {

    private val repository = app.repository
    private val scheduler = AlarmScheduler(app)

    override suspend fun snapshot(): LocalBackupSnapshot {
        val categories = repository.getAllCategories()
        val reels = repository.getAllReels()
        val deletedItems = repository.getAllDeletedItems()
        val syncIdByReelId = reels.associate { it.id to it.syncId }
        val watchLogs = repository.getAllWatchLogs().mapNotNull { w ->
            val sid = syncIdByReelId[w.reelId] ?: return@mapNotNull null
            BackupWatchLog(reelSyncId = sid, watchedAt = w.watchedAt)
        }
        val coversDir = File(app.filesDir, "covers").canonicalFile
        val coverFiles = LinkedHashMap<String, File>()
        reels.forEach { reel ->
            val rawPath = reel.coverUri ?: return@forEach
            val file = File(rawPath)
            val isSafeLocalFile = runCatching {
                file.isFile && file.canonicalFile.path.startsWith(coversDir.path + File.separator)
            }.getOrDefault(false)
            if (isSafeLocalFile) {
                coverFiles[reel.syncId] = file
            }
        }
        return LocalBackupSnapshot(
            categories = categories,
            reels = reels,
            deletedItems = deletedItems,
            watchLogs = watchLogs,
            coverFilesByReelSyncId = coverFiles
        )
    }

    override suspend fun applyPlan(
        plan: MergePlan,
        watchLogs: List<BackupWatchLog>,
        coverBytesByEntry: Map<String, ByteArray>,
        coverRefsByReelSyncId: Map<String, String>
    ): AppliedMergeResult {
        val coversDir = File(app.filesDir, "covers").apply { mkdirs() }
        val newlyWrittenCoverFiles = mutableListOf<File>()

        fun writeCoverIfPresent(reelSyncId: String, existingCoverPath: String?): String? {
            if (!existingCoverPath.isNullOrBlank() && File(existingCoverPath).isFile) {
                return existingCoverPath
            }
            val entryName = coverRefsByReelSyncId[reelSyncId] ?: return existingCoverPath
            val bytes = coverBytesByEntry[entryName] ?: return existingCoverPath
            if (bytes.isEmpty() || bytes.size > CloudBackupArchive.MAX_SINGLE_COVER_BYTES) {
                return existingCoverPath
            }
            return runCatching {
                val dest = File(coversDir, "cover_${UUID.randomUUID()}.jpg")
                dest.outputStream().use { it.write(bytes) }
                newlyWrittenCoverFiles.add(dest)
                dest.absolutePath
            }.getOrDefault(existingCoverPath)
        }

        val patchedPlan = plan.copy(
            reelsToInsert = plan.reelsToInsert.map { r ->
                r.copy(coverUri = writeCoverIfPresent(r.syncId, r.coverUri))
            },
            reelsToUpdate = plan.reelsToUpdate.map { r ->
                r.copy(coverUri = writeCoverIfPresent(r.syncId, r.coverUri))
            }
        )

        val applied = try {
            repository.applyMergePlan(patchedPlan)
        } catch (t: Throwable) {
            // Avoid leaving orphaned cover files behind if the database transaction fails.
            newlyWrittenCoverFiles.forEach { file -> runCatching { file.delete() } }
            throw t
        }

        // Cancel alarms & remove orphaned covers for deleted reels.
        applied.deletedReels.forEach { reel ->
            scheduler.cancel(reel.id)
            NotificationHelper.cancel(app, reel.id)
            CoverStorage.deleteFile(reel.coverUri)
        }

        // Reschedule active reminders for inserted/updated reels.
        val now = System.currentTimeMillis()
        applied.insertedOrUpdatedReels.forEach { saved ->
            scheduler.cancel(saved.id)
            if (!saved.done && !saved.paused && saved.remindEnabled && saved.nextTriggerAt > now) {
                scheduler.schedule(saved, saved.nextTriggerAt)
            }
        }

        if (watchLogs.isNotEmpty()) {
            val reelIdBySyncId = repository.getAllReels().associate { it.syncId to it.id }
            val logs = watchLogs.mapNotNull { wl ->
                val rid = reelIdBySyncId[wl.reelSyncId] ?: return@mapNotNull null
                WatchLog(reelId = rid, watchedAt = wl.watchedAt)
            }
            repository.insertWatchLogs(logs)
        }

        return applied.copy(coversRestored = newlyWrittenCoverFiles.size)
    }
}
