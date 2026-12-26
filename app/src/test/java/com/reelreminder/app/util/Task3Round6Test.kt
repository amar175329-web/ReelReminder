package com.reelreminder.app.util

import com.reelreminder.app.cloud.CloudBackupManager
import com.reelreminder.app.cloud.CloudBackupOutcome
import com.reelreminder.app.cloud.CloudBackupStateStore
import com.reelreminder.app.cloud.CloudBackupStatus
import com.reelreminder.app.cloud.CloudLocalDataSource
import com.reelreminder.app.cloud.CloudRestoreOutcome
import com.reelreminder.app.cloud.DriveApiException
import com.reelreminder.app.cloud.DriveAppDataClient
import com.reelreminder.app.cloud.DriveBackupFile
import com.reelreminder.app.cloud.LocalBackupSnapshot
import com.reelreminder.app.cloud.RestDriveAppDataClient
import com.reelreminder.app.cloud.UnpackedCloudBackup
import com.reelreminder.app.data.AppliedMergeResult
import com.reelreminder.app.data.Category
import com.reelreminder.app.data.DeletedItem
import com.reelreminder.app.data.Reel
import com.reelreminder.app.data.TransactionRunner
import java.io.IOException
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Task3Round6Test {

    @Test
    fun syncMergeReassignsSurvivingNewerReelWhenItsCategoryIsDeletedInReplaceOrRemoteTombstone() {
        val tempCat = Category(id = 9L, name = "Temp", gradientStart = "#0f766e", gradientEnd = "#115e59", syncId = "cat-temp", updatedAt = 1_000L)
        val study = Category.DEFAULT_CATEGORIES[3]
        val newerLocalReel = Reel(
            id = 5L,
            url = "https://www.instagram.com/reel/KeepAlive5/",
            note = "Updated locally",
            categoryId = 9L,
            syncId = "r-5",
            updatedAt = 10_000L
        )
        val olderIncomingReel = newerLocalReel.copy(categoryId = study.id, updatedAt = 5_000L)

        // REPLACE mode deletes Temp; newerLocalReel stays, so it MUST move to Study (not stay orphaned on id=9).
        val replacePlan = SyncMergeEngine.plan(
            mode = RestoreMode.REPLACE,
            localCategories = listOf(tempCat, study),
            localReels = listOf(newerLocalReel),
            localTombstones = emptyList(),
            incomingCategories = listOf(study),
            incomingReels = listOf(olderIncomingReel),
            incomingTombstones = emptyList()
        )
        assertTrue(replacePlan.categoriesToDelete.any { it.id == 9L })
        assertTrue(replacePlan.reelsToDelete.isEmpty())
        assertTrue(replacePlan.reelsToUpdate.any { it.id == 5L })
        assertEquals("local:${study.id}", replacePlan.reelTargetCategoryKey["r-5"])

        // MERGE mode with remote tombstone on Temp also reassigns newerLocalReel to Study.
        val mergePlan = SyncMergeEngine.plan(
            mode = RestoreMode.MERGE,
            localCategories = listOf(tempCat, study),
            localReels = listOf(newerLocalReel),
            localTombstones = emptyList(),
            incomingCategories = listOf(study),
            incomingReels = emptyList(),
            incomingTombstones = listOf(DeletedItem.forCategory(tempCat, deletedAt = 8_000L))
        )
        assertTrue(mergePlan.categoriesToDelete.any { it.id == 9L })
        assertTrue(mergePlan.reelsToUpdate.any { it.id == 5L })
        assertEquals("local:${study.id}", mergePlan.reelTargetCategoryKey["r-5"])
    }

    @Test
    fun driveHttpErrorClassificationAndResumableUrlGuardAreStrict() {
        val quotaJson = """{"error":{"code":403,"message":"Drive storage quota exceeded","errors":[{"reason":"storageQuotaExceeded"}]}}"""
        val rateJson = """{"error":{"code":403,"message":"User rate limit exceeded","errors":[{"reason":"userRateLimitExceeded"}]}}"""
        val permJson = """{"error":{"code":403,"message":"Insufficient Permission","errors":[{"reason":"insufficientPermissions"}]}}"""
        val disabledJson = """{"error":{"code":403,"message":"Drive API has not been used","errors":[{"reason":"accessNotConfigured"}]}}"""

        assertEquals("storageQuotaExceeded", RestDriveAppDataClient.parseErrorReason(quotaJson))
        assertEquals("userRateLimitExceeded", RestDriveAppDataClient.parseErrorReason(rateJson))
        assertEquals("insufficientPermissions", RestDriveAppDataClient.parseErrorReason(permJson))
        assertEquals("accessNotConfigured", RestDriveAppDataClient.parseErrorReason(disabledJson))

        assertTrue(RestDriveAppDataClient.isAuthExpiredResponse(401, null))
        assertTrue(RestDriveAppDataClient.isAuthExpiredResponse(403, "insufficientPermissions"))
        assertTrue(RestDriveAppDataClient.isAuthExpiredResponse(403, "authError"))
        assertFalse(RestDriveAppDataClient.isAuthExpiredResponse(403, "storageQuotaExceeded"))
        assertFalse(RestDriveAppDataClient.isAuthExpiredResponse(403, "userRateLimitExceeded"))
        assertFalse(RestDriveAppDataClient.isAuthExpiredResponse(403, "accessNotConfigured"))

        assertTrue(RestDriveAppDataClient.isTransientDriveError(429, null))
        assertTrue(RestDriveAppDataClient.isTransientDriveError(503, null))
        assertTrue(RestDriveAppDataClient.isTransientDriveError(403, "userRateLimitExceeded"))
        assertFalse(RestDriveAppDataClient.isTransientDriveError(403, "storageQuotaExceeded"))
        assertFalse(RestDriveAppDataClient.isTransientDriveError(403, "accessNotConfigured"))

        assertTrue(RestDriveAppDataClient.isSafeResumableUploadUrl("https://www.googleapis.com/upload/drive/v3/files?uploadType=resumable&upload_id=abc123"))
        assertFalse(RestDriveAppDataClient.isSafeResumableUploadUrl("http://www.googleapis.com/upload/drive/v3/files?upload_id=abc"))
        assertFalse(RestDriveAppDataClient.isSafeResumableUploadUrl("https://evil.example/upload/drive/v3/files?upload_id=abc"))
        assertFalse(RestDriveAppDataClient.isSafeResumableUploadUrl("https://user@www.googleapis.com/upload/drive/v3/files?upload_id=abc"))
        assertFalse(RestDriveAppDataClient.isSafeResumableUploadUrl("https://www.googleapis.com/drive/v3/files/123"))
    }

    @Test(expected = IOException::class)
    fun driveParseSingleFileRejectsMissingIdWithIoException() {
        val client = RestDriveAppDataClient(accessTokenProvider = { null })
        client.parseSingleFile(JSONObject("""{"name":"reelreminder-backup-1000.zip","size":"123"}"""))
    }

    @Test
    fun cloudBackupManagerPropagatesTransientFlagScrubsReturnedFailuresAndReportsRealCoverCount() = runBlocking {
        val cat = Category.DEFAULT_CATEGORIES[0]
        val reel = Reel(id = 1L, url = "https://www.instagram.com/reel/Quota1/", categoryId = cat.id, syncId = "q-1", updatedAt = 100L)
        var failureToThrow: Throwable? = DriveApiException(403, "Storage full", transient = false)
        val fakeDrive = object : DriveAppDataClient {
            override suspend fun listBackups(): List<DriveBackupFile> {
                failureToThrow?.let { throw it }
                return emptyList()
            }
            override suspend fun uploadBackup(fileName: String, zipBytes: ByteArray): DriveBackupFile =
                error("unused")
            override suspend fun downloadBackup(fileId: String): ByteArray = error("unused")
            override suspend fun deleteFile(fileId: String) = Unit
        }
        val state = object : CloudBackupStateStore {
            var s = CloudBackupStatus(connected = true)
            override fun load(): CloudBackupStatus = s
            override fun save(status: CloudBackupStatus) { s = status }
        }
        val local = object : CloudLocalDataSource {
            override suspend fun snapshot(): LocalBackupSnapshot =
                LocalBackupSnapshot(listOf(cat), listOf(reel), emptyList(), emptyList(), emptyMap())
            override suspend fun applyPlan(
                plan: MergePlan,
                watchLogs: List<BackupWatchLog>,
                coverBytesByEntry: Map<String, ByteArray>,
                coverRefsByReelSyncId: Map<String, String>
            ): AppliedMergeResult = AppliedMergeResult(emptyList(), emptyList(), plan.preview, coversRestored = 1)
        }
        val manager = CloudBackupManager(fakeDrive, local, state)

        val nonTransient = manager.backupNow() as CloudBackupOutcome.Failed
        assertFalse(nonTransient.transient)

        failureToThrow = DriveApiException(403, "Rate limit", transient = true)
        val transient = manager.backupNow() as CloudBackupOutcome.Failed
        assertTrue(transient.transient)

        failureToThrow = RuntimeException("Oops Bearer ya29.LEAK_SECRET_TOKEN_ABC")
        val listErr = manager.listVersions().exceptionOrNull()?.message.orEmpty()
        assertFalse(listErr.contains("LEAK_SECRET_TOKEN_ABC"))
        assertFalse(listErr.contains("ya29."))

        val delErr = manager.deleteAllCloudBackups().exceptionOrNull()?.message.orEmpty()
        assertFalse(delErr.contains("LEAK_SECRET_TOKEN_ABC"))
        assertFalse(delErr.contains("ya29."))

        val unpacked = UnpackedCloudBackup(
            json = "{}",
            payload = BackupPayload(listOf(cat), emptyList()),
            covers = mapOf("a.jpg" to byteArrayOf(1), "b.jpg" to byteArrayOf(2), "c.jpg" to byteArrayOf(3))
        )
        val restored = manager.applyRestore(unpacked, RestoreMode.MERGE) as CloudRestoreOutcome.Restored
        assertEquals(1, restored.coversRestored)
    }

    @Test
    fun crashLogStoreRedactsOAuthAndBearerTokens() {
        val raw = "IOException: Request failed with Authorization: Bearer ya29.SUPERSECRET_12345 and Bearer abc.def.ghi"
        val clean = CrashLogStore.sanitizeText(raw)
        assertFalse(clean.contains("SUPERSECRET_12345"))
        assertFalse(clean.contains("ya29."))
        assertFalse(clean.contains("abc.def.ghi"))
        assertTrue(clean.contains("<redacted-token>"))
    }

    @Test
    fun transactionRunnerDefaultExecutesBlockDirectly() = runBlocking {
        var ran = false
        val value = TransactionRunner.Direct.run {
            ran = true
            42
        }
        assertTrue(ran)
        assertEquals(42, value)
    }
}
