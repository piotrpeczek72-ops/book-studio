package com.example.data

import com.example.data.db.ActivityLogEntity
import com.example.data.db.BibleEntryEntity
import com.example.data.db.BookDao
import com.example.data.db.BookEntity
import com.example.data.db.ChapterEntity
import com.example.data.db.LEGACY_BOOK_ID
import com.example.data.db.MarginCommentEntity
import com.example.data.db.MatrixCellEntity
import com.example.data.db.PlotThreadEntity
import com.example.data.db.SceneEntity
import com.example.data.db.SnapshotEntity
import com.example.data.db.TimelineEventEntity
import com.example.data.prefs.StudioPreferences
import com.example.data.prefs.StudioSettings
import com.example.data.prefs.todayDateKey
import com.example.ui.theme.StudioThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import java.util.UUID

class BookRepository(
    private val dao: BookDao,
    private val prefs: StudioPreferences
) {
    val books: Flow<List<BookEntity>> = dao.observeBooks()
    val allChapters: Flow<List<ChapterEntity>> = dao.observeAllChapters()
    val allScenes: Flow<List<SceneEntity>> = dao.observeAllScenes()
    val allBibleEntries: Flow<List<BibleEntryEntity>> = dao.observeAllBibleEntries()
    val allTimelineEvents: Flow<List<TimelineEventEntity>> = dao.observeAllTimelineEvents()
    val allSnapshots: Flow<List<SnapshotEntity>> = dao.observeAllSnapshots()
    val allMarginComments: Flow<List<MarginCommentEntity>> = dao.observeAllMarginComments()
    val allPlotThreads: Flow<List<PlotThreadEntity>> = dao.observeAllPlotThreads()
    val allMatrixCells: Flow<List<MatrixCellEntity>> = dao.observeAllMatrixCells()
    val activityLogs: Flow<List<ActivityLogEntity>> = dao.observeActivityLogs()
    val settings: Flow<StudioSettings> = prefs.settings

    /**
     * Losslessly promotes any legacy v1 DataStore metadata onto the migrated 'legacy-book' row
     * created by Room MIGRATION_1_2. Never deletes or overwrites chapters/scenes/bible/timeline.
     */
    suspend fun migrateLegacyBookMetaIfNeeded() {
        val currentSettings = prefs.settings.first()
        if (currentSettings.legacyMetaMigrated) return

        val legacyBook = dao.getBookById(LEGACY_BOOK_ID)
        if (legacyBook != null) {
            val updated = legacyBook.copy(
                title = currentSettings.bookTitle.ifBlank { legacyBook.title },
                author = currentSettings.bookAuthor.ifBlank { legacyBook.author },
                wordGoal = currentSettings.bookWordGoal.coerceAtLeast(100),
                dailyWordGoal = currentSettings.dailyWordGoal.coerceAtLeast(50)
            )
            dao.updateBook(updated)
            if (currentSettings.activeBookId == null) {
                prefs.setActiveBookId(LEGACY_BOOK_ID)
            }
        }
        prefs.markLegacyMetaMigrated()
    }

    suspend fun clearAllData() {
        dao.clearAllTables()
        prefs.clearBookData()
    }

    suspend fun createBook(
        title: String,
        subtitle: String,
        author: String,
        genre: String,
        status: String,
        coverColorHex: Long,
        wordGoal: Int,
        dailyWordGoal: Int
    ): BookEntity {
        val now = System.currentTimeMillis()
        val book = BookEntity(
            id = "bk-${UUID.randomUUID().toString().take(8)}",
            title = title.trim().ifEmpty { "Nowa książka" },
            subtitle = subtitle.trim(),
            author = author.trim(),
            genre = genre.trim(),
            status = status,
            coverColorHex = coverColorHex,
            wordGoal = wordGoal.coerceAtLeast(100),
            dailyWordGoal = dailyWordGoal.coerceAtLeast(50),
            createdAt = now,
            updatedAt = now
        )
        dao.insertBook(book)
        prefs.setActiveBookId(book.id)
        prefs.touchLastSaved()
        return book
    }

    suspend fun updateBook(book: BookEntity) {
        dao.updateBook(book.copy(updatedAt = System.currentTimeMillis()))
        prefs.touchLastSaved()
    }

    suspend fun touchBookUpdated(bookId: String) {
        val book = dao.getBookById(bookId) ?: return
        dao.updateBook(book.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun deleteBook(bookId: String) {
        dao.deleteWholeBook(bookId)
        val current = prefs.settings.first().activeBookId
        if (current == bookId) {
            prefs.setActiveBookId(null)
        }
        prefs.touchLastSaved()
    }

    suspend fun duplicateBook(
        source: BookEntity,
        sourceChapters: List<ChapterEntity>,
        sourceScenes: List<SceneEntity>,
        sourceBible: List<BibleEntryEntity>,
        sourceTimeline: List<TimelineEventEntity>
    ): BookEntity {
        val now = System.currentTimeMillis()
        val newBookId = "bk-${UUID.randomUUID().toString().take(8)}"
        val bookCopy = source.copy(
            id = newBookId,
            title = "${source.title} (kopia)",
            createdAt = now,
            updatedAt = now
        )

        val chapterIdMap = mutableMapOf<String, String>()
        val chaptersCopy = sourceChapters.sortedBy { it.orderIndex }.mapIndexed { idx, ch ->
            val newId = "ch-${UUID.randomUUID().toString().take(8)}"
            chapterIdMap[ch.id] = newId
            ch.copy(id = newId, orderIndex = idx, bookId = newBookId)
        }

        val scenesCopy = sourceScenes.mapNotNull { sc ->
            val mappedCh = chapterIdMap[sc.chapterId] ?: return@mapNotNull null
            sc.copy(
                id = "sc-${UUID.randomUUID().toString().take(8)}",
                chapterId = mappedCh,
                updatedAt = now
            )
        }

        val bibleCopy = sourceBible.map { entry ->
            val remappedLinks = entry.linkedChapterIds()
                .mapNotNull { chapterIdMap[it] }
                .joinToString(", ")
            entry.copy(
                id = "bib-${UUID.randomUUID().toString().take(8)}",
                linkedChapterIdsCsv = remappedLinks,
                updatedAt = now,
                bookId = newBookId
            )
        }

        val timelineCopy = sourceTimeline.sortedBy { it.orderIndex }.mapIndexed { idx, ev ->
            ev.copy(
                id = "tl-${UUID.randomUUID().toString().take(8)}",
                linkedChapterId = ev.linkedChapterId?.let { chapterIdMap[it] },
                orderIndex = idx,
                bookId = newBookId
            )
        }

        dao.insertWholeBook(
            book = bookCopy,
            chapters = chaptersCopy,
            scenes = scenesCopy,
            bibleEntries = bibleCopy,
            timelineEvents = timelineCopy
        )
        prefs.touchLastSaved()
        return bookCopy
    }

    /**
     * Imports a validated JSON backup safely as a brand-new book on the bookshelf
     * with remapped IDs so existing books are never overwritten or deleted.
     */
    suspend fun importBackupAsNewBook(payload: BookBackupPayload): BookEntity {
        val now = System.currentTimeMillis()
        val newBookId = "bk-${UUID.randomUUID().toString().take(8)}"
        val book = BookEntity(
            id = newBookId,
            title = payload.bookTitle,
            subtitle = payload.bookSubtitle,
            author = payload.bookAuthor,
            genre = payload.bookGenre,
            status = payload.bookStatus,
            coverColorHex = payload.coverColorHex,
            wordGoal = payload.bookWordGoal,
            dailyWordGoal = payload.dailyWordGoal,
            createdAt = now,
            updatedAt = now
        )

        val chapterIdMap = mutableMapOf<String, String>()
        val chapters = payload.chapters.sortedBy { it.orderIndex }.mapIndexed { idx, ch ->
            val newId = "ch-${UUID.randomUUID().toString().take(8)}"
            chapterIdMap[ch.id] = newId
            ch.copy(id = newId, orderIndex = idx, bookId = newBookId)
        }

        val scenes = payload.scenes.mapNotNull { sc ->
            val mappedCh = chapterIdMap[sc.chapterId] ?: return@mapNotNull null
            sc.copy(
                id = "sc-${UUID.randomUUID().toString().take(8)}",
                chapterId = mappedCh,
                updatedAt = now
            )
        }

        val bibleEntries = payload.bibleEntries.map { entry ->
            val remappedLinks = entry.linkedChapterIds()
                .mapNotNull { chapterIdMap[it] }
                .joinToString(", ")
            entry.copy(
                id = "bib-${UUID.randomUUID().toString().take(8)}",
                linkedChapterIdsCsv = remappedLinks,
                updatedAt = now,
                bookId = newBookId
            )
        }

        val timelineEvents = payload.timelineEvents.sortedBy { it.orderIndex }.mapIndexed { idx, ev ->
            ev.copy(
                id = "tl-${UUID.randomUUID().toString().take(8)}",
                linkedChapterId = ev.linkedChapterId?.let { chapterIdMap[it] },
                orderIndex = idx,
                bookId = newBookId
            )
        }

        dao.insertWholeBook(
            book = book,
            chapters = chapters,
            scenes = scenes,
            bibleEntries = bibleEntries,
            timelineEvents = timelineEvents
        )
        prefs.setActiveBookId(newBookId)
        prefs.touchLastSaved()
        return book
    }

    suspend fun setActiveBookId(bookId: String?) = prefs.setActiveBookId(bookId)

    suspend fun setThemeMode(mode: StudioThemeMode) = prefs.setThemeMode(mode)

    suspend fun setEditorFontSize(sizeSp: Float) = prefs.setEditorFontSize(sizeSp)

    suspend fun resetDailyWords() = prefs.resetDailyWords()

    suspend fun addChapter(bookId: String, title: String, summary: String, orderIndex: Int): ChapterEntity {
        val chapter = ChapterEntity(
            id = "ch-${UUID.randomUUID().toString().take(8)}",
            title = title.trim().ifEmpty { "Nowy rozdział" },
            summary = summary.trim(),
            orderIndex = orderIndex,
            bookId = bookId
        )
        dao.insertChapter(chapter)
        touchBookUpdated(bookId)
        prefs.touchLastSaved()
        return chapter
    }

    suspend fun updateChapter(chapter: ChapterEntity) {
        dao.updateChapter(chapter)
        touchBookUpdated(chapter.bookId)
        prefs.touchLastSaved()
    }

    suspend fun reorderChapters(ordered: List<ChapterEntity>) {
        val reindexed = ordered.mapIndexed { index, ch -> ch.copy(orderIndex = index) }
        dao.updateChapters(reindexed)
        ordered.firstOrNull()?.bookId?.let { touchBookUpdated(it) }
        prefs.touchLastSaved()
    }

    suspend fun deleteChapter(chapterId: String) {
        dao.deleteChapterById(chapterId)
        prefs.touchLastSaved()
    }

    suspend fun duplicateChapter(chapter: ChapterEntity, chapterScenes: List<SceneEntity>, nextOrder: Int) {
        val newChapterId = "ch-${UUID.randomUUID().toString().take(8)}"
        val copyChapter = chapter.copy(
            id = newChapterId,
            title = "${chapter.title} (kopia)",
            orderIndex = nextOrder,
            bookId = chapter.bookId
        )
        val copyScenes = chapterScenes.sortedBy { it.orderIndex }.mapIndexed { idx, scene ->
            scene.copy(
                id = "sc-${UUID.randomUUID().toString().take(8)}",
                chapterId = newChapterId,
                orderIndex = idx,
                updatedAt = System.currentTimeMillis()
            )
        }
        dao.insertChapter(copyChapter)
        if (copyScenes.isNotEmpty()) dao.insertScenes(copyScenes)
        touchBookUpdated(chapter.bookId)
        prefs.touchLastSaved()
    }

    suspend fun addScene(
        chapterId: String,
        title: String,
        beat: String,
        status: String,
        wordGoal: Int,
        orderIndex: Int
    ): SceneEntity {
        val scene = SceneEntity(
            id = "sc-${UUID.randomUUID().toString().take(8)}",
            chapterId = chapterId,
            title = title.trim().ifEmpty { "Nowa podczęść" },
            beat = beat.trim(),
            status = status,
            wordGoal = wordGoal.coerceAtLeast(50),
            content = "",
            notes = "",
            orderIndex = orderIndex,
            updatedAt = System.currentTimeMillis()
        )
        dao.insertScene(scene)
        prefs.touchLastSaved()
        return scene
    }

    suspend fun updateScene(scene: SceneEntity, wordDelta: Int = 0) {
        dao.updateScene(scene.copy(updatedAt = System.currentTimeMillis()))
        if (wordDelta != 0) {
            prefs.recordWordsDelta(wordDelta)
            if (wordDelta > 0) recordWordActivity(wordDelta)
        } else {
            prefs.touchLastSaved()
        }
    }

    private suspend fun recordWordActivity(wordsAdded: Int) {
        if (wordsAdded <= 0) return
        val today = todayDateKey()
        val existing = dao.getActivityLog(today)
        dao.insertActivityLog(
            ActivityLogEntity(
                dateKey = today,
                wordsAdded = (existing?.wordsAdded ?: 0) + wordsAdded,
                snapshotsCount = existing?.snapshotsCount ?: 0,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    private suspend fun recordSnapshotActivity() {
        val today = todayDateKey()
        val existing = dao.getActivityLog(today)
        dao.insertActivityLog(
            ActivityLogEntity(
                dateKey = today,
                wordsAdded = existing?.wordsAdded ?: 0,
                snapshotsCount = (existing?.snapshotsCount ?: 0) + 1,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun updateScenesBatch(scenes: List<SceneEntity>) {
        if (scenes.isEmpty()) return
        dao.updateScenes(scenes.map { it.copy(updatedAt = System.currentTimeMillis()) })
        prefs.touchLastSaved()
    }

    suspend fun reorderScenes(ordered: List<SceneEntity>) {
        val reindexed = ordered.mapIndexed { index, sc -> sc.copy(orderIndex = index) }
        dao.updateScenes(reindexed)
        prefs.touchLastSaved()
    }

    suspend fun duplicateScene(scene: SceneEntity, nextOrder: Int): SceneEntity {
        val copy = scene.copy(
            id = "sc-${UUID.randomUUID().toString().take(8)}",
            title = "${scene.title} (kopia)",
            orderIndex = nextOrder,
            updatedAt = System.currentTimeMillis()
        )
        dao.insertScene(copy)
        prefs.touchLastSaved()
        return copy
    }

    suspend fun deleteScene(sceneId: String) {
        dao.deleteSceneById(sceneId)
        prefs.touchLastSaved()
    }

    suspend fun saveBibleEntry(entry: BibleEntryEntity) {
        val normalized = if (entry.id.isBlank()) {
            entry.copy(id = "bib-${UUID.randomUUID().toString().take(8)}", updatedAt = System.currentTimeMillis())
        } else {
            entry.copy(updatedAt = System.currentTimeMillis())
        }
        dao.insertBibleEntry(normalized)
        touchBookUpdated(normalized.bookId)
        prefs.touchLastSaved()
    }

    suspend fun deleteBibleEntry(id: String) {
        dao.deleteBibleEntryById(id)
        prefs.touchLastSaved()
    }

    suspend fun saveTimelineEvent(event: TimelineEventEntity) {
        val normalized = if (event.id.isBlank()) {
            event.copy(id = "tl-${UUID.randomUUID().toString().take(8)}")
        } else {
            event
        }
        dao.insertTimelineEvent(normalized)
        touchBookUpdated(normalized.bookId)
        prefs.touchLastSaved()
    }

    suspend fun reorderTimelineEvents(ordered: List<TimelineEventEntity>) {
        dao.updateTimelineEvents(ordered.mapIndexed { index, e -> e.copy(orderIndex = index) })
        prefs.touchLastSaved()
    }

    suspend fun deleteTimelineEvent(id: String) {
        dao.deleteTimelineEventById(id)
        prefs.touchLastSaved()
    }

    // Snapshots (Versioning)
    suspend fun saveSnapshot(
        bookId: String,
        scopeType: String,
        targetId: String,
        targetTitle: String,
        note: String,
        payloadJson: String,
        wordCount: Int
    ): SnapshotEntity {
        val snap = SnapshotEntity(
            id = "sn-${UUID.randomUUID().toString().take(8)}",
            bookId = bookId,
            scopeType = scopeType,
            targetId = targetId,
            targetTitle = targetTitle,
            note = note.trim(),
            payloadJson = payloadJson,
            wordCount = wordCount,
            createdAt = System.currentTimeMillis()
        )
        dao.insertSnapshot(snap)
        recordSnapshotActivity()
        prefs.touchLastSaved()
        return snap
    }

    suspend fun deleteSnapshot(id: String) {
        dao.deleteSnapshotById(id)
        prefs.touchLastSaved()
    }

    // Margin Comments
    suspend fun saveMarginComment(comment: MarginCommentEntity): MarginCommentEntity {
        val normalized = if (comment.id.isBlank()) {
            comment.copy(
                id = "mc-${UUID.randomUUID().toString().take(8)}",
                createdAt = System.currentTimeMillis()
            )
        } else comment
        dao.insertMarginComment(normalized)
        prefs.touchLastSaved()
        return normalized
    }

    suspend fun updateMarginComment(comment: MarginCommentEntity) {
        dao.updateMarginComment(comment)
        prefs.touchLastSaved()
    }

    suspend fun deleteMarginComment(id: String) {
        dao.deleteMarginCommentById(id)
        prefs.touchLastSaved()
    }

    // Plot Threads & Matrix Cells
    suspend fun savePlotThread(thread: PlotThreadEntity): PlotThreadEntity {
        val normalized = if (thread.id.isBlank()) {
            thread.copy(id = "pt-${UUID.randomUUID().toString().take(8)}")
        } else thread
        dao.insertPlotThread(normalized)
        prefs.touchLastSaved()
        return normalized
    }

    suspend fun deletePlotThread(id: String) {
        dao.deleteMatrixCellsForRow("thread:$id")
        dao.deletePlotThreadById(id)
        prefs.touchLastSaved()
    }

    suspend fun saveMatrixCell(cell: MatrixCellEntity) {
        if (cell.intensity <= 0 && cell.note.isBlank()) {
            dao.deleteMatrixCell(cell.chapterId, cell.rowKey)
        } else {
            dao.insertMatrixCell(cell)
        }
        prefs.touchLastSaved()
    }
}
