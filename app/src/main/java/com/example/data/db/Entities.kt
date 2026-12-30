package com.example.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "books")
data class BookEntity(
    @PrimaryKey val id: String,
    val title: String,
    val subtitle: String = "",
    val author: String = "",
    val genre: String = "",
    val status: String = "draft",
    val coverColorHex: Long = 0xFF8C4C1CL,
    val wordGoal: Int = 50000,
    val dailyWordGoal: Int = 500,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "chapters")
data class ChapterEntity(
    @PrimaryKey val id: String,
    val title: String,
    val summary: String = "",
    val orderIndex: Int = 0,
    @ColumnInfo(defaultValue = "legacy-book")
    val bookId: String = LEGACY_BOOK_ID,
    @ColumnInfo(defaultValue = "")
    val povCharacterId: String = ""
)

@Entity(
    tableName = "scenes",
    foreignKeys = [
        ForeignKey(
            entity = ChapterEntity::class,
            parentColumns = ["id"],
            childColumns = ["chapterId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("chapterId")]
)
data class SceneEntity(
    @PrimaryKey val id: String,
    val chapterId: String,
    val title: String,
    val beat: String = "",
    val status: String = "draft",
    val wordGoal: Int = 500,
    val content: String = "",
    val notes: String = "",
    val orderIndex: Int = 0,
    val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(defaultValue = "")
    val povCharacterId: String = ""
)

@Entity(tableName = "bible_entries")
data class BibleEntryEntity(
    @PrimaryKey val id: String,
    val name: String,
    val category: String,
    val tagsCsv: String = "",
    val description: String = "",
    val linkedChapterIdsCsv: String = "",
    val currentState: String = "",
    val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(defaultValue = "legacy-book")
    val bookId: String = LEGACY_BOOK_ID
) {
    fun tagsList(): List<String> =
        tagsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }

    fun linkedChapterIds(): List<String> =
        linkedChapterIdsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }
}

@Entity(tableName = "timeline_events")
data class TimelineEventEntity(
    @PrimaryKey val id: String,
    val dateLabel: String,
    val title: String,
    val description: String = "",
    val linkedChapterId: String? = null,
    val orderIndex: Int = 0,
    @ColumnInfo(defaultValue = "legacy-book")
    val bookId: String = LEGACY_BOOK_ID
)

@Entity(
    tableName = "snapshots",
    indices = [Index("bookId"), Index("targetId")]
)
data class SnapshotEntity(
    @PrimaryKey val id: String,
    val bookId: String,
    val scopeType: String, // "scene" or "chapter"
    val targetId: String,
    val targetTitle: String,
    val note: String = "",
    val payloadJson: String,
    val wordCount: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "margin_comments",
    indices = [Index("bookId"), Index("sceneId")]
)
data class MarginCommentEntity(
    @PrimaryKey val id: String,
    val bookId: String,
    val sceneId: String,
    val anchorQuote: String = "",
    val text: String,
    val resolved: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "plot_threads",
    indices = [Index("bookId")]
)
data class PlotThreadEntity(
    @PrimaryKey val id: String,
    val bookId: String,
    val name: String,
    val colorHex: Long = 0xFFD9A04AL,
    val orderIndex: Int = 0
)

@Entity(
    tableName = "matrix_cells",
    primaryKeys = ["chapterId", "rowKey"],
    indices = [Index("bookId")]
)
data class MatrixCellEntity(
    val bookId: String,
    val chapterId: String,
    val rowKey: String, // "thread:<id>" or "char:<bibleId>"
    val intensity: Int = 0, // 0=none, 1=mention, 2=subplot, 3=main
    val note: String = ""
)

@Entity(tableName = "activity_logs")
data class ActivityLogEntity(
    @PrimaryKey val dateKey: String, // yyyy-MM-dd
    val wordsAdded: Int = 0,
    val snapshotsCount: Int = 0,
    val updatedAt: Long = System.currentTimeMillis()
)

const val LEGACY_BOOK_ID = "legacy-book"
