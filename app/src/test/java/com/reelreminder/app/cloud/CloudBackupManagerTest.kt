package com.reelreminder.app.cloud

import com.reelreminder.app.data.AppliedMergeResult
import com.reelreminder.app.data.Category
import com.reelreminder.app.data.DeletedItem
import com.reelreminder.app.data.Reel
import com.reelreminder.app.util.BackupCodec
import com.reelreminder.app.util.BackupWatchLog
import com.reelreminder.app.util.MergePlan
import com.reelreminder.app.util.RestoreMode
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CloudBackupManagerTest {

    private class FakeDriveAppDataClient : DriveAppDataClient {
        val files = linkedMapOf<String, Pair<DriveBackupFile, ByteArray>>()
        var failWith: Throwable? = null
        private var seq = 0L
        var uploadCount = 0
        var deletedIds = mutableListOf<String>()

        override suspend fun listBackups(): List<DriveBackupFile> {
            failWith?.let { throw it }
            return files.values.map { it.first }.sortedByDescending { it.createdTimeMillis }
        }

        override suspend fun uploadBackup(fileName: String, zipBytes: ByteArray): DriveBackupFile {
            failWith?.let { throw it }
            uploadCount++
            seq++
            val ts = fileName.removePrefix(RestDriveAppDataClient.BACKUP_PREFIX)
                .removeSuffix(".zip").toLongOrNull() ?: (1000L * seq)
            val meta = DriveBackupFile(
                id = "drv_$seq",
                name = fileName,
                createdTimeMillis = ts,
                sizeBytes = zipBytes.size.toLong()
            )
            files[meta.id] = meta to zipBytes
            return meta
        }

        override suspend fun downloadBackup(fileId: String): ByteArray {
            failWith?.let { throw it }
            return files[fileId]?.second ?: throw IllegalArgumentException("Missing $fileId")
        }

        override suspend fun deleteFile(fileId: String) {
            failWith?.let { throw it }
            deletedIds.add(fileId)
            files.remove(fileId)
        }
    }

    private class FakeStateStore(initial: CloudBackupStatus = CloudBackupStatus(connected = true)) : CloudBackupStateStore {
        var current: CloudBackupStatus = initial
        override fun load(): CloudBackupStatus = current
        override fun save(status: CloudBackupStatus) {
            current = status
        }
    }

    private class FakeLocalDataSource(
        var categories: MutableList<Category>,
        var reels: MutableList<Reel>,
        var deletedItems: MutableList<DeletedItem> = mutableListOf(),
        var watchLogs: MutableList<BackupWatchLog> = mutableListOf(),
        var coverFiles: MutableMap<String, File> = mutableMapOf()
    ) : CloudLocalDataSource {
        var lastRestoredCovers: Map<String, ByteArray> = emptyMap()
        var applyCount = 0

        override suspend fun snapshot(): LocalBackupSnapshot =
            LocalBackupSnapshot(
                categories = categories.toList(),
                reels = reels.toList(),
                deletedItems = deletedItems.toList(),
                watchLogs = watchLogs.toList(),
                coverFilesByReelSyncId = coverFiles.toMap()
            )

        override suspend fun applyPlan(
            plan: MergePlan,
            watchLogs: List<BackupWatchLog>,
            coverBytesByEntry: Map<String, ByteArray>,
            coverRefsByReelSyncId: Map<String, String>
        ): AppliedMergeResult {
            applyCount++
            lastRestoredCovers = coverBytesByEntry
            deletedItems.clear()
            deletedItems.addAll(plan.mergedTombstones)

            var nextCatId = (categories.maxOfOrNull { it.id } ?: 0L) + 1L
            val catIdByKey = mutableMapOf<String, Long>()
            categories.forEach { catIdByKey["local:${it.id}"] = it.id; catIdByKey["sync:${it.syncId}"] = it.id }
            plan.categoriesToUpdate.forEach { upd ->
                val idx = categories.indexOfFirst { it.id == upd.id }
                if (idx >= 0) categories[idx] = upd
                catIdByKey["local:${upd.id}"] = upd.id
                catIdByKey["sync:${upd.syncId}"] = upd.id
            }
            plan.categoriesToInsert.forEach { ins ->
                val assigned = ins.copy(id = nextCatId++)
                categories.add(assigned)
                catIdByKey["sync:${assigned.syncId}"] = assigned.id
            }

            var nextReelId = (reels.maxOfOrNull { it.id } ?: 0L) + 1L
            val affected = mutableListOf<Reel>()
            val fallbackCatId = categories.firstOrNull()?.id ?: 1L
            plan.reelsToUpdate.forEach { upd ->
                val catId = plan.reelTargetCategoryKey[upd.syncId]?.let { catIdByKey[it] } ?: fallbackCatId
                val finalReel = upd.copy(categoryId = catId)
                val idx = reels.indexOfFirst { it.id == upd.id }
                if (idx >= 0) reels[idx] = finalReel
                affected.add(finalReel)
            }
            plan.reelsToInsert.forEach { ins ->
                val catId = plan.reelTargetCategoryKey[ins.syncId]?.let { catIdByKey[it] } ?: fallbackCatId
                val finalReel = ins.copy(id = nextReelId++, categoryId = catId)
                reels.add(finalReel)
                affected.add(finalReel)
            }

            val delReelIds = plan.reelsToDelete.map { it.id }.toSet()
            reels.removeAll { it.id in delReelIds }
            val delCatIds = plan.categoriesToDelete.map { it.id }.toSet()
            categories.removeAll { it.id in delCatIds }

            return AppliedMergeResult(affected, plan.reelsToDelete, plan.preview)
        }
    }

    @Test
    fun backupPacksCoversAndMetadataAndUpdatesState() = runBlocking {
        val coverFile = File.createTempFile("rr_cover_test_", ".jpg")
        val fakeJpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0x01, 0x02, 0x03, 0xFF.toByte(), 0xD9.toByte())
        coverFile.writeBytes(fakeJpeg)
        try {
            val cat = Category.DEFAULT_CATEGORIES[0]
            val reel = Reel(
                id = 1L,
                url = "https://www.instagram.com/reel/CoverReel1/",
                note = "With cover",
                categoryId = cat.id,
                syncId = "reel-cover-1",
                updatedAt = 5_000L
            )
            val drive = FakeDriveAppDataClient()
            val store = FakeStateStore()
            val local = FakeLocalDataSource(
                categories = mutableListOf(cat),
                reels = mutableListOf(reel),
                watchLogs = mutableListOf(BackupWatchLog("reel-cover-1", 6_000L)),
                coverFiles = mutableMapOf("reel-cover-1" to coverFile)
            )
            val manager = CloudBackupManager(drive, local, store, clock = { 10_000L })

            val outcome = manager.backupNow()
            assertTrue(outcome is CloudBackupOutcome.Uploaded)
            val uploaded = outcome as CloudBackupOutcome.Uploaded
            assertEquals(1, uploaded.coversPacked)
            assertEquals(1, uploaded.versionCount)
            assertEquals(10_000L, store.current.lastBackupAt)
            assertNull(store.current.lastError)

            val rawZip = drive.downloadBackup(uploaded.file.id)
            val unpacked = CloudBackupArchive.unpack(rawZip)
            assertNotNull(unpacked)
            assertEquals(1, unpacked!!.payload.reels.size)
            assertEquals(1, unpacked.payload.watchLogs.size)
            val entry = unpacked.payload.coverRefs["reel-cover-1"]
            assertNotNull(entry)
            assertArrayEquals(fakeJpeg, unpacked.covers[entry])
        } finally {
            coverFile.delete()
        }
    }

    @Test
    fun backupNeverOverwritesGoodCloudBackupWithEmptyLocalState() = runBlocking {
        val cat = Category.DEFAULT_CATEGORIES[0]
        val reel = Reel(id = 1L, url = "https://www.instagram.com/reel/Good1/", categoryId = 1L, syncId = "good-1", updatedAt = 100L)
        val drive = FakeDriveAppDataClient()
        val store = FakeStateStore()
        val populated = FakeLocalDataSource(mutableListOf(cat), mutableListOf(reel))
        val firstManager = CloudBackupManager(drive, populated, store, clock = { 10_000L })
        assertTrue(firstManager.backupNow() is CloudBackupOutcome.Uploaded)
        assertEquals(1, drive.files.size)

        // Now local database is empty (e.g. accidental wipe) — backup MUST refuse to overwrite/prune!
        val emptyLocal = FakeLocalDataSource(mutableListOf(cat), mutableListOf())
        val emptyManager = CloudBackupManager(drive, emptyLocal, store, clock = { 20_000L })
        val outcome = emptyManager.backupNow()
        assertTrue(outcome is CloudBackupOutcome.SkippedEmpty)
        assertEquals(1, drive.uploadCount)
        assertEquals(1, drive.files.size)
        assertTrue(drive.deletedIds.isEmpty())
        assertEquals(10_000L, store.current.lastBackupAt)
        assertTrue(store.current.lastError!!.contains("kept safe"))
    }

    @Test
    fun keepsOnlyLast5VersionsAndPrunesOldest() = runBlocking {
        val cat = Category.DEFAULT_CATEGORIES[0]
        val reel = Reel(id = 1L, url = "https://www.instagram.com/reel/VersionOne1/", categoryId = 1L, syncId = "ver-1", updatedAt = 100L)
        val drive = FakeDriveAppDataClient()
        val store = FakeStateStore()
        val local = FakeLocalDataSource(mutableListOf(cat), mutableListOf(reel))
        var clockMs = 1_000L
        val manager = CloudBackupManager(drive, local, store, clock = { clockMs })

        repeat(7) { idx ->
            clockMs = (idx + 1) * 10_000L
            val out = manager.backupNow()
            assertTrue(out is CloudBackupOutcome.Uploaded)
        }

        val remaining = drive.listBackups()
        assertEquals(5, remaining.size)
        assertEquals(listOf(70_000L, 60_000L, 50_000L, 40_000L, 30_000L), remaining.map { it.createdTimeMillis })
        assertEquals(2, drive.deletedIds.size)
        assertEquals(5, store.current.versionCount)
    }

    @Test
    fun restorePreviewDoesNotMutateLocalAndHonorsMergeReplaceNoDuplicatesAndTombstones() = runBlocking {
        val morning = Category.DEFAULT_CATEGORIES[0] // default-cat-1
        val study = Category.DEFAULT_CATEGORIES[3] // default-cat-4
        val keepReel = Reel(id = 1L, url = "https://www.instagram.com/reel/Keep1/", note = "Keep", categoryId = 4L, syncId = "r-keep", updatedAt = 2_000L)
        val deletedReel = Reel(id = 2L, url = "https://www.instagram.com/reel/Deleted2/", note = "Gone", categoryId = 1L, syncId = "r-del", updatedAt = 2_000L)
        val localOnlyReel = Reel(id = 3L, url = "https://www.instagram.com/reel/Local3/", note = "Local only", categoryId = 4L, syncId = "r-local", updatedAt = 8_000L)
        val brandNewBackupReel = Reel(id = 4L, url = "https://www.instagram.com/reel/Cloud4/", note = "From cloud", categoryId = 4L, syncId = "r-cloud", updatedAt = 3_000L)

        // Create remote backup BEFORE deleting Morning & Del2
        val drive = FakeDriveAppDataClient()
        val remoteJson = BackupCodec.encode(
            categories = listOf(morning, study),
            reels = listOf(keepReel, deletedReel, brandNewBackupReel),
            exportedAt = 5_000L
        )
        val remoteFile = drive.uploadBackup(
            "${RestDriveAppDataClient.BACKUP_PREFIX}5000.zip",
            CloudBackupArchive.pack(remoteJson, emptyMap())
        )

        // Local device deleted Morning and Del2 at t=9000, added Local3
        val local = FakeLocalDataSource(
            categories = mutableListOf(study),
            reels = mutableListOf(keepReel, localOnlyReel),
            deletedItems = mutableListOf(
                DeletedItem.forCategory(morning, deletedAt = 9_000L),
                DeletedItem.forReel(deletedReel, deletedAt = 9_000L)
            )
        )
        val store = FakeStateStore()
        val manager = CloudBackupManager(drive, local, store)

        // Preview MERGE does NOT mutate local DB
        val mergePreview = manager.previewRestore(remoteFile, RestoreMode.MERGE).getOrThrow()
        assertEquals(0, local.applyCount)
        assertEquals(0, mergePreview.preview.categoriesToAdd) // Morning is tombstoned!
        assertEquals(1, mergePreview.preview.reelsToAdd) // Cloud4
        assertEquals(1, mergePreview.preview.duplicatesSkipped) // Keep1
        assertEquals(2, mergePreview.preview.deletedSkipped) // Morning + Del2
        assertEquals(0, mergePreview.preview.reelsToRemove)

        // Preview REPLACE shows Local3 will be removed, still blocks deleted items
        val replacePreview = manager.previewRestore(remoteFile, RestoreMode.REPLACE).getOrThrow()
        assertEquals(0, local.applyCount)
        assertEquals(1, replacePreview.preview.reelsToRemove)
        assertEquals(2, replacePreview.preview.deletedSkipped)

        // Apply MERGE
        val mergeResult = manager.applyRestore(mergePreview.unpacked, RestoreMode.MERGE)
        assertTrue(mergeResult is CloudRestoreOutcome.Restored)
        assertEquals(listOf("Study"), local.categories.map { it.name })
        assertEquals(setOf("r-keep", "r-local", "r-cloud"), local.reels.map { it.syncId }.toSet())

        // Re-applying MERGE again creates zero duplicates
        val secondMerge = manager.applyRestore(mergePreview.unpacked, RestoreMode.MERGE) as CloudRestoreOutcome.Restored
        assertEquals(0, secondMerge.applied.preview.reelsToAdd)
        assertEquals(3, local.reels.size)

        // Apply REPLACE removes localOnlyReel, still keeps Morning & Del2 deleted!
        val replaceResult = manager.applyRestore(replacePreview.unpacked, RestoreMode.REPLACE)
        assertTrue(replaceResult is CloudRestoreOutcome.Restored)
        assertEquals(listOf("Study"), local.categories.map { it.name })
        assertEquals(setOf("r-keep", "r-cloud"), local.reels.map { it.syncId }.toSet())
    }

    @Test
    fun deleteCloudBackupRemovesAllRemoteVersionsWithoutTouchingLocal() = runBlocking {
        val cat = Category.DEFAULT_CATEGORIES[0]
        val reel = Reel(id = 1L, url = "https://www.instagram.com/reel/SafeLocal1/", categoryId = 1L, syncId = "safe-1", updatedAt = 100L)
        val drive = FakeDriveAppDataClient()
        val store = FakeStateStore()
        val local = FakeLocalDataSource(mutableListOf(cat), mutableListOf(reel))
        var ts = 1_000L
        val manager = CloudBackupManager(drive, local, store, clock = { ts })

        repeat(3) {
            ts += 1_000L
            manager.backupNow()
        }
        assertEquals(3, drive.files.size)

        val deletedCount = manager.deleteAllCloudBackups().getOrThrow()
        assertEquals(3, deletedCount)
        assertTrue(drive.files.isEmpty())
        assertEquals(0L, store.current.lastBackupAt)
        assertEquals(0, store.current.versionCount)
        assertNull(store.current.lastError)
        // Local data untouched
        assertEquals(1, local.reels.size)
    }

    @Test
    fun authErrorsAndTokenStringsAreHandledSafelyWithoutLeakingSecrets() = runBlocking {
        val cat = Category.DEFAULT_CATEGORIES[0]
        val reel = Reel(id = 1L, url = "https://www.instagram.com/reel/TokenTest1/", categoryId = 1L, syncId = "tok-1", updatedAt = 100L)
        val drive = FakeDriveAppDataClient().apply {
            failWith = DriveUnauthorizedException("Denied")
        }
        val store = FakeStateStore()
        val local = FakeLocalDataSource(mutableListOf(cat), mutableListOf(reel))
        val manager = CloudBackupManager(drive, local, store)

        val out1 = manager.backupNow()
        assertTrue(out1 is CloudBackupOutcome.AuthExpired)
        assertTrue(store.current.lastError!!.contains("expired", ignoreCase = true))

        // Transient error containing sensitive token-like strings MUST be scrubbed
        drive.failWith = RuntimeException("Failed with Bearer ya29.SUPER_SECRET_TOKEN_XYZ")
        val out2 = manager.backupNow()
        assertTrue(out2 is CloudBackupOutcome.Failed)
        val err = store.current.lastError.orEmpty()
        assertFalse(err.contains("SUPER_SECRET_TOKEN"))
        assertFalse(err.contains("ya29."))
        assertTrue(err.contains("[redacted]"))
    }

    @Test
    fun archiveRejectsZipSlipAndCorruptArchives() {
        val maliciousZip = ByteArrayOutputStream().apply {
            ZipOutputStream(this).use { zos ->
                zos.putNextEntry(ZipEntry("../../etc/passwd"))
                zos.write("bad".toByteArray())
                zos.closeEntry()
                zos.putNextEntry(ZipEntry("covers/../escape.jpg"))
                zos.write("bad".toByteArray())
                zos.closeEntry()
                zos.putNextEntry(ZipEntry("backup.json"))
                zos.write("""{"version":2,"categories":[],"reels":[]}""".toByteArray())
                zos.closeEntry()
            }
        }.toByteArray()

        val unpacked = CloudBackupArchive.unpack(maliciousZip)
        assertNotNull(unpacked)
        assertTrue(unpacked!!.covers.isEmpty())
        assertNull(CloudBackupArchive.unpack(byteArrayOf(1, 2, 3, 4)))
        assertFalse(CloudBackupArchive.isSafeCoverEntryName("../evil.jpg"))
        assertFalse(CloudBackupArchive.isSafeCoverEntryName("dir/file.jpg"))
        assertTrue(CloudBackupArchive.isSafeCoverEntryName("reel-abc_123.jpg"))
    }
}
