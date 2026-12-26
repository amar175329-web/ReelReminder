package com.reelreminder.app.cloud

import com.reelreminder.app.data.AppliedMergeResult
import com.reelreminder.app.data.Category
import com.reelreminder.app.data.DeletedItem
import com.reelreminder.app.data.Reel
import com.reelreminder.app.util.BackupCodec
import com.reelreminder.app.util.BackupWatchLog
import com.reelreminder.app.util.MergePlan
import com.reelreminder.app.util.RestoreMode
import com.reelreminder.app.util.RestorePreview
import com.reelreminder.app.util.SyncMergeEngine
import java.io.File

data class CloudBackupStatus(
    val connected: Boolean = false,
    val autoBackupEnabled: Boolean = true,
    val lastBackupAt: Long = 0L,
    val lastError: String? = null,
    val versionCount: Int = 0
)

interface CloudBackupStateStore {
    fun load(): CloudBackupStatus
    fun save(status: CloudBackupStatus)
}

data class LocalBackupSnapshot(
    val categories: List<Category>,
    val reels: List<Reel>,
    val deletedItems: List<DeletedItem>,
    val watchLogs: List<BackupWatchLog>,
    /** Map from reel.syncId -> existing local cover file. */
    val coverFilesByReelSyncId: Map<String, File>
)

interface CloudLocalDataSource {
    suspend fun snapshot(): LocalBackupSnapshot
    suspend fun applyPlan(
        plan: MergePlan,
        watchLogs: List<BackupWatchLog>,
        coverBytesByEntry: Map<String, ByteArray>,
        coverRefsByReelSyncId: Map<String, String>
    ): AppliedMergeResult
}

data class CloudRestorePreview(
    val file: DriveBackupFile,
    val preview: RestorePreview,
    val backupExportedAt: Long,
    val totalCategoriesInBackup: Int,
    val totalReelsInBackup: Int,
    val unpacked: UnpackedCloudBackup
)

sealed interface CloudBackupOutcome {
    data class Uploaded(
        val file: DriveBackupFile,
        val prunedCount: Int,
        val coversPacked: Int,
        val versionCount: Int
    ) : CloudBackupOutcome

    data class SkippedEmpty(val reason: String) : CloudBackupOutcome
    data class AuthExpired(val message: String) : CloudBackupOutcome
    data class Failed(val message: String, val transient: Boolean) : CloudBackupOutcome
}

sealed interface CloudRestoreOutcome {
    data class Restored(val applied: AppliedMergeResult, val coversRestored: Int) : CloudRestoreOutcome
    data class AuthExpired(val message: String) : CloudRestoreOutcome
    data class Failed(val message: String) : CloudRestoreOutcome
}

/**
 * Pure JVM-testable orchestrator for private Google Drive appDataFolder backup.
 *
 * Guarantees:
 * - Never overwrites an existing good cloud backup with an empty local snapshot.
 * - Keeps at most [MAX_VERSIONS] (5) backup versions, pruning oldest after upload.
 * - Includes bounded cover images inside the ZIP archive.
 * - Previews restore before applying; supports MERGE and REPLACE without duplicates
 *   and without resurrecting tombstoned (deleted) collections or reels.
 * - Records honest lastBackupAt / lastError / versionCount without persisting secrets.
 */
class CloudBackupManager(
    private val driveClient: DriveAppDataClient,
    private val localData: CloudLocalDataSource,
    private val stateStore: CloudBackupStateStore,
    private val clock: () -> Long = { System.currentTimeMillis() }
) {
    companion object {
        const val MAX_VERSIONS = 5
    }

    suspend fun backupNow(): CloudBackupOutcome {
        val now = clock()
        return try {
            val snap = localData.snapshot()
            val existing = driveClient.listBackups().sortedByDescending { it.createdTimeMillis }

            // Safety rule: never overwrite a good cloud backup with an empty local library.
            if (snap.reels.isEmpty()) {
                val msg = if (existing.isNotEmpty()) {
                    "Skipped backup: local reels are empty, so your existing cloud backup was kept safe."
                } else {
                    "Nothing to back up yet — save at least one reel first."
                }
                val current = stateStore.load()
                stateStore.save(current.copy(versionCount = existing.size, lastError = msg))
                return CloudBackupOutcome.SkippedEmpty(msg)
            }

            val coverFiles = LinkedHashMap<String, File>()
            val coverRefs = LinkedHashMap<String, String>()
            snap.coverFilesByReelSyncId.entries
                .take(CloudBackupArchive.MAX_COVER_COUNT)
                .forEach { (reelSyncId, file) ->
                    if (!file.isFile || file.length() <= 0L || file.length() > CloudBackupArchive.MAX_SINGLE_COVER_BYTES) {
                        return@forEach
                    }
                    val safeName = "${reelSyncId.replace(Regex("[^A-Za-z0-9_-]"), "_")}.jpg"
                    if (CloudBackupArchive.isSafeCoverEntryName(safeName)) {
                        coverFiles[safeName] = file
                        coverRefs[reelSyncId] = safeName
                    }
                }

            val json = BackupCodec.encode(
                categories = snap.categories,
                reels = snap.reels,
                deletedItems = snap.deletedItems,
                watchLogs = snap.watchLogs,
                coverRefs = coverRefs,
                exportedAt = now
            )
            val zipBytes = CloudBackupArchive.pack(json, coverFiles)
            val fileName = "${RestDriveAppDataClient.BACKUP_PREFIX}$now.zip"
            val uploaded = driveClient.uploadBackup(fileName, zipBytes)

            // Refresh list and prune oldest versions beyond MAX_VERSIONS.
            val afterUpload = driveClient.listBackups()
                .let { list -> if (list.any { it.id == uploaded.id }) list else listOf(uploaded) + list }
                .sortedByDescending { it.createdTimeMillis }
            val toPrune = afterUpload.drop(MAX_VERSIONS)
            var pruned = 0
            toPrune.forEach { old ->
                runCatching {
                    driveClient.deleteFile(old.id)
                    pruned++
                }
            }
            val finalCount = (afterUpload.size - pruned).coerceAtLeast(1)

            val current = stateStore.load()
            stateStore.save(
                current.copy(
                    lastBackupAt = now,
                    lastError = null,
                    versionCount = finalCount
                )
            )
            CloudBackupOutcome.Uploaded(
                file = uploaded,
                prunedCount = pruned,
                coversPacked = coverFiles.size,
                versionCount = finalCount
            )
        } catch (e: DriveUnauthorizedException) {
            val msg = "Google Drive access expired. Tap Connect to sign in again."
            stateStore.save(stateStore.load().copy(lastError = msg))
            CloudBackupOutcome.AuthExpired(msg)
        } catch (e: DriveApiException) {
            val msg = sanitizeError(e)
            stateStore.save(stateStore.load().copy(lastError = msg))
            CloudBackupOutcome.Failed(msg, transient = e.transient)
        } catch (t: Throwable) {
            val msg = sanitizeError(t)
            stateStore.save(stateStore.load().copy(lastError = msg))
            CloudBackupOutcome.Failed(msg, transient = true)
        }
    }

    suspend fun listVersions(): Result<List<DriveBackupFile>> {
        return try {
            val files = driveClient.listBackups().sortedByDescending { it.createdTimeMillis }
            stateStore.save(stateStore.load().copy(versionCount = files.size))
            Result.success(files)
        } catch (e: DriveUnauthorizedException) {
            val msg = "Google Drive access expired. Tap Connect to sign in again."
            stateStore.save(stateStore.load().copy(lastError = msg))
            Result.failure(DriveUnauthorizedException(msg))
        } catch (t: Throwable) {
            val msg = sanitizeError(t)
            stateStore.save(stateStore.load().copy(lastError = msg))
            Result.failure(IllegalStateException(msg))
        }
    }

    suspend fun previewRestore(
        file: DriveBackupFile,
        mode: RestoreMode
    ): Result<CloudRestorePreview> {
        return try {
            val zipBytes = driveClient.downloadBackup(file.id)
            val unpacked = CloudBackupArchive.unpack(zipBytes)
                ?: return Result.failure(IllegalStateException("Backup archive is corrupt or unreadable."))
            val local = localData.snapshot()
            val plan = SyncMergeEngine.plan(
                mode = mode,
                localCategories = local.categories,
                localReels = local.reels,
                localTombstones = local.deletedItems,
                incomingCategories = unpacked.payload.categories,
                incomingReels = unpacked.payload.reels,
                incomingTombstones = unpacked.payload.deletedItems,
                coversIncluded = unpacked.covers.size
            )
            Result.success(
                CloudRestorePreview(
                    file = file,
                    preview = plan.preview,
                    backupExportedAt = unpacked.payload.exportedAt.takeIf { it > 0L } ?: file.createdTimeMillis,
                    totalCategoriesInBackup = unpacked.payload.categories.size,
                    totalReelsInBackup = unpacked.payload.reels.size,
                    unpacked = unpacked
                )
            )
        } catch (e: DriveUnauthorizedException) {
            val msg = "Google Drive access expired. Tap Connect to sign in again."
            stateStore.save(stateStore.load().copy(lastError = msg))
            Result.failure(e)
        } catch (t: Throwable) {
            val msg = sanitizeError(t)
            stateStore.save(stateStore.load().copy(lastError = msg))
            Result.failure(IllegalStateException(msg, t))
        }
    }

    suspend fun applyRestore(
        unpacked: UnpackedCloudBackup,
        mode: RestoreMode
    ): CloudRestoreOutcome {
        return try {
            val local = localData.snapshot()
            val plan = SyncMergeEngine.plan(
                mode = mode,
                localCategories = local.categories,
                localReels = local.reels,
                localTombstones = local.deletedItems,
                incomingCategories = unpacked.payload.categories,
                incomingReels = unpacked.payload.reels,
                incomingTombstones = unpacked.payload.deletedItems,
                coversIncluded = unpacked.covers.size
            )
            val applied = localData.applyPlan(
                plan = plan,
                watchLogs = unpacked.payload.watchLogs,
                coverBytesByEntry = unpacked.covers,
                coverRefsByReelSyncId = unpacked.payload.coverRefs
            )
            stateStore.save(stateStore.load().copy(lastError = null))
            CloudRestoreOutcome.Restored(
                applied = applied,
                coversRestored = applied.coversRestored
            )
        } catch (t: Throwable) {
            val msg = sanitizeError(t)
            stateStore.save(stateStore.load().copy(lastError = msg))
            CloudRestoreOutcome.Failed(msg)
        }
    }

    suspend fun deleteAllCloudBackups(): Result<Int> {
        return try {
            val files = driveClient.listBackups()
            files.forEach { file -> driveClient.deleteFile(file.id) }
            val current = stateStore.load()
            stateStore.save(
                current.copy(
                    lastBackupAt = 0L,
                    versionCount = 0,
                    lastError = null
                )
            )
            Result.success(files.size)
        } catch (e: DriveUnauthorizedException) {
            val msg = "Google Drive access expired. Tap Connect to sign in again."
            stateStore.save(stateStore.load().copy(lastError = msg))
            Result.failure(DriveUnauthorizedException(msg))
        } catch (t: Throwable) {
            val msg = sanitizeError(t)
            stateStore.save(stateStore.load().copy(lastError = msg))
            Result.failure(IllegalStateException(msg))
        }
    }

    private fun sanitizeError(t: Throwable): String {
        val raw = t.message?.trim().orEmpty()
        val scrubbed = raw.replace(Regex("""ya29\.[A-Za-z0-9._-]+"""), "[redacted]")
            .replace(Regex("""Bearer\s+\S+""", RegexOption.IGNORE_CASE), "Bearer [redacted]")
            .take(160)
        return scrubbed.ifEmpty { "Backup error (${t::class.java.simpleName})" }
    }
}
