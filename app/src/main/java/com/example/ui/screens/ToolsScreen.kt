package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FindReplace
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Spellcheck
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CommaSuggestion
import com.example.data.TextAnalytics
import com.example.data.TypographyScope
import com.example.ui.StudioUiState
import com.example.ui.TimerState
import com.example.ui.components.TypographyFixerPanel

@Composable
fun ToolsScreen(
    state: StudioUiState,
    onSelectToolsChapter: (String) -> Unit,
    onReplaceInScene: (String, String, String, Boolean) -> Unit,
    onReplaceAll: (String, String, Boolean) -> Unit,
    onApplyTypographyFixes: (Map<String, String>, Int) -> Unit,
    onInsertComma: (CommaSuggestion) -> Unit,
    onUndoTypography: () -> Unit,
    onOpenScene: (String) -> Unit,
    onSetTimerPreset: (Int) -> Unit,
    onToggleTimer: () -> Unit,
    onResetTimer: () -> Unit,
    onResetDailyWords: () -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var replaceQuery by remember { mutableStateOf("") }
    var caseSensitive by remember { mutableStateOf(false) }

    val bookStats = remember(state.scenes) { TextAnalytics.statsForScenes(state.scenes) }

    val activeChapter = state.chapters.firstOrNull { it.id == state.activeToolsChapterId }
        ?: state.chapters.firstOrNull()
    val activeChapterScenes = remember(activeChapter, state.scenes) {
        if (activeChapter == null) emptyList() else state.scenesForChapter(activeChapter.id)
    }
    val repetitions = remember(activeChapterScenes) {
        val combined = activeChapterScenes.joinToString("\n\n") { it.content }
        TextAnalytics.detectRepetitions(combined, minLength = 4, minCount = 2, limit = 16)
    }

    val searchMatches = remember(searchQuery, caseSensitive, state.chapters, state.scenes) {
        if (searchQuery.length < 2) emptyList()
        else TextAnalytics.findMatches(searchQuery, caseSensitive, state.chapters, state.scenes)
    }
    val totalMatchesCount = remember(searchMatches) { searchMatches.sumOf { it.matchCount } }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Statistics Card
            item(key = "stats_card") {
                SectionCard(title = "Statystyki książki") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StatTile("Rozdziały", "${state.chapters.size}", Modifier.weight(1f))
                        StatTile("Podczęści", "${state.scenes.size}", Modifier.weight(1f))
                        StatTile("Słowa", "${bookStats.words}", Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StatTile("Znaki", "${bookStats.charsWithSpaces}", Modifier.weight(1f))
                        StatTile("Czytanie", "~${bookStats.readingMinutes} min", Modifier.weight(1f))
                        StatTile("Strony*", "%.1f".format(bookStats.standardPages), Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "*1 strona maszynopisu = 1800 znaków ze spacjami (czysty algorytm offline).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // 2. Writing Session Timer & Daily Counter
            item(key = "timer_card") {
                SessionTimerCard(
                    timer = state.timer,
                    dailyWords = state.settings.dailyWordsWritten,
                    dailyGoal = state.activeDailyWordGoal,
                    onSetPreset = onSetTimerPreset,
                    onToggle = onToggleTimer,
                    onResetTimer = onResetTimer,
                    onResetDaily = onResetDailyWords
                )
            }

            // 3. Polish Punctuation & Typography Fixer (100% offline RegEx)
            item(key = "typography_fixer_card") {
                SectionCard(
                    title = "Poprawiacz interpunkcji i typografii (PL)",
                    icon = {
                        Icon(
                            Icons.Rounded.Spellcheck,
                            null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                ) {
                    TypographyFixerPanel(
                        chapters = state.chapters,
                        allScenes = state.scenes,
                        activeSceneId = state.editingSceneId ?: activeChapterScenes.firstOrNull()?.id,
                        activeChapterId = activeChapter?.id,
                        initialScope = TypographyScope.ACTIVE_CHAPTER,
                        canUndo = state.canUndoTypography,
                        lastUndoLabel = state.lastTypographyUndoLabel,
                        onApplyFixes = onApplyTypographyFixes,
                        onInsertComma = onInsertComma,
                        onUndoLast = onUndoTypography,
                        onOpenScene = onOpenScene
                    )
                }
            }

            // 4. Find & Replace across the whole book
            item(key = "find_replace_card") {
                SectionCard(
                    title = "Szukaj i zamień w całej książce",
                    icon = { Icon(Icons.Rounded.FindReplace, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp)) }
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        label = { Text("Szukaj frazy (min. 2 znaki)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("tools_search_input")
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = replaceQuery,
                        onValueChange = { replaceQuery = it },
                        label = { Text("Zamień na") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("tools_replace_input")
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { caseSensitive = !caseSensitive }
                                .padding(end = 8.dp)
                        ) {
                            Checkbox(
                                checked = caseSensitive,
                                onCheckedChange = { caseSensitive = it }
                            )
                            Text("Rozróżniaj wielkość liter", style = MaterialTheme.typography.bodySmall)
                        }
                        if (searchQuery.length >= 2) {
                            Text(
                                text = "$totalMatchesCount trafień",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Button(
                        onClick = { onReplaceAll(searchQuery, replaceQuery, caseSensitive) },
                        enabled = searchQuery.length >= 2 && totalMatchesCount > 0,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("replace_all_button")
                    ) {
                        Text("Zamień wszystko ($totalMatchesCount)")
                    }

                    if (searchMatches.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Spacer(Modifier.height(8.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            searchMatches.forEach { match ->
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(MaterialTheme.shapes.small)
                                        .clickable { onOpenScene(match.sceneId) }
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "${match.chapterTitle} → ${match.sceneTitle}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Text(
                                                text = "${match.matchCount}×",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = match.snippet,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.End
                                        ) {
                                            TextButton(
                                                onClick = { onReplaceInScene(match.sceneId, searchQuery, replaceQuery, caseSensitive) }
                                            ) {
                                                Text("Zamień tutaj")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else if (searchQuery.length >= 2) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Brak trafień dla „$searchQuery”.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // 4. Algorithmic Repetition Detector
            item(key = "repetition_card") {
                SectionCard(
                    title = "Detektor powtórzeń",
                    icon = { Icon(Icons.Rounded.Repeat, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp)) }
                ) {
                    Text(
                        text = "Zlicza najczęściej powtarzające się słowa (≥4 znaki) w wybranym rozdziale, ignorując krótkie spójniki i zaimki.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (state.chapters.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            state.chapters.forEach { ch ->
                                FilterChip(
                                    selected = ch.id == activeChapter?.id,
                                    onClick = { onSelectToolsChapter(ch.id) },
                                    label = { Text(ch.title, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                                )
                            }
                        }
                    }

                    if (repetitions.isEmpty()) {
                        Text(
                            text = "Brak wyraźnych powtórzeń w tym rozdziale (lub za mało tekstu).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            repetitions.forEach { item ->
                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = item.word,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = if (item.count >= 4) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "${item.count}×",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (item.count >= 4) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    LinearProgressIndicator(
                                        progress = { item.ratio },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(5.dp)
                                            .clip(RoundedCornerShape(99.dp)),
                                        color = if (item.count >= 4) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.secondary,
                                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                        strokeCap = StrokeCap.Round,
                                        drawStopIndicator = {}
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

@Composable
private fun SessionTimerCard(
    timer: TimerState,
    dailyWords: Int,
    dailyGoal: Int,
    onSetPreset: (Int) -> Unit,
    onToggle: () -> Unit,
    onResetTimer: () -> Unit,
    onResetDaily: () -> Unit
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val dailyProgress = if (dailyGoal <= 0) 0f else (dailyWords.toFloat() / dailyGoal).coerceIn(0f, 1f)

    SectionCard(
        title = "Timer sesji i licznik dzienny",
        icon = { Icon(Icons.Rounded.Timer, null, tint = primaryColor, modifier = Modifier.size(20.dp)) }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Circular timer dial drawn cleanly via Compose Canvas
            Box(
                modifier = Modifier.size(110.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokeWidth = 9.dp.toPx()
                    val pad = strokeWidth / 2f
                    val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
                    val topLeft = Offset(pad, pad)
                    drawArc(
                        color = trackColor,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = primaryColor,
                        startAngle = -90f,
                        sweepAngle = 360f * timer.progress,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )
                }
                Text(
                    text = timer.formatted(),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(15, 25, 45).forEach { min ->
                        FilterChip(
                            selected = timer.presetMinutes == min,
                            onClick = { onSetPreset(min) },
                            label = { Text("${min}m", style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onToggle,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("timer_toggle_btn")
                    ) {
                        Icon(
                            if (timer.isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(if (timer.isRunning) "Pauza" else "Start")
                    }
                    OutlinedButton(
                        onClick = onResetTimer,
                        modifier = Modifier.testTag("timer_reset_btn")
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Resetuj timer", modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "Dzisiejszy wynik pisania",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "$dailyWords / $dailyGoal słów",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            TextButton(onClick = onResetDaily) {
                Text("Zeruj")
            }
        }
        Spacer(Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { dailyProgress },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(99.dp)),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
            strokeCap = StrokeCap.Round,
            drawStopIndicator = {}
        )
    }
}

@Composable
private fun SectionCard(
    title: String,
    icon: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                icon?.invoke()
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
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
