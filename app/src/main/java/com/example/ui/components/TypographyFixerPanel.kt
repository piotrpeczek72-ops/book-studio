package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Spellcheck
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.example.data.CommaSuggestion
import com.example.data.DiffPreviewItem
import com.example.data.PolishTypographyFixer
import com.example.data.TypographyRules
import com.example.data.TypographyScope
import com.example.data.db.ChapterEntity
import com.example.data.db.SceneEntity
import com.example.ui.theme.LocalStudioColors

@Composable
fun TypographyFixerPanel(
    chapters: List<ChapterEntity>,
    allScenes: List<SceneEntity>,
    activeSceneId: String?,
    activeChapterId: String?,
    initialScope: TypographyScope,
    canUndo: Boolean,
    lastUndoLabel: String?,
    onApplyFixes: (Map<String, String>, Int) -> Unit,
    onInsertComma: (CommaSuggestion) -> Unit,
    onUndoLast: () -> Unit,
    onOpenScene: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val extra = LocalStudioColors.current
    var scope by remember(activeSceneId != null, initialScope) {
        mutableStateOf(
            if (initialScope == TypographyScope.ACTIVE_SCENE && activeSceneId == null) {
                TypographyScope.ACTIVE_CHAPTER
            } else {
                initialScope
            }
        )
    }
    var rules by remember { mutableStateOf(TypographyRules()) }
    var showRules by remember { mutableStateOf(true) }

    val targetScenes = remember(scope, activeSceneId, activeChapterId, allScenes, chapters) {
        when (scope) {
            TypographyScope.ACTIVE_SCENE -> {
                allScenes.filter { it.id == activeSceneId }
            }
            TypographyScope.ACTIVE_CHAPTER -> {
                val chId = activeChapterId ?: chapters.firstOrNull()?.id
                allScenes.filter { it.chapterId == chId }.sortedBy { it.orderIndex }
            }
            TypographyScope.WHOLE_BOOK -> {
                val chOrder = chapters.withIndex().associate { it.value.id to it.index }
                allScenes.sortedWith(compareBy({ chOrder[it.chapterId] ?: Int.MAX_VALUE }, { it.orderIndex }))
            }
        }
    }

    val analysis = remember(targetScenes, chapters, rules) {
        PolishTypographyFixer.analyze(
            scenes = targetScenes,
            chapters = chapters,
            rules = rules
        )
    }

    val activeSceneTitle = remember(activeSceneId, allScenes) {
        allScenes.firstOrNull { it.id == activeSceneId }?.title
    }
    val activeChapterTitle = remember(activeChapterId, chapters) {
        chapters.firstOrNull { it.id == activeChapterId }?.title
            ?: chapters.firstOrNull()?.title
    }

    val summaryText = remember(analysis.totalAutoFixes, analysis.commaSuggestions.size) {
        val fixWord = polishPlural(analysis.totalAutoFixes, "poprawka", "poprawki", "poprawek")
        val commaWord = polishPlural(analysis.commaSuggestions.size, "sugestia", "sugestie", "sugestii")
        "${analysis.totalAutoFixes} $fixWord interpunkcji, ${analysis.commaSuggestions.size} $commaWord przecinków"
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Scope selector
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "Zakres sprawdzania",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                TypographyScope.entries.forEach { option ->
                    val enabled = when (option) {
                        TypographyScope.ACTIVE_SCENE -> activeSceneId != null
                        TypographyScope.ACTIVE_CHAPTER -> activeChapterId != null || chapters.isNotEmpty()
                        TypographyScope.WHOLE_BOOK -> true
                    }
                    FilterChip(
                        selected = scope == option,
                        enabled = enabled,
                        onClick = { scope = option },
                        label = { Text(option.label, maxLines = 1) },
                        modifier = Modifier.testTag("typo_scope_${option.name.lowercase()}")
                    )
                }
            }
            val scopeCaption = when (scope) {
                TypographyScope.ACTIVE_SCENE -> activeSceneTitle?.let { "Podczęść: $it" } ?: "Brak aktywnej podczęści"
                TypographyScope.ACTIVE_CHAPTER -> activeChapterTitle?.let { "Rozdział: $it (${targetScenes.size} podcz.)" } ?: "Brak rozdziału"
                TypographyScope.WHOLE_BOOK -> "Cała książka (${targetScenes.size} podczęści)"
            }
            Text(
                text = scopeCaption,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Collapsible 7 rules checkboxes
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showRules = !showRules }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Reguły typograficzne (7)",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Icon(
                        imageVector = if (showRules) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = if (showRules) "Zwiń reguły" else "Rozwiń reguły",
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                AnimatedVisibility(visible = showRules) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 4.dp, end = 12.dp, bottom = 8.dp)
                    ) {
                        RuleCheckboxRow(
                            checked = rules.fixPunctuationSpacing,
                            label = "1. Spacje przy znakach (, . ; : ! ?) z pominięciem 3,14 i skrótów (r., np., itp., tzn.)",
                            onToggle = { rules = rules.copy(fixPunctuationSpacing = !rules.fixPunctuationSpacing) },
                            tag = "typo_rule_spacing"
                        )
                        RuleCheckboxRow(
                            checked = rules.normalizeWhitespace,
                            label = "2. Usuń wielokrotne spacje i nadmiarowe puste linie",
                            onToggle = { rules = rules.copy(normalizeWhitespace = !rules.normalizeWhitespace) },
                            tag = "typo_rule_whitespace"
                        )
                        RuleCheckboxRow(
                            checked = rules.polishQuotes,
                            label = "3. Cudzysłowy proste \"...\" → polskie „...”",
                            onToggle = { rules = rules.copy(polishQuotes = !rules.polishQuotes) },
                            tag = "typo_rule_quotes"
                        )
                        RuleCheckboxRow(
                            checked = rules.fixDashes,
                            label = "4. Półpauza \" - \" → \" – \" i dialogowe \"- \" → \"– \"",
                            onToggle = { rules = rules.copy(fixDashes = !rules.fixDashes) },
                            tag = "typo_rule_dashes"
                        )
                        RuleCheckboxRow(
                            checked = rules.ellipsis,
                            label = "5. Trzy kropki \"...\" → wielokropek \"…\"",
                            onToggle = { rules = rules.copy(ellipsis = !rules.ellipsis) },
                            tag = "typo_rule_ellipsis"
                        )
                        RuleCheckboxRow(
                            checked = rules.capitalizeSentences,
                            label = "6. (Opcjonalnie) Wielka litera po zakończeniu zdania (. ! ?)",
                            onToggle = { rules = rules.copy(capitalizeSentences = !rules.capitalizeSentences) },
                            tag = "typo_rule_capitalize"
                        )
                        RuleCheckboxRow(
                            checked = rules.detectMissingCommas,
                            label = "7. Sugestie przecinków przed spójnikami (że, który, ale, ponieważ…)",
                            onToggle = { rules = rules.copy(detectMissingCommas = !rules.detectMissingCommas) },
                            tag = "typo_rule_commas"
                        )
                    }
                }
            }
        }

        // Summary Counter Banner
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = if (analysis.totalAutoFixes > 0 || analysis.commaSuggestions.isNotEmpty()) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
            } else {
                extra.savedIndicator.copy(alpha = 0.14f)
            },
            border = BorderStroke(
                1.dp,
                if (analysis.totalAutoFixes > 0 || analysis.commaSuggestions.isNotEmpty()) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                } else {
                    extra.savedIndicator.copy(alpha = 0.35f)
                }
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (analysis.totalAutoFixes == 0 && analysis.commaSuggestions.isEmpty()) {
                        Icons.Rounded.Check
                    } else {
                        Icons.Rounded.Spellcheck
                    },
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = if (analysis.totalAutoFixes == 0 && analysis.commaSuggestions.isEmpty()) {
                        extra.savedIndicator
                    } else {
                        MaterialTheme.colorScheme.primary
                    }
                )
                Text(
                    text = summaryText,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.testTag("typo_summary_counter")
                )
            }
        }

        // Apply & Undo Action Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = { onApplyFixes(analysis.updatedContents, analysis.totalAutoFixes) },
                enabled = analysis.totalAutoFixes > 0,
                modifier = Modifier
                    .weight(1f)
                    .testTag("typo_apply_btn")
            ) {
                Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Zastosuj zmiany", maxLines = 1)
            }
            OutlinedButton(
                onClick = onUndoLast,
                enabled = canUndo,
                modifier = Modifier.testTag("typo_undo_btn")
            ) {
                Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Cofnij ostatnią poprawkę", modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Cofnij", maxLines = 1)
            }
        }
        if (canUndo && !lastUndoLabel.isNullOrBlank()) {
            Text(
                text = "Możesz cofnąć ostatnią poprawkę: $lastUndoLabel",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Preview of changed snippets (before -> after)
        if (analysis.diffPreviews.isNotEmpty()) {
            Spacer(Modifier.height(2.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Text(
                text = "Podgląd zmian przed zapisem",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                analysis.diffPreviews.take(8).forEach { diff ->
                    DiffPreviewCard(
                        item = diff,
                        onOpenScene = onOpenScene
                    )
                }
                if (analysis.diffPreviews.size > 8) {
                    Text(
                        text = "…i ${analysis.diffPreviews.size - 8} kolejnych fragmentów.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Comma Suggestions List (manual check, never auto-inserted)
        if (rules.detectMissingCommas) {
            Spacer(Modifier.height(2.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Sugestie przecinków (${analysis.commaSuggestions.size})",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Ręczna weryfikacja",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (analysis.commaSuggestions.isEmpty()) {
                Text(
                    text = "Nie wykryto brakujących przecinków przed najczęstszymi spójnikami.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    analysis.commaSuggestions.take(15).forEach { suggestion ->
                        CommaSuggestionCard(
                            suggestion = suggestion,
                            onInsert = { onInsertComma(suggestion) },
                            onOpenScene = onOpenScene
                        )
                    }
                    if (analysis.commaSuggestions.size > 15) {
                        Text(
                            text = "Pokazano pierwsze 15 z ${analysis.commaSuggestions.size} sugestii.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RuleCheckboxRow(
    checked: Boolean,
    label: String,
    onToggle: () -> Unit,
    tag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onToggle)
            .padding(end = 4.dp, top = 2.dp, bottom = 2.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = { onToggle() }
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun DiffPreviewCard(
    item: DiffPreviewItem,
    onOpenScene: ((String) -> Unit)?
) {
    val extra = LocalStudioColors.current
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (onOpenScene != null) Modifier.clip(MaterialTheme.shapes.small).clickable { onOpenScene(item.sceneId) }
                else Modifier
            )
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "${item.chapterTitle} → ${item.sceneTitle}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "Przed: ${item.beforeSnippet}",
                style = MaterialTheme.typography.bodySmall.copy(textDecoration = TextDecoration.LineThrough),
                color = MaterialTheme.colorScheme.error.copy(alpha = 0.85f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "Po: ${item.afterSnippet}",
                style = MaterialTheme.typography.bodySmall,
                color = extra.savedIndicator,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CommaSuggestionCard(
    suggestion: CommaSuggestion,
    onInsert: () -> Unit,
    onOpenScene: ((String) -> Unit)?
) {
    val primary = MaterialTheme.colorScheme.primary
    val snippet = remember(suggestion) {
        buildAnnotatedString {
            append(suggestion.beforeText)
            withStyle(SpanStyle(color = primary, fontWeight = FontWeight.Bold)) {
                append(" [,]")
            }
            append(suggestion.afterText)
        }
    }

    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(99.dp),
                    color = primary.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, primary.copy(alpha = 0.35f))
                ) {
                    Text(
                        text = "Sprawdź przecinek • ${suggestion.conjunction}",
                        style = MaterialTheme.typography.labelSmall,
                        color = primary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                if (onOpenScene != null) {
                    Text(
                        text = suggestion.sceneTitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .padding(start = 8.dp)
                            .clickable { onOpenScene(suggestion.sceneId) }
                    )
                }
            }
            Text(
                text = snippet,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(
                    onClick = onInsert,
                    modifier = Modifier.testTag("typo_insert_comma_${suggestion.conjunction}")
                ) {
                    Text("Wstaw")
                }
            }
        }
    }
}

private fun polishPlural(count: Int, one: String, few: String, many: String): String {
    val abs = kotlin.math.abs(count)
    val mod10 = abs % 10
    val mod100 = abs % 100
    return when {
        abs == 1 -> one
        mod10 in 2..4 && mod100 !in 12..14 -> few
        else -> many
    }
}
