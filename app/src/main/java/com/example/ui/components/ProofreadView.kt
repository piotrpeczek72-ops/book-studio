package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.data.ProofreadAnalyzer
import com.example.ui.theme.LocalStudioColors
import com.example.ui.theme.manuscriptTextStyle

@Composable
fun ProofreadView(
    rawMarkdown: String,
    fontSizeSp: Float,
    modifier: Modifier = Modifier
) {
    val report = remember(rawMarkdown) { ProofreadAnalyzer.analyze(rawMarkdown) }
    var showDoubleSpaces by remember { mutableStateOf(true) }
    var showOrphans by remember { mutableStateOf(true) }
    var showLongSentences by remember { mutableStateOf(true) }

    val extra = LocalStudioColors.current
    val spaceBg = if (extra.isDark) Color(0xFF6B2A24) else Color(0xFFFAD1CE)
    val orphanBg = if (extra.isDark) Color(0xFF594318) else Color(0xFFFBE6B5)
    val longBg = if (extra.isDark) Color(0xFF283B52) else Color(0xFFD8E8FA)

    val annotated = remember(report, showDoubleSpaces, showOrphans, showLongSentences, spaceBg, orphanBg, longBg) {
        buildAnnotatedString {
            append(report.plainText)
            // Apply long sentences first so sharper highlights stay visible on top
            if (showLongSentences) {
                report.longSentences.forEach { issue ->
                    val s = issue.start.coerceIn(0, length)
                    val e = issue.end.coerceIn(s, length)
                    if (s < e) {
                        addStyle(SpanStyle(background = longBg), s, e)
                    }
                }
            }
            if (showOrphans) {
                report.orphans.forEach { issue ->
                    val s = issue.start.coerceIn(0, length)
                    val e = issue.end.coerceIn(s, length)
                    if (s < e) {
                        addStyle(SpanStyle(background = orphanBg), s, e)
                    }
                }
            }
            if (showDoubleSpaces) {
                report.doubleSpaces.forEach { issue ->
                    val s = issue.start.coerceIn(0, length)
                    val e = issue.end.coerceIn(s, length)
                    if (s < e) {
                        addStyle(
                            SpanStyle(
                                background = spaceBg,
                                textDecoration = TextDecoration.Underline
                            ),
                            s,
                            e
                        )
                    }
                }
            }
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Tryb korekty „tylko tekst” — ukryto znaki Markdown (#, *, **). Podświetlenia offline:",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = showDoubleSpaces,
                        onClick = { showDoubleSpaces = !showDoubleSpaces },
                        label = { Text("Podwójne spacje (${report.doubleSpaces.size})") }
                    )
                    FilterChip(
                        selected = showOrphans,
                        onClick = { showOrphans = !showOrphans },
                        label = { Text("Sierotki (${report.orphans.size})") }
                    )
                    FilterChip(
                        selected = showLongSentences,
                        onClick = { showLongSentences = !showLongSentences },
                        label = { Text("Długie zdania (${report.longSentences.size})") }
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        if (report.plainText.isBlank()) {
            Text(
                text = "Brak tekstu do korekty w tej podczęści.",
                style = manuscriptTextStyle(fontSizeSp).copy(
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )
        } else {
            Text(
                text = annotated,
                style = manuscriptTextStyle(fontSizeSp).copy(
                    color = MaterialTheme.colorScheme.onBackground
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
