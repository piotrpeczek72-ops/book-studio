package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        BookEntity::class,
        ChapterEntity::class,
        SceneEntity::class,
        BibleEntryEntity::class,
        TimelineEventEntity::class,
        SnapshotEntity::class,
        MarginCommentEntity::class,
        PlotThreadEntity::class,
        MatrixCellEntity::class,
        ActivityLogEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class BookDatabase : RoomDatabase() {
    abstract fun bookDao(): BookDao

    companion object {
        @Volatile
        private var INSTANCE: BookDatabase? = null

        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `books` (
                        `id` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `subtitle` TEXT NOT NULL,
                        `author` TEXT NOT NULL,
                        `genre` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `coverColorHex` INTEGER NOT NULL,
                        `wordGoal` INTEGER NOT NULL,
                        `dailyWordGoal` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )

                db.execSQL("ALTER TABLE `chapters` ADD COLUMN `bookId` TEXT NOT NULL DEFAULT '$LEGACY_BOOK_ID'")
                db.execSQL("ALTER TABLE `bible_entries` ADD COLUMN `bookId` TEXT NOT NULL DEFAULT '$LEGACY_BOOK_ID'")
                db.execSQL("ALTER TABLE `timeline_events` ADD COLUMN `bookId` TEXT NOT NULL DEFAULT '$LEGACY_BOOK_ID'")

                val hasChapters = queryCount(db, "SELECT COUNT(*) FROM `chapters`") > 0
                val hasBible = queryCount(db, "SELECT COUNT(*) FROM `bible_entries`") > 0
                val hasTimeline = queryCount(db, "SELECT COUNT(*) FROM `timeline_events`") > 0
                if (hasChapters || hasBible || hasTimeline) {
                    val now = System.currentTimeMillis()
                    db.execSQL(
                        """
                        INSERT OR IGNORE INTO `books` (
                            `id`, `title`, `subtitle`, `author`, `genre`, `status`,
                            `coverColorHex`, `wordGoal`, `dailyWordGoal`, `createdAt`, `updatedAt`
                        ) VALUES (
                            '$LEGACY_BOOK_ID', 'Moja książka', '', '', '', 'in_progress',
                            ${0xFF8C4C1CL}, 50000, 500, $now, $now
                        )
                        """.trimIndent()
                    )
                }
            }

            private fun queryCount(db: SupportSQLiteDatabase, sql: String): Long {
                db.query(sql).use { cursor ->
                    return if (cursor.moveToFirst()) cursor.getLong(0) else 0L
                }
            }
        }

        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Preserve ALL existing chapters, scenes, books, bible entries, and timeline events
                db.execSQL("ALTER TABLE `chapters` ADD COLUMN `povCharacterId` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `scenes` ADD COLUMN `povCharacterId` TEXT NOT NULL DEFAULT ''")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `snapshots` (
                        `id` TEXT NOT NULL,
                        `bookId` TEXT NOT NULL,
                        `scopeType` TEXT NOT NULL,
                        `targetId` TEXT NOT NULL,
                        `targetTitle` TEXT NOT NULL,
                        `note` TEXT NOT NULL,
                        `payloadJson` TEXT NOT NULL,
                        `wordCount` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_snapshots_bookId` ON `snapshots` (`bookId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_snapshots_targetId` ON `snapshots` (`targetId`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `margin_comments` (
                        `id` TEXT NOT NULL,
                        `bookId` TEXT NOT NULL,
                        `sceneId` TEXT NOT NULL,
                        `anchorQuote` TEXT NOT NULL,
                        `text` TEXT NOT NULL,
                        `resolved` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_margin_comments_bookId` ON `margin_comments` (`bookId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_margin_comments_sceneId` ON `margin_comments` (`sceneId`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `plot_threads` (
                        `id` TEXT NOT NULL,
                        `bookId` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `colorHex` INTEGER NOT NULL,
                        `orderIndex` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_plot_threads_bookId` ON `plot_threads` (`bookId`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `matrix_cells` (
                        `bookId` TEXT NOT NULL,
                        `chapterId` TEXT NOT NULL,
                        `rowKey` TEXT NOT NULL,
                        `intensity` INTEGER NOT NULL,
                        `note` TEXT NOT NULL,
                        PRIMARY KEY(`chapterId`, `rowKey`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_matrix_cells_bookId` ON `matrix_cells` (`bookId`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `activity_logs` (
                        `dateKey` TEXT NOT NULL,
                        `wordsAdded` INTEGER NOT NULL,
                        `snapshotsCount` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`dateKey`)
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): BookDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    BookDatabase::class.java,
                    "book_studio_offline.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
