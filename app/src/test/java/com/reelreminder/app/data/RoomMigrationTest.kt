package com.reelreminder.app.data

import androidx.sqlite.db.SupportSQLiteDatabase
import java.lang.reflect.Proxy
import java.sql.Connection
import java.sql.DriverManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Real SQLite execution test for AppDatabase.MIGRATION_1_2 and MIGRATION_2_3.
 * Uses sqlite-jdbc on the JVM so schema migrations are verified without an emulator.
 */
class RoomMigrationTest {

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

    private fun createV1SchemaAndSeed(conn: Connection) {
        conn.createStatement().use { st ->
            st.execute(
                """
                CREATE TABLE `reels` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `url` TEXT NOT NULL,
                    `note` TEXT NOT NULL,
                    `scheduleType` TEXT NOT NULL,
                    `time` TEXT NOT NULL,
                    `daysOfWeek` TEXT NOT NULL,
                    `nextTriggerAt` INTEGER NOT NULL,
                    `done` INTEGER NOT NULL,
                    `paused` INTEGER NOT NULL,
                    `createdAt` INTEGER NOT NULL
                )
                """.trimIndent()
            )
            st.execute(
                """
                INSERT INTO `reels` (`id`, `url`, `note`, `scheduleType`, `time`, `daysOfWeek`, `nextTriggerAt`, `done`, `paused`, `createdAt`)
                VALUES (42, 'https://www.instagram.com/reel/KeepMe12345/', 'Important stretch', 'DAILY', '07:30', '', 1764295800000, 0, 0, 1764000000000)
                """.trimIndent()
            )
        }
    }

    private fun tableColumns(conn: Connection, table: String): Map<String, String?> {
        val cols = mutableMapOf<String, String?>()
        conn.createStatement().use { st ->
            st.executeQuery("PRAGMA table_info(`$table`)").use { rs ->
                while (rs.next()) {
                    cols[rs.getString("name")] = rs.getString("dflt_value")
                }
            }
        }
        return cols
    }

    private fun indexNames(conn: Connection, table: String): Set<String> {
        val names = mutableSetOf<String>()
        conn.createStatement().use { st ->
            st.executeQuery("PRAGMA index_list(`$table`)").use { rs ->
                while (rs.next()) {
                    names.add(rs.getString("name"))
                }
            }
        }
        return names
    }

    @Test
    fun migration1To2PreservesReelsAndSeedsDefaultCategories() {
        DriverManager.getConnection("jdbc:sqlite::memory:").use { conn ->
            createV1SchemaAndSeed(conn)
            AppDatabase.MIGRATION_1_2.migrate(jdbcSupportDb(conn))

            val reelCols = tableColumns(conn, "reels")
            assertTrue(reelCols.containsKey("categoryId"))
            assertEquals("1", reelCols["categoryId"])
            assertTrue("index_reels_categoryId" in indexNames(conn, "reels"))

            val categories = mutableListOf<Pair<Long, String>>()
            conn.createStatement().use { st ->
                st.executeQuery("SELECT id, name FROM categories ORDER BY id").use { rs ->
                    while (rs.next()) {
                        categories.add(rs.getLong("id") to rs.getString("name"))
                    }
                }
            }
            assertEquals(
                listOf(1L to "Morning", 2L to "Motivation", 3L to "Evening", 4L to "Study"),
                categories
            )

            conn.createStatement().use { st ->
                st.executeQuery("SELECT id, url, note, categoryId FROM reels WHERE id = 42").use { rs ->
                    assertTrue(rs.next())
                    assertEquals("https://www.instagram.com/reel/KeepMe12345/", rs.getString("url"))
                    assertEquals("Important stretch", rs.getString("note"))
                    assertEquals(1L, rs.getLong("categoryId"))
                }
            }
        }
    }

    @Test
    fun migration1To3PreservesExistingDataAndAppliesDefaults() {
        DriverManager.getConnection("jdbc:sqlite::memory:").use { conn ->
            createV1SchemaAndSeed(conn)
            val supportDb = jdbcSupportDb(conn)
            AppDatabase.MIGRATION_1_2.migrate(supportDb)
            AppDatabase.MIGRATION_2_3.migrate(supportDb)

            val reelCols = tableColumns(conn, "reels")
            assertTrue(reelCols.containsKey("repeatInterval"))
            assertTrue(reelCols.containsKey("repeatUnit"))
            assertTrue(reelCols.containsKey("endType"))
            assertTrue(reelCols.containsKey("endDateIso"))
            assertTrue(reelCols.containsKey("endAfterCount"))
            assertTrue(reelCols.containsKey("firedCount"))
            assertTrue(reelCols.containsKey("coverUri"))

            val watchCols = tableColumns(conn, "watch_logs")
            assertTrue(watchCols.containsKey("id"))
            assertTrue(watchCols.containsKey("reelId"))
            assertTrue(watchCols.containsKey("watchedAt"))
            val watchIndexes = indexNames(conn, "watch_logs")
            assertTrue("index_watch_logs_reelId" in watchIndexes)
            assertTrue("index_watch_logs_watchedAt" in watchIndexes)

            conn.createStatement().use { st ->
                st.executeQuery(
                    """
                    SELECT url, note, categoryId, repeatInterval, repeatUnit, endType,
                           endDateIso, endAfterCount, firedCount, coverUri
                    FROM reels WHERE id = 42
                    """.trimIndent()
                ).use { rs ->
                    assertTrue(rs.next())
                    assertEquals("https://www.instagram.com/reel/KeepMe12345/", rs.getString("url"))
                    assertEquals("Important stretch", rs.getString("note"))
                    assertEquals(1L, rs.getLong("categoryId"))
                    assertEquals(1, rs.getInt("repeatInterval"))
                    assertEquals("DAYS", rs.getString("repeatUnit"))
                    assertEquals("NEVER", rs.getString("endType"))
                    assertEquals(null, rs.getString("endDateIso"))
                    assertEquals(0, rs.getInt("firedCount"))
                    assertEquals(null, rs.getString("coverUri"))
                }
            }
        }
    }

    @Test
    fun migration1To6BackfillsSyncIdsTimestampsAndCreatesDeletedItems() {
        DriverManager.getConnection("jdbc:sqlite::memory:").use { conn ->
            createV1SchemaAndSeed(conn)
            val supportDb = jdbcSupportDb(conn)
            AppDatabase.MIGRATION_1_2.migrate(supportDb)
            AppDatabase.MIGRATION_2_3.migrate(supportDb)
            AppDatabase.MIGRATION_3_4.migrate(supportDb)
            AppDatabase.MIGRATION_4_5.migrate(supportDb)
            // Simulate user deleting default category 1 ("Morning") BEFORE upgrading to v6
            conn.createStatement().use { st ->
                st.execute("DELETE FROM `categories` WHERE `id` = 1")
            }
            AppDatabase.MIGRATION_5_6.migrate(supportDb)

            // Migration 5->6 must NOT re-seed deleted category 1
            val remainingCatIds = mutableListOf<Long>()
            conn.createStatement().use { st ->
                st.executeQuery("SELECT id, syncId, updatedAt FROM `categories` ORDER BY id").use { rs ->
                    while (rs.next()) {
                        remainingCatIds.add(rs.getLong("id"))
                        assertTrue(rs.getString("syncId").startsWith("default-cat-"))
                    }
                }
            }
            assertEquals(listOf(2L, 3L, 4L), remainingCatIds)

            // Reel 42 preserved with non-empty syncId and backfilled updatedAt
            conn.createStatement().use { st ->
                st.executeQuery("SELECT syncId, updatedAt, createdAt FROM `reels` WHERE id = 42").use { rs ->
                    assertTrue(rs.next())
                    assertTrue(rs.getString("syncId").startsWith("reel-"))
                    assertEquals(rs.getLong("createdAt"), rs.getLong("updatedAt"))
                }
            }

            // deleted_items table and index exist
            val deletedCols = tableColumns(conn, "deleted_items")
            assertTrue(deletedCols.containsKey("key"))
            assertTrue(deletedCols.containsKey("entityType"))
            assertTrue(deletedCols.containsKey("syncId"))
            assertTrue(deletedCols.containsKey("legacyKey"))
            assertTrue(deletedCols.containsKey("deletedAt"))
            assertTrue("index_deleted_items_entityType_legacyKey" in indexNames(conn, "deleted_items"))
        }
    }

    @Test
    fun migration1To7AddsUniversalRecurrenceColumnsAndBackfillsAnchor() {
        DriverManager.getConnection("jdbc:sqlite::memory:").use { conn ->
            createV1SchemaAndSeed(conn)
            val supportDb = jdbcSupportDb(conn)
            AppDatabase.MIGRATION_1_2.migrate(supportDb)
            AppDatabase.MIGRATION_2_3.migrate(supportDb)
            AppDatabase.MIGRATION_3_4.migrate(supportDb)
            AppDatabase.MIGRATION_4_5.migrate(supportDb)
            AppDatabase.MIGRATION_5_6.migrate(supportDb)
            AppDatabase.MIGRATION_6_7.migrate(supportDb)

            val reelCols = tableColumns(conn, "reels")
            assertTrue(reelCols.containsKey("recurrenceRuleJson"))
            assertTrue(reelCols.containsKey("startAnchorAt"))
            assertTrue(reelCols.containsKey("startZoneId"))
            assertTrue(reelCols.containsKey("lastOccurrenceAt"))

            conn.createStatement().use { st ->
                st.executeQuery(
                    "SELECT url, nextTriggerAt, recurrenceRuleJson, startAnchorAt, startZoneId, lastOccurrenceAt FROM `reels` WHERE id = 42"
                ).use { rs ->
                    assertTrue(rs.next())
                    assertEquals("https://www.instagram.com/reel/KeepMe12345/", rs.getString("url"))
                    assertEquals(null, rs.getString("recurrenceRuleJson"))
                    assertEquals(rs.getLong("nextTriggerAt"), rs.getLong("startAnchorAt"))
                    assertEquals(null, rs.getString("startZoneId"))
                    assertEquals(0L, rs.getLong("lastOccurrenceAt"))
                }
            }
        }
    }
}
