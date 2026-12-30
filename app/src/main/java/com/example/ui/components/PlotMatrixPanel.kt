package com.example.ui.components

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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.db.BibleEntryEntity
import com.example.data.db.ChapterEntity
import com.example.data.db.MatrixCellEntity
import com.example.data.db.PlotThreadEntity
import com.example.data.model.BibleCategory
import com.example.ui.theme.LocalStudioColors

private val THREAD_PALETTE = listOf(
    0xFFD9A04AL, // Amber
    0xFF6FBF8BL, // Sage
    0xFF73B09DL, // Teal
    0xFF9B9AD6L, // Slate Violet
    0xFFD1828AL, // Dusty Rose
    0xFFD99B66L  // Terracotta
)

private data class MatrixRowItem(
    val rowKey: String,
    val label: String,
    val subtitle: String,
    val color: Color,
    val deletableThread: PlotThreadEntity? = null
)

@Composable
fun PlotMatrixPanel(
    chapters: List<ChapterEntity>,
    bibleEntries: List<BibleEntryEntity>,
    plotThreads: List<PlotThreadEntity>,
    matrixCells: List<MatrixCellEntity>,
    onAddThread: (name: String, colorHex: Long) -> Unit,
    onDeleteThread: (String) -> Unit,
    onSetChapterPov: (ChapterEntity, String) -> Unit,
    onCycleCell: (chapterId: String, rowKey: String) -> Unit,
    onSaveCellDetails: (chapterId: String, rowKey: String, intensity: Int, note: String) -> Unit,
    onJumpToChapter: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showAddThread by remember { mutableStateOf(false) }
    var povDialogChapter by remember { mutableStateOf<ChapterEntity?>(null) }
    var cellDialogTarget by remember { mutableStateOf<Triple<ChapterEntity, MatrixRowItem, MatrixCellEntity?>?>(null) }

    val characters = remember(bibleEntries) {
        bibleEntries.filter { it.category == BibleCategory.CHARACTER.key }
            .sortedBy { it.name.lowercase() }
    }
    val charMap = remember(characters) { characters.associateBy { it.id } }

    val extra = LocalStudioColors.current
    val rows = remember(plotThreads, characters, extra) {
        buildList {
            plotThreads.sortedBy { it.orderIndex }.forEach { t ->
                add(
                    MatrixRowItem(
                        rowKey = "thread:${t.id}",
                        label = t.name,
                        subtitle = "Wątek",
                        color = Color(t.colorHex.toInt()),
                        deletableThread = t
                    )
                )
            }
            characters.forEach { ch ->
                add(
                    MatrixRowItem(
                        rowKey = "char:${ch.id}",
                        label = ch.name,
                        subtitle = "Postać",
                        color = extra.catCharacter
                    )
                )
            }
        }
    }

    val cellMap = remember(matrixCells) {
        matrixCells.associateBy { "${it.chapterId}::${it.rowKey}" }
    }

    // Detect repeated consecutive POVs
    val repeatedPovChapterIds = remember(chapters) {
        val flagged = mutableSetOf<String>()
        for (i in 1 until chapters.size) {
            val prev = chapters[i - 1].povCharacterId
            val curr = chapters[i].povCharacterId
            if (curr.isNotBlank() && curr == prev) {
                flagged += chapters[i - 1].id
                flagged += chapters[i].id
            }
        }
        flagged
    }

    val emptyGapChapters = remember(chapters, rows, cellMap) {
        chapters.count { ch ->
            rows.none { row -> (cellMap["${ch.id}::${row.rowKey}"]?.intensity ?: 0) > 0 }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header & warnings summary
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.GridView, null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text("Macierz wątków i POV", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Dotknij pola: 0 → 1 → 2 → 3. Wiersz POV wykrywa powtórzenia.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = { showAddThread = true },
                        modifier = Modifier.testTag("matrix_add_thread_btn")
                    ) {
                        Icon(Icons.Rounded.Add, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Wątek", maxLines = 1)
                    }
                }

                // Legend
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LegendDot(color = Color.Transparent, border = MaterialTheme.colorScheme.outlineVariant, label = "Luka (0)")
                    LegendDot(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f), border = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f), label = "Wzmianka (1)")
                    LegendDot(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f), border = MaterialTheme.colorScheme.primary, label = "Ważny (2)")
                    LegendDot(color = MaterialTheme.colorScheme.primary, border = MaterialTheme.colorScheme.primary, label = "Zwrot (3)")
                }

                if (repeatedPovChapterIds.isNotEmpty() || (rows.isNotEmpty() && emptyGapChapters > 0)) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (repeatedPovChapterIds.isNotEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Rounded.WarningAmber, null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                                    Text(
                                        text = "Powtarzający się POV (${repeatedPovChapterIds.size} rozdz.)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }
                        if (rows.isNotEmpty() && emptyGapChapters > 0) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Text(
                                    text = "Luki: $emptyGapChapters rozdz. bez wątku",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (chapters.isEmpty()) {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Dodaj pierwszy rozdział w zakładce „Rozdziały”, aby uzupełniać macierz wątków i POV.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(20.dp)
                )
            }
        } else {
            val hScroll = rememberScrollState()
            val labelColWidth = 128.dp
            val cellWidth = 86.dp

            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    // Sticky left column (row labels)
                    Column(
                        modifier = Modifier
                            .width(labelColWidth)
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                    ) {
                        // Corner header
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .padding(horizontal = 10.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Text(
                                text = "Wątek / Postać",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        // POV row header
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
                                .padding(horizontal = 10.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Column {
                                Text(
                                    text = "POV rozdziału",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "narrator",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        rows.forEach { row ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
                                    .padding(start = 8.dp, end = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(row.color)
                                )
                                Spacer(Modifier.width(6.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = row.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = row.subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                row.deletableThread?.let { t ->
                                    IconButton(onClick = { onDeleteThread(t.id) }) {
                                        Icon(
                                            Icons.Rounded.DeleteOutline,
                                            contentDescription = "Usuń wątek",
                                            modifier = Modifier.size(16.dp),
                                            tint = MaterialTheme.colorScheme.error.copy(alpha = 0.7f)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Scrollable chapter columns
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(hScroll)
                    ) {
                        chapters.forEachIndexed { idx, ch ->
                            val isPovRepeated = ch.id in repeatedPovChapterIds
                            val povChar = charMap[ch.povCharacterId]
                            Column(modifier = Modifier.width(cellWidth)) {
                                // Chapter column header
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(54.dp)
                                        .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
                                        .clickable { onJumpToChapter(ch.id) }
                                        .padding(horizontal = 6.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = "R${idx + 1}",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = ch.title,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }

                                // POV cell
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .background(
                                            if (isPovRepeated) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                                            else Color.Transparent
                                        )
                                        .border(
                                            width = if (isPovRepeated) 1.dp else 0.5.dp,
                                            color = if (isPovRepeated) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.outlineVariant
                                        )
                                        .clickable { povDialogChapter = ch }
                                        .padding(4.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = povChar?.name?.take(10) ?: "—",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isPovRepeated) MaterialTheme.colorScheme.onPrimaryContainer
                                            else if (povChar != null) MaterialTheme.colorScheme.onSurface
                                            else MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (isPovRepeated) {
                                            Text(
                                                text = "powt.!",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }

                                // Thread / Character cells
                                rows.forEach { row ->
                                    val cell = cellMap["${ch.id}::${row.rowKey}"]
                                    val intensity = cell?.intensity ?: 0
                                    val cellBg = when (intensity) {
                                        1 -> row.color.copy(alpha = 0.22f)
                                        2 -> row.color.copy(alpha = 0.52f)
                                        3 -> row.color
                                        else -> Color.Transparent
                                    }
                                    val cellLabel = when (intensity) {
                                        1 -> "•"
                                        2 -> "••"
                                        3 -> "•••"
                                        else -> ""
                                    }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(50.dp)
                                            .background(cellBg)
                                            .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
                                            .clickable { onCycleCell(ch.id, row.rowKey) }
                                            .padding(4.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            if (cellLabel.isNotEmpty()) {
                                                Text(
                                                    text = cellLabel,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = if (intensity == 3) Color(0xFF1A140B)
                                                    else MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                            if (!cell?.note.isNullOrBlank()) {
                                                Text(
                                                    text = "✎",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (intensity == 3) Color(0xFF1A140B)
                                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (rows.isEmpty()) {
                Text(
                    text = "Wskazówka: dodaj własny wątek przyciskiem „Wątek” albo utwórz karty postaci w zakładce „Biblia”, aby pojawiły się automatycznie jako wiersze macierzy.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    if (showAddThread) {
        AddThreadDialog(
            onSave = { name, color ->
                onAddThread(name, color)
                showAddThread = false
            },
            onDismiss = { showAddThread = false }
        )
    }

    povDialogChapter?.let { ch ->
        PovPickerDialog(
            chapterTitle = ch.title,
            currentPovId = ch.povCharacterId,
            characters = characters,
            onSelect = { id ->
                onSetChapterPov(ch, id)
                povDialogChapter = null
            },
            onDismiss = { povDialogChapter = null }
        )
    }

    cellDialogTarget?.let { (ch, row, existing) ->
        var level by remember(existing) { mutableIntStateOf(existing?.intensity ?: 0) }
        var note by remember(existing) { mutableStateOf(existing?.note.orEmpty()) }
        AlertDialog(
            onDismissRequest = { cellDialogTarget = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("${row.label} • ${ch.title}", style = MaterialTheme.typography.titleMedium) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(0 to "Brak", 1 to "Wzmianka", 2 to "Ważny", 3 to "Zwrot").forEach { (lv, lbl) ->
                            FilterChip(selected = level == lv, onClick = { level = lv }, label = { Text(lbl) })
                        }
                    }
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("Notatka komórki") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onSaveCellDetails(ch.id, row.rowKey, level, note)
                    cellDialogTarget = null
                }) { Text("Zapisz") }
            },
            dismissButton = {
                TextButton(onClick = { cellDialogTarget = null }) { Text("Anuluj") }
            }
        )
    }
}

@Composable
private fun LegendDot(color: Color, border: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(color)
                .border(1.dp, border, RoundedCornerShape(3.dp))
        )
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddThreadDialog(
    onSave: (String, Long) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var colorHex by remember { mutableLongStateOf(THREAD_PALETTE.first()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("Nowy wątek fabularny", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nazwa wątku (np. Tajemnica listu)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    THREAD_PALETTE.forEach { hex ->
                        val selected = colorHex == hex
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color(hex.toInt()))
                                .border(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.onSurface else Color.White.copy(alpha = 0.25f),
                                    shape = CircleShape
                                )
                                .clickable { colorHex = hex },
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) Icon(Icons.Rounded.Check, null, tint = Color(0xFF1A140B), modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(enabled = name.isNotBlank(), onClick = { onSave(name, colorHex) }) {
                Text("Dodaj")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Anuluj") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PovPickerDialog(
    chapterTitle: String,
    currentPovId: String,
    characters: List<BibleEntryEntity>,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("POV: $chapterTitle", style = MaterialTheme.typography.titleLarge) },
        text = {
            if (characters.isEmpty()) {
                Text(
                    text = "Dodaj najpierw karty postaci w zakładce „Biblia”, aby przypisywać punkt widzenia (POV) do rozdziałów.",
                    style = MaterialTheme.typography.bodyMedium
                )
            } else {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = currentPovId.isBlank(),
                        onClick = { onSelect("") },
                        label = { Text("Brak") }
                    )
                    characters.forEach { ch ->
                        FilterChip(
                            selected = currentPovId == ch.id,
                            onClick = { onSelect(ch.id) },
                            label = { Text(ch.name) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Zamknij") }
        }
    )
}
