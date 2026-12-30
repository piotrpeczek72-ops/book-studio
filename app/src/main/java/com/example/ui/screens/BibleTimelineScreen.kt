package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.db.BibleEntryEntity
import com.example.data.db.ChapterEntity
import com.example.data.db.TimelineEventEntity
import com.example.data.model.BibleCategory
import com.example.ui.StudioUiState
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.PlotMatrixPanel
import com.example.ui.components.categoryAccentColor

@Composable
fun BibleTimelineScreen(
    state: StudioUiState,
    onSaveBibleEntry: (BibleEntryEntity) -> Unit,
    onDeleteBibleEntry: (String) -> Unit,
    onSaveTimelineEvent: (TimelineEventEntity) -> Unit,
    onMoveTimelineEvent: (String, Int) -> Unit,
    onDeleteTimelineEvent: (String) -> Unit,
    onJumpToChapter: (String) -> Unit,
    onAddPlotThread: (String, Long) -> Unit = { _, _ -> },
    onDeletePlotThread: (String) -> Unit = {},
    onSetChapterPov: (ChapterEntity, String) -> Unit = { _, _ -> },
    onCycleMatrixCell: (String, String) -> Unit = { _, _ -> },
    onSaveMatrixCellDetails: (String, String, Int, String) -> Unit = { _, _, _, _ -> },
    modifier: Modifier = Modifier
) {
    var subTab by remember { mutableIntStateOf(0) } // 0 = Karty, 1 = Oś czasu, 2 = Macierz
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<BibleCategory?>(null) }
    var selectedTag by remember { mutableStateOf<String?>(null) }

    var editingEntry by remember { mutableStateOf<BibleEntryEntity?>(null) }
    var showNewEntryDialog by remember { mutableStateOf(false) }
    var deletingEntry by remember { mutableStateOf<BibleEntryEntity?>(null) }

    var editingEvent by remember { mutableStateOf<TimelineEventEntity?>(null) }
    var showNewEventDialog by remember { mutableStateOf(false) }
    var deletingEvent by remember { mutableStateOf<TimelineEventEntity?>(null) }

    val chapterMap = remember(state.chapters) { state.chapters.associateBy { it.id } }

    val allTags = remember(state.bibleEntries) {
        state.bibleEntries.flatMap { it.tagsList() }.distinct().sortedBy { it.lowercase() }
    }

    val filteredEntries = remember(state.bibleEntries, searchQuery, selectedCategory, selectedTag) {
        val q = searchQuery.trim().lowercase()
        state.bibleEntries.filter { entry ->
            val catOk = selectedCategory == null || entry.category == selectedCategory?.key
            val tagOk = selectedTag == null || entry.tagsList().any { it.equals(selectedTag, ignoreCase = true) }
            val queryOk = q.isEmpty() ||
                entry.name.lowercase().contains(q) ||
                entry.description.lowercase().contains(q) ||
                entry.currentState.lowercase().contains(q) ||
                entry.tagsCsv.lowercase().contains(q)
            catOk && tagOk && queryOk
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .align(Alignment.TopCenter)
        ) {
            // Segmented switch between Karty Biblii, Oś czasu & Macierz wątków/POV
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                SegmentedButton(
                    selected = subTab == 0,
                    onClick = { subTab = 0 },
                    shape = SegmentedButtonDefaults.itemShape(0, 3),
                    icon = { Icon(Icons.Rounded.AutoStories, null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("bible_tab_cards")
                ) {
                    Text("Biblia", maxLines = 1)
                }
                SegmentedButton(
                    selected = subTab == 1,
                    onClick = { subTab = 1 },
                    shape = SegmentedButtonDefaults.itemShape(1, 3),
                    icon = { Icon(Icons.Rounded.Timeline, null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("bible_tab_timeline")
                ) {
                    Text("Oś czasu", maxLines = 1)
                }
                SegmentedButton(
                    selected = subTab == 2,
                    onClick = { subTab = 2 },
                    shape = SegmentedButtonDefaults.itemShape(2, 3),
                    icon = { Icon(Icons.Rounded.GridView, null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("bible_tab_matrix")
                ) {
                    Text("Macierz", maxLines = 1)
                }
            }

            if (subTab == 0) {
                // Search & Filters
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Szukaj w Biblii świata…") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Rounded.Clear, contentDescription = "Wyczyść")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .testTag("bible_search_input")
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = selectedCategory == null,
                        onClick = { selectedCategory = null },
                        label = { Text("Wszystkie") }
                    )
                    BibleCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
                            label = { Text(cat.label) }
                        )
                    }
                }

                if (allTags.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(start = 16.dp, end = 16.dp, bottom = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        allTags.forEach { tag ->
                            val isSelected = selectedTag.equals(tag, ignoreCase = true)
                            FilterChip(
                                selected = isSelected,
                                onClick = { selectedTag = if (isSelected) null else tag },
                                label = { Text("#$tag", style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }

                if (filteredEntries.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (state.bibleEntries.isEmpty()) {
                                "Dodaj pierwszą kartę postaci, miejsca lub zasady świata."
                            } else {
                                "Brak kart pasujących do filtra."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filteredEntries, key = { it.id }) { entry ->
                            BibleEntryCard(
                                entry = entry,
                                chapterMap = chapterMap,
                                onEdit = { editingEntry = entry },
                                onDelete = { deletingEntry = entry },
                                onJumpToChapter = onJumpToChapter
                            )
                        }
                    }
                }
            } else if (subTab == 1) {
                // Timeline View
                if (state.timelineEvents.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Dodaj pierwsze wydarzenie na osi czasu książki.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        itemsIndexed(state.timelineEvents, key = { _, e -> e.id }) { idx, event ->
                            TimelineEventCard(
                                event = event,
                                linkedChapter = event.linkedChapterId?.let { chapterMap[it] },
                                canMoveUp = idx > 0,
                                canMoveDown = idx < state.timelineEvents.lastIndex,
                                onMoveUp = { onMoveTimelineEvent(event.id, -1) },
                                onMoveDown = { onMoveTimelineEvent(event.id, 1) },
                                onEdit = { editingEvent = event },
                                onDelete = { deletingEvent = event },
                                onJumpToChapter = onJumpToChapter
                            )
                        }
                    }
                }
            } else {
                PlotMatrixPanel(
                    chapters = state.chapters,
                    bibleEntries = state.bibleEntries,
                    plotThreads = state.plotThreads,
                    matrixCells = state.matrixCells,
                    onAddThread = onAddPlotThread,
                    onDeleteThread = onDeletePlotThread,
                    onSetChapterPov = onSetChapterPov,
                    onCycleCell = onCycleMatrixCell,
                    onSaveCellDetails = onSaveMatrixCellDetails,
                    onJumpToChapter = onJumpToChapter
                )
            }
        }

        if (subTab != 2) {
            FloatingActionButton(
            onClick = {
                if (subTab == 0) showNewEntryDialog = true else showNewEventDialog = true
            },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("bible_add_fab")
        ) {
            Icon(
                Icons.Rounded.Add,
                contentDescription = if (subTab == 0) "Nowa karta Biblii" else "Nowe wydarzenie"
            )
            }
        }
    }

    if (showNewEntryDialog) {
        BibleEntryFormDialog(
            initial = null,
            chapters = state.chapters,
            onSave = {
                onSaveBibleEntry(it)
                showNewEntryDialog = false
            },
            onDismiss = { showNewEntryDialog = false }
        )
    }

    editingEntry?.let { entry ->
        BibleEntryFormDialog(
            initial = entry,
            chapters = state.chapters,
            onSave = {
                onSaveBibleEntry(it)
                editingEntry = null
            },
            onDismiss = { editingEntry = null }
        )
    }

    deletingEntry?.let { entry ->
        ConfirmDeleteDialog(
            title = "Usunąć kartę?",
            message = "Karta „${entry.name}” zostanie usunięta z Biblii świata.",
            onConfirm = {
                onDeleteBibleEntry(entry.id)
                deletingEntry = null
            },
            onDismiss = { deletingEntry = null }
        )
    }

    if (showNewEventDialog) {
        TimelineEventFormDialog(
            initial = null,
            chapters = state.chapters,
            onSave = {
                onSaveTimelineEvent(it)
                showNewEventDialog = false
            },
            onDismiss = { showNewEventDialog = false }
        )
    }

    editingEvent?.let { ev ->
        TimelineEventFormDialog(
            initial = ev,
            chapters = state.chapters,
            onSave = {
                onSaveTimelineEvent(it)
                editingEvent = null
            },
            onDismiss = { editingEvent = null }
        )
    }

    deletingEvent?.let { ev ->
        ConfirmDeleteDialog(
            title = "Usunąć wydarzenie?",
            message = "„${ev.title}” zostanie usunięte z osi czasu.",
            onConfirm = {
                onDeleteTimelineEvent(ev.id)
                deletingEvent = null
            },
            onDismiss = { deletingEvent = null }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BibleEntryCard(
    entry: BibleEntryEntity,
    chapterMap: Map<String, ChapterEntity>,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onJumpToChapter: (String) -> Unit
) {
    val category = BibleCategory.fromKey(entry.category)
    val accent = categoryAccentColor(category)
    val tags = entry.tagsList()
    val linkedChapters = entry.linkedChapterIds().mapNotNull { chapterMap[it] }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onEdit),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(99.dp),
                    color = accent.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
                ) {
                    Text(
                        text = category.singular,
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onEdit) {
                    Icon(
                        Icons.Rounded.Edit,
                        contentDescription = "Edytuj kartę",
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Rounded.DeleteOutline,
                        contentDescription = "Usuń kartę",
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.error.copy(alpha = 0.85f)
                    )
                }
            }

            Text(
                text = entry.name,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )

            if (entry.description.isNotBlank()) {
                Text(
                    text = entry.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.9f)
                )
            }

            if (entry.currentState.isNotBlank()) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                        Text(
                            text = "STAN AKTUALNY",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = entry.currentState,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            if (tags.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    tags.forEach { tag ->
                        Text(
                            text = "#$tag",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (linkedChapters.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    linkedChapters.forEach { ch ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onJumpToChapter(ch.id) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.MenuBook,
                                    contentDescription = null,
                                    modifier = Modifier.size(13.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = ch.title,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TimelineEventCard(
    event: TimelineEventEntity,
    linkedChapter: ChapterEntity?,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onJumpToChapter: (String) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        Column(
            modifier = Modifier
                .width(24.dp)
                .padding(top = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
            )
            Box(
                modifier = Modifier
                    .width(2.dp)
                    .height(92.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant)
            )
        }
        Spacer(Modifier.width(8.dp))
        Surface(
            modifier = Modifier
                .weight(1f)
                .clip(MaterialTheme.shapes.large)
                .clickable(onClick = onEdit),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = event.dateLabel.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    if (canMoveUp) {
                        IconButton(onClick = onMoveUp) {
                            Icon(Icons.Rounded.ArrowUpward, contentDescription = "Wcześniej", modifier = Modifier.size(18.dp))
                        }
                    }
                    if (canMoveDown) {
                        IconButton(onClick = onMoveDown) {
                            Icon(Icons.Rounded.ArrowDownward, contentDescription = "Później", modifier = Modifier.size(18.dp))
                        }
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = "Usuń",
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.error.copy(alpha = 0.85f)
                        )
                    }
                }
                Text(
                    text = event.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (event.description.isNotBlank()) {
                    Text(
                        text = event.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                linkedChapter?.let { ch ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onJumpToChapter(ch.id) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.MenuBook,
                                contentDescription = null,
                                modifier = Modifier.size(13.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Przejdź: ${ch.title}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BibleEntryFormDialog(
    initial: BibleEntryEntity?,
    chapters: List<ChapterEntity>,
    onSave: (BibleEntryEntity) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var category by remember { mutableStateOf(BibleCategory.fromKey(initial?.category)) }
    var tagsCsv by remember { mutableStateOf(initial?.tagsCsv.orEmpty()) }
    var description by remember { mutableStateOf(initial?.description.orEmpty()) }
    var currentState by remember { mutableStateOf(initial?.currentState.orEmpty()) }
    var selectedChapters by remember {
        mutableStateOf(initial?.linkedChapterIds()?.toSet().orEmpty())
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(if (initial == null) "Nowa karta Biblii" else "Edytuj kartę") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nazwa") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    BibleCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.singular) }
                        )
                    }
                }
                OutlinedTextField(
                    value = tagsCsv,
                    onValueChange = { tagsCsv = it },
                    label = { Text("Tagi (oddzielone przecinkiem)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Opis") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = currentState,
                    onValueChange = { currentState = it },
                    label = { Text("Stan aktualny (lokalizacja, status, relacje)") },
                    minLines = 2,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                if (chapters.isNotEmpty()) {
                    Text(
                        text = "Powiązane rozdziały",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        chapters.forEach { ch ->
                            val selected = ch.id in selectedChapters
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    selectedChapters = if (selected) selectedChapters - ch.id else selectedChapters + ch.id
                                },
                                label = { Text(ch.title, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank(),
                onClick = {
                    onSave(
                        BibleEntryEntity(
                            id = initial?.id.orEmpty(),
                            name = name.trim(),
                            category = category.key,
                            tagsCsv = tagsCsv,
                            description = description.trim(),
                            linkedChapterIdsCsv = selectedChapters.joinToString(", "),
                            currentState = currentState.trim()
                        )
                    )
                }
            ) {
                Text("Zapisz")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Anuluj") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TimelineEventFormDialog(
    initial: TimelineEventEntity?,
    chapters: List<ChapterEntity>,
    onSave: (TimelineEventEntity) -> Unit,
    onDismiss: () -> Unit
) {
    var dateLabel by remember { mutableStateOf(initial?.dateLabel.orEmpty()) }
    var title by remember { mutableStateOf(initial?.title.orEmpty()) }
    var description by remember { mutableStateOf(initial?.description.orEmpty()) }
    var linkedChapterId by remember { mutableStateOf(initial?.linkedChapterId) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(if (initial == null) "Nowe wydarzenie" else "Edytuj wydarzenie") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = dateLabel,
                    onValueChange = { dateLabel = it },
                    label = { Text("Data / epoka (np. Dzień 2, świt)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Tytuł wydarzenia") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Krótki opis") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
                if (chapters.isNotEmpty()) {
                    Text(
                        text = "Powiązany rozdział",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FilterChip(
                            selected = linkedChapterId == null,
                            onClick = { linkedChapterId = null },
                            label = { Text("Brak") }
                        )
                        chapters.forEach { ch ->
                            FilterChip(
                                selected = linkedChapterId == ch.id,
                                onClick = { linkedChapterId = ch.id },
                                label = { Text(ch.title, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = title.isNotBlank(),
                onClick = {
                    onSave(
                        TimelineEventEntity(
                            id = initial?.id.orEmpty(),
                            dateLabel = dateLabel.trim().ifEmpty { "Bez daty" },
                            title = title.trim(),
                            description = description.trim(),
                            linkedChapterId = linkedChapterId,
                            orderIndex = initial?.orderIndex ?: 0
                        )
                    )
                }
            ) {
                Text("Zapisz")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Anuluj") }
        }
    )
}
