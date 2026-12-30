package com.example.data

enum class ProofreadIssueType { DOUBLE_SPACE, ORPHAN, LONG_SENTENCE }

data class ProofreadIssue(
    val type: ProofreadIssueType,
    val start: Int,
    val end: Int,
    val excerpt: String = ""
)

data class ProofreadReport(
    val plainText: String,
    val doubleSpaces: List<ProofreadIssue>,
    val orphans: List<ProofreadIssue>,
    val longSentences: List<ProofreadIssue>
) {
    val totalIssues: Int get() = doubleSpaces.size + orphans.size + longSentences.size
}

object ProofreadAnalyzer {
    private val DOUBLE_SPACE_REGEX = Regex(" {2,}")
    // Polish single-letter conjunctions/prepositions followed by a regular space or end of line
    private val ORPHAN_REGEX = Regex("(?<![\\p{L}\\p{N}])([aAiIoOuUwWzZ])(?: (?=\\S)|(?=[\\r\\n]|$))")
    private val SENTENCE_SPLIT_REGEX = Regex("[^.!?…]+(?:[.!?…]+|$)")
    private val WORD_REGEX = Regex("[\\p{L}\\p{N}]+")

    const val LONG_SENTENCE_WORD_THRESHOLD = 32
    const val LONG_SENTENCE_CHAR_THRESHOLD = 220

    /**
     * Converts Markdown manuscript text into clean plain text (hiding #, *, **, _, >, ```, ---)
     * while preserving paragraphs and horizontal whitespace so double spaces stay detectable.
     */
    fun stripMarkdownForReading(raw: String): String {
        if (raw.isEmpty()) return ""
        return raw
            .replace("\r\n", "\n")
            .lines()
            .joinToString("\n") { line ->
                val trimmed = line.trim()
                if (trimmed.matches(Regex("^[-*_]{3,}$"))) {
                    "• • •"
                } else {
                    line
                        .replace(Regex("^#{1,6}\\s+"), "")
                        .replace(Regex("^>\\s?"), "")
                        .replace(Regex("\\*\\*(.+?)\\*\\*"), "$1")
                        .replace(Regex("__(.+?)__"), "$1")
                        .replace(Regex("(?<!\\*)\\*(?!\\*)(.+?)(?<!\\*)\\*(?!\\*)"), "$1")
                        .replace(Regex("(?<!_)_(?!_)(.+?)(?<!_)_(?!_)"), "$1")
                        .replace(Regex("`([^`]*)`"), "$1")
                        .replace("**", "")
                        .replace(Regex("^#+\\s*"), "")
                }
            }
    }

    fun analyze(
        rawMarkdown: String,
        minWordsForLongSentence: Int = LONG_SENTENCE_WORD_THRESHOLD,
        minCharsForLongSentence: Int = LONG_SENTENCE_CHAR_THRESHOLD
    ): ProofreadReport {
        val plain = stripMarkdownForReading(rawMarkdown)
        if (plain.isEmpty()) {
            return ProofreadReport("", emptyList(), emptyList(), emptyList())
        }

        val doubleSpaces = DOUBLE_SPACE_REGEX.findAll(plain).map { match ->
            ProofreadIssue(
                type = ProofreadIssueType.DOUBLE_SPACE,
                start = match.range.first,
                end = match.range.last + 1,
                excerpt = "␠×${match.value.length}"
            )
        }.toList()

        val orphans = ORPHAN_REGEX.findAll(plain).map { match ->
            val group = match.groups[1] ?: match.groups[0]!!
            ProofreadIssue(
                type = ProofreadIssueType.ORPHAN,
                start = group.range.first,
                end = (match.range.last + 1).coerceAtMost(plain.length),
                excerpt = group.value
            )
        }.toList()

        val longSentences = mutableListOf<ProofreadIssue>()
        var lineOffset = 0
        plain.split("\n").forEach { paragraph ->
            SENTENCE_SPLIT_REGEX.findAll(paragraph).forEach { sentenceMatch ->
                val rawSentence = sentenceMatch.value
                val leadingTrim = rawSentence.indexOfFirst { !it.isWhitespace() }.takeIf { it >= 0 } ?: return@forEach
                val trailingTrim = rawSentence.indexOfLast { !it.isWhitespace() } + 1
                val clean = rawSentence.substring(leadingTrim, trailingTrim)
                val wordCount = WORD_REGEX.findAll(clean).count()
                if (wordCount >= minWordsForLongSentence || clean.length >= minCharsForLongSentence) {
                    val start = lineOffset + sentenceMatch.range.first + leadingTrim
                    val end = lineOffset + sentenceMatch.range.first + trailingTrim
                    longSentences += ProofreadIssue(
                        type = ProofreadIssueType.LONG_SENTENCE,
                        start = start,
                        end = end,
                        excerpt = "$wordCount słów"
                    )
                }
            }
            lineOffset += paragraph.length + 1
        }

        return ProofreadReport(
            plainText = plain,
            doubleSpaces = doubleSpaces,
            orphans = orphans,
            longSentences = longSentences
        )
    }
}
