package com.example.data

import com.example.data.db.ChapterEntity
import com.example.data.db.SceneEntity

data class TextStats(
    val words: Int,
    val charsWithSpaces: Int,
    val charsWithoutSpaces: Int,
    val readingMinutes: Int,
    val standardPages: Float
)

data class RepetitionItem(
    val word: String,
    val count: Int,
    val ratio: Float
)

data class SearchMatchPreview(
    val sceneId: String,
    val chapterId: String,
    val chapterTitle: String,
    val sceneTitle: String,
    val matchCount: Int,
    val snippet: String
)

object TextAnalytics {
    private val WORD_REGEX = Regex("[\\p{L}\\p{N}]+(?:[-'’][\\p{L}\\p{N}]+)*")
    private val POLISH_STOPWORDS = setOf(
        "i", "oraz", "a", "ale", "lecz", "że", "żeby", "aby", "bo", "ponieważ",
        "gdy", "kiedy", "jeśli", "jeżeli", "choć", "chociaż", "więc", "zatem",
        "to", "ta", "te", "ten", "tych", "tym", "tę", "tą", "jego", "jej", "ich",
        "się", "nie", "tak", "czy", "już", "jeszcze", "tylko", "też", "także",
        "jak", "jako", "tam", "tu", "tutaj", "gdzie", "skąd", "dokąd", "kto",
        "co", "który", "która", "które", "których", "którym", "dla", "od", "do",
        "na", "pod", "nad", "przed", "za", "po", "przy", "bez", "przez", "między",
        "ze", "z", "we", "w", "o", "u", "ku", "by", "być", "jest", "są", "będzie",
        "będą", "był", "była", "było", "byli", "były", "mam", "masz", "ma", "miał",
        "miała", "mieć", "jego", "jej", "nim", "niej", "nich", "nam", "wam", "nas",
        "was", "mnie", "mi", "ci", "cię", "sobie", "swoje", "swój", "swoja", "gdyż",
        "ani", "lub", "albo", "bardzo", "wszystko", "zawsze", "nigdy", "jednak",
        "wtedy", "potem", "nagle", "tylko", "nawet", "może", "chyba", "więcej",
        "przedtem", "wobec", "według", "około", "przecież", "czyli", "oraz", "bądź"
    )

    fun countWords(text: String): Int {
        if (text.isBlank()) return 0
        return WORD_REGEX.findAll(text).count()
    }

    fun statsFor(text: String): TextStats {
        val words = countWords(text)
        val charsWithSpaces = text.length
        val charsWithoutSpaces = text.count { !it.isWhitespace() }
        val readingMinutes = if (words == 0) 0 else ((words + 199) / 200).coerceAtLeast(1)
        val pages = charsWithSpaces / 1800f
        return TextStats(
            words = words,
            charsWithSpaces = charsWithSpaces,
            charsWithoutSpaces = charsWithoutSpaces,
            readingMinutes = readingMinutes,
            standardPages = pages
        )
    }

    fun statsForScenes(scenes: List<SceneEntity>): TextStats {
        if (scenes.isEmpty()) return TextStats(0, 0, 0, 0, 0f)
        val combined = scenes.joinToString("\n\n") { it.content }
        return statsFor(combined)
    }

    fun detectRepetitions(
        text: String,
        minLength: Int = 4,
        minCount: Int = 2,
        limit: Int = 18
    ): List<RepetitionItem> {
        if (text.isBlank()) return emptyList()
        val counts = mutableMapOf<String, Int>()
        WORD_REGEX.findAll(text.lowercase()).forEach { match ->
            val token = match.value
            if (token.length >= minLength && token !in POLISH_STOPWORDS && token.any { it.isLetter() }) {
                counts[token] = (counts[token] ?: 0) + 1
            }
        }
        val filtered = counts.entries
            .filter { it.value >= minCount }
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .take(limit)
        val maxCount = filtered.firstOrNull()?.value?.toFloat() ?: 1f
        return filtered.map { (word, count) ->
            RepetitionItem(
                word = word,
                count = count,
                ratio = (count / maxCount).coerceIn(0f, 1f)
            )
        }
    }

    fun findMatches(
        query: String,
        caseSensitive: Boolean,
        chapters: List<ChapterEntity>,
        scenes: List<SceneEntity>
    ): List<SearchMatchPreview> {
        if (query.isEmpty()) return emptyList()
        val chapterById = chapters.associateBy { it.id }
        val results = mutableListOf<SearchMatchPreview>()
        val chapterOrder = chapters.withIndex().associate { it.value.id to it.index }

        scenes
            .sortedWith(compareBy({ chapterOrder[it.chapterId] ?: Int.MAX_VALUE }, { it.orderIndex }))
            .forEach { scene ->
                val text = scene.content
                var count = 0
                var startIdx = 0
                var firstIdx = -1
                while (startIdx <= text.length - query.length) {
                    val found = text.indexOf(query, startIndex = startIdx, ignoreCase = !caseSensitive)
                    if (found < 0) break
                    if (firstIdx < 0) firstIdx = found
                    count++
                    startIdx = found + query.length.coerceAtLeast(1)
                }
                if (count > 0) {
                    val snippetStart = (firstIdx - 32).coerceAtLeast(0)
                    val snippetEnd = (firstIdx + query.length + 48).coerceAtMost(text.length)
                    val raw = text.substring(snippetStart, snippetEnd).replace("\n", " ")
                    val prefix = if (snippetStart > 0) "…" else ""
                    val suffix = if (snippetEnd < text.length) "…" else ""
                    results += SearchMatchPreview(
                        sceneId = scene.id,
                        chapterId = scene.chapterId,
                        chapterTitle = chapterById[scene.chapterId]?.title ?: "Rozdział",
                        sceneTitle = scene.title,
                        matchCount = count,
                        snippet = "$prefix$raw$suffix"
                    )
                }
            }
        return results
    }

    fun replaceInText(
        text: String,
        query: String,
        replacement: String,
        caseSensitive: Boolean
    ): Pair<String, Int> {
        if (query.isEmpty()) return text to 0
        val builder = StringBuilder()
        var startIdx = 0
        var count = 0
        while (startIdx <= text.length) {
            val found = text.indexOf(query, startIndex = startIdx, ignoreCase = !caseSensitive)
            if (found < 0) {
                builder.append(text, startIdx, text.length)
                break
            }
            builder.append(text, startIdx, found)
            builder.append(replacement)
            count++
            startIdx = found + query.length
        }
        return builder.toString() to count
    }
}
