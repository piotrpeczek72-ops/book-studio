package com.example

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.TextAnalytics
import com.example.data.model.MainTab
import com.example.ui.BookStudioViewModel
import com.example.ui.StudioUiState
import com.example.ui.components.StudioBottomBar
import com.example.ui.components.StudioNavRail
import com.example.ui.components.StudioTopHeader
import com.example.ui.screens.BibleTimelineScreen
import com.example.ui.screens.BookshelfScreen
import com.example.ui.screens.ChaptersScreen
import com.example.ui.screens.ExportScreen
import com.example.ui.screens.SceneEditorScreen
import com.example.ui.screens.ToolsScreen
import com.example.ui.theme.BookStudioTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            BookStudioApp()
        }
    }
}

@Composable
private fun BookStudioApp(viewModel: BookStudioViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    var pendingFileContent by remember { mutableStateOf<String?>(null) }
    var pendingBinaryContent by remember { mutableStateOf<ByteArray?>(null) }

    val saveMarkdownLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/markdown")
    ) { uri ->
        val content = pendingFileContent
        if (uri != null && content != null) {
            writeTextToUri(context, uri, content) { ok ->
                viewModel.notifyMessage(if (ok) "Zapisano plik .md" else "Nie udało się zapisać pliku.")
            }
        }
        pendingFileContent = null
    }

    val saveTextLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        val content = pendingFileContent
        if (uri != null && content != null) {
            writeTextToUri(context, uri, content) { ok ->
                viewModel.notifyMessage(if (ok) "Zapisano plik .txt" else "Nie udało się zapisać pliku.")
            }
        }
        pendingFileContent = null
    }

    val saveHtmlLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/html")
    ) { uri ->
        val content = pendingFileContent
        if (uri != null && content != null) {
            writeTextToUri(context, uri, content) { ok ->
                viewModel.notifyMessage(if (ok) "Zapisano plik .html (gotowy do druku)" else "Nie udało się zapisać pliku .html.")
            }
        }
        pendingFileContent = null
    }

    val saveEpubLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/epub+zip")
    ) { uri ->
        val bytes = pendingBinaryContent
        if (uri != null && bytes != null) {
            writeBytesToUri(context, uri, bytes) { ok ->
                viewModel.notifyMessage(if (ok) "Wyeksportowano e-book .epub" else "Nie udało się zapisać pliku .epub.")
            }
        }
        pendingBinaryContent = null
    }

    val saveJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val content = pendingFileContent
        if (uri != null && content != null) {
            writeTextToUri(context, uri, content) { ok ->
                viewModel.notifyMessage(if (ok) "Wyeksportowano kopię zapasową .json" else "Błąd zapisu kopii.")
            }
        }
        pendingFileContent = null
    }

    val importJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                val raw = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                    it.readText()
                }.orEmpty()
                viewModel.validateImportJson(raw)
            } catch (e: Exception) {
                viewModel.notifyMessage("Nie udało się odczytać pliku: ${e.localizedMessage ?: "błąd"}")
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    BookStudioTheme(mode = state.settings.themeMode) {
        if (!state.isLoaded) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
        } else {
            val activeScene = state.activeScene
            val hideChrome = activeScene != null

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useNavRail = maxWidth >= 600.dp

                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = MaterialTheme.colorScheme.background,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                    topBar = {
                        if (!hideChrome) {
                            val headerTitle = if (state.activeTab == MainTab.SHELF) {
                                "Półka • Book Studio"
                            } else {
                                state.activeBookTitle.ifBlank { "Book Studio Offline" }
                            }
                            val headerWords = if (state.activeTab == MainTab.SHELF) {
                                state.totalShelfWords
                            } else {
                                state.totalBookWords
                            }
                            val headerGoal = if (state.activeTab == MainTab.SHELF) {
                                state.books.sumOf { it.wordGoal }.coerceAtLeast(100)
                            } else {
                                state.activeBookWordGoal
                            }
                            StudioTopHeader(
                                bookTitle = headerTitle,
                                totalWords = headerWords,
                                wordGoal = headerGoal,
                                isSaving = state.isSaving,
                                themeMode = state.settings.themeMode,
                                onCycleTheme = viewModel::cycleTheme
                            )
                        }
                    },
                    bottomBar = {
                        if (!hideChrome && !useNavRail) {
                            StudioBottomBar(
                                activeTab = state.activeTab,
                                onSelectTab = viewModel::selectTab
                            )
                        }
                    }
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        if (!hideChrome && useNavRail) {
                            StudioNavRail(
                                activeTab = state.activeTab,
                                onSelectTab = viewModel::selectTab
                            )
                        }

                        Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                            if (activeScene != null) {
                                val chapterTitle = state.chapters
                                    .firstOrNull { it.id == activeScene.chapterId }?.title
                                    ?: "Rozdział"
                                val chapterOtherWords = state.scenesForChapter(activeScene.chapterId)
                                    .filter { it.id != activeScene.id }
                                    .sumOf { TextAnalytics.countWords(it.content) }
                                val bookOtherWords = state.scenes
                                    .filter { it.id != activeScene.id }
                                    .sumOf { TextAnalytics.countWords(it.content) }

                                SceneEditorScreen(
                                    scene = activeScene,
                                    chapters = state.chapters,
                                    allScenes = state.scenes,
                                    chapterTitle = chapterTitle,
                                    chapterOtherWords = chapterOtherWords,
                                    bookOtherWords = bookOtherWords,
                                    bookWordGoal = state.activeBookWordGoal,
                                    isSaving = state.isSaving,
                                    isFocusMode = state.isFocusMode,
                                    editorFontSizeSp = state.settings.editorFontSizeSp,
                                    canUndoTypography = state.canUndoTypography,
                                    lastTypographyUndoLabel = state.lastTypographyUndoLabel,
                                    sceneSnapshots = state.snapshotsForTarget("scene", activeScene.id),
                                    sceneComments = state.commentsForScene(activeScene.id),
                                    onToggleFocusMode = { viewModel.setFocusMode(!state.isFocusMode) },
                                    onChangeFontSize = viewModel::setEditorFontSize,
                                    onSaveDebounced = viewModel::saveSceneDebounced,
                                    onSaveImmediate = viewModel::saveSceneImmediate,
                                    onApplyTypographyFixes = viewModel::applyTypographyFixes,
                                    onInsertComma = viewModel::insertCommaSuggestion,
                                    onUndoTypography = viewModel::undoLastTypographyFix,
                                    onSaveSceneSnapshot = viewModel::saveSceneSnapshot,
                                    onRestoreSnapshot = viewModel::restoreSnapshot,
                                    onDeleteSnapshot = viewModel::deleteSnapshot,
                                    onAddMarginComment = viewModel::addMarginComment,
                                    onToggleCommentResolved = viewModel::toggleMarginCommentResolved,
                                    onDeleteComment = viewModel::deleteMarginComment,
                                    onClose = viewModel::closeSceneEditor
                                )
                            } else {
                                ActiveTabContent(
                                    state = state,
                                    viewModel = viewModel,
                                    onCopyMarkdown = { md ->
                                        copyToClipboard(context, md)
                                        viewModel.notifyMessage("Skopiowano Markdown do schowka")
                                    },
                                    onSaveMarkdown = { fileName, md ->
                                        pendingFileContent = md
                                        saveMarkdownLauncher.launch(fileName)
                                    },
                                    onSaveTxt = { fileName, txt ->
                                        pendingFileContent = txt
                                        saveTextLauncher.launch(fileName)
                                    },
                                    onSaveHtml = { fileName, incBible, incTl, incBeats ->
                                        pendingFileContent = viewModel.buildPrintableHtml(incBible, incTl, incBeats)
                                        saveHtmlLauncher.launch(fileName)
                                    },
                                    onSaveEpub = { fileName, incBible, incTl, incBeats ->
                                        try {
                                            pendingBinaryContent = viewModel.buildEpubBytes(incBible, incTl, incBeats)
                                            saveEpubLauncher.launch(fileName)
                                        } catch (e: Exception) {
                                            viewModel.notifyMessage("Błąd generowania EPUB: ${e.localizedMessage ?: "nieznany"}")
                                        }
                                    },
                                    onExportJson = { fileName, json ->
                                        pendingFileContent = json
                                        saveJsonLauncher.launch(fileName)
                                    },
                                    onImportJson = {
                                        importJsonLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Safe JSON Import Confirmation Dialog (available from Empty State & Export tab)
            state.pendingImport?.let { payload ->
                AlertDialog(
                    onDismissRequest = viewModel::dismissImportDialogs,
                    containerColor = MaterialTheme.colorScheme.surface,
                    title = { Text("Potwierdź import kopii", style = MaterialTheme.typography.titleLarge) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Plik przeszedł walidację struktury. Zostanie dodany na Twoją Półkę jako nowa książka (bez usuwania istniejących):",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text("Książka: ${payload.bookTitle}", style = MaterialTheme.typography.titleSmall)
                                    if (payload.bookAuthor.isNotBlank()) {
                                        Text("Autor: ${payload.bookAuthor}", style = MaterialTheme.typography.bodySmall)
                                    }
                                    Text("Rozdziały: ${payload.chapters.size}", style = MaterialTheme.typography.bodySmall)
                                    Text("Podczęści: ${payload.scenes.size}", style = MaterialTheme.typography.bodySmall)
                                    Text("Karty Biblii: ${payload.bibleEntries.size}", style = MaterialTheme.typography.bodySmall)
                                    Text("Wydarzenia osi czasu: ${payload.timelineEvents.size}", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    },
                    confirmButton = {
                        Button(
                            onClick = viewModel::confirmPendingImport,
                            modifier = Modifier.testTag("confirm_import_btn")
                        ) {
                            Text("Dodaj na Półkę")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = viewModel::dismissImportDialogs) { Text("Anuluj") }
                    }
                )
            }

            // Safe JSON Import Validation Error Dialog
            state.importError?.let { error ->
                AlertDialog(
                    onDismissRequest = viewModel::dismissImportDialogs,
                    containerColor = MaterialTheme.colorScheme.surface,
                    title = { Text("Błąd walidacji JSON", style = MaterialTheme.typography.titleLarge) },
                    text = {
                        Text(
                            text = "Import został zablokowany, aby chronić Twój obecny projekt.\n\nSzczegóły: $error",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    },
                    confirmButton = {
                        Button(onClick = viewModel::dismissImportDialogs) { Text("Rozumiem") }
                    }
                )
            }
        }
    }
}

@Composable
private fun ActiveTabContent(
    state: StudioUiState,
    viewModel: BookStudioViewModel,
    onCopyMarkdown: (String) -> Unit,
    onSaveMarkdown: (String, String) -> Unit,
    onSaveTxt: (String, String) -> Unit,
    onSaveHtml: (String, Boolean, Boolean, Boolean) -> Unit,
    onSaveEpub: (String, Boolean, Boolean, Boolean) -> Unit,
    onExportJson: (String, String) -> Unit,
    onImportJson: () -> Unit
) {
    when (state.activeTab) {
        MainTab.SHELF -> BookshelfScreen(
            state = state,
            onOpenBook = viewModel::openBook,
            onCreateBook = { title, subtitle, author, genre, status, colorHex, goal ->
                viewModel.createNewBook(
                    title = title,
                    subtitle = subtitle,
                    author = author,
                    genre = genre,
                    status = status,
                    coverColorHex = colorHex,
                    wordGoal = goal
                )
            },
            onUpdateBook = viewModel::updateBookDetails,
            onDuplicateBook = viewModel::duplicateBook,
            onExportBookJson = { book ->
                val slug = book.title.lowercase()
                    .replace(Regex("[^a-z0-9ąćęłńóśźż]+"), "_")
                    .trim('_')
                    .ifEmpty { "ksiazka" }
                onExportJson("${slug}_kopia.json", viewModel.buildJsonBackupForBook(book))
            },
            onDeleteBook = viewModel::deleteBook,
            onImportJson = onImportJson
        )

        MainTab.CHAPTERS -> ChaptersScreen(
            state = state,
            onToggleChapter = viewModel::toggleChapterCollapsed,
            onOpenScene = viewModel::openScene,
            onAddChapter = viewModel::addChapter,
            onUpdateChapter = viewModel::updateChapter,
            onDuplicateChapter = viewModel::duplicateChapter,
            onDeleteChapter = viewModel::deleteChapter,
            onMoveChapter = viewModel::moveChapter,
            onAddScene = viewModel::addScene,
            onDuplicateScene = viewModel::duplicateScene,
            onDeleteScene = viewModel::deleteScene,
            onMoveScene = viewModel::moveScene,
            onCreateNewBook = { title, subtitle, author, genre, status, colorHex, goal ->
                viewModel.createNewBook(
                    title = title,
                    subtitle = subtitle,
                    author = author,
                    genre = genre,
                    status = status,
                    coverColorHex = colorHex,
                    wordGoal = goal
                )
            },
            onImportJson = onImportJson,
            onSaveChapterSnapshot = viewModel::saveChapterSnapshot,
            onRestoreSnapshot = viewModel::restoreSnapshot,
            onDeleteSnapshot = viewModel::deleteSnapshot
        )

        MainTab.BIBLE -> BibleTimelineScreen(
            state = state,
            onSaveBibleEntry = viewModel::saveBibleEntry,
            onDeleteBibleEntry = viewModel::deleteBibleEntry,
            onSaveTimelineEvent = viewModel::saveTimelineEvent,
            onMoveTimelineEvent = viewModel::moveTimelineEvent,
            onDeleteTimelineEvent = viewModel::deleteTimelineEvent,
            onJumpToChapter = viewModel::jumpToChapter,
            onAddPlotThread = viewModel::addPlotThread,
            onDeletePlotThread = viewModel::deletePlotThread,
            onSetChapterPov = viewModel::setChapterPov,
            onCycleMatrixCell = viewModel::cycleMatrixCell,
            onSaveMatrixCellDetails = viewModel::saveMatrixCellDetails
        )

        MainTab.TOOLS -> ToolsScreen(
            state = state,
            onSelectToolsChapter = viewModel::selectToolsChapter,
            onReplaceInScene = viewModel::replaceInScene,
            onReplaceAll = viewModel::replaceAll,
            onApplyTypographyFixes = viewModel::applyTypographyFixes,
            onInsertComma = viewModel::insertCommaSuggestion,
            onUndoTypography = viewModel::undoLastTypographyFix,
            onOpenScene = viewModel::openScene,
            onSetTimerPreset = viewModel::setTimerPreset,
            onToggleTimer = viewModel::toggleTimer,
            onResetTimer = viewModel::resetTimer,
            onResetDailyWords = viewModel::resetDailyWords
        )

        MainTab.EXPORT -> ExportScreen(
            state = state,
            onUpdateBookMeta = viewModel::updateBookMeta,
            onCopyMarkdown = onCopyMarkdown,
            onSaveMarkdownFile = onSaveMarkdown,
            onSaveTxtFile = onSaveTxt,
            onSaveHtmlFile = onSaveHtml,
            onSaveEpubFile = onSaveEpub,
            onExportJsonBackup = onExportJson,
            onRequestImportJson = onImportJson,
            onClearAllData = viewModel::clearAllData
        )
    }
}

private fun copyToClipboard(context: Context, text: String) {
    val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    manager.setPrimaryClip(ClipData.newPlainText("Book Studio Markdown", text))
}

private fun writeTextToUri(
    context: Context,
    uri: android.net.Uri,
    text: String,
    onDone: (Boolean) -> Unit
) {
    writeBytesToUri(context, uri, text.toByteArray(Charsets.UTF_8), onDone)
}

private fun writeBytesToUri(
    context: Context,
    uri: android.net.Uri,
    bytes: ByteArray,
    onDone: (Boolean) -> Unit
) {
    try {
        context.contentResolver.openOutputStream(uri)?.use { stream ->
            stream.write(bytes)
            stream.flush()
        } ?: run {
            onDone(false)
            return
        }
        onDone(true)
    } catch (_: Exception) {
        onDone(false)
    }
}
