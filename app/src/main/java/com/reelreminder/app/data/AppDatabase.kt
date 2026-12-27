package com.reelreminder.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [Reel::class, Category::class, WatchLog::class, DeletedItem::class],
    version = 7,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun reelDao(): ReelDao
    abstract fun categoryDao(): CategoryDao
    abstract fun watchLogDao(): WatchLogDao
    abstract fun deletedItemDao(): DeletedItemDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `categories` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `gradientStart` TEXT NOT NULL,
                        `gradientEnd` TEXT NOT NULL,
                        `isDefault` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("INSERT OR IGNORE INTO `categories` (`id`, `name`, `gradientStart`, `gradientEnd`, `isDefault`, `createdAt`) VALUES (1, 'Morning', '#0891b2', '#155e75', 1, 0)")
                db.execSQL("INSERT OR IGNORE INTO `categories` (`id`, `name`, `gradientStart`, `gradientEnd`, `isDefault`, `createdAt`) VALUES (2, 'Motivation', '#0d9488', '#134e4a', 1, 0)")
                db.execSQL("INSERT OR IGNORE INTO `categories` (`id`, `name`, `gradientStart`, `gradientEnd`, `isDefault`, `createdAt`) VALUES (3, 'Evening', '#2563eb', '#1e3a8a', 1, 0)")
                db.execSQL("INSERT OR IGNORE INTO `categories` (`id`, `name`, `gradientStart`, `gradientEnd`, `isDefault`, `createdAt`) VALUES (4, 'Study', '#059669', '#064e3b', 1, 0)")
                db.execSQL("ALTER TABLE `reels` ADD COLUMN `categoryId` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_reels_categoryId` ON `reels` (`categoryId`)")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `reels` ADD COLUMN `repeatInterval` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `reels` ADD COLUMN `repeatUnit` TEXT NOT NULL DEFAULT 'DAYS'")
                db.execSQL("ALTER TABLE `reels` ADD COLUMN `endType` TEXT NOT NULL DEFAULT 'NEVER'")
                db.execSQL("ALTER TABLE `reels` ADD COLUMN `endDateIso` TEXT")
                db.execSQL("ALTER TABLE `reels` ADD COLUMN `endAfterCount` INTEGER")
                db.execSQL("ALTER TABLE `reels` ADD COLUMN `firedCount` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `reels` ADD COLUMN `coverUri` TEXT")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `watch_logs` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `reelId` INTEGER NOT NULL,
                        `watchedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_watch_logs_reelId` ON `watch_logs` (`reelId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_watch_logs_watchedAt` ON `watch_logs` (`watchedAt`)")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `reels` ADD COLUMN `remindEnabled` INTEGER NOT NULL DEFAULT 1")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `reels` ADD COLUMN `metaTitle` TEXT")
                db.execSQL("ALTER TABLE `reels` ADD COLUMN `metaAuthor` TEXT")
                db.execSQL("ALTER TABLE `reels` ADD COLUMN `metaDescription` TEXT")
                db.execSQL("ALTER TABLE `reels` ADD COLUMN `metaThumbnailUrl` TEXT")
                db.execSQL("ALTER TABLE `reels` ADD COLUMN `metaSource` TEXT")
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `categories` ADD COLUMN `syncId` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `categories` ADD COLUMN `updatedAt` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE `categories` SET `syncId` = 'default-cat-' || `id` WHERE `syncId` = '' AND `isDefault` = 1 AND `id` IN (1, 2, 3, 4)")
                db.execSQL("UPDATE `categories` SET `syncId` = 'cat-' || lower(hex(randomblob(16))) WHERE `syncId` = ''")
                db.execSQL("UPDATE `categories` SET `updatedAt` = `createdAt` WHERE `updatedAt` = 0")

                db.execSQL("ALTER TABLE `reels` ADD COLUMN `syncId` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `reels` ADD COLUMN `updatedAt` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE `reels` SET `syncId` = 'reel-' || lower(hex(randomblob(16))) WHERE `syncId` = ''")
                db.execSQL("UPDATE `reels` SET `updatedAt` = `createdAt` WHERE `updatedAt` = 0")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `deleted_items` (
                        `key` TEXT NOT NULL,
                        `entityType` TEXT NOT NULL,
                        `syncId` TEXT NOT NULL,
                        `legacyKey` TEXT,
                        `deletedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`key`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_deleted_items_entityType_legacyKey` ON `deleted_items` (`entityType`, `legacyKey`)")
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `reels` ADD COLUMN `recurrenceRuleJson` TEXT")
                db.execSQL("ALTER TABLE `reels` ADD COLUMN `startAnchorAt` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `reels` ADD COLUMN `startZoneId` TEXT")
                db.execSQL("ALTER TABLE `reels` ADD COLUMN `lastOccurrenceAt` INTEGER NOT NULL DEFAULT 0")
                // Backfill anchor from existing nextTriggerAt where available so existing reminders keep their exact schedule anchor.
                db.execSQL("UPDATE `reels` SET `startAnchorAt` = `nextTriggerAt` WHERE `startAnchorAt` = 0 AND `nextTriggerAt` > 0")
            }
        }

        /**
         * Seeds initial default categories synchronously on FIRST database creation only.
         * Never call this from onOpen() — deleted default collections must stay deleted.
         */
        fun seedDefaultCategories(db: SupportSQLiteDatabase) {
            Category.DEFAULT_CATEGORIES.forEach { cat ->
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `categories`
                    (`id`, `name`, `gradientStart`, `gradientEnd`, `isDefault`, `createdAt`, `syncId`, `updatedAt`)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                    """.trimIndent(),
                    arrayOf<Any>(
                        cat.id,
                        cat.name,
                        cat.gradientStart,
                        cat.gradientEnd,
                        if (cat.isDefault) 1 else 0,
                        cat.createdAt,
                        cat.syncId,
                        cat.updatedAt
                    )
                )
            }
        }

        fun getInstance(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "reelreminder.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7)
                    .addCallback(object : RoomDatabase.Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            super.onCreate(db)
                            seedDefaultCategories(db)
                        }
                    })
                    .build()
                    .also { instance = it }
            }
    }
}
