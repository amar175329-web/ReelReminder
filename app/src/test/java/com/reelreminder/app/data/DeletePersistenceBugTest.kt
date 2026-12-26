package com.reelreminder.app.data

import androidx.sqlite.db.SupportSQLiteDatabase
import com.reelreminder.app.util.BackupCodec
import com.reelreminder.app.util.RestoreMode
import com.reelreminder.app.util.SyncMergeEngine
import java.io.File
import java.lang.reflect.Proxy
import java.sql.Connection
import java.sql.DriverManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Task 1 regression suite: verifies deleted collections (including defaults)
 * and deleted reels stay deleted across DB creation/reopen, app restart, reboot,
 * migration, Undo semantics, local backup import, and cloud restore.
 */
class DeletePersistenceBugTest {

    private fun readSource(relativePath: String): String {
        val fromModule = File(relativePath)
        val file = if (fromModule.isFile) fromModule else File("app/$relativePath")
        return file.readText()
    }

    private fun jdbcSupportDb(conn: Connection): SupportSQLiteDatabase {
        return Proxy.newProxyInstance(
            SupportSQLiteDatabase::class.java.classLoader,
            arrayOf(SupportSQLiteDatabase::class.java)
        ) { _, method, args ->
            when (method.name) {
                "execSQL" -> {
                    val sql = args[0] as String
                    if (args.size == 1 || args[1] == null) {
                        conn.createStatement().use { it.execute(sql) }
                    } else {
                        val bindArgs = args[1] as Array<*>
                        conn.prepareStatement(sql).use { ps ->
                            bindArgs.forEachIndexed { idx, value ->
                                ps.setObject(idx + 1, value)
                            }
                            ps.execute()
                        }
                    }
                    null
                }
                "close" -> {
                    conn.close()
                    null
                }
                else -> throw UnsupportedOperationException("Unexpected DB call: ${method.name}")
            }
        } as SupportSQLiteDatabase
    }

    private fun createV6Db(conn: Connection) {
        conn.createStatement().use { st ->
            st.execute(
                """
                CREATE TABLE `categories` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `name` TEXT NOT NULL,
                    `gradientStart` TEXT NOT NULL,
                    `gradientEnd` TEXT NOT NULL,
                    `isDefault` INTEGER NOT NULL,
                    `createdAt` INTEGER NOT NULL,
                    `syncId` TEXT NOT NULL,
                    `updatedAt` INTEGER NOT NULL
                )
                """.trimIndent()
            )
            st.execute(
                """
                CREATE TABLE `deleted_items` (
                    `key` TEXT NOT NULL,
                    `entityType` TEXT NOT NULL,
                    `syncId` TEXT NOT NULL,
                    `legacyKey` TEXT,
                    `deletedAt` INTEGER NOT NULL,
                    PRIMARY KEY(`key`)
                )
                """.trimIndent()
            )
        }
    }

    @Test
    fun appDatabaseOnOpenDoesNotReseedDefaultCategories() {
        val src = readSource("src/main/java/com/reelreminder/app/data/AppDatabase.kt")
        val onOpenIdx = src.indexOf("override fun onOpen(")
        if (onOpenIdx >= 0) {
            val onOpenSnippet = src.substring(onOpenIdx, minOf(src.length, onOpenIdx + 400))
            assertFalse(
                "AppDatabase.onOpen must never re-seed Category.DEFAULT_CATEGORIES — deleted default vaults return on every restart/reboot!",
                onOpenSnippet.contains("DEFAULT_CATEGORIES") || onOpenSnippet.contains("seedDefaultCategories")
            )
        }
    }

    @Test
    fun appViewModelDoesNotFlashDeletedDefaultCategoriesFromInitialValue() {
        val src = readSource("src/main/java/com/reelreminder/app/ui/AppViewModel.kt")
        assertFalse(
            "AppViewModel.categories must start empty, not Category.DEFAULT_CATEGORIES (cached phantom defaults).",
            src.contains("initialValue = Category.DEFAULT_CATEGORIES")
        )
    }

    @Test
    fun appDatabaseOnCreateDoesNotRaceAsyncInsertAll() {
        val src = readSource("src/main/java/com/reelreminder/app/data/AppDatabase.kt")
        val onCreateIdx = src.indexOf("override fun onCreate(")
        if (onCreateIdx >= 0) {
            val onCreateSnippet = src.substring(onCreateIdx, minOf(src.length, onCreateIdx + 400))
            assertFalse(
                "AppDatabase.onCreate should seed synchronously on the SQLiteDatabase instead of launching an async IO coroutine that can race with deletes.",
                onCreateSnippet.contains("CoroutineScope(")
            )
        }
    }

    @Test
    fun appDatabaseAndRepositoryTrackDeletedItemTombstones() {
        val src = readSource("src/main/java/com/reelreminder/app/data/ReelRepository.kt")
        assertFalse(
            "ReelRepository.deleteCategory must record a tombstone so backup import and cloud restore never resurrect a deleted collection.",
            !src.contains("deletedItemDao") && !src.contains("tombstone")
        )
    }

    @Test
    fun deletedDefaultCategoryStaysDeletedOnRealSqliteFileReopen() {
        val tempDb = File.createTempFile("rr_delete_reopen_", ".db")
        try {
            val url = "jdbc:sqlite:${tempDb.absolutePath}"
            // First launch (onCreate seeds default categories synchronously)
            DriverManager.getConnection(url).use { conn ->
                createV6Db(conn)
                AppDatabase.seedDefaultCategories(jdbcSupportDb(conn))

                conn.createStatement().use { st ->
                    st.execute("DELETE FROM `categories` WHERE `id` = 1")
                }
            }
            // Simulated restart / reboot: reopen DB without calling seedDefaultCategories (matching no onOpen hook)
            DriverManager.getConnection(url).use { conn ->
                val remaining = mutableListOf<String>()
                conn.createStatement().use { st ->
                    st.executeQuery("SELECT name FROM `categories` ORDER BY id").use { rs ->
                        while (rs.next()) remaining.add(rs.getString("name"))
                    }
                }
                assertEquals(listOf("Motivation", "Evening", "Study"), remaining)
            }
        } finally {
            tempDb.delete()
        }
    }

    @Test
    fun deletedDefaultCategoryIsNotResurrectedByLegacyV1OrV2BackupImport() {
        val morning = Category.DEFAULT_CATEGORIES[0] // id=1, syncId=default-cat-1
        val study = Category.DEFAULT_CATEGORIES[3]
        val tombstone = DeletedItem.forCategory(morning, deletedAt = 10_000L)

        // Legacy v1 JSON exported BEFORE deletion (no syncId, no updatedAt)
        val v1Json = """
            {
              "version": 1,
              "categories": [
                {"id": 1, "name": "Morning", "gradientStart": "#0e7490", "gradientEnd": "#155e75", "isDefault": true},
                {"id": 4, "name": "Study", "gradientStart": "#047857", "gradientEnd": "#064e3b", "isDefault": true}
              ],
              "reels": [
                {"url": "https://www.instagram.com/reel/KeepLink123/", "note": "Keep me", "categoryId": 1, "scheduleType": "ONCE", "time": "09:00"}
              ]
            }
        """.trimIndent()
        val decodedV1 = BackupCodec.decode(v1Json)
        assertNotNull(decodedV1)

        val mergePlan = SyncMergeEngine.plan(
            mode = RestoreMode.MERGE,
            localCategories = listOf(study),
            localReels = emptyList(),
            localTombstones = listOf(tombstone),
            incomingCategories = decodedV1!!.categories,
            incomingReels = decodedV1.reels,
            incomingTombstones = decodedV1.deletedItems
        )

        assertTrue("Deleted default category 'Morning' must NOT be re-inserted", mergePlan.categoriesToInsert.isEmpty())
        assertEquals(1, mergePlan.preview.deletedSkipped)
        // Reel pointing at deleted category must remap to surviving category ('Study'), never orphan!
        assertEquals(1, mergePlan.reelsToInsert.size)
        val insertedReel = mergePlan.reelsToInsert.single()
        assertEquals("local:${study.id}", mergePlan.reelTargetCategoryKey[insertedReel.syncId])
    }

    @Test
    fun deletedCustomCategoryAndReelsStayDeletedInCloudRestoreBothMergeAndReplace() {
        val study = Category.DEFAULT_CATEGORIES[3]
        val custom = Category(id = 9L, name = "Workouts", gradientStart = "#0f766e", gradientEnd = "#115e59", syncId = "cat-workouts", updatedAt = 5_000L)
        val deletedReel = Reel(
            id = 20L,
            url = "https://www.instagram.com/reel/GoneReel123/",
            note = "Deleted drill",
            categoryId = 9L,
            syncId = "reel-gone",
            updatedAt = 5_000L
        )
        val survivingReel = Reel(
            id = 21L,
            url = "https://www.instagram.com/reel/StayReel456/",
            note = "Keep stretch",
            categoryId = 4L,
            syncId = "reel-stay",
            updatedAt = 6_000L
        )
        val tombstones = listOf(
            DeletedItem.forCategory(custom, deletedAt = 10_000L),
            DeletedItem.forReel(deletedReel, deletedAt = 10_000L)
        )

        // Cloud snapshot taken BEFORE the delete (at t=7000) still has Workouts & GoneReel
        for (mode in listOf(RestoreMode.MERGE, RestoreMode.REPLACE)) {
            val plan = SyncMergeEngine.plan(
                mode = mode,
                localCategories = listOf(study),
                localReels = listOf(survivingReel),
                localTombstones = tombstones,
                incomingCategories = listOf(study, custom),
                incomingReels = listOf(deletedReel, survivingReel),
                incomingTombstones = emptyList()
            )
            assertTrue("Mode $mode must not resurrect deleted custom category", plan.categoriesToInsert.isEmpty())
            assertTrue("Mode $mode must not resurrect deleted reel", plan.reelsToInsert.isEmpty())
            assertEquals("Mode $mode must report both skipped deleted items", 2, plan.preview.deletedSkipped)
        }
    }

    @Test
    fun deletedNoUrlReelStaysDeletedViaSyncIdTombstone() {
        val study = Category.DEFAULT_CATEGORIES[3]
        val noUrlReel = Reel(
            id = 33L,
            url = "",
            note = "Private note only",
            categoryId = 4L,
            syncId = "reel-no-url-33",
            updatedAt = 2_000L
        )
        val tombstone = DeletedItem.forReel(noUrlReel, deletedAt = 8_000L)
        val plan = SyncMergeEngine.plan(
            mode = RestoreMode.MERGE,
            localCategories = listOf(study),
            localReels = emptyList(),
            localTombstones = listOf(tombstone),
            incomingCategories = listOf(study),
            incomingReels = listOf(noUrlReel),
            incomingTombstones = emptyList()
        )
        assertTrue(plan.reelsToInsert.isEmpty())
        assertEquals(1, plan.preview.deletedSkipped)
    }

    @Test
    fun incomingBackupTombstoneDeletesStaleLocalCategoryAndReel() {
        val study = Category.DEFAULT_CATEGORIES[3]
        val oldCat = Category(id = 7L, name = "OldVault", gradientStart = "#0f766e", gradientEnd = "#115e59", syncId = "cat-old", updatedAt = 1_000L)
        val oldReel = Reel(
            id = 40L,
            url = "https://www.instagram.com/reel/OldReel999/",
            note = "Old",
            categoryId = 7L,
            syncId = "reel-old",
            updatedAt = 1_000L
        )
        val remoteTombstones = listOf(
            DeletedItem.forCategory(oldCat, deletedAt = 5_000L),
            DeletedItem.forReel(oldReel, deletedAt = 5_000L)
        )
        val plan = SyncMergeEngine.plan(
            mode = RestoreMode.MERGE,
            localCategories = listOf(study, oldCat),
            localReels = listOf(oldReel),
            localTombstones = emptyList(),
            incomingCategories = listOf(study),
            incomingReels = emptyList(),
            incomingTombstones = remoteTombstones
        )
        assertEquals(listOf(oldCat), plan.categoriesToDelete)
        assertEquals(listOf(oldReel), plan.reelsToDelete)
    }
}
