package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.DiffEngine
import com.example.data.TextAnalytics
import com.example.data.db.ChapterEntity
import com.example.data.db.SceneEntity
import com.example.data.db.SnapshotEntity
import com.example.data.model.SceneStatus
import com.example.ui.StudioUiState
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.SnapshotsSheet
import com.example.ui.components.StatusBadge

@Composable
fun ChaptersScreen(
    state: StudioUiState,
    onToggleChapter: (String) -> Unit,
    onOpenScene: (String) -> Unit,
    onAddChapter: (String, String) -> Unit,
    onUpdateChapter: (ChapterEntity) -> Unit,
    onDuplicateChapter: (ChapterEntity) -> Unit,
    onDeleteChapter: (String) -> Unit,
    onMoveChapter: (String, Int) -> Unit,
    onAddScene: (String, String, String, String, Int) -> Unit,
    onDuplicateScene: (SceneEntity) -> Unit,
    onDeleteScene: (String) -> Unit,
    onMoveScene: (String, String, Int) -> Unit,
    onCreateNewBook: (title: String, subtitle: String, author: String, genre: String, status: String, coverColorHex: Long, wordGoal: Int) -> Unit,
    onImportJson: () -> Unit,
    onSaveChapterSnapshot: (ChapterEntity, String) -> Unit = { _, _ -> },
    onRestoreSnapshot: (SnapshotEntity) -> Unit = {},
    onDeleteSnapshot: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var showNewBookDialog by remember { mutableStateOf(false) }
    var showAddChapterDialog by remember { mutableStateOf(false) }
    var editingChapter by remember { mutableStateOf<ChapterEntity?>(null) }
    var deletingChapter by remember { mutableStateOf<ChapterEntity?>(null) }
    var snapshotChapter by remember { mutableStateOf<ChapterEntity?>(null) }
    var addSceneChapterId by remember { mutableStateOf<String?>(null) }
    var deletingScene by remember { mutableStateOf<SceneEntity?>(null) }

    val doneScenes = remember(state.scenes) {
        state.scenes.count { it.status == SceneStatus.DONE.key }
    }

    Box(modifier = modifier.fillMaxSize()) {
        if (state.chapters.isEmpty()) {
            EmptyManuscriptState(
                onNewBook = { showNewBookDialog = true },
                onAddChapter = { showAddChapterDialog = true },
                onImportJson = onImportJson,
                modifier = Modifier.align(Alignment.Center)
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp)
                    .align(Alignment.TopCenter),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "overview_strip") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SummaryChipCard(
                            label = "Rozdziały",
                            value = "${state.chapters.size}",
                            modifier = Modifier.weight(1f)
                        )
                        SummaryChipCard(
                            label = "Podczęści",
                            value = "${state.scenes.size}",
                            modifier = Modifier.weight(1f)
                        )
                        SummaryChipCard(
                            label = "Gotowe",
                            value = "$doneScenes/${state.scenes.size}",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                itemsIndexed(
                    items = state.chapters,
                    key = { _, ch -> ch.id }
                ) { chIndex, chapter ->
                    val chScenes = state.scenesForChapter(chapter.id)
                    val chStats = remember(chScenes) { TextAnalytics.statsForScenes(chScenes) }
                    val chGoal = remember(chScenes) { chScenes.sumOf { it.wordGoal }.coerceAtLeast(100) }
                    val isCollapsed = chapter.id in state.collapsedChapterIds

                    ChapterCard(
                        chapter = chapter,
                        scenes = chScenes,
                        chapterWords = chStats.words,
                        chapterGoal = chGoal,
                        isCollapsed = isCollapsed,
                        canMoveUp = chIndex > 0,
                        canMoveDown = chIndex < state.chapters.lastIndex,
                        onToggleExpand = { onToggleChapter(chapter.id) },
                        onMoveUp = { onMoveChapter(chapter.id, -1) },
                        onMoveDown = { onMoveChapter(chapter.id, 1) },
                        onEdit = { editingChapter = chapter },
                        onSnapshots = { snapshotChapter = chapter },
                        onDuplicate = { onDuplicateChapter(chapter) },
                        onDelete = { deletingChapter = chapter },
                        onAddScene = { addSceneChapterId = chapter.id },
                        onOpenScene = onOpenScene,
                        onDuplicateScene = onDuplicateScene,
                        onDeleteScene = { deletingScene = it },
                        onMoveScene = { sceneId, dir -> onMoveScene(chapter.id, sceneId, dir) }
                    )
                }
            }
        }

        FloatingActionButton(
            onClick = { showAddChapterDialog = true },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("add_chapter_fab")
        ) {
            Icon(Icons.Rounded.Add, contentDescription = "Nowy rozdział")
        }
    }

    if (showNewBookDialog) {
        BookFormDialog(
            titleHeader = "Nowa książka",
            initial = null,
            onSave = { title, subtitle, author, genre, status, colorHex, goal ->
                onCreateNewBook(title, subtitle, author, genre, status.key, colorHex, goal)
                showNewBookDialog = false
            },
            onDismiss = { showNewBookDialog = false }
        )
    }

    if (showAddChapterDialog) {
        ChapterFormDialog(
            titleHeader = "Nowy rozdział",
            initialTitle = "Rozdział ${state.chapters.size + 1}: ",
            initialSummary = "",
            onConfirm = { t, s ->
                onAddChapter(t, s)
                showAddChapterDialog = false
            },
            onDismiss = { showAddChapterDialog = false }
        )
    }

    editingChapter?.let { ch ->
        ChapterFormDialog(
            titleHeader = "Edytuj rozdział",
            initialTitle = ch.title,
            initialSummary = ch.summary,
            onConfirm = { t, s ->
                onUpdateChapter(ch.copy(title = t.trim().ifEmpty { ch.title }, summary = s.trim()))
                editingChapter = null
            },
            onDismiss = { editingChapter = null }
        )
    }

    deletingChapter?.let { ch ->
        ConfirmDeleteDialog(
            title = "Usunąć rozdział?",
            message = "„${ch.title}” wraz ze wszystkimi podczęściami zostanie usunięty z urządzenia.",
            onConfirm = {
                onDeleteChapter(ch.id)
                deletingChapter = null
            },
            onDismiss = { deletingChapter = null }
        )
    }

    addSceneChapterId?.let { chId ->
        SceneFormDialog(
            onConfirm = { title, beat, status, goal ->
                onAddScene(chId, title, beat, status.key, goal)
                addSceneChapterId = null
            },
            onDismiss = { addSceneChapterId = null }
        )
    }

    deletingScene?.let { sc ->
        ConfirmDeleteDialog(
            title = "Usunąć podczęść?",
            message = "Treść sceny „${sc.title}” zostanie trwale usunięta.",
            onConfirm = {
                onDeleteScene(sc.id)
                deletingScene = null
            },
            onDismiss = { deletingScene = null }
        )
    }

    snapshotChapter?.let { ch ->
        val chScenes = state.scenesForChapter(ch.id)
        val chWords = chScenes.sumOf { TextAnalytics.countWords(it.content) }
        val chText = remember(chScenes) { DiffEngine.scenesToPlainText(chScenes) }
        SnapshotsSheet(
            scopeLabel = "rozdział",
            targetTitle = ch.title,
            currentWordCount = chWords,
            currentTextForDiff = chText,
            snapshots = state.snapshotsForTarget("chapter", ch.id),
            onSaveSnapshot = { note -> onSaveChapterSnapshot(ch, note) },
            onRestoreSnapshot = { snap ->
                onRestoreSnapshot(snap)
                snapshotChapter = null
            },
            onDeleteSnapshot = onDeleteSnapshot,
            onDismiss = { snapshotChapter = null }
        )
    }
}

@Composable
private fun SummaryChipCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ChapterCard(
    chapter: ChapterEntity,
    scenes: List<SceneEntity>,
    chapterWords: Int,
    chapterGoal: Int,
    isCollapsed: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onToggleExpand: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onEdit: () -> Unit,
    onSnapshots: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    onAddScene: () -> Unit,
    onOpenScene: (String) -> Unit,
    onDuplicateScene: (SceneEntity) -> Unit,
    onDeleteScene: (SceneEntity) -> Unit,
    onMoveScene: (String, Int) -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val progress = (chapterWords.toFloat() / chapterGoal).coerceIn(0f, 1f)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("chapter_card_${chapter.id}"),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Chapter header row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpand)
                    .padding(start = 16.dp, end = 4.dp, top = 12.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (isCollapsed) Icons.Rounded.ExpandMore else Icons.Rounded.ExpandLess,
                    contentDescription = if (isCollapsed) "Rozwiń" else "Zwiń",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = chapter.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (chapter.summary.isNotBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = chapter.summary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "$chapterWords / $chapterGoal słów • ${scenes.size} podczęści",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.testTag("chapter_menu_${chapter.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "Opcje rozdziału",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Edytuj rozdział") },
                            leadingIcon = { Icon(Icons.Rounded.Edit, null) },
                            onClick = {
                                menuExpanded = false
                                onEdit()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Migawki rozdziału") },
                            leadingIcon = { Icon(Icons.Rounded.History, null) },
                            onClick = {
                                menuExpanded = false
                                onSnapshots()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Duplikuj") },
                            leadingIcon = { Icon(Icons.Rounded.ContentCopy, null) },
                            onClick = {
                                menuExpanded = false
                                onDuplicate()
                            }
                        )
                        if (canMoveUp) {
                            DropdownMenuItem(
                                text = { Text("Przesuń w górę") },
                                leadingIcon = { Icon(Icons.Rounded.ArrowUpward, null) },
                                onClick = {
                                    menuExpanded = false
                                    onMoveUp()
                                }
                            )
                        }
                        if (canMoveDown) {
                            DropdownMenuItem(
                                text = { Text("Przesuń w dół") },
                                leadingIcon = { Icon(Icons.Rounded.ArrowDownward, null) },
                                onClick = {
                                    menuExpanded = false
                                    onMoveDown()
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Usuń", color = MaterialTheme.colorScheme.error) },
                            leadingIcon = {
                                Icon(Icons.Rounded.DeleteOutline, null, tint = MaterialTheme.colorScheme.error)
                            },
                            onClick = {
                                menuExpanded = false
                                onDelete()
                            }
                        )
                    }
                }
            }

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .height(3.dp)
                    .clip(RoundedCornerShape(99.dp)),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                strokeCap = StrokeCap.Round,
                drawStopIndicator = {}
            )

            AnimatedVisibility(
                visible = !isCollapsed,
                enter = fadeIn() + expandVertically(spring(stiffness = Spring.StiffnessMediumLow)),
                exit = fadeOut() + shrinkVertically(spring(stiffness = Spring.StiffnessMediumLow))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    scenes.forEachIndexed { idx, scene ->
                        SceneRow(
                            scene = scene,
                            canMoveUp = idx > 0,
                            canMoveDown = idx < scenes.lastIndex,
                            onClick = { onOpenScene(scene.id) },
                            onMoveUp = { onMoveScene(scene.id, -1) },
                            onMoveDown = { onMoveScene(scene.id, 1) },
                            onDuplicate = { onDuplicateScene(scene) },
                            onDelete = { onDeleteScene(scene) }
                        )
                    }

                    TextButton(
                        onClick = onAddScene,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("add_scene_btn_${chapter.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Dodaj podczęść")
                    }
                }
            }
            if (isCollapsed) {
                Spacer(Modifier.height(10.dp))
            }
        }
    }
}

@Composable
private fun SceneRow(
    scene: SceneEntity,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onClick: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val stats = remember(scene.content) { TextAnalytics.statsFor(scene.content) }
    val status = SceneStatus.fromKey(scene.status)
    val goalProgress = if (scene.wordGoal <= 0) 0f else (stats.words.toFloat() / scene.wordGoal).coerceIn(0f, 1f)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("scene_row_${scene.id}")
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 2.dp, top = 10.dp, bottom = 8.dp),
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = scene.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        StatusBadge(status)
                    }
                    if (scene.beat.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = scene.beat,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "${stats.words} / ${scene.wordGoal} słów • ${stats.charsWithSpaces} zn.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.testTag("scene_menu_${scene.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "Opcje podczęści",
                            modifier = Modifier.size(20.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Otwórz w edytorze") },
                            leadingIcon = { Icon(Icons.Rounded.Edit, null) },
                            onClick = {
                                menuExpanded = false
                                onClick()
                            }
                        )
                        if (canMoveUp) {
                            DropdownMenuItem(
                                text = { Text("W górę") },
                                leadingIcon = { Icon(Icons.Rounded.ArrowUpward, null) },
                                onClick = {
                                    menuExpanded = false
                                    onMoveUp()
                                }
                            )
                        }
                        if (canMoveDown) {
                            DropdownMenuItem(
                                text = { Text("W dół") },
                                leadingIcon = { Icon(Icons.Rounded.ArrowDownward, null) },
                                onClick = {
                                    menuExpanded = false
                                    onMoveDown()
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Duplikuj") },
                            leadingIcon = { Icon(Icons.Rounded.ContentCopy, null) },
                            onClick = {
                                menuExpanded = false
                                onDuplicate()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Usuń", color = MaterialTheme.colorScheme.error) },
                            leadingIcon = {
                                Icon(Icons.Rounded.DeleteOutline, null, tint = MaterialTheme.colorScheme.error)
                            },
                            onClick = {
                                menuExpanded = false
                                onDelete()
                            }
                        )
                    }
                }
            }

            LinearProgressIndicator(
                progress = { goalProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                trackColor = MaterialTheme.colorScheme.outlineVariant,
                strokeCap = StrokeCap.Butt,
                drawStopIndicator = {}
            )
        }
    }
}

@Composable
private fun EmptyManuscriptState(
    onNewBook: () -> Unit,
    onAddChapter: () -> Unit,
    onImportJson: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 460.dp)
            .padding(horizontal = 28.dp, vertical = 32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                contentDescription = null,
                modifier = Modifier
                    .padding(20.dp)
                    .size(44.dp),
                tint = MaterialTheme.colorScheme.primary
            )
        }
        Spacer(Modifier.height(20.dp))
        Text(
            text = "Brak zapisanej książki",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Twoja przestrzeń jest pusta i gotowa do pracy offline. Utwórz nową książkę, dodaj rozdział albo zaimportuj kopię zapasową .json.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(24.dp))
        Button(
            onClick = onNewBook,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("empty_new_book_btn")
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Nowa książka")
        }
        Spacer(Modifier.height(10.dp))
        OutlinedButton(
            onClick = onAddChapter,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("empty_add_chapter_btn")
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Nowy rozdział")
        }
        Spacer(Modifier.height(10.dp))
        OutlinedButton(
            onClick = onImportJson,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("empty_import_json_btn")
        ) {
            Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Importuj kopię .json")
        }
    }
}

@Composable
private fun ChapterFormDialog(
    titleHeader: String,
    initialTitle: String,
    initialSummary: String,
    onConfirm: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf(initialTitle) }
    var summary by remember { mutableStateOf(initialSummary) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(titleHeader, style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Tytuł rozdziału") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("chapter_title_input")
                )
                OutlinedTextField(
                    value = summary,
                    onValueChange = { summary = it },
                    label = { Text("Krótkie streszczenie (opcjonalne)") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(title, summary) },
                modifier = Modifier.testTag("save_chapter_button")
            ) {
                Text("Zapisz")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Anuluj") }
        }
    )
}

@Composable
private fun SceneFormDialog(
    onConfirm: (String, String, SceneStatus, Int) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf("") }
    var beat by remember { mutableStateOf("") }
    var goalText by remember { mutableStateOf("500") }
    var status by remember { mutableStateOf(SceneStatus.DRAFT) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("Nowa podczęść", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Tytuł (np. Cel sceny, Konflikt)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("scene_title_input")
                )
                OutlinedTextField(
                    value = beat,
                    onValueChange = { beat = it },
                    label = { Text("Streszczenie / beat") },
                    minLines = 2,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = goalText,
                    onValueChange = { goalText = it.filter(Char::isDigit) },
                    label = { Text("Cel słów") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SceneStatus.entries.forEach { option ->
                        FilterChip(
                            selected = status == option,
                            onClick = { status = option },
                            label = { Text(option.label, maxLines = 1) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val goal = goalText.toIntOrNull()?.coerceAtLeast(50) ?: 500
                    onConfirm(title, beat, status, goal)
                },
                modifier = Modifier.testTag("save_scene_button")
            ) {
                Text("Dodaj")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Anuluj") }
        }
    )
}
