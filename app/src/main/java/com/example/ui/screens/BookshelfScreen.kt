package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.db.BookEntity
import com.example.data.model.BOOK_COVER_PALETTE
import com.example.data.model.BookStatus
import com.example.ui.StudioUiState
import com.example.ui.components.Activity14DaysCard
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.theme.LocalStudioColors

@Composable
fun BookshelfScreen(
    state: StudioUiState,
    onOpenBook: (String) -> Unit,
    onCreateBook: (title: String, subtitle: String, author: String, genre: String, status: String, coverColorHex: Long, wordGoal: Int) -> Unit,
    onUpdateBook: (BookEntity) -> Unit,
    onDuplicateBook: (BookEntity) -> Unit,
    onExportBookJson: (BookEntity) -> Unit,
    onDeleteBook: (String) -> Unit,
    onImportJson: () -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf<BookStatus?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var editingBook by remember { mutableStateOf<BookEntity?>(null) }
    var deletingBook by remember { mutableStateOf<BookEntity?>(null) }

    val filteredBooks = remember(state.books, searchQuery, statusFilter) {
        val q = searchQuery.trim().lowercase()
        state.books.filter { book ->
            val stOk = statusFilter == null || book.status == statusFilter?.key
            val qOk = q.isEmpty() ||
                book.title.lowercase().contains(q) ||
                book.subtitle.lowercase().contains(q) ||
                book.genre.lowercase().contains(q) ||
                book.author.lowercase().contains(q)
            stOk && qOk
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        if (state.books.isEmpty()) {
            EmptyShelfState(
                onCreateBook = { showCreateDialog = true },
                onImportJson = onImportJson,
                modifier = Modifier.align(Alignment.Center)
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 780.dp)
                    .align(Alignment.TopCenter),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Aggregate shelf stats
                item(key = "shelf_stats") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ShelfStatCard(
                            label = "Książki na półce",
                            value = "${state.books.size}",
                            modifier = Modifier.weight(1f)
                        )
                        ShelfStatCard(
                            label = "Łącznie słów",
                            value = "${state.totalShelfWords}",
                            modifier = Modifier.weight(1f)
                        )
                        ShelfStatCard(
                            label = "Rozdziały",
                            value = "${state.allChapters.size}",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // 14-day activity & streak bar chart
                item(key = "shelf_activity_14d") {
                    Activity14DaysCard(
                        logs = state.activityLogs,
                        todayFallbackWords = state.settings.dailyWordsWritten
                    )
                }

                // Search & status filter
                item(key = "shelf_filters") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Szukaj książki, gatunku lub autora…") },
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
                                .testTag("shelf_search_input")
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = statusFilter == null,
                                onClick = { statusFilter = null },
                                label = { Text("Wszystkie") }
                            )
                            BookStatus.entries.forEach { st ->
                                FilterChip(
                                    selected = statusFilter == st,
                                    onClick = { statusFilter = if (statusFilter == st) null else st },
                                    label = { Text(st.label) }
                                )
                            }
                        }
                    }
                }

                if (filteredBooks.isEmpty()) {
                    item(key = "no_matches") {
                        Surface(
                            shape = MaterialTheme.shapes.large,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Brak książek pasujących do wyszukiwania lub filtra.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(20.dp)
                            )
                        }
                    }
                } else {
                    items(filteredBooks, key = { it.id }) { book ->
                        val chapterCount = state.chaptersCountForBook(book.id)
                        val wordCount = state.wordsCountForBook(book.id)
                        val isActive = state.activeBook?.id == book.id
                        BookCoverCard(
                            book = book,
                            isActive = isActive,
                            chapterCount = chapterCount,
                            wordCount = wordCount,
                            onOpen = { onOpenBook(book.id) },
                            onEdit = { editingBook = book },
                            onDuplicate = { onDuplicateBook(book) },
                            onExportJson = { onExportBookJson(book) },
                            onDelete = { deletingBook = book }
                        )
                    }
                }
            }
        }

        if (state.books.isNotEmpty()) {
            ExtendedFloatingActionButton(
                onClick = { showCreateDialog = true },
                icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                text = { Text("Nowa książka") },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp)
                    .testTag("shelf_add_book_fab")
            )
        }
    }

    if (showCreateDialog) {
        BookFormDialog(
            titleHeader = "Nowa książka",
            initial = null,
            onSave = { title, subtitle, author, genre, status, colorHex, goal ->
                onCreateBook(title, subtitle, author, genre, status.key, colorHex, goal)
                showCreateDialog = false
            },
            onDismiss = { showCreateDialog = false }
        )
    }

    editingBook?.let { book ->
        BookFormDialog(
            titleHeader = "Zmień okładkę i dane",
            initial = book,
            onSave = { title, subtitle, author, genre, status, colorHex, goal ->
                onUpdateBook(
                    book.copy(
                        title = title,
                        subtitle = subtitle,
                        author = author,
                        genre = genre,
                        status = status.key,
                        coverColorHex = colorHex,
                        wordGoal = goal
                    )
                )
                editingBook = null
            },
            onDismiss = { editingBook = null }
        )
    }

    deletingBook?.let { book ->
        ConfirmDeleteDialog(
            title = "Usunąć książkę z półki?",
            message = "„${book.title}” wraz ze wszystkimi rozdziałami, podczęściami, Biblią świata i osią czasu zostanie trwale usunięta z urządzenia.",
            onConfirm = {
                onDeleteBook(book.id)
                deletingBook = null
            },
            onDismiss = { deletingBook = null }
        )
    }
}

@Composable
private fun ShelfStatCard(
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
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun BookCoverCard(
    book: BookEntity,
    isActive: Boolean,
    chapterCount: Int,
    wordCount: Int,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onExportJson: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val spineColor = Color(book.coverColorHex.toInt())
    val status = BookStatus.fromKey(book.status)
    val progress = if (book.wordGoal <= 0) 0f else (wordCount.toFloat() / book.wordGoal).coerceIn(0f, 1f)
    val percent = (progress * 100).toInt()
    val extra = LocalStudioColors.current

    val statusColor = when (status) {
        BookStatus.DRAFT -> extra.statusDraft
        BookStatus.IN_PROGRESS -> extra.statusProgress
        BookStatus.EDITING -> MaterialTheme.colorScheme.primary
        BookStatus.DONE -> extra.statusDone
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("book_card_${book.id}")
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onOpen),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (isActive) 1.5.dp else 1.dp,
            color = if (isActive) MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
            else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            // Aesthetic cloth-bound book cover / spine visual
            Box(
                modifier = Modifier
                    .width(74.dp)
                    .height(172.dp)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                spineColor.copy(alpha = 0.82f),
                                spineColor,
                                spineColor.copy(alpha = 0.92f)
                            )
                        )
                    )
            ) {
                // Subtle spine crease + gilded accent line
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = 10.dp)
                        .width(1.5.dp)
                        .fillMaxHeight()
                        .background(Color.White.copy(alpha = 0.2f))
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 14.dp, end = 10.dp)
                        .width(28.dp)
                        .height(1.5.dp)
                        .background(Color(0xFFF3E4C8).copy(alpha = 0.65f))
                )
                Text(
                    text = book.title.take(2).uppercase(),
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color(0xFFF6EFE2),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(start = 6.dp)
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(bottom = 14.dp, end = 10.dp)
                        .width(28.dp)
                        .height(1.5.dp)
                        .background(Color(0xFFF3E4C8).copy(alpha = 0.65f))
                )
            }

            // Card details & actions
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(99.dp),
                            color = statusColor.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, statusColor.copy(alpha = 0.35f))
                        ) {
                            Text(
                                text = status.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = statusColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                        if (isActive) {
                            Text(
                                text = "• Aktywna",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Box {
                        IconButton(
                            onClick = { menuExpanded = true },
                            modifier = Modifier.testTag("book_menu_${book.id}")
                        ) {
                            Icon(
                                Icons.Rounded.MoreVert,
                                contentDescription = "Opcje książki",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Zmień okładkę / tytuł") },
                                leadingIcon = { Icon(Icons.Rounded.Edit, null) },
                                onClick = {
                                    menuExpanded = false
                                    onEdit()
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
                            DropdownMenuItem(
                                text = { Text("Eksportuj .json") },
                                leadingIcon = { Icon(Icons.Rounded.Save, null) },
                                onClick = {
                                    menuExpanded = false
                                    onExportJson()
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

                Column(
                    modifier = Modifier.padding(end = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = book.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val metaLine = listOf(book.subtitle, book.genre, book.author)
                        .filter { it.isNotBlank() }
                        .joinToString(" • ")
                    if (metaLine.isNotBlank()) {
                        Text(
                            text = metaLine,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Column(
                    modifier = Modifier.padding(end = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "$chapterCount rozdz. • $wordCount / ${book.wordGoal} słów ($percent%)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(99.dp)),
                        color = spineColor,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        strokeCap = StrokeCap.Round,
                        drawStopIndicator = {}
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 8.dp, top = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = onOpen,
                        modifier = Modifier.testTag("open_book_btn_${book.id}")
                    ) {
                        Text("Otwórz")
                    }
                    OutlinedButton(onClick = onEdit) {
                        Text("Okładka", maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyShelfState(
    onCreateBook: () -> Unit,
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
                imageVector = Icons.Rounded.Bookmarks,
                contentDescription = null,
                modifier = Modifier
                    .padding(20.dp)
                    .size(44.dp),
                tint = MaterialTheme.colorScheme.primary
            )
        }
        Spacer(Modifier.height(20.dp))
        Text(
            text = "Twoja Półka jest pusta",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Utwórz pierwszą książkę albo zaimportuj kopię zapasową .json. Wszystko zapisuje się lokalnie na Twoim urządzeniu.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(24.dp))
        Button(
            onClick = onCreateBook,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("shelf_empty_new_book_btn")
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Nowa książka")
        }
        Spacer(Modifier.height(10.dp))
        OutlinedButton(
            onClick = onImportJson,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("shelf_empty_import_json_btn")
        ) {
            Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Importuj kopię .json")
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BookFormDialog(
    titleHeader: String,
    initial: BookEntity?,
    onSave: (title: String, subtitle: String, author: String, genre: String, status: BookStatus, coverColorHex: Long, wordGoal: Int) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf(initial?.title.orEmpty()) }
    var subtitle by remember { mutableStateOf(initial?.subtitle.orEmpty()) }
    var author by remember { mutableStateOf(initial?.author.orEmpty()) }
    var genre by remember { mutableStateOf(initial?.genre.orEmpty()) }
    var goalText by remember { mutableStateOf((initial?.wordGoal ?: 50000).toString()) }
    var status by remember { mutableStateOf(BookStatus.fromKey(initial?.status)) }
    var selectedColor by remember {
        mutableLongStateOf(initial?.coverColorHex ?: BOOK_COVER_PALETTE.first().argbHex)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(titleHeader, style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Tytuł książki") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("book_form_title_input")
                )
                OutlinedTextField(
                    value = subtitle,
                    onValueChange = { subtitle = it },
                    label = { Text("Podtytuł (opcjonalnie)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = genre,
                        onValueChange = { genre = it },
                        label = { Text("Gatunek") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = goalText,
                        onValueChange = { goalText = it.filter(Char::isDigit) },
                        label = { Text("Cel słów") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.width(116.dp)
                    )
                }
                OutlinedTextField(
                    value = author,
                    onValueChange = { author = it },
                    label = { Text("Autor (opcjonalnie)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "Status książki",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    BookStatus.entries.forEach { st ->
                        FilterChip(
                            selected = status == st,
                            onClick = { status = st },
                            label = { Text(st.label, maxLines = 1) }
                        )
                    }
                }

                Text(
                    text = "Kolor grzbietu i okładki",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BOOK_COVER_PALETTE.forEach { option ->
                        val isSelected = selectedColor == option.argbHex
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color(option.argbHex.toInt()))
                                .border(
                                    width = if (isSelected) 2.5.dp else 1.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.onSurface
                                    else Color.White.copy(alpha = 0.25f),
                                    shape = CircleShape
                                )
                                .clickable { selectedColor = option.argbHex },
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) {
                                Icon(
                                    Icons.Rounded.Check,
                                    contentDescription = option.name,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val goal = goalText.toIntOrNull()?.coerceAtLeast(100) ?: 50000
                    onSave(
                        title.trim().ifEmpty { "Nowa książka" },
                        subtitle.trim(),
                        author.trim(),
                        genre.trim(),
                        status,
                        selectedColor,
                        goal
                    )
                },
                modifier = Modifier.testTag("book_form_save_btn")
            ) {
                Text(if (initial == null) "Utwórz" else "Zapisz")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Anuluj") }
        }
    )
}
