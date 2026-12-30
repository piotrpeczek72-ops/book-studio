package com.example.data

import com.example.data.db.ChapterEntity
import com.example.data.db.SceneEntity

enum class TypographyScope(val label: String) {
    ACTIVE_SCENE("Podczęść"),
    ACTIVE_CHAPTER("Rozdział"),
    WHOLE_BOOK("Książka")
}

data class TypographyRules(
    val fixPunctuationSpacing: Boolean = true,
    val normalizeWhitespace: Boolean = true,
    val polishQuotes: Boolean = true,
    val fixDashes: Boolean = true,
    val ellipsis: Boolean = true,
    val capitalizeSentences: Boolean = false,
    val detectMissingCommas: Boolean = true
)

data class DiffPreviewItem(
    val sceneId: String,
    val chapterTitle: String,
    val sceneTitle: String,
    val fixCount: Int,
    val beforeSnippet: String,
    val afterSnippet: String
)

data class CommaSuggestion(
    val id: String,
    val sceneId: String,
    val chapterTitle: String,
    val sceneTitle: String,
    val conjunction: String,
    val insertOffset: Int,
    val expectedBefore: String,
    val beforeText: String,
    val afterText: String
)

data class TypographyAnalysisResult(
    val totalAutoFixes: Int,
    val updatedContents: Map<String, String>,
    val diffPreviews: List<DiffPreviewItem>,
    val commaSuggestions: List<CommaSuggestion>
)

data class RuleFixResult(
    val text: String,
    val fixCount: Int
)

object PolishTypographyFixer {

    private val POLISH_ABBREVIATIONS = setOf(
        "r", "np", "itp", "itd", "tzn", "tj", "pt", "dr", "prof", "mgr", "inż",
        "ul", "pl", "al", "ok", "jw", "cd", "nr", "s", "t", "zob", "por",
        "tys", "mln", "mld", "godz", "pkt", "art", "ust", "ww", "m", "in",
        "św", "p", "bp", "ks", "gen", "płk", "kpt", "szer", "zw"
    )

    private val COMMA_CONJUNCTIONS = listOf(
        "dlatego że", "pomimo że", "mimo że", "chyba że", "tak że", "jako że",
        "podczas gdy", "tak jakby", "chyba iż",
        "których", "któremu", "którymi", "którym", "którzy", "której",
        "który", "która", "które", "którą",
        "chociaż", "ponieważ", "albowiem", "dlatego", "jednakże",
        "ażeby", "żeby", "gdyby", "gdyż", "choć", "lecz", "więc", "zatem",
        "aby", "gdy", "ale", "bo", "że", "iż"
    )

    // Precompiled regexes
    private val MULTI_DOTS_REGEX = Regex("\\.{3,}")
    private val SPACE_BEFORE_PUNCT_REGEX = Regex("[ \\t]+([,.;:!?])")
    private val MISSING_SPACE_AFTER_PUNCT_REGEX = Regex("([,.;:!?])([^\\s,.;:!?…\"„”»«\\)\\]\\}\"'0-9])")
    private val MISSING_SPACE_AFTER_DIGIT_PUNCT_REGEX = Regex("([;:!?])([0-9])")
    private val MULTI_SPACES_REGEX = Regex("[ \\t]{2,}")
    private val TRAILING_SPACE_REGEX = Regex("[ \\t]+$", RegexOption.MULTILINE)
    private val EXCESS_BLANK_LINES_REGEX = Regex("\\n{3,}")
    private val INLINE_DASH_REGEX = Regex("(?<=\\S) - (?=\\S)")
    private val DIALOG_DASH_START_REGEX = Regex("(?m)^([ \\t]*)- (?![-])")
    private val STRAIGHT_QUOTE_PAIR_REGEX = Regex("\"([^\"\\n]{1,600}?)\"")
    private val SENTENCE_CAP_REGEX = Regex("([.!?])(\\s+)([\\p{Ll}])")

    private val CONJUNCTION_PATTERN: Regex = run {
        val alternation = COMMA_CONJUNCTIONS
            .sortedByDescending { it.length }
            .joinToString("|") { Regex.escape(it) }
        Regex("(?iu)(?<=[\\p{L}\\p{N}\\)”»])([ \\t]+)($alternation)(?=[ \\t\\n,.;:!?…\"”»]|$)")
    }

    // Words that frequently precede "że", "gdy", etc. where comma shouldn't be inserted between them
    private val SKIP_BEFORE_CONJUNCTION = setOf(
        "mimo", "pomimo", "chyba", "tylko", "nawet", "podczas", "zanim", "skoro",
        "jak", "gdy", "czy", "a", "i", "lub", "albo", "ani", "ni", "nie", "bez",
        "do", "od", "na", "w", "we", "z", "ze", "za", "po", "przed", "nad", "pod",
        "przez", "dla", "o", "u", "przy", "tak", "właśnie", "szczególnie", "zwłaszcza",
        "to"
    )

    fun analyze(
        scenes: List<SceneEntity>,
        chapters: List<ChapterEntity>,
        rules: TypographyRules
    ): TypographyAnalysisResult {
        val chapterById = chapters.associateBy { it.id }
        val updatedContents = mutableMapOf<String, String>()
        val diffPreviews = mutableListOf<DiffPreviewItem>()
        val commaSuggestions = mutableListOf<CommaSuggestion>()
        var totalFixes = 0

        for (scene in scenes) {
            val chTitle = chapterById[scene.chapterId]?.title ?: "Rozdział"
            val fixed = applyAutoRules(scene.content, rules)

            if (fixed.text != scene.content && fixed.fixCount > 0) {
                updatedContents[scene.id] = fixed.text
                totalFixes += fixed.fixCount
                diffPreviews += buildDiffPreviews(
                    scene = scene,
                    chapterTitle = chTitle,
                    original = scene.content,
                    modified = fixed.text,
                    fixCount = fixed.fixCount
                )
            }

            if (rules.detectMissingCommas) {
                commaSuggestions += detectCommaSuggestions(
                    scene = scene,
                    chapterTitle = chTitle,
                    text = scene.content
                )
            }
        }

        return TypographyAnalysisResult(
            totalAutoFixes = totalFixes,
            updatedContents = updatedContents,
            diffPreviews = diffPreviews,
            commaSuggestions = commaSuggestions
        )
    }

    fun applyAutoRules(input: String, rules: TypographyRules): RuleFixResult {
        if (input.isEmpty()) return RuleFixResult(input, 0)
        var text = input
        var fixes = 0

        // Rule 5: Replace ... with … FIRST so rule 1 doesn't insert spaces inside ellipsis
        if (rules.ellipsis) {
            val (next, count) = replaceEllipsis(text)
            text = next
            fixes += count
        }

        // Rule 3: Replace straight quotes "..." with Polish typographic „...”
        if (rules.polishQuotes) {
            val (next, count) = replacePolishQuotes(text)
            text = next
            fixes += count
        }

        // Rule 4: Replace " - " with " – " and leading dialogue "- " with "– "
        if (rules.fixDashes) {
            val (next, count) = replaceDashes(text)
            text = next
            fixes += count
        }

        // Rule 1: Punctuation spacing (respecting decimals and Polish abbreviations)
        if (rules.fixPunctuationSpacing) {
            val (next, count) = fixPunctuationSpacing(text)
            text = next
            fixes += count
        }

        // Rule 2: Collapse multiple spaces and excessive blank lines
        if (rules.normalizeWhitespace) {
            val (next, count) = normalizeWhitespace(text)
            text = next
            fixes += count
        }

        // Rule 6: Optional sentence-start capitalization
        if (rules.capitalizeSentences) {
            val (next, count) = capitalizeAfterSentenceEnd(text)
            text = next
            fixes += count
        }

        return RuleFixResult(text, fixes)
    }

    private fun replaceEllipsis(input: String): Pair<String, Int> {
        var count = 0
        val out = MULTI_DOTS_REGEX.replace(input) {
            count++
            "…"
        }
        return out to count
    }

    private fun replacePolishQuotes(input: String): Pair<String, Int> {
        var count = 0
        val out = STRAIGHT_QUOTE_PAIR_REGEX.replace(input) { match ->
            val inner = match.groupValues[1]
            // Skip empty or markdown/code-like attributes with '=' directly before quote
            val start = match.range.first
            if (start > 0 && input[start - 1] == '=') {
                match.value
            } else {
                count++
                "„$inner”"
            }
        }
        return out to count
    }

    private fun replaceDashes(input: String): Pair<String, Int> {
        var count = 0
        var out = DIALOG_DASH_START_REGEX.replace(input) { match ->
            count++
            "${match.groupValues[1]}– "
        }
        out = INLINE_DASH_REGEX.replace(out) {
            count++
            " – "
        }
        return out to count
    }

    private fun fixPunctuationSpacing(input: String): Pair<String, Int> {
        var count = 0

        // 1a. Remove space before , . ; : ! ?
        var out = SPACE_BEFORE_PUNCT_REGEX.replace(input) { match ->
            count++
            match.groupValues[1]
        }

        // 1b. Add missing space after , . ; : ! ? (skipping decimals, URLs, abbreviations)
        out = MISSING_SPACE_AFTER_PUNCT_REGEX.replace(out) { match ->
            val punct = match.groupValues[1]
            val nextChar = match.groupValues[2]
            val idx = match.range.first

            // Skip abbreviations like m.in. or np.z or r.n.
            if (punct == "." && isAbbreviationBefore(out, idx)) {
                return@replace match.value
            }
            // Skip markdown/file extensions or URLs containing :// or www.
            if (punct == ":" && idx + 2 < out.length && out.substring(idx, idx + 3) == "://") {
                return@replace match.value
            }
            if (punct == "." && isInsideUrl(out, idx)) {
                return@replace match.value
            }
            // Skip markdown bold/italic markers directly after punctuation like **.”** or ,*
            if (nextChar == "*" || nextChar == "_" || nextChar == "`") {
                return@replace match.value
            }
            // Skip comma/period between digits is already excluded by regex; keep Polish quotes intact
            count++
            "$punct $nextChar"
        }

        // 1c. Add missing space after ; : ! ? before digits (skip time like 12:30)
        out = MISSING_SPACE_AFTER_DIGIT_PUNCT_REGEX.replace(out) { match ->
            val punct = match.groupValues[1]
            val digit = match.groupValues[2]
            val idx = match.range.first
            val prevIsDigit = idx > 0 && out[idx - 1].isDigit()
            if (punct == ":" && prevIsDigit) {
                match.value
            } else {
                count++
                "$punct $digit"
            }
        }

        return out to count
    }

    private fun normalizeWhitespace(input: String): Pair<String, Int> {
        var count = 0
        var out = TRAILING_SPACE_REGEX.replace(input) {
            count++
            ""
        }
        out = MULTI_SPACES_REGEX.replace(out) { match ->
            // Preserve intentional markdown list indentation at very start of line
            val start = match.range.first
            val isLineStart = start == 0 || out[start - 1] == '\n'
            val nextChar = out.getOrNull(match.range.last + 1)
            if (isLineStart && (nextChar == '-' || nextChar == '*' || nextChar == '–' || nextChar == '—')) {
                match.value
            } else {
                count++
                " "
            }
        }
        out = EXCESS_BLANK_LINES_REGEX.replace(out) {
            count++
            "\n\n"
        }
        return out to count
    }

    private fun capitalizeAfterSentenceEnd(input: String): Pair<String, Int> {
        var count = 0
        val out = SENTENCE_CAP_REGEX.replace(input) { match ->
            val punct = match.groupValues[1]
            val space = match.groupValues[2]
            val lower = match.groupValues[3]
            val idx = match.range.first

            if (punct == "." && isAbbreviationBefore(input, idx)) {
                match.value
            } else {
                count++
                "$punct$space${lower.uppercase()}"
            }
        }
        return out to count
    }

    private fun isAbbreviationBefore(text: String, dotIndex: Int): Boolean {
        var start = dotIndex - 1
        while (start >= 0 && text[start].isLetter()) {
            start--
        }
        val word = text.substring(start + 1, dotIndex).lowercase()
        if (word in POLISH_ABBREVIATIONS) return true
        // Single-letter initials like "J." or "m.in."
        if (word.length == 1 && start >= 0 && (text[start].isWhitespace() || text[start] == '.')) return true
        return false
    }

    private fun isInsideUrl(text: String, idx: Int): Boolean {
        val left = text.lastIndexOfAny(charArrayOf(' ', '\n', '\t'), idx).let { if (it < 0) 0 else it + 1 }
        val right = text.indexOfAny(charArrayOf(' ', '\n', '\t'), idx).let { if (it < 0) text.length else it }
        val token = text.substring(left, right).lowercase()
        return token.startsWith("http://") || token.startsWith("https://") || token.startsWith("www.")
    }

    fun detectCommaSuggestions(
        scene: SceneEntity,
        chapterTitle: String,
        text: String
    ): List<CommaSuggestion> {
        if (text.isBlank()) return emptyList()
        val suggestions = mutableListOf<CommaSuggestion>()

        CONJUNCTION_PATTERN.findAll(text).forEach { match ->
            val wsRange = match.groups[1]?.range ?: return@forEach
            val conj = match.groups[2]?.value ?: return@forEach
            val insertOffset = wsRange.first

            // Grab previous word to avoid false positives like "mimo że", "i że", "tak aby"
            val prevWord = extractPreviousWord(text, insertOffset).lowercase()
            if (prevWord.isEmpty() || prevWord in SKIP_BEFORE_CONJUNCTION) {
                return@forEach
            }
            // Skip if character immediately before whitespace is already a separator or opening quote
            val charBefore = text.getOrNull(insertOffset - 1) ?: return@forEach
            if (charBefore in setOf(',', ';', ':', '.', '!', '?', '…', '–', '—', '-', '(', '„', '«')) {
                return@forEach
            }
            // Skip "ale" inside "wcale" already handled by lookbehind; skip markdown headers
            val lineStart = text.lastIndexOf('\n', insertOffset - 1).let { if (it < 0) 0 else it + 1 }
            if (text.substring(lineStart, insertOffset).trimStart().startsWith("#")) {
                return@forEach
            }

            val snipStart = (insertOffset - 26).coerceAtLeast(0)
            val snipEnd = (match.range.last + 1 + 28).coerceAtMost(text.length)
            val beforePart = (if (snipStart > 0) "…" else "") +
                text.substring(snipStart, insertOffset).replace("\n", " ")
            val afterPart = text.substring(insertOffset, snipEnd).replace("\n", " ") +
                (if (snipEnd < text.length) "…" else "")

            val expectedBefore = text.substring((insertOffset - 8).coerceAtLeast(0), insertOffset)

            suggestions += CommaSuggestion(
                id = "${scene.id}:$insertOffset:$conj",
                sceneId = scene.id,
                chapterTitle = chapterTitle,
                sceneTitle = scene.title,
                conjunction = conj.lowercase(),
                insertOffset = insertOffset,
                expectedBefore = expectedBefore,
                beforeText = beforePart,
                afterText = afterPart
            )
        }

        return suggestions
    }

    private fun extractPreviousWord(text: String, endExclusive: Int): String {
        var i = endExclusive - 1
        while (i >= 0 && text[i].isWhitespace()) i--
        val end = i + 1
        while (i >= 0 && text[i].isLetterOrDigit()) i--
        return if (end > i + 1) text.substring(i + 1, end) else ""
    }

    fun insertCommaSafely(text: String, suggestion: CommaSuggestion): String? {
        val offset = suggestion.insertOffset
        if (offset !in 0..text.length) return null
        val checkStart = (offset - suggestion.expectedBefore.length).coerceAtLeast(0)
        val actualBefore = text.substring(checkStart, offset)
        if (actualBefore != suggestion.expectedBefore) return null
        if (offset > 0 && text[offset - 1] == ',') return null
        return text.substring(0, offset) + "," + text.substring(offset)
    }

    private fun buildDiffPreviews(
        scene: SceneEntity,
        chapterTitle: String,
        original: String,
        modified: String,
        fixCount: Int
    ): List<DiffPreviewItem> {
        val origLines = original.split("\n")
        val modLines = modified.split("\n")
        val maxSamples = 2
        val items = mutableListOf<DiffPreviewItem>()

        val minLen = minOf(origLines.size, modLines.size)
        for (i in 0 until minLen) {
            if (origLines[i] != modLines[i]) {
                items += DiffPreviewItem(
                    sceneId = scene.id,
                    chapterTitle = chapterTitle,
                    sceneTitle = scene.title,
                    fixCount = fixCount,
                    beforeSnippet = origLines[i].trim().take(120).ifEmpty { "(pusta linia)" },
                    afterSnippet = modLines[i].trim().take(120).ifEmpty { "(pusta linia)" }
                )
                if (items.size >= maxSamples) break
            }
        }
        if (items.isEmpty()) {
            items += DiffPreviewItem(
                sceneId = scene.id,
                chapterTitle = chapterTitle,
                sceneTitle = scene.title,
                fixCount = fixCount,
                beforeSnippet = original.replace("\n", "↵ ").take(120),
                afterSnippet = modified.replace("\n", "↵ ").take(120)
            )
        }
        return items
    }
}
