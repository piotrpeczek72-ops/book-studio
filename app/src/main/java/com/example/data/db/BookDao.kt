package com.example.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface BookDao {
    // Books
    @Query("SELECT * FROM books ORDER BY updatedAt DESC, title COLLATE NOCASE ASC")
    fun observeBooks(): Flow<List<BookEntity>>

    @Query("SELECT * FROM books WHERE id = :id LIMIT 1")
    suspend fun getBookById(id: String): BookEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBook(book: BookEntity)

    @Update
    suspend fun updateBook(book: BookEntity)

    @Query("DELETE FROM books WHERE id = :id")
    suspend fun deleteBookById(id: String)

    // Chapters / Scenes / Bible / Timeline
    @Query("SELECT * FROM chapters ORDER BY orderIndex ASC, id ASC")
    fun observeAllChapters(): Flow<List<ChapterEntity>>

    @Query("SELECT * FROM scenes ORDER BY chapterId ASC, orderIndex ASC, id ASC")
    fun observeAllScenes(): Flow<List<SceneEntity>>

    @Query("SELECT * FROM bible_entries ORDER BY category ASC, name COLLATE NOCASE ASC")
    fun observeAllBibleEntries(): Flow<List<BibleEntryEntity>>

    @Query("SELECT * FROM timeline_events ORDER BY orderIndex ASC, id ASC")
    fun observeAllTimelineEvents(): Flow<List<TimelineEventEntity>>

    // Snapshots
    @Query("SELECT * FROM snapshots ORDER BY createdAt DESC")
    fun observeAllSnapshots(): Flow<List<SnapshotEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSnapshot(snapshot: SnapshotEntity)

    @Query("DELETE FROM snapshots WHERE id = :id")
    suspend fun deleteSnapshotById(id: String)

    @Query("DELETE FROM snapshots WHERE bookId = :bookId")
    suspend fun deleteSnapshotsForBook(bookId: String)

    @Query("DELETE FROM snapshots")
    suspend fun clearSnapshots()

    // Margin Comments
    @Query("SELECT * FROM margin_comments ORDER BY resolved ASC, createdAt DESC")
    fun observeAllMarginComments(): Flow<List<MarginCommentEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMarginComment(comment: MarginCommentEntity)

    @Update
    suspend fun updateMarginComment(comment: MarginCommentEntity)

    @Query("DELETE FROM margin_comments WHERE id = :id")
    suspend fun deleteMarginCommentById(id: String)

    @Query("DELETE FROM margin_comments WHERE sceneId = :sceneId")
    suspend fun deleteMarginCommentsForScene(sceneId: String)

    @Query("DELETE FROM margin_comments WHERE bookId = :bookId")
    suspend fun deleteMarginCommentsForBook(bookId: String)

    @Query("DELETE FROM margin_comments")
    suspend fun clearMarginComments()

    // Plot Threads & Matrix Cells
    @Query("SELECT * FROM plot_threads ORDER BY orderIndex ASC, name COLLATE NOCASE ASC")
    fun observeAllPlotThreads(): Flow<List<PlotThreadEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlotThread(thread: PlotThreadEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlotThreads(threads: List<PlotThreadEntity>)

    @Query("DELETE FROM plot_threads WHERE id = :id")
    suspend fun deletePlotThreadById(id: String)

    @Query("DELETE FROM plot_threads WHERE bookId = :bookId")
    suspend fun deletePlotThreadsForBook(bookId: String)

    @Query("DELETE FROM plot_threads")
    suspend fun clearPlotThreads()

    @Query("SELECT * FROM matrix_cells")
    fun observeAllMatrixCells(): Flow<List<MatrixCellEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMatrixCell(cell: MatrixCellEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMatrixCells(cells: List<MatrixCellEntity>)

    @Query("DELETE FROM matrix_cells WHERE chapterId = :chapterId AND rowKey = :rowKey")
    suspend fun deleteMatrixCell(chapterId: String, rowKey: String)

    @Query("DELETE FROM matrix_cells WHERE rowKey = :rowKey")
    suspend fun deleteMatrixCellsForRow(rowKey: String)

    @Query("DELETE FROM matrix_cells WHERE chapterId = :chapterId")
    suspend fun deleteMatrixCellsForChapter(chapterId: String)

    @Query("DELETE FROM matrix_cells WHERE bookId = :bookId")
    suspend fun deleteMatrixCellsForBook(bookId: String)

    @Query("DELETE FROM matrix_cells")
    suspend fun clearMatrixCells()

    // Activity Logs
    @Query("SELECT * FROM activity_logs ORDER BY dateKey DESC LIMIT 60")
    fun observeActivityLogs(): Flow<List<ActivityLogEntity>>

    @Query("SELECT * FROM activity_logs WHERE dateKey = :dateKey LIMIT 1")
    suspend fun getActivityLog(dateKey: String): ActivityLogEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertActivityLog(log: ActivityLogEntity)

    @Query("DELETE FROM activity_logs")
    suspend fun clearActivityLogs()

    // Existing CRUD
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChapter(chapter: ChapterEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChapters(chapters: List<ChapterEntity>)

    @Update
    suspend fun updateChapter(chapter: ChapterEntity)

    @Update
    suspend fun updateChapters(chapters: List<ChapterEntity>)

    @Query("DELETE FROM chapters WHERE id = :id")
    suspend fun deleteChapterById(id: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertScene(scene: SceneEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertScenes(scenes: List<SceneEntity>)

    @Update
    suspend fun updateScene(scene: SceneEntity)

    @Update
    suspend fun updateScenes(scenes: List<SceneEntity>)

    @Query("DELETE FROM scenes WHERE id = :id")
    suspend fun deleteSceneById(id: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBibleEntry(entry: BibleEntryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBibleEntries(entries: List<BibleEntryEntity>)

    @Query("DELETE FROM bible_entries WHERE id = :id")
    suspend fun deleteBibleEntryById(id: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTimelineEvent(event: TimelineEventEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTimelineEvents(events: List<TimelineEventEntity>)

    @Update
    suspend fun updateTimelineEvents(events: List<TimelineEventEntity>)

    @Query("DELETE FROM timeline_events WHERE id = :id")
    suspend fun deleteTimelineEventById(id: String)

    @Query("DELETE FROM timeline_events WHERE bookId = :bookId")
    suspend fun deleteTimelineForBook(bookId: String)

    @Query("DELETE FROM bible_entries WHERE bookId = :bookId")
    suspend fun deleteBibleForBook(bookId: String)

    @Query("DELETE FROM chapters WHERE bookId = :bookId")
    suspend fun deleteChaptersForBook(bookId: String)

    @Query("DELETE FROM timeline_events")
    suspend fun clearTimelineEvents()

    @Query("DELETE FROM bible_entries")
    suspend fun clearBibleEntries()

    @Query("DELETE FROM scenes")
    suspend fun clearScenes()

    @Query("DELETE FROM chapters")
    suspend fun clearChapters()

    @Query("DELETE FROM books")
    suspend fun clearBooks()

    @Transaction
    suspend fun insertWholeBook(
        book: BookEntity,
        chapters: List<ChapterEntity>,
        scenes: List<SceneEntity>,
        bibleEntries: List<BibleEntryEntity>,
        timelineEvents: List<TimelineEventEntity>
    ) {
        insertBook(book)
        if (chapters.isNotEmpty()) insertChapters(chapters)
        if (scenes.isNotEmpty()) insertScenes(scenes)
        if (bibleEntries.isNotEmpty()) insertBibleEntries(bibleEntries)
        if (timelineEvents.isNotEmpty()) insertTimelineEvents(timelineEvents)
    }

    @Transaction
    suspend fun deleteWholeBook(bookId: String) {
        deleteSnapshotsForBook(bookId)
        deleteMarginCommentsForBook(bookId)
        deleteMatrixCellsForBook(bookId)
        deletePlotThreadsForBook(bookId)
        deleteTimelineForBook(bookId)
        deleteBibleForBook(bookId)
        deleteChaptersForBook(bookId) // cascades to scenes
        deleteBookById(bookId)
    }

    @Transaction
    suspend fun clearAllTables() {
        clearSnapshots()
        clearMarginComments()
        clearMatrixCells()
        clearPlotThreads()
        clearActivityLogs()
        clearTimelineEvents()
        clearBibleEntries()
        clearScenes()
        clearChapters()
        clearBooks()
    }
}
