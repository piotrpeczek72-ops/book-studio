package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BookBackupPayload
import com.example.data.BookRepository
import com.example.data.CommaSuggestion
import com.example.data.DiffEngine
import com.example.data.EpubHtmlExporter
import com.example.data.ExportImportManager
import com.example.data.ImportValidationResult
import com.example.data.PolishTypographyFixer
import com.example.data.TextAnalytics
import com.example.data.db.ActivityLogEntity
import com.example.data.db.BibleEntryEntity
import com.example.data.db.BookDatabase
import com.example.data.db.BookEntity
import com.example.data.db.ChapterEntity
import com.example.data.db.MarginCommentEntity
import com.example.data.db.MatrixCellEntity
import com.example.data.db.PlotThreadEntity
import com.example.data.db.SceneEntity
import com.example.data.db.SnapshotEntity
import com.example.data.db.TimelineEventEntity
import com.example.data.model.BookStatus
import com.example.data.model.MainTab
import com.example.data.prefs.StudioPreferences
import com.example.data.prefs.StudioSettings
import com.example.ui.theme.StudioThemeMode
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TimerState(
    val presetMinutes: Int = 25,
    val remainingSeconds: Int = 25 * 60,
    val isRunning: Boolean = false
) {
    val totalSeconds: Int get() = presetMinutes * 60
    val progress: Float get() = if (totalSeconds <= 0) 0f else (1f - remainingSeconds.toFloat() / totalSeconds).coerceIn(0f, 1f)
    fun formatted(): String {
        val m = remainingSeconds / 60
        val s = remainingSeconds % 60
        return "%02d:%02d".format(m, s)
    }
}

data class StudioUiState(
    val isLoaded: Boolean = false,
    val settings: StudioSettings = StudioSettings(),
    val books: List<BookEntity> = emptyList(),
    val activeBook: BookEntity? = null,
    val allChapters: List<ChapterEntity> = emptyList(),
    val allScenes: List<SceneEntity> = emptyList(),
    val allBibleEntries: List<BibleEntryEntity> = emptyList(),
    val allTimelineEvents: List<TimelineEventEntity> = emptyList(),
    // Active-book scoped views
    val chapters: List<ChapterEntity> = emptyList(),
    val scenes: List<SceneEntity> = emptyList(),
    val bibleEntries: List<BibleEntryEntity> = emptyList(),
    val timelineEvents: List<TimelineEventEntity> = emptyList(),
    val snapshots: List<SnapshotEntity> = emptyList(),
    val marginComments: List<MarginCommentEntity> = emptyList(),
    val plotThreads: List<PlotThreadEntity> = emptyList(),
    val matrixCells: List<MatrixCellEntity> = emptyList(),
    val activityLogs: List<ActivityLogEntity> = emptyList(),
    val activeTab: MainTab = MainTab.SHELF,
    val editingSceneId: String? = null,
    val isFocusMode: Boolean = false,
    val activeToolsChapterId: String? = null,
    val collapsedChapterIds: Set<String> = emptySet(),
    val isSaving: Boolean = false,
    val timer: TimerState = TimerState(),
    val pendingImport: BookBackupPayload? = null,
    val importError: String? = null,
    val canUndoTypography: Boolean = false,
    val lastTypographyUndoLabel: String? = null
) {
    fun snapshotsForTarget(scopeType: String, targetId: String): List<SnapshotEntity> =
        snapshots.filter { it.scopeType == scopeType && it.targetId == targetId }
            .sortedByDescending { it.createdAt }

    fun commentsForScene(sceneId: String): List<MarginCommentEntity> =
        marginComments.filter { it.sceneId == sceneId }
            .sortedWith(compareBy<MarginCommentEntity> { it.resolved }.thenByDescending { it.createdAt })

    fun openCommentsCountForScene(sceneId: String): Int =
        marginComments.count { it.sceneId == sceneId && !it.resolved }

    val activeScene: SceneEntity?
        get() = editingSceneId?.let { id -> scenes.firstOrNull { it.id == id } }

    fun scenesForChapter(chapterId: String): List<SceneEntity> =
        scenes.filter { it.chapterId == chapterId }.sortedBy { it.orderIndex }

    fun chaptersCountForBook(bookId: String): Int =
        allChapters.count { it.bookId == bookId }

    fun wordsCountForBook(bookId: String): Int {
        val chIds = allChapters.filter { it.bookId == bookId }.mapTo(mutableSetOf()) { it.id }
        return allScenes.filter { it.chapterId in chIds }.sumOf { TextAnalytics.countWords(it.content) }
    }

    val totalBookWords: Int
        get() = scenes.sumOf { TextAnalytics.countWords(it.content) }

    val totalShelfWords: Int
        get() = allScenes.sumOf { TextAnalytics.countWords(it.content) }

    val activeBookTitle: String
        get() = activeBook?.title ?: settings.bookTitle

    val activeBookWordGoal: Int
        get() = activeBook?.wordGoal ?: settings.bookWordGoal

    val activeDailyWordGoal: Int
        get() = activeBook?.dailyWordGoal ?: settings.dailyWordGoal

    val activeBookAuthor: String
        get() = activeBook?.author ?: settings.bookAuthor
}

class BookStudioViewModel(application: Application) : AndroidViewModel(application) {
    private val repository: BookRepository = BookRepository(
        dao = BookDatabase.getInstance(application).bookDao(),
        prefs = StudioPreferences(application)
    )

    private val _localState = MutableStateFlow(LocalUiControls())
    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private var timerJob: Job? = null
    private var saveJobs = mutableMapOf<String, Job>()

    private data class LocalUiControls(
        val isLoaded: Boolean = false,
        val activeTab: MainTab = MainTab.SHELF,
        val editingSceneId: String? = null,
        val isFocusMode: Boolean = false,
        val activeToolsChapterId: String? = null,
        val collapsedChapterIds: Set<String> = emptySet(),
        val isSaving: Boolean = false,
        val timer: TimerState = TimerState(),
        val pendingImport: BookBackupPayload? = null,
        val importError: String? = null,
        val lastTypographyUndo: Map<String, String>? = null,
        val lastTypographyUndoLabel: String? = null
    )

    private data class DbSnapshot(
        val books: List<BookEntity>,
        val chapters: List<ChapterEntity>,
        val scenes: List<SceneEntity>,
        val bible: List<BibleEntryEntity>,
        val timeline: List<TimelineEventEntity>
    )

    private val dbSnapshotFlow = combine(
        repository.books,
        repository.allChapters,
        repository.allScenes,
        repository.allBibleEntries,
        repository.allTimelineEvents
    ) { books, chapters, scenes, bible, timeline ->
        DbSnapshot(books, chapters, scenes, bible, timeline)
    }

    private data class ExtrasSnapshot(
        val snapshots: List<SnapshotEntity>,
        val marginComments: List<MarginCommentEntity>,
        val plotThreads: List<PlotThreadEntity>,
        val matrixCells: List<MatrixCellEntity>,
        val activityLogs: List<ActivityLogEntity>
    )

    private val extrasFlow = combine(
        repository.allSnapshots,
        repository.allMarginComments,
        repository.allPlotThreads,
        repository.allMatrixCells,
        repository.activityLogs
    ) { snapshots, comments, threads, cells, logs ->
        ExtrasSnapshot(snapshots, comments, threads, cells, logs)
    }

    val uiState: StateFlow<StudioUiState> = combine(
        repository.settings,
        dbSnapshotFlow,
        extrasFlow,
        _localState
    ) { settings, db, extras, local ->
        val activeBook = settings.activeBookId
            ?.let { id -> db.books.firstOrNull { it.id == id } }
            ?: db.books.firstOrNull()

        val activeBookId = activeBook?.id
        val scopedChapters = if (activeBookId == null) emptyList()
        else db.chapters.filter { it.bookId == activeBookId }.sortedBy { it.orderIndex }
        val scopedChapterIds = scopedChapters.mapTo(mutableSetOf()) { it.id }
        val scopedScenes = db.scenes.filter { it.chapterId in scopedChapterIds }
        val scopedBible = if (activeBookId == null) emptyList()
        else db.bible.filter { it.bookId == activeBookId }
        val scopedTimeline = if (activeBookId == null) emptyList()
        else db.timeline.filter { it.bookId == activeBookId }.sortedBy { it.orderIndex }
        val scopedSnapshots = if (activeBookId == null) emptyList()
        else extras.snapshots.filter { it.bookId == activeBookId }
        val scopedComments = if (activeBookId == null) emptyList()
        else extras.marginComments.filter { it.bookId == activeBookId }
        val scopedThreads = if (activeBookId == null) emptyList()
        else extras.plotThreads.filter { it.bookId == activeBookId }.sortedBy { it.orderIndex }
        val scopedCells = if (activeBookId == null) emptyList()
        else extras.matrixCells.filter { it.bookId == activeBookId }

        val validEditingId = local.editingSceneId?.takeIf { id -> scopedScenes.any { it.id == id } }
        val defaultToolsChapter = local.activeToolsChapterId
            ?.takeIf { id -> scopedChapters.any { it.id == id } }
            ?: scopedChapters.firstOrNull()?.id

        StudioUiState(
            isLoaded = local.isLoaded,
            settings = settings,
            books = db.books,
            activeBook = activeBook,
            allChapters = db.chapters,
            allScenes = db.scenes,
            allBibleEntries = db.bible,
            allTimelineEvents = db.timeline,
            chapters = scopedChapters,
            scenes = scopedScenes,
            bibleEntries = scopedBible,
            timelineEvents = scopedTimeline,
            snapshots = scopedSnapshots,
            marginComments = scopedComments,
            plotThreads = scopedThreads,
            matrixCells = scopedCells,
            activityLogs = extras.activityLogs,
            activeTab = local.activeTab,
            editingSceneId = validEditingId,
            isFocusMode = local.isFocusMode && validEditingId != null,
            activeToolsChapterId = defaultToolsChapter,
            collapsedChapterIds = local.collapsedChapterIds,
            isSaving = local.isSaving,
            timer = local.timer,
            pendingImport = local.pendingImport,
            importError = local.importError,
            canUndoTypography = !local.lastTypographyUndo.isNullOrEmpty(),
            lastTypographyUndoLabel = local.lastTypographyUndoLabel
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = StudioUiState()
    )

    init {
        viewModelScope.launch {
            repository.migrateLegacyBookMetaIfNeeded()
            _localState.update { it.copy(isLoaded = true) }
        }
    }

    fun selectTab(tab: MainTab) {
        _localState.update { it.copy(activeTab = tab, isFocusMode = false) }
    }

    fun cycleTheme() {
        val next = uiState.value.settings.themeMode.next()
        viewModelScope.launch { repository.setThemeMode(next) }
    }

    fun setEditorFontSize(sizeSp: Float) {
        viewModelScope.launch { repository.setEditorFontSize(sizeSp) }
    }

    // Bookshelf (Półka) actions
    fun openBook(bookId: String) {
        viewModelScope.launch {
            repository.setActiveBookId(bookId)
            _localState.update {
                it.copy(
                    activeTab = MainTab.CHAPTERS,
                    editingSceneId = null,
                    isFocusMode = false,
                    collapsedChapterIds = emptySet(),
                    lastTypographyUndo = null,
                    lastTypographyUndoLabel = null
                )
            }
        }
    }

    fun createNewBook(
        title: String,
        subtitle: String,
        author: String,
        genre: String,
        status: String,
        coverColorHex: Long,
        wordGoal: Int,
        dailyWordGoal: Int = 500,
        firstChapterTitle: String = ""
    ) {
        viewModelScope.launch {
            val book = repository.createBook(
                title = title,
                subtitle = subtitle,
                author = author,
                genre = genre,
                status = status,
                coverColorHex = coverColorHex,
                wordGoal = wordGoal,
                dailyWordGoal = dailyWordGoal
            )
            if (firstChapterTitle.isNotBlank()) {
                val ch = repository.addChapter(book.id, firstChapterTitle, "", 0)
                repository.addScene(ch.id, "Scena 1: Otwarcie", "", "draft", 500, 0)
            }
            _localState.update {
                it.copy(
                    activeTab = MainTab.CHAPTERS,
                    editingSceneId = null,
                    isFocusMode = false,
                    collapsedChapterIds = emptySet()
                )
            }
            _messages.tryEmit("Utworzono książkę: ${book.title}")
        }
    }

    fun updateBookDetails(book: BookEntity) {
        viewModelScope.launch {
            repository.updateBook(book)
            _messages.tryEmit("Zaktualizowano książkę: ${book.title}")
        }
    }

    fun duplicateBook(book: BookEntity) {
        viewModelScope.launch {
            val st = uiState.value
            val chs = st.allChapters.filter { it.bookId == book.id }
            val chIds = chs.mapTo(mutableSetOf()) { it.id }
            val scs = st.allScenes.filter { it.chapterId in chIds }
            val bib = st.allBibleEntries.filter { it.bookId == book.id }
            val tl = st.allTimelineEvents.filter { it.bookId == book.id }
            val copy = repository.duplicateBook(book, chs, scs, bib, tl)
            _messages.tryEmit("Zduplikowano: ${copy.title}")
        }
    }

    fun deleteBook(bookId: String) {
        viewModelScope.launch {
            repository.deleteBook(bookId)
            if (uiState.value.activeBook?.id == bookId) {
                _localState.update {
                    it.copy(
                        editingSceneId = null,
                        isFocusMode = false,
                        lastTypographyUndo = null,
                        lastTypographyUndoLabel = null
                    )
                }
            }
            _messages.tryEmit("Usunięto książkę z półki")
        }
    }

    fun buildJsonBackupForBook(book: BookEntity): String {
        val st = uiState.value
        val chs = st.allChapters.filter { it.bookId == book.id }
        val chIds = chs.mapTo(mutableSetOf()) { it.id }
        val scs = st.allScenes.filter { it.chapterId in chIds }
        val bib = st.allBibleEntries.filter { it.bookId == book.id }
        val tl = st.allTimelineEvents.filter { it.bookId == book.id }
        return ExportImportManager.buildBackupJson(
            BookBackupPayload(
                schemaVersion = 1,
                bookTitle = book.title,
                bookSubtitle = book.subtitle,
                bookAuthor = book.author,
                bookGenre = book.genre,
                bookStatus = book.status,
                coverColorHex = book.coverColorHex,
                bookWordGoal = book.wordGoal,
                dailyWordGoal = book.dailyWordGoal,
                chapters = chs,
                scenes = scs,
                bibleEntries = bib,
                timelineEvents = tl
            )
        )
    }

    fun toggleChapterCollapsed(chapterId: String) {
        _localState.update { state ->
            val updated = if (chapterId in state.collapsedChapterIds) {
                state.collapsedChapterIds - chapterId
            } else {
                state.collapsedChapterIds + chapterId
            }
            state.copy(collapsedChapterIds = updated)
        }
    }

    fun jumpToChapter(chapterId: String) {
        _localState.update { state ->
            state.copy(
                activeTab = MainTab.CHAPTERS,
                editingSceneId = null,
                isFocusMode = false,
                collapsedChapterIds = state.collapsedChapterIds - chapterId,
                activeToolsChapterId = chapterId
            )
        }
    }

    fun openScene(sceneId: String) {
        val scene = uiState.value.scenes.firstOrNull { it.id == sceneId }
        _localState.update {
            it.copy(
                activeTab = MainTab.CHAPTERS,
                editingSceneId = sceneId,
                activeToolsChapterId = scene?.chapterId ?: it.activeToolsChapterId
            )
        }
    }

    fun closeSceneEditor() {
        _localState.update { it.copy(editingSceneId = null, isFocusMode = false) }
    }

    fun setFocusMode(enabled: Boolean) {
        _localState.update { it.copy(isFocusMode = enabled) }
    }

    fun selectToolsChapter(chapterId: String) {
        _localState.update { it.copy(activeToolsChapterId = chapterId) }
    }

    // Chapters CRUD & Reorder
    fun addChapter(title: String, summary: String) {
        viewModelScope.launch {
            val activeBook = uiState.value.activeBook ?: repository.createBook(
                title = "Nowa książka",
                subtitle = "",
                author = "",
                genre = "",
                status = BookStatus.DRAFT.key,
                coverColorHex = 0xFF8C4C1CL,
                wordGoal = 50000,
                dailyWordGoal = 500
            )
            val nextIdx = uiState.value.chapters.size
            val ch = repository.addChapter(activeBook.id, title, summary, nextIdx)
            repository.addScene(
                chapterId = ch.id,
                title = "Scena 1: Otwarcie",
                beat = "",
                status = "draft",
                wordGoal = 500,
                orderIndex = 0
            )
            _messages.tryEmit("Dodano rozdział: ${ch.title}")
        }
    }

    fun updateChapter(chapter: ChapterEntity) {
        viewModelScope.launch {
            repository.updateChapter(chapter)
            _messages.tryEmit("Zaktualizowano rozdział")
        }
    }

    fun duplicateChapter(chapter: ChapterEntity) {
        viewModelScope.launch {
            val state = uiState.value
            val chScenes = state.scenesForChapter(chapter.id)
            repository.duplicateChapter(chapter, chScenes, state.chapters.size)
            _messages.tryEmit("Zduplikowano rozdział")
        }
    }

    fun deleteChapter(chapterId: String) {
        viewModelScope.launch {
            repository.deleteChapter(chapterId)
            _messages.tryEmit("Usunięto rozdział")
        }
    }

    fun moveChapter(chapterId: String, direction: Int) {
        val list = uiState.value.chapters.toMutableList()
        val index = list.indexOfFirst { it.id == chapterId }
        val target = index + direction
        if (index < 0 || target !in list.indices) return
        val item = list.removeAt(index)
        list.add(target, item)
        viewModelScope.launch { repository.reorderChapters(list) }
    }

    // Scenes CRUD & Reorder
    fun addScene(chapterId: String, title: String, beat: String, status: String, wordGoal: Int) {
        viewModelScope.launch {
            val existing = uiState.value.scenesForChapter(chapterId)
            val created = repository.addScene(
                chapterId = chapterId,
                title = title,
                beat = beat,
                status = status,
                wordGoal = wordGoal,
                orderIndex = existing.size
            )
            _localState.update { it.copy(collapsedChapterIds = it.collapsedChapterIds - chapterId) }
            _messages.tryEmit("Dodano podczęść: ${created.title}")
        }
    }

    fun saveSceneImmediate(scene: SceneEntity, wordDelta: Int = 0) {
        saveJobs.remove(scene.id)?.cancel()
        viewModelScope.launch {
            _localState.update { it.copy(isSaving = true) }
            repository.updateScene(scene, wordDelta)
            uiState.value.activeBook?.id?.let { repository.touchBookUpdated(it) }
            _localState.update { it.copy(isSaving = false) }
        }
    }

    fun saveSceneDebounced(scene: SceneEntity, previousWords: Int) {
        saveJobs[scene.id]?.cancel()
        _localState.update { it.copy(isSaving = true) }
        val newWords = TextAnalytics.countWords(scene.content)
        val delta = newWords - previousWords
        saveJobs[scene.id] = viewModelScope.launch {
            delay(320)
            repository.updateScene(scene, delta)
            uiState.value.activeBook?.id?.let { repository.touchBookUpdated(it) }
            _localState.update { it.copy(isSaving = false) }
            saveJobs.remove(scene.id)
        }
    }

    fun duplicateScene(scene: SceneEntity) {
        viewModelScope.launch {
            val nextIdx = uiState.value.scenesForChapter(scene.chapterId).size
            repository.duplicateScene(scene, nextIdx)
            _messages.tryEmit("Zduplikowano podczęść")
        }
    }

    fun deleteScene(sceneId: String) {
        viewModelScope.launch {
            if (_localState.value.editingSceneId == sceneId) {
                _localState.update { it.copy(editingSceneId = null, isFocusMode = false) }
            }
            repository.deleteScene(sceneId)
            _messages.tryEmit("Usunięto podczęść")
        }
    }

    fun moveScene(chapterId: String, sceneId: String, direction: Int) {
        val list = uiState.value.scenesForChapter(chapterId).toMutableList()
        val index = list.indexOfFirst { it.id == sceneId }
        val target = index + direction
        if (index < 0 || target !in list.indices) return
        val item = list.removeAt(index)
        list.add(target, item)
        viewModelScope.launch { repository.reorderScenes(list) }
    }

    // Bible CRUD (scoped to activeBook)
    fun saveBibleEntry(entry: BibleEntryEntity) {
        viewModelScope.launch {
            val bookId = uiState.value.activeBook?.id ?: repository.createBook(
                title = "Nowa książka",
                subtitle = "",
                author = "",
                genre = "",
                status = BookStatus.DRAFT.key,
                coverColorHex = 0xFF8C4C1CL,
                wordGoal = 50000,
                dailyWordGoal = 500
            ).id
            repository.saveBibleEntry(entry.copy(bookId = bookId))
            _messages.tryEmit("Zapisano kartę: ${entry.name}")
        }
    }

    fun deleteBibleEntry(id: String) {
        viewModelScope.launch {
            repository.deleteBibleEntry(id)
            _messages.tryEmit("Usunięto kartę z Biblii")
        }
    }

    // Timeline CRUD (scoped to activeBook)
    fun saveTimelineEvent(event: TimelineEventEntity) {
        viewModelScope.launch {
            val bookId = uiState.value.activeBook?.id ?: repository.createBook(
                title = "Nowa książka",
                subtitle = "",
                author = "",
                genre = "",
                status = BookStatus.DRAFT.key,
                coverColorHex = 0xFF8C4C1CL,
                wordGoal = 50000,
                dailyWordGoal = 500
            ).id
            val normalized = if (event.id.isBlank()) {
                event.copy(orderIndex = uiState.value.timelineEvents.size, bookId = bookId)
            } else event.copy(bookId = bookId)
            repository.saveTimelineEvent(normalized)
            _messages.tryEmit("Zapisano wydarzenie na osi czasu")
        }
    }

    fun moveTimelineEvent(eventId: String, direction: Int) {
        val list = uiState.value.timelineEvents.toMutableList()
        val index = list.indexOfFirst { it.id == eventId }
        val target = index + direction
        if (index < 0 || target !in list.indices) return
        val item = list.removeAt(index)
        list.add(target, item)
        viewModelScope.launch { repository.reorderTimelineEvents(list) }
    }

    fun deleteTimelineEvent(id: String) {
        viewModelScope.launch {
            repository.deleteTimelineEvent(id)
            _messages.tryEmit("Usunięto wydarzenie")
        }
    }

    // Tools: Find & Replace
    fun replaceInScene(sceneId: String, query: String, replacement: String, caseSensitive: Boolean) {
        val scene = uiState.value.scenes.firstOrNull { it.id == sceneId } ?: return
        val (updatedText, count) = TextAnalytics.replaceInText(scene.content, query, replacement, caseSensitive)
        if (count == 0) return
        val oldWords = TextAnalytics.countWords(scene.content)
        val newWords = TextAnalytics.countWords(updatedText)
        viewModelScope.launch {
            repository.updateScene(scene.copy(content = updatedText), newWords - oldWords)
            _messages.tryEmit("Zamieniono $count wystąpień w: ${scene.title}")
        }
    }

    fun replaceAll(query: String, replacement: String, caseSensitive: Boolean) {
        if (query.isEmpty()) return
        val updated = mutableListOf<SceneEntity>()
        var totalReplacements = 0
        uiState.value.scenes.forEach { scene ->
            val (newText, count) = TextAnalytics.replaceInText(scene.content, query, replacement, caseSensitive)
            if (count > 0) {
                updated += scene.copy(content = newText)
                totalReplacements += count
            }
        }
        if (totalReplacements == 0) {
            _messages.tryEmit("Brak trafień do zamiany.")
            return
        }
        viewModelScope.launch {
            repository.updateScenesBatch(updated)
            _messages.tryEmit("Zamieniono $totalReplacements wystąpień w ${updated.size} podczęściach.")
        }
    }

    // Tools: Polish Punctuation & Typography Fixer
    fun applyTypographyFixes(updatedContents: Map<String, String>, totalFixes: Int) {
        if (updatedContents.isEmpty()) return
        val currentScenes = uiState.value.scenes
        val undoSnapshot = mutableMapOf<String, String>()
        val toUpdate = mutableListOf<SceneEntity>()

        currentScenes.forEach { scene ->
            val newText = updatedContents[scene.id]
            if (newText != null && newText != scene.content) {
                undoSnapshot[scene.id] = scene.content
                toUpdate += scene.copy(content = newText)
            }
        }
        if (toUpdate.isEmpty()) return

        viewModelScope.launch {
            repository.updateScenesBatch(toUpdate)
            _localState.update {
                it.copy(
                    lastTypographyUndo = undoSnapshot,
                    lastTypographyUndoLabel = "$totalFixes poprawek (${toUpdate.size} podcz.)"
                )
            }
            _messages.tryEmit("Zastosowano $totalFixes poprawek typografii w ${toUpdate.size} podczęściach.")
        }
    }

    fun insertCommaSuggestion(suggestion: CommaSuggestion) {
        val scene = uiState.value.scenes.firstOrNull { it.id == suggestion.sceneId } ?: return
        val updatedText = PolishTypographyFixer.insertCommaSafely(scene.content, suggestion)
        if (updatedText == null) {
            _messages.tryEmit("Tekst uległ zmianie — odświeżono sugestie.")
            return
        }
        val undoSnapshot = mapOf(scene.id to scene.content)
        viewModelScope.launch {
            repository.updateScene(scene.copy(content = updatedText), 0)
            _localState.update {
                it.copy(
                    lastTypographyUndo = undoSnapshot,
                    lastTypographyUndoLabel = "przecinek przed „${suggestion.conjunction}”"
                )
            }
            _messages.tryEmit("Wstawiono przecinek przed „${suggestion.conjunction}”.")
        }
    }

    fun undoLastTypographyFix() {
        val snapshot = _localState.value.lastTypographyUndo ?: return
        val scenesById = uiState.value.scenes.associateBy { it.id }
        val restored = snapshot.mapNotNull { (id, prevContent) ->
            scenesById[id]?.copy(content = prevContent)
        }
        if (restored.isEmpty()) {
            _localState.update { it.copy(lastTypographyUndo = null, lastTypographyUndoLabel = null) }
            return
        }
        viewModelScope.launch {
            repository.updateScenesBatch(restored)
            _localState.update { it.copy(lastTypographyUndo = null, lastTypographyUndoLabel = null) }
            _messages.tryEmit("Cofnięto ostatnią poprawkę typografii.")
        }
    }

    // Timer
    fun setTimerPreset(minutes: Int) {
        timerJob?.cancel()
        _localState.update {
            it.copy(timer = TimerState(presetMinutes = minutes, remainingSeconds = minutes * 60, isRunning = false))
        }
    }

    fun toggleTimer() {
        val current = _localState.value.timer
        if (current.isRunning) {
            timerJob?.cancel()
            _localState.update { it.copy(timer = it.timer.copy(isRunning = false)) }
        } else {
            if (current.remainingSeconds <= 0) {
                _localState.update {
                    it.copy(timer = it.timer.copy(remainingSeconds = it.timer.totalSeconds, isRunning = true))
                }
            } else {
                _localState.update { it.copy(timer = it.timer.copy(isRunning = true)) }
            }
            timerJob?.cancel()
            timerJob = viewModelScope.launch {
                while (_localState.value.timer.isRunning && _localState.value.timer.remainingSeconds > 0) {
                    delay(1000)
                    _localState.update { st ->
                        val next = (st.timer.remainingSeconds - 1).coerceAtLeast(0)
                        st.copy(timer = st.timer.copy(remainingSeconds = next, isRunning = next > 0))
                    }
                }
                if (_localState.value.timer.remainingSeconds == 0) {
                    _messages.tryEmit("Sesja pisania zakończona! Świetna robota.")
                }
            }
        }
    }

    fun resetTimer() {
        timerJob?.cancel()
        _localState.update {
            val preset = it.timer.presetMinutes
            it.copy(timer = TimerState(presetMinutes = preset, remainingSeconds = preset * 60, isRunning = false))
        }
    }

    fun resetDailyWords() {
        viewModelScope.launch {
            repository.resetDailyWords()
            _messages.tryEmit("Wyzerowano dzienny licznik słów")
        }
    }

    // Book meta & export/import
    fun updateBookMeta(title: String, author: String, wordGoal: Int, dailyGoal: Int) {
        viewModelScope.launch {
            val active = uiState.value.activeBook
            if (active != null) {
                repository.updateBook(
                    active.copy(
                        title = title.trim().ifEmpty { "Bez tytułu" },
                        author = author.trim(),
                        wordGoal = wordGoal.coerceAtLeast(100),
                        dailyWordGoal = dailyGoal.coerceAtLeast(50)
                    )
                )
            } else {
                repository.createBook(
                    title = title.trim().ifEmpty { "Nowa książka" },
                    subtitle = "",
                    author = author.trim(),
                    genre = "",
                    status = BookStatus.DRAFT.key,
                    coverColorHex = 0xFF8C4C1CL,
                    wordGoal = wordGoal,
                    dailyWordGoal = dailyGoal
                )
            }
            _messages.tryEmit("Zapisano ustawienia książki")
        }
    }

    fun validateImportJson(rawJson: String) {
        when (val result = ExportImportManager.validateAndParseBackupJson(rawJson)) {
            is ImportValidationResult.Valid -> {
                _localState.update { it.copy(pendingImport = result.payload, importError = null) }
            }
            is ImportValidationResult.Invalid -> {
                _localState.update { it.copy(pendingImport = null, importError = result.errorMessage) }
            }
        }
    }

    fun confirmPendingImport() {
        val payload = _localState.value.pendingImport ?: return
        viewModelScope.launch {
            val imported = repository.importBackupAsNewBook(payload)
            _localState.update {
                it.copy(
                    activeTab = MainTab.CHAPTERS,
                    pendingImport = null,
                    importError = null,
                    editingSceneId = null,
                    isFocusMode = false,
                    collapsedChapterIds = emptySet()
                )
            }
            _messages.tryEmit("Dodano na półkę: ${imported.title}")
        }
    }

    fun dismissImportDialogs() {
        _localState.update { it.copy(pendingImport = null, importError = null) }
    }

    fun clearAllData() {
        viewModelScope.launch {
            repository.clearAllData()
            _localState.update {
                it.copy(
                    activeTab = MainTab.SHELF,
                    editingSceneId = null,
                    isFocusMode = false,
                    activeToolsChapterId = null,
                    collapsedChapterIds = emptySet(),
                    lastTypographyUndo = null,
                    lastTypographyUndoLabel = null
                )
            }
            _messages.tryEmit("Wyczyszczono wszystkie dane lokalne")
        }
    }

    // 1. Snapshots (Versioning & Diff & Restore)
    fun saveSceneSnapshot(scene: SceneEntity, note: String) {
        val bookId = uiState.value.activeBook?.id ?: return
        viewModelScope.launch {
            val payload = DiffEngine.encodeSceneSnapshot(scene)
            val words = TextAnalytics.countWords(scene.content)
            repository.saveSnapshot(
                bookId = bookId,
                scopeType = "scene",
                targetId = scene.id,
                targetTitle = scene.title,
                note = note,
                payloadJson = payload,
                wordCount = words
            )
            _messages.tryEmit("Zapisano migawkę podczęści (${words} sł.)")
        }
    }

    fun saveChapterSnapshot(chapter: ChapterEntity, note: String) {
        val st = uiState.value
        val bookId = st.activeBook?.id ?: return
        val chScenes = st.scenesForChapter(chapter.id)
        viewModelScope.launch {
            val payload = DiffEngine.encodeChapterSnapshot(chapter.title, chapter.summary, chScenes)
            val words = chScenes.sumOf { TextAnalytics.countWords(it.content) }
            repository.saveSnapshot(
                bookId = bookId,
                scopeType = "chapter",
                targetId = chapter.id,
                targetTitle = chapter.title,
                note = note,
                payloadJson = payload,
                wordCount = words
            )
            _messages.tryEmit("Zapisano migawkę rozdziału (${words} sł.)")
        }
    }

    fun restoreSnapshot(snapshot: SnapshotEntity) {
        val st = uiState.value
        viewModelScope.launch {
            if (snapshot.scopeType == "scene") {
                val data = DiffEngine.decodeSceneSnapshot(snapshot.payloadJson) ?: run {
                    _messages.tryEmit("Nie udało się odczytać migawki.")
                    return@launch
                }
                val target = st.scenes.firstOrNull { it.id == snapshot.targetId } ?: return@launch
                val oldWords = TextAnalytics.countWords(target.content)
                val newWords = TextAnalytics.countWords(data.content)
                repository.updateScene(
                    target.copy(
                        title = data.title.ifBlank { target.title },
                        beat = data.beat,
                        notes = data.notes,
                        content = data.content
                    ),
                    wordDelta = (newWords - oldWords).coerceAtLeast(0)
                )
                _messages.tryEmit("Przywrócono migawkę podczęści.")
            } else {
                val data = DiffEngine.decodeChapterSnapshot(snapshot.payloadJson) ?: run {
                    _messages.tryEmit("Nie udało się odczytać migawki rozdziału.")
                    return@launch
                }
                val chapter = st.chapters.firstOrNull { it.id == snapshot.targetId } ?: return@launch
                repository.updateChapter(
                    chapter.copy(
                        title = data.chapterTitle.ifBlank { chapter.title },
                        summary = data.chapterSummary
                    )
                )
                val existingById = st.scenesForChapter(chapter.id).associateBy { it.id }
                val toUpdate = data.scenes.mapNotNull { snapScene ->
                    existingById[snapScene.sceneId]?.copy(
                        title = snapScene.title.ifBlank { "Bez tytułu" },
                        beat = snapScene.beat,
                        notes = snapScene.notes,
                        content = snapScene.content
                    )
                }
                if (toUpdate.isNotEmpty()) {
                    repository.updateScenesBatch(toUpdate)
                }
                _messages.tryEmit("Przywrócono migawkę rozdziału (${toUpdate.size} podcz.).")
            }
        }
    }

    fun deleteSnapshot(id: String) {
        viewModelScope.launch {
            repository.deleteSnapshot(id)
            _messages.tryEmit("Usunięto migawkę")
        }
    }

    // 2. Margin Comments (separate from manuscript content)
    fun addMarginComment(sceneId: String, anchorQuote: String, text: String) {
        val bookId = uiState.value.activeBook?.id ?: return
        if (text.isBlank()) return
        viewModelScope.launch {
            repository.saveMarginComment(
                MarginCommentEntity(
                    id = "",
                    bookId = bookId,
                    sceneId = sceneId,
                    anchorQuote = anchorQuote.trim(),
                    text = text.trim(),
                    resolved = false
                )
            )
            _messages.tryEmit("Dodano komentarz na marginesie")
        }
    }

    fun toggleMarginCommentResolved(comment: MarginCommentEntity) {
        viewModelScope.launch {
            repository.updateMarginComment(comment.copy(resolved = !comment.resolved))
        }
    }

    fun updateMarginCommentText(comment: MarginCommentEntity, newText: String, newAnchor: String) {
        if (newText.isBlank()) return
        viewModelScope.launch {
            repository.updateMarginComment(
                comment.copy(text = newText.trim(), anchorQuote = newAnchor.trim())
            )
        }
    }

    fun deleteMarginComment(id: String) {
        viewModelScope.launch {
            repository.deleteMarginComment(id)
        }
    }

    // 3. Plot Threads & POV Matrix
    fun addPlotThread(name: String, colorHex: Long) {
        val bookId = uiState.value.activeBook?.id ?: return
        if (name.isBlank()) return
        viewModelScope.launch {
            repository.savePlotThread(
                PlotThreadEntity(
                    id = "",
                    bookId = bookId,
                    name = name.trim(),
                    colorHex = colorHex,
                    orderIndex = uiState.value.plotThreads.size
                )
            )
            _messages.tryEmit("Dodano wątek: ${name.trim()}")
        }
    }

    fun updatePlotThread(thread: PlotThreadEntity) {
        viewModelScope.launch {
            repository.savePlotThread(thread)
        }
    }

    fun deletePlotThread(id: String) {
        viewModelScope.launch {
            repository.deletePlotThread(id)
            _messages.tryEmit("Usunięto wątek z macierzy")
        }
    }

    fun setChapterPov(chapter: ChapterEntity, povCharacterId: String) {
        viewModelScope.launch {
            repository.updateChapter(chapter.copy(povCharacterId = povCharacterId))
        }
    }

    fun cycleMatrixCell(chapterId: String, rowKey: String) {
        val bookId = uiState.value.activeBook?.id ?: return
        val existing = uiState.value.matrixCells.firstOrNull {
            it.chapterId == chapterId && it.rowKey == rowKey
        }
        val nextIntensity = ((existing?.intensity ?: 0) + 1) % 4
        viewModelScope.launch {
            repository.saveMatrixCell(
                MatrixCellEntity(
                    bookId = bookId,
                    chapterId = chapterId,
                    rowKey = rowKey,
                    intensity = nextIntensity,
                    note = existing?.note.orEmpty()
                )
            )
        }
    }

    fun saveMatrixCellDetails(chapterId: String, rowKey: String, intensity: Int, note: String) {
        val bookId = uiState.value.activeBook?.id ?: return
        viewModelScope.launch {
            repository.saveMatrixCell(
                MatrixCellEntity(
                    bookId = bookId,
                    chapterId = chapterId,
                    rowKey = rowKey,
                    intensity = intensity.coerceIn(0, 3),
                    note = note.trim()
                )
            )
        }
    }

    // 4. Print / E-Reader Export Builders (margin comments strictly excluded)
    fun buildPrintableHtml(
        includeBible: Boolean,
        includeTimeline: Boolean,
        includeBeats: Boolean
    ): String {
        val st = uiState.value
        return EpubHtmlExporter.buildPrintableHtml(
            bookTitle = st.activeBookTitle,
            bookSubtitle = st.activeBook?.subtitle.orEmpty(),
            bookAuthor = st.activeBookAuthor,
            chapters = st.chapters,
            scenes = st.scenes,
            bibleEntries = st.bibleEntries,
            timelineEvents = st.timelineEvents,
            includeBibleAnnex = includeBible,
            includeTimelineAnnex = includeTimeline,
            includeBeatsAndNotes = includeBeats
        )
    }

    fun buildEpubBytes(
        includeBible: Boolean,
        includeTimeline: Boolean,
        includeBeats: Boolean
    ): ByteArray {
        val st = uiState.value
        return EpubHtmlExporter.buildEpubBytes(
            bookTitle = st.activeBookTitle,
            bookSubtitle = st.activeBook?.subtitle.orEmpty(),
            bookAuthor = st.activeBookAuthor,
            chapters = st.chapters,
            scenes = st.scenes,
            bibleEntries = st.bibleEntries,
            timelineEvents = st.timelineEvents,
            includeBibleAnnex = includeBible,
            includeTimelineAnnex = includeTimeline,
            includeBeatsAndNotes = includeBeats
        )
    }

    fun notifyMessage(msg: String) {
        _messages.tryEmit(msg)
    }

    override fun onCleared() {
        timerJob?.cancel()
        super.onCleared()
    }
}
