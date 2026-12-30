package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.CloseFullscreen
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FormatBold
import androidx.compose.material.icons.rounded.FormatItalic
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.HorizontalRule
import androidx.compose.material.icons.rounded.Spellcheck
import androidx.compose.material.icons.rounded.TextDecrease
import androidx.compose.material.icons.rounded.TextIncrease
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CommaSuggestion
import com.example.data.TextAnalytics
import com.example.data.TypographyScope
import com.example.data.db.ChapterEntity
import com.example.data.db.MarginCommentEntity
import com.example.data.db.SceneEntity
import com.example.data.db.SnapshotEntity
import com.example.data.model.SceneStatus
import com.example.ui.components.MarginCommentsSheet
import com.example.ui.components.ProofreadView
import com.example.ui.components.SnapshotsSheet
import com.example.ui.components.TypographyFixerPanel
import com.example.ui.theme.LocalStudioColors
import com.example.ui.theme.manuscriptTextStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SceneEditorScreen(
    scene: SceneEntity,
    chapters: List<ChapterEntity>,
    allScenes: List<SceneEntity>,
    chapterTitle: String,
    chapterOtherWords: Int,
    bookOtherWords: Int,
    bookWordGoal: Int,
    isSaving: Boolean,
    isFocusMode: Boolean,
    editorFontSizeSp: Float,
    canUndoTypography: Boolean,
    lastTypographyUndoLabel: String?,
    sceneSnapshots: List<SnapshotEntity> = emptyList(),
    sceneComments: List<MarginCommentEntity> = emptyList(),
    onToggleFocusMode: () -> Unit,
    onChangeFontSize: (Float) -> Unit,
    onSaveDebounced: (SceneEntity, Int) -> Unit,
    onSaveImmediate: (SceneEntity, Int) -> Unit,
    onApplyTypographyFixes: (Map<String, String>, Int) -> Unit,
    onInsertComma: (CommaSuggestion) -> Unit,
    onUndoTypography: () -> Unit,
    onSaveSceneSnapshot: (SceneEntity, String) -> Unit = { _, _ -> },
    onRestoreSnapshot: (SnapshotEntity) -> Unit = {},
    onDeleteSnapshot: (String) -> Unit = {},
    onAddMarginComment: (String, String, String) -> Unit = { _, _, _ -> },
    onToggleCommentResolved: (MarginCommentEntity) -> Unit = {},
    onDeleteComment: (String) -> Unit = {},
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extra = LocalStudioColors.current

    var title by remember(scene.id) { mutableStateOf(scene.title) }
    var beat by remember(scene.id) { mutableStateOf(scene.beat) }
    var status by remember(scene.id) { mutableStateOf(SceneStatus.fromKey(scene.status)) }
    var goalText by remember(scene.id) { mutableStateOf(scene.wordGoal.toString()) }
    var notes by remember(scene.id) { mutableStateOf(scene.notes) }
    var contentField by remember(scene.id) {
        mutableStateOf(TextFieldValue(text = scene.content, selection = TextRange(scene.content.length)))
    }
    var lastSavedWordCount by remember(scene.id) { mutableIntStateOf(TextAnalytics.countWords(scene.content)) }
    var showMetaPanel by remember(scene.id) { mutableStateOf(false) }
    var showTypographySheet by remember(scene.id) { mutableStateOf(false) }
    var showSnapshotsSheet by remember(scene.id) { mutableStateOf(false) }
    var showCommentsSheet by remember(scene.id) { mutableStateOf(false) }
    var isProofreadMode by remember(scene.id) { mutableStateOf(false) }
    val openCommentsCount = remember(sceneComments) { sceneComments.count { !it.resolved } }

    // Sync external edits (e.g. from Find & Replace or Polish Typography Fixer)
    LaunchedEffect(scene.updatedAt, scene.content) {
        if (scene.content != contentField.text && !isSaving) {
            val safeCursor = contentField.selection.start.coerceIn(0, scene.content.length)
            contentField = TextFieldValue(
                text = scene.content,
                selection = TextRange(safeCursor)
            )
            lastSavedWordCount = TextAnalytics.countWords(scene.content)
        }
    }

    val sceneStats = remember(contentField.text) { TextAnalytics.statsFor(contentField.text) }
    val sceneGoal = goalText.toIntOrNull()?.coerceAtLeast(50) ?: 500
    val chapterWords = chapterOtherWords + sceneStats.words
    val bookWords = bookOtherWords + sceneStats.words
    val sceneProgress = (sceneStats.words.toFloat() / sceneGoal).coerceIn(0f, 1f)

    fun buildCurrentEntity(
        newTitle: String = title,
        newBeat: String = beat,
        newStatus: SceneStatus = status,
        newGoal: Int = sceneGoal,
        newNotes: String = notes,
        newContent: String = contentField.text
    ): SceneEntity = scene.copy(
        title = newTitle.ifBlank { "Bez tytułu" },
        beat = newBeat,
        status = newStatus.key,
        wordGoal = newGoal,
        notes = newNotes,
        content = newContent
    )

    fun flushAndExit() {
        val currentWords = TextAnalytics.countWords(contentField.text)
        onSaveImmediate(buildCurrentEntity(), currentWords - lastSavedWordCount)
        lastSavedWordCount = currentWords
        onClose()
    }

    fun insertMarkdown(prefix: String, suffix: String = "", placeholder: String = "") {
        val sel = contentField.selection
        val text = contentField.text
        val selected = if (sel.start != sel.end) text.substring(sel.min, sel.max) else placeholder
        val replacement = "$prefix$selected$suffix"
        val newText = text.replaceRange(sel.min, sel.max, replacement)
        val cursorPos = sel.min + prefix.length + selected.length
        contentField = TextFieldValue(newText, TextRange(cursorPos))
        val prevWords = lastSavedWordCount
        onSaveDebounced(buildCurrentEntity(newContent = newText), prevWords)
        lastSavedWordCount = TextAnalytics.countWords(newText)
    }

    BackHandler {
        if (isFocusMode) {
            onToggleFocusMode()
        } else {
            flushAndExit()
        }
    }

    val dotColor by animateColorAsState(
        targetValue = if (isSaving) extra.statusProgress else extra.savedIndicator,
        label = "editor_saved_dot"
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(extra.editorBg)
            .imePadding()
    ) {
        if (isFocusMode) {
            // Ultra-minimal fullscreen header for distraction-free writing
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                    Text(
                        text = "${sceneStats.words} słów • ${sceneStats.charsWithSpaces} zn.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { onChangeFontSize(editorFontSizeSp - 1f) }) {
                        Icon(
                            Icons.Rounded.TextDecrease,
                            contentDescription = "Zmniejsz czcionkę",
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { onChangeFontSize(editorFontSizeSp + 1f) }) {
                        Icon(
                            Icons.Rounded.TextIncrease,
                            contentDescription = "Powiększ czcionkę",
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(99.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .testTag("exit_focus_mode_btn")
                            .clip(RoundedCornerShape(99.dp))
                            .clickable(onClick = onToggleFocusMode)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Rounded.CloseFullscreen,
                                contentDescription = "Wyjdź z trybu skupienia",
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Wyjdź",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        } else {
            // Standard editor header with scene / chapter / book counters
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = ::flushAndExit,
                            modifier = Modifier.testTag("editor_back_btn")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Powrót do rozdziałów"
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = title.ifBlank { "Bez tytułu" },
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(dotColor)
                                )
                                Text(
                                    text = "$chapterTitle • ${if (isSaving) "Zapisywanie…" else "Zapisano lokalnie"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        IconButton(
                            onClick = { isProofreadMode = !isProofreadMode },
                            modifier = Modifier.testTag("editor_proofread_toggle")
                        ) {
                            Icon(
                                imageVector = if (isProofreadMode) Icons.Rounded.Edit else Icons.Rounded.Visibility,
                                contentDescription = if (isProofreadMode) "Wróć do edycji" else "Tryb korekty tylko tekst",
                                tint = if (isProofreadMode) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = {
                                val currentWords = TextAnalytics.countWords(contentField.text)
                                onSaveImmediate(buildCurrentEntity(), currentWords - lastSavedWordCount)
                                lastSavedWordCount = currentWords
                                showTypographySheet = true
                            },
                            modifier = Modifier.testTag("editor_typography_btn")
                        ) {
                            Icon(
                                Icons.Rounded.Spellcheck,
                                contentDescription = "Poprawiacz interpunkcji i typografii (PL)",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = { showMetaPanel = !showMetaPanel },
                            modifier = Modifier.testTag("editor_meta_toggle")
                        ) {
                            Icon(
                                Icons.Rounded.Tune,
                                contentDescription = "Metadane i uwagi",
                                tint = if (showMetaPanel) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = onToggleFocusMode,
                            modifier = Modifier.testTag("enter_focus_mode_btn")
                        ) {
                            Icon(
                                Icons.Rounded.Fullscreen,
                                contentDescription = "Tryb skupienia",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    // Multi-level counters + quick action chips: migawki, komentarze, korekta
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Scena: ${sceneStats.words}/$sceneGoal sł.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Rozdz.: $chapterWords",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Książka: $bookWords/$bookWordGoal",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Surface(
                            shape = RoundedCornerShape(99.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .clip(RoundedCornerShape(99.dp))
                                .clickable {
                                    val cw = TextAnalytics.countWords(contentField.text)
                                    onSaveImmediate(buildCurrentEntity(), cw - lastSavedWordCount)
                                    lastSavedWordCount = cw
                                    showSnapshotsSheet = true
                                }
                                .testTag("editor_snapshots_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Rounded.History, null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                                Text(
                                    text = "Migawki (${sceneSnapshots.size})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(99.dp),
                            color = if (openCommentsCount > 0) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .clip(RoundedCornerShape(99.dp))
                                .clickable { showCommentsSheet = true }
                                .testTag("editor_comments_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.ChatBubbleOutline,
                                    null,
                                    modifier = Modifier.size(14.dp),
                                    tint = if (openCommentsCount > 0) MaterialTheme.colorScheme.onPrimaryContainer
                                    else MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = if (openCommentsCount > 0) "Margines ($openCommentsCount)" else "Margines",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (openCommentsCount > 0) MaterialTheme.colorScheme.onPrimaryContainer
                                    else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    LinearProgressIndicator(
                        progress = { sceneProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        strokeCap = StrokeCap.Butt,
                        drawStopIndicator = {}
                    )
                }
            }
        }

        // Collapsible Metadata Drawer (title, beat, status, word goal, notes)
        AnimatedVisibility(
            visible = !isFocusMode && showMetaPanel,
            enter = expandVertically(),
            exit = shrinkVertically()
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = {
                            title = it
                            onSaveDebounced(buildCurrentEntity(newTitle = it), lastSavedWordCount)
                        },
                        label = { Text("Tytuł podczęści") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = beat,
                        onValueChange = {
                            beat = it
                            onSaveDebounced(buildCurrentEntity(newBeat = it), lastSavedWordCount)
                        },
                        label = { Text("Streszczenie (beat)") },
                        minLines = 2,
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = goalText,
                            onValueChange = { digits ->
                                val filtered = digits.filter(Char::isDigit)
                                goalText = filtered
                                val parsed = filtered.toIntOrNull()?.coerceAtLeast(50) ?: 500
                                onSaveDebounced(buildCurrentEntity(newGoal = parsed), lastSavedWordCount)
                            },
                            label = { Text("Cel słów") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.width(120.dp)
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            SceneStatus.entries.forEach { option ->
                                FilterChip(
                                    selected = status == option,
                                    onClick = {
                                        status = option
                                        onSaveImmediate(buildCurrentEntity(newStatus = option), 0)
                                    },
                                    label = { Text(option.label, maxLines = 1) }
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = notes,
                        onValueChange = {
                            notes = it
                            onSaveDebounced(buildCurrentEntity(newNotes = it), lastSavedWordCount)
                        },
                        label = { Text("Uwagi / źródła") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Rozmiar tekstu: ${editorFontSizeSp.toInt()} sp",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { onChangeFontSize(editorFontSizeSp - 1f) }) {
                            Icon(Icons.Rounded.TextDecrease, contentDescription = "Zmniejsz czcionkę")
                        }
                        IconButton(onClick = { onChangeFontSize(editorFontSizeSp + 1f) }) {
                            Icon(Icons.Rounded.TextIncrease, contentDescription = "Powiększ czcionkę")
                        }
                    }
                }
            }
        }

        // Main Manuscript Writing Surface
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 700.dp)
                    .align(Alignment.TopCenter)
                    .padding(
                        horizontal = if (isFocusMode) 24.dp else 20.dp,
                        vertical = if (isFocusMode) 20.dp else 16.dp
                    )
            ) {
                if (isFocusMode) {
                    Text(
                        text = title.ifBlank { "Bez tytułu" },
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f)
                    )
                    Spacer(Modifier.height(14.dp))
                } else if (beat.isNotBlank()) {
                    Text(
                        text = beat,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                        modifier = Modifier.padding(bottom = 12.dp)
                    )
                }

                if (isProofreadMode && !isFocusMode) {
                    ProofreadView(
                        rawMarkdown = contentField.text,
                        fontSizeSp = editorFontSizeSp
                    )
                } else {
                    BasicTextField(
                        value = contentField,
                        onValueChange = { updated ->
                            contentField = updated
                            val prevWords = lastSavedWordCount
                            val newWords = TextAnalytics.countWords(updated.text)
                            onSaveDebounced(buildCurrentEntity(newContent = updated.text), prevWords)
                            lastSavedWordCount = newWords
                        },
                        textStyle = manuscriptTextStyle(editorFontSizeSp).copy(
                            color = MaterialTheme.colorScheme.onBackground
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("scene_content_editor"),
                        decorationBox = { innerTextField ->
                            Box(modifier = Modifier.fillMaxWidth()) {
                                if (contentField.text.isEmpty()) {
                                    Text(
                                        text = "Zacznij pisać… (Markdown: **pogrubienie**, *kursywa*, > cytat)",
                                        style = manuscriptTextStyle(editorFontSizeSp).copy(
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                        )
                                    )
                                }
                                innerTextField()
                            }
                        }
                    )
                }
                Spacer(Modifier.height(220.dp))
            }
        }

        // Minimal Markdown Formatting Strip
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Surface(
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                IconButton(onClick = { insertMarkdown("**", "**", "tekst") }) {
                    Icon(Icons.Rounded.FormatBold, contentDescription = "Pogrubienie", modifier = Modifier.size(20.dp))
                }
                IconButton(onClick = { insertMarkdown("*", "*", "tekst") }) {
                    Icon(Icons.Rounded.FormatItalic, contentDescription = "Kursywa", modifier = Modifier.size(20.dp))
                }
                IconButton(onClick = { insertMarkdown("\n> ", "", "cytat") }) {
                    Icon(Icons.Rounded.FormatQuote, contentDescription = "Cytat", modifier = Modifier.size(20.dp))
                }
                IconButton(onClick = { insertMarkdown("— ", "", "") }) {
                    Text(
                        text = "—",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                IconButton(onClick = { insertMarkdown("\n\n---\n\n", "", "") }) {
                    Icon(Icons.Rounded.HorizontalRule, contentDescription = "Separator sceny", modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Czytanie ~${sceneStats.readingMinutes} min • ${"%.1f".format(sceneStats.standardPages)} str.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = 12.dp)
                )
            }
        }
    }

    if (showTypographySheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showTypographySheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Rounded.Spellcheck,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Poprawiacz interpunkcji i typografii (PL)",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                TypographyFixerPanel(
                    chapters = chapters,
                    allScenes = allScenes,
                    activeSceneId = scene.id,
                    activeChapterId = scene.chapterId,
                    initialScope = TypographyScope.ACTIVE_SCENE,
                    canUndo = canUndoTypography,
                    lastUndoLabel = lastTypographyUndoLabel,
                    onApplyFixes = onApplyTypographyFixes,
                    onInsertComma = onInsertComma,
                    onUndoLast = onUndoTypography
                )
            }
        }
    }

    if (showSnapshotsSheet) {
        SnapshotsSheet(
            scopeLabel = "podczęść",
            targetTitle = title.ifBlank { scene.title },
            currentWordCount = sceneStats.words,
            currentTextForDiff = contentField.text,
            snapshots = sceneSnapshots,
            onSaveSnapshot = { note ->
                onSaveSceneSnapshot(buildCurrentEntity(), note)
            },
            onRestoreSnapshot = { snap ->
                onRestoreSnapshot(snap)
                showSnapshotsSheet = false
            },
            onDeleteSnapshot = onDeleteSnapshot,
            onDismiss = { showSnapshotsSheet = false }
        )
    }

    if (showCommentsSheet) {
        val selectedQuote = remember(showCommentsSheet) {
            val sel = contentField.selection
            if (sel.start != sel.end) {
                contentField.text.substring(sel.min, sel.max).take(140)
            } else ""
        }
        MarginCommentsSheet(
            sceneTitle = title.ifBlank { scene.title },
            initialQuote = selectedQuote,
            comments = sceneComments,
            onAddComment = { quote, text -> onAddMarginComment(scene.id, quote, text) },
            onToggleResolved = onToggleCommentResolved,
            onDeleteComment = onDeleteComment,
            onDismiss = { showCommentsSheet = false }
        )
    }
}
