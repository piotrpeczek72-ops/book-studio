package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.BookBackupPayload
import com.example.data.ExportImportManager
import com.example.ui.StudioUiState
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
fun ExportScreen(
    state: StudioUiState,
    onUpdateBookMeta: (String, String, Int, Int) -> Unit,
    onCopyMarkdown: (String) -> Unit,
    onSaveMarkdownFile: (String, String) -> Unit,
    onSaveTxtFile: (String, String) -> Unit,
    onSaveHtmlFile: (fileName: String, includeBible: Boolean, includeTimeline: Boolean, includeBeats: Boolean) -> Unit = { _, _, _, _ -> },
    onSaveEpubFile: (fileName: String, includeBible: Boolean, includeTimeline: Boolean, includeBeats: Boolean) -> Unit = { _, _, _, _ -> },
    onExportJsonBackup: (String, String) -> Unit,
    onRequestImportJson: () -> Unit,
    onClearAllData: () -> Unit,
    modifier: Modifier = Modifier
) {
    var includeBible by remember { mutableStateOf(true) }
    var includeTimeline by remember { mutableStateOf(true) }
    var includeBeats by remember { mutableStateOf(false) }
    var clearDataStep by remember { mutableStateOf(0) } // 0 = closed, 1 = warning, 2 = final confirmation
    var confirmIrreversible by remember { mutableStateOf(false) }

    var bookTitle by remember { mutableStateOf(state.activeBookTitle) }
    var bookAuthor by remember { mutableStateOf(state.activeBookAuthor) }
    var bookGoalText by remember { mutableStateOf(state.activeBookWordGoal.toString()) }
    var dailyGoalText by remember { mutableStateOf(state.activeDailyWordGoal.toString()) }

    LaunchedEffect(state.activeBook?.id, state.activeBookTitle, state.activeBookAuthor, state.activeBookWordGoal, state.activeDailyWordGoal) {
        bookTitle = state.activeBookTitle
        bookAuthor = state.activeBookAuthor
        bookGoalText = state.activeBookWordGoal.toString()
        dailyGoalText = state.activeDailyWordGoal.toString()
    }

    val markdownPreview = remember(
        state.activeBookTitle,
        state.activeBookAuthor,
        state.chapters,
        state.scenes,
        state.bibleEntries,
        state.timelineEvents,
        includeBible,
        includeTimeline,
        includeBeats
    ) {
        ExportImportManager.buildMarkdown(
            bookTitle = state.activeBookTitle,
            bookAuthor = state.activeBookAuthor,
            chapters = state.chapters,
            scenes = state.scenes,
            bibleEntries = state.bibleEntries,
            timelineEvents = state.timelineEvents,
            includeBibleAnnex = includeBible,
            includeTimelineAnnex = includeTimeline,
            includeBeatsAndNotes = includeBeats
        )
    }

    val safeSlug = remember(state.activeBookTitle) {
        state.activeBookTitle
            .lowercase()
            .replace(Regex("[^a-z0-9ąćęłńóśźż]+"), "_")
            .trim('_')
            .ifEmpty { "ksiazka" }
    }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Export Actions Card
            item(key = "export_actions") {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Eksport i kopie zapasowe", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = "Wszystkie pliki generowane są lokalnie na urządzeniu bez połączenia z siecią.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        ToggleOptionRow(
                            checked = includeBible,
                            label = "Dołącz aneks Biblii świata (${state.bibleEntries.size})",
                            onToggle = { includeBible = !includeBible }
                        )
                        ToggleOptionRow(
                            checked = includeTimeline,
                            label = "Dołącz aneks Osi czasu (${state.timelineEvents.size})",
                            onToggle = { includeTimeline = !includeTimeline }
                        )
                        ToggleOptionRow(
                            checked = includeBeats,
                            label = "Dołącz streszczenia scen i uwagi (bez komentarzy z marginesu)",
                            onToggle = { includeBeats = !includeBeats }
                        )

                        Spacer(Modifier.height(4.dp))
                        Button(
                            onClick = { onCopyMarkdown(markdownPreview) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("copy_markdown_btn")
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Kopiuj Markdown")
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onSaveMarkdownFile("$safeSlug.md", markdownPreview) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("download_md_btn")
                            ) {
                                Icon(Icons.Rounded.Download, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Pobierz .md")
                            }
                            OutlinedButton(
                                onClick = {
                                    val plain = ExportImportManager.buildPlainText(markdownPreview)
                                    onSaveTxtFile("$safeSlug.txt", plain)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("download_txt_btn")
                            ) {
                                Icon(Icons.Rounded.Description, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Pobierz .txt")
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    onSaveHtmlFile("$safeSlug.html", includeBible, includeTimeline, includeBeats)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("download_html_btn")
                            ) {
                                Icon(Icons.Rounded.Print, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Druk .html")
                            }
                            OutlinedButton(
                                onClick = {
                                    onSaveEpubFile("$safeSlug.epub", includeBible, includeTimeline, includeBeats)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("download_epub_btn")
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.MenuBook, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("E-book .epub")
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val json = ExportImportManager.buildBackupJson(
                                        BookBackupPayload(
                                            schemaVersion = 1,
                                            bookTitle = state.activeBookTitle,
                                            bookSubtitle = state.activeBook?.subtitle.orEmpty(),
                                            bookAuthor = state.activeBookAuthor,
                                            bookGenre = state.activeBook?.genre.orEmpty(),
                                            bookStatus = state.activeBook?.status ?: "draft",
                                            coverColorHex = state.activeBook?.coverColorHex ?: 0xFF8C4C1CL,
                                            bookWordGoal = state.activeBookWordGoal,
                                            dailyWordGoal = state.activeDailyWordGoal,
                                            chapters = state.chapters,
                                            scenes = state.scenes,
                                            bibleEntries = state.bibleEntries,
                                            timelineEvents = state.timelineEvents
                                        )
                                    )
                                    onExportJsonBackup("${safeSlug}_kopia.json", json)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("export_json_btn")
                            ) {
                                Icon(Icons.Rounded.Save, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Kopia .json")
                            }
                            OutlinedButton(
                                onClick = onRequestImportJson,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("import_json_btn")
                            ) {
                                Icon(Icons.Rounded.UploadFile, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Importuj .json")
                            }
                        }
                    }
                }
            }

            // Live Markdown Preview
            item(key = "md_preview") {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Podgląd Markdown na żywo", style = MaterialTheme.typography.titleLarge)
                            Text(
                                text = "${markdownPreview.length} zn.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = markdownPreview,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 12.sp,
                                lineHeight = 18.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .horizontalScroll(rememberScrollState())
                                    .padding(12.dp)
                            )
                        }
                    }
                }
            }

            // Book Metadata Settings Card
            item(key = "book_settings") {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Ustawienia projektu", style = MaterialTheme.typography.titleLarge)
                        OutlinedTextField(
                            value = bookTitle,
                            onValueChange = { bookTitle = it },
                            label = { Text("Tytuł książki") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = bookAuthor,
                            onValueChange = { bookAuthor = it },
                            label = { Text("Autor") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = bookGoalText,
                                onValueChange = { bookGoalText = it.filter(Char::isDigit) },
                                label = { Text("Cel książki (słowa)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = dailyGoalText,
                                onValueChange = { dailyGoalText = it.filter(Char::isDigit) },
                                label = { Text("Cel dzienny") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(
                                onClick = {
                                    confirmIrreversible = false
                                    clearDataStep = 1
                                },
                                colors = ButtonDefaults.textButtonColors(
                                    contentColor = MaterialTheme.colorScheme.error
                                ),
                                modifier = Modifier.testTag("clear_all_data_btn")
                            ) {
                                Icon(Icons.Rounded.DeleteForever, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Wyczyść wszystkie dane")
                            }
                            Button(
                                onClick = {
                                    onUpdateBookMeta(
                                        bookTitle,
                                        bookAuthor,
                                        bookGoalText.toIntOrNull()?.coerceAtLeast(100) ?: 50000,
                                        dailyGoalText.toIntOrNull()?.coerceAtLeast(50) ?: 500
                                    )
                                }
                            ) {
                                Text("Zapisz")
                            }
                        }
                    }
                }
            }
        }
    }

    // Two-step manual confirmation for "Wyczyść wszystkie dane"
    if (clearDataStep == 1) {
        AlertDialog(
            onDismissRequest = { clearDataStep = 0 },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Wyczyścić wszystkie dane?", style = MaterialTheme.typography.titleLarge) },
            text = {
                Text(
                    text = "Krok 1 z 2: Ta operacja usunie z urządzenia wszystkie książki (${state.books.size}), rozdziały (${state.allChapters.size}), podczęści (${state.allScenes.size}), karty Biblii (${state.allBibleEntries.size}) i oś czasu (${state.allTimelineEvents.size}).\n\nZalecamy wcześniejszy eksport kopii zapasowych .json.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = { clearDataStep = 2 },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("clear_data_step1_next_btn")
                ) {
                    Text("Kontynuuj")
                }
            },
            dismissButton = {
                TextButton(onClick = { clearDataStep = 0 }) { Text("Anuluj") }
            }
        )
    }

    if (clearDataStep == 2) {
        AlertDialog(
            onDismissRequest = { clearDataStep = 0 },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Ostateczne potwierdzenie", style = MaterialTheme.typography.titleLarge) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Krok 2 z 2: Usuniętych danych nie będzie można cofnąć bez pliku kopii .json.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { confirmIrreversible = !confirmIrreversible }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = confirmIrreversible,
                            onCheckedChange = { confirmIrreversible = it },
                            modifier = Modifier.testTag("clear_data_confirm_checkbox")
                        )
                        Text(
                            text = "Rozumiem, że wszystkie lokalne dane zostaną trwale usunięte",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = confirmIrreversible,
                    onClick = {
                        clearDataStep = 0
                        confirmIrreversible = false
                        onClearAllData()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("clear_data_final_confirm_btn")
                ) {
                    Text("Usuń wszystko")
                }
            },
            dismissButton = {
                TextButton(onClick = { clearDataStep = 0 }) { Text("Anuluj") }
            }
        )
    }
}

@Composable
private fun ToggleOptionRow(
    checked: Boolean,
    label: String,
    onToggle: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onToggle),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = checked, onCheckedChange = { onToggle() })
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
