package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.DiffEngine
import com.example.data.DiffType
import com.example.data.db.SnapshotEntity
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalStudioColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SnapshotsSheet(
    scopeLabel: String,
    targetTitle: String,
    currentWordCount: Int,
    currentTextForDiff: String,
    snapshots: List<SnapshotEntity>,
    onSaveSnapshot: (note: String) -> Unit,
    onRestoreSnapshot: (SnapshotEntity) -> Unit,
    onDeleteSnapshot: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var noteInput by remember { mutableStateOf("") }
    var diffSnapshot by remember { mutableStateOf<SnapshotEntity?>(null) }
    var restoreConfirm by remember { mutableStateOf<SnapshotEntity?>(null) }
    val dateFmt = remember { SimpleDateFormat("dd.MM.yyyy • HH:mm", Locale("pl", "PL")) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Migawki ($scopeLabel)",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "$targetTitle • teraz $currentWordCount sł.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Save new snapshot card
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = noteInput,
                        onValueChange = { noteInput = it },
                        label = { Text("Notatka do migawki (opcjonalnie)") },
                        placeholder = { Text("np. przed skróceniem dialogu…") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("snapshot_note_input")
                    )
                    Button(
                        onClick = {
                            onSaveSnapshot(noteInput)
                            noteInput = ""
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("save_snapshot_btn")
                    ) {
                        Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Zapisz migawkę teraz")
                    }
                }
            }

            if (snapshots.isEmpty()) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Brak zapisanych migawek. Zapisz wersję zapasową przed większymi zmianami, aby potem porównać różnice lub przywrócić jednym kliknięciem.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            } else {
                Text(
                    text = "Historia wersji (${snapshots.size})",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                snapshots.forEach { snap ->
                    val wordDiff = currentWordCount - snap.wordCount
                    val diffBadge = when {
                        wordDiff > 0 -> "+$wordDiff sł. teraz"
                        wordDiff < 0 -> "$wordDiff sł. teraz"
                        else -> "bez zmian słów"
                    }
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = dateFmt.format(Date(snap.createdAt)),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "${snap.wordCount} słów • $diffBadge",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { onDeleteSnapshot(snap.id) }) {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = "Usuń migawkę",
                                        modifier = Modifier.size(18.dp),
                                        tint = MaterialTheme.colorScheme.error.copy(alpha = 0.85f)
                                    )
                                }
                            }
                            if (snap.note.isNotBlank()) {
                                Text(
                                    text = snap.note,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { diffSnapshot = snap },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.CompareArrows, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Różnice (diff)", maxLines = 1)
                                }
                                Button(
                                    onClick = { restoreConfirm = snap },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.Restore, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Przywróć", maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    diffSnapshot?.let { snap ->
        val snapText = remember(snap) {
            if (snap.scopeType == "scene") {
                DiffEngine.decodeSceneSnapshot(snap.payloadJson)?.content.orEmpty()
            } else {
                DiffEngine.decodeChapterSnapshot(snap.payloadJson)?.let {
                    DiffEngine.chapterDataToPlainText(it)
                }.orEmpty()
            }
        }
        val diff = remember(snapText, currentTextForDiff) {
            DiffEngine.computeLineDiff(oldText = snapText, newText = currentTextForDiff)
        }
        val extra = LocalStudioColors.current
        val addedBg = if (extra.isDark) Color(0xFF1F3828) else Color(0xFFDFF4E5)
        val removedBg = if (extra.isDark) Color(0xFF3E2020) else Color(0xFFFBE1DF)
        val addedText = if (extra.isDark) Color(0xFF9EE0B5) else Color(0xFF1B5E34)
        val removedText = if (extra.isDark) Color(0xFFF5A9A2) else Color(0xFF8C2119)

        AlertDialog(
            onDismissRequest = { diffSnapshot = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Column {
                    Text("Porównanie wersji", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "+${diff.addedCount} dod. • −${diff.removedCount} usun. (migawka → teraz)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            text = {
                if (diff.addedCount == 0 && diff.removedCount == 0) {
                    Text(
                        text = "Brak różnic — aktualny tekst jest identyczny z tą migawką.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                } else {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .verticalScroll(rememberScrollState())
                                .horizontalScroll(rememberScrollState())
                                .padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            diff.lines.forEach { line ->
                                val bg = when (line.type) {
                                    DiffType.ADDED -> addedBg
                                    DiffType.REMOVED -> removedBg
                                    DiffType.EQUAL -> Color.Transparent
                                }
                                val fg = when (line.type) {
                                    DiffType.ADDED -> addedText
                                    DiffType.REMOVED -> removedText
                                    DiffType.EQUAL -> MaterialTheme.colorScheme.onSurfaceVariant
                                }
                                val prefix = when (line.type) {
                                    DiffType.ADDED -> "+ "
                                    DiffType.REMOVED -> "− "
                                    DiffType.EQUAL -> "  "
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(bg, RoundedCornerShape(4.dp))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = "$prefix${line.text.ifEmpty { " " }}",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 11.sp,
                                        lineHeight = 16.sp,
                                        fontWeight = if (line.type != DiffType.EQUAL) FontWeight.Medium else FontWeight.Normal,
                                        color = fg
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    diffSnapshot = null
                    restoreConfirm = snap
                }) {
                    Text("Przywróć tę wersję")
                }
            },
            dismissButton = {
                TextButton(onClick = { diffSnapshot = null }) { Text("Zamknij") }
            }
        )
    }

    restoreConfirm?.let { snap ->
        AlertDialog(
            onDismissRequest = { restoreConfirm = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Przywrócić migawkę?", style = MaterialTheme.typography.titleLarge) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Aktualny tekst zostanie zastąpiony wersją z ${dateFmt.format(Date(snap.createdAt))} (${snap.wordCount} słów).",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    if (snap.note.isNotBlank()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Text("Notatka: ${snap.note}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onRestoreSnapshot(snap)
                    restoreConfirm = null
                    onDismiss()
                }) {
                    Text("Przywróć")
                }
            },
            dismissButton = {
                TextButton(onClick = { restoreConfirm = null }) { Text("Anuluj") }
            }
        )
    }
}
