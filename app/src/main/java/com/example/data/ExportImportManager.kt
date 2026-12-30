package com.example.data

import com.example.data.db.BibleEntryEntity
import com.example.data.db.ChapterEntity
import com.example.data.db.SceneEntity
import com.example.data.db.TimelineEventEntity
import com.example.data.model.BibleCategory
import com.example.data.model.SceneStatus
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

data class BookBackupPayload(
    val schemaVersion: Int,
    val bookTitle: String,
    val bookSubtitle: String = "",
    val bookAuthor: String,
    val bookGenre: String = "",
    val bookStatus: String = "draft",
    val coverColorHex: Long = 0xFF8C4C1CL,
    val bookWordGoal: Int,
    val dailyWordGoal: Int,
    val chapters: List<ChapterEntity>,
    val scenes: List<SceneEntity>,
    val bibleEntries: List<BibleEntryEntity>,
    val timelineEvents: List<TimelineEventEntity>
)

sealed interface ImportValidationResult {
    data class Valid(val payload: BookBackupPayload) : ImportValidationResult
    data class Invalid(val errorMessage: String) : ImportValidationResult
}

object ExportImportManager {
    private const val SCHEMA_VERSION = 1

    fun buildMarkdown(
        bookTitle: String,
        bookAuthor: String,
        chapters: List<ChapterEntity>,
        scenes: List<SceneEntity>,
        bibleEntries: List<BibleEntryEntity>,
        timelineEvents: List<TimelineEventEntity>,
        includeBibleAnnex: Boolean,
        includeTimelineAnnex: Boolean,
        includeBeatsAndNotes: Boolean
    ): String {
        val sb = StringBuilder()
        sb.appendLine("# ${bookTitle.ifBlank { "Bez tytułu" }}")
        if (bookAuthor.isNotBlank()) {
            sb.appendLine()
            sb.appendLine("*Autor: $bookAuthor*")
        }
        sb.appendLine()

        val sortedChapters = chapters.sortedBy { it.orderIndex }
        val scenesByChapter = scenes.groupBy { it.chapterId }

        for (chapter in sortedChapters) {
            sb.appendLine("---")
            sb.appendLine()
            sb.appendLine("## ${chapter.title}")
            if (includeBeatsAndNotes && chapter.summary.isNotBlank()) {
                sb.appendLine()
                sb.appendLine("> ${chapter.summary}")
            }
            val chScenes = scenesByChapter[chapter.id].orEmpty().sortedBy { it.orderIndex }
            for (scene in chScenes) {
                sb.appendLine()
                sb.appendLine("### ${scene.title}")
                if (includeBeatsAndNotes && scene.beat.isNotBlank()) {
                    sb.appendLine()
                    sb.appendLine("*Plan sceny:* ${scene.beat}")
                }
                if (scene.content.isNotBlank()) {
                    sb.appendLine()
                    sb.appendLine(scene.content.trim())
                }
                if (includeBeatsAndNotes && scene.notes.isNotBlank()) {
                    sb.appendLine()
                    sb.appendLine("> Uwagi: ${scene.notes.trim()}")
                }
            }
            sb.appendLine()
        }

        if (includeBibleAnnex && bibleEntries.isNotEmpty()) {
            sb.appendLine("---")
            sb.appendLine()
            sb.appendLine("## Aneks: Biblia świata")
            sb.appendLine()
            val chapterTitles = chapters.associate { it.id to it.title }
            for (category in BibleCategory.entries) {
                val items = bibleEntries.filter { it.category == category.key }
                if (items.isEmpty()) continue
                sb.appendLine("### ${category.label}")
                sb.appendLine()
                for (entry in items) {
                    sb.appendLine("#### ${entry.name}")
                    val tags = entry.tagsList()
                    if (tags.isNotEmpty()) {
                        sb.appendLine("- **Tagi:** ${tags.joinToString(", ")}")
                    }
                    if (entry.currentState.isNotBlank()) {
                        sb.appendLine("- **Stan aktualny:** ${entry.currentState}")
                    }
                    val linked = entry.linkedChapterIds().mapNotNull { chapterTitles[it] }
                    if (linked.isNotEmpty()) {
                        sb.appendLine("- **Rozdziały:** ${linked.joinToString("; ")}")
                    }
                    if (entry.description.isNotBlank()) {
                        sb.appendLine()
                        sb.appendLine(entry.description.trim())
                    }
                    sb.appendLine()
                }
            }
        }

        if (includeTimelineAnnex && timelineEvents.isNotEmpty()) {
            sb.appendLine("---")
            sb.appendLine()
            sb.appendLine("## Aneks: Oś czasu")
            sb.appendLine()
            val chapterTitles = chapters.associate { it.id to it.title }
            for (event in timelineEvents.sortedBy { it.orderIndex }) {
                val chSuffix = event.linkedChapterId?.let { id ->
                    chapterTitles[id]?.let { " *($it)*" }
                }.orEmpty()
                sb.appendLine("- **${event.dateLabel}** — **${event.title}**$chSuffix")
                if (event.description.isNotBlank()) {
                    sb.appendLine("  ${event.description.trim()}")
                }
            }
            sb.appendLine()
        }

        return sb.toString().trimEnd() + "\n"
    }

    fun buildPlainText(markdown: String): String {
        return markdown
            .replace(Regex("(?m)^#{1,6}\\s+"), "")
            .replace(Regex("(?m)^>\\s?"), "")
            .replace(Regex("(?m)^---+$"), "────────────────────────")
            .replace(Regex("\\*\\*(.*?)\\*\\*"), "$1")
            .replace(Regex("\\*(.*?)\\*"), "$1")
            .replace(Regex("`([^`]*)`"), "$1")
    }

    fun buildBackupJson(payload: BookBackupPayload): String {
        val root = JSONObject()
        root.put("format", "book_studio_offline")
        root.put("schemaVersion", SCHEMA_VERSION)
        root.put("exportedAt", System.currentTimeMillis())

        val meta = JSONObject()
        meta.put("bookTitle", payload.bookTitle)
        meta.put("bookSubtitle", payload.bookSubtitle)
        meta.put("bookAuthor", payload.bookAuthor)
        meta.put("bookGenre", payload.bookGenre)
        meta.put("bookStatus", payload.bookStatus)
        meta.put("coverColorHex", payload.coverColorHex)
        meta.put("bookWordGoal", payload.bookWordGoal)
        meta.put("dailyWordGoal", payload.dailyWordGoal)
        root.put("meta", meta)

        val chaptersArray = JSONArray()
        payload.chapters.sortedBy { it.orderIndex }.forEach { ch ->
            chaptersArray.put(
                JSONObject()
                    .put("id", ch.id)
                    .put("title", ch.title)
                    .put("summary", ch.summary)
                    .put("orderIndex", ch.orderIndex)
            )
        }
        root.put("chapters", chaptersArray)

        val scenesArray = JSONArray()
        payload.scenes.sortedWith(compareBy({ it.chapterId }, { it.orderIndex })).forEach { sc ->
            scenesArray.put(
                JSONObject()
                    .put("id", sc.id)
                    .put("chapterId", sc.chapterId)
                    .put("title", sc.title)
                    .put("beat", sc.beat)
                    .put("status", sc.status)
                    .put("wordGoal", sc.wordGoal)
                    .put("content", sc.content)
                    .put("notes", sc.notes)
                    .put("orderIndex", sc.orderIndex)
                    .put("updatedAt", sc.updatedAt)
            )
        }
        root.put("scenes", scenesArray)

        val bibleArray = JSONArray()
        payload.bibleEntries.forEach { entry ->
            bibleArray.put(
                JSONObject()
                    .put("id", entry.id)
                    .put("name", entry.name)
                    .put("category", entry.category)
                    .put("tagsCsv", entry.tagsCsv)
                    .put("description", entry.description)
                    .put("linkedChapterIdsCsv", entry.linkedChapterIdsCsv)
                    .put("currentState", entry.currentState)
                    .put("updatedAt", entry.updatedAt)
            )
        }
        root.put("bibleEntries", bibleArray)

        val timelineArray = JSONArray()
        payload.timelineEvents.sortedBy { it.orderIndex }.forEach { event ->
            timelineArray.put(
                JSONObject()
                    .put("id", event.id)
                    .put("dateLabel", event.dateLabel)
                    .put("title", event.title)
                    .put("description", event.description)
                    .put("linkedChapterId", event.linkedChapterId ?: JSONObject.NULL)
                    .put("orderIndex", event.orderIndex)
            )
        }
        root.put("timelineEvents", timelineArray)

        return root.toString(2)
    }

    fun validateAndParseBackupJson(rawJson: String): ImportValidationResult {
        if (rawJson.isBlank()) {
            return ImportValidationResult.Invalid("Plik jest pusty.")
        }
        val root = try {
            JSONObject(rawJson)
        } catch (e: JSONException) {
            return ImportValidationResult.Invalid("Nieprawidłowa składnia JSON: ${e.localizedMessage ?: "błąd odczytu"}")
        }

        val format = root.optString("format", "")
        if (format != "book_studio_offline") {
            return ImportValidationResult.Invalid("Nieznany format pliku. Wymagane pole format = \"book_studio_offline\".")
        }

        val schemaVersion = root.optInt("schemaVersion", -1)
        if (schemaVersion !in 1..SCHEMA_VERSION) {
            return ImportValidationResult.Invalid("Nieobsługiwana wersja schematu kopii: $schemaVersion.")
        }

        val meta = root.optJSONObject("meta")
            ?: return ImportValidationResult.Invalid("Brak sekcji metadanych \"meta\".")
        val bookTitle = meta.optString("bookTitle", "").trim()
        if (bookTitle.isEmpty()) {
            return ImportValidationResult.Invalid("Tytuł książki w sekcji \"meta\" jest pusty.")
        }
        val bookAuthor = meta.optString("bookAuthor", "").trim()
        val bookSubtitle = meta.optString("bookSubtitle", "").trim()
        val bookGenre = meta.optString("bookGenre", "").trim()
        val bookStatus = com.example.data.model.BookStatus.fromKey(meta.optString("bookStatus", "draft")).key
        val coverColorHex = meta.optLong("coverColorHex", 0xFF8C4C1CL)
        val bookWordGoal = meta.optInt("bookWordGoal", 50000).coerceIn(100, 1_000_000)
        val dailyWordGoal = meta.optInt("dailyWordGoal", 500).coerceIn(50, 50_000)

        val chaptersJson = root.optJSONArray("chapters")
            ?: return ImportValidationResult.Invalid("Brak tablicy \"chapters\".")
        val scenesJson = root.optJSONArray("scenes")
            ?: return ImportValidationResult.Invalid("Brak tablicy \"scenes\".")
        val bibleJson = root.optJSONArray("bibleEntries")
            ?: return ImportValidationResult.Invalid("Brak tablicy \"bibleEntries\".")
        val timelineJson = root.optJSONArray("timelineEvents")
            ?: return ImportValidationResult.Invalid("Brak tablicy \"timelineEvents\".")

        val chapterIds = mutableSetOf<String>()
        val chapters = mutableListOf<ChapterEntity>()
        for (i in 0 until chaptersJson.length()) {
            val obj = chaptersJson.optJSONObject(i)
                ?: return ImportValidationResult.Invalid("Rozdział nr ${i + 1} nie jest obiektem JSON.")
            val id = obj.optString("id", "").trim()
            val title = obj.optString("title", "").trim()
            if (id.isEmpty() || title.isEmpty()) {
                return ImportValidationResult.Invalid("Rozdział nr ${i + 1} nie ma wymaganego pola \"id\" lub \"title\".")
            }
            if (!chapterIds.add(id)) {
                return ImportValidationResult.Invalid("Zduplikowane ID rozdziału: $id.")
            }
            chapters += ChapterEntity(
                id = id,
                title = title,
                summary = obj.optString("summary", ""),
                orderIndex = obj.optInt("orderIndex", i)
            )
        }

        val sceneIds = mutableSetOf<String>()
        val scenes = mutableListOf<SceneEntity>()
        for (i in 0 until scenesJson.length()) {
            val obj = scenesJson.optJSONObject(i)
                ?: return ImportValidationResult.Invalid("Podczęść nr ${i + 1} nie jest obiektem JSON.")
            val id = obj.optString("id", "").trim()
            val chapterId = obj.optString("chapterId", "").trim()
            val title = obj.optString("title", "").trim()
            if (id.isEmpty() || chapterId.isEmpty() || title.isEmpty()) {
                return ImportValidationResult.Invalid("Podczęść nr ${i + 1} wymaga pól \"id\", \"chapterId\" oraz \"title\".")
            }
            if (chapterId !in chapterIds) {
                return ImportValidationResult.Invalid("Podczęść \"$title\" odwołuje się do nieistniejącego rozdziału ($chapterId).")
            }
            if (!sceneIds.add(id)) {
                return ImportValidationResult.Invalid("Zduplikowane ID podczęści: $id.")
            }
            val statusKey = SceneStatus.fromKey(obj.optString("status", "draft")).key
            scenes += SceneEntity(
                id = id,
                chapterId = chapterId,
                title = title,
                beat = obj.optString("beat", ""),
                status = statusKey,
                wordGoal = obj.optInt("wordGoal", 500).coerceIn(50, 200_000),
                content = obj.optString("content", ""),
                notes = obj.optString("notes", ""),
                orderIndex = obj.optInt("orderIndex", i),
                updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
            )
        }

        val bibleIds = mutableSetOf<String>()
        val bibleEntries = mutableListOf<BibleEntryEntity>()
        for (i in 0 until bibleJson.length()) {
            val obj = bibleJson.optJSONObject(i)
                ?: return ImportValidationResult.Invalid("Karta Biblii nr ${i + 1} nie jest obiektem JSON.")
            val id = obj.optString("id", "").trim()
            val name = obj.optString("name", "").trim()
            if (id.isEmpty() || name.isEmpty()) {
                return ImportValidationResult.Invalid("Karta Biblii nr ${i + 1} wymaga pól \"id\" i \"name\".")
            }
            if (!bibleIds.add(id)) {
                return ImportValidationResult.Invalid("Zduplikowane ID karty Biblii: $id.")
            }
            val catKey = BibleCategory.fromKey(obj.optString("category", "character")).key
            val cleanLinks = obj.optString("linkedChapterIdsCsv", "")
                .split(",")
                .map { it.trim() }
                .filter { it in chapterIds }
                .joinToString(",")
            bibleEntries += BibleEntryEntity(
                id = id,
                name = name,
                category = catKey,
                tagsCsv = obj.optString("tagsCsv", ""),
                description = obj.optString("description", ""),
                linkedChapterIdsCsv = cleanLinks,
                currentState = obj.optString("currentState", ""),
                updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
            )
        }

        val timelineIds = mutableSetOf<String>()
        val timelineEvents = mutableListOf<TimelineEventEntity>()
        for (i in 0 until timelineJson.length()) {
            val obj = timelineJson.optJSONObject(i)
                ?: return ImportValidationResult.Invalid("Wydarzenie osi czasu nr ${i + 1} nie jest obiektem JSON.")
            val id = obj.optString("id", "").trim()
            val title = obj.optString("title", "").trim()
            val dateLabel = obj.optString("dateLabel", "").trim()
            if (id.isEmpty() || title.isEmpty()) {
                return ImportValidationResult.Invalid("Wydarzenie osi czasu nr ${i + 1} wymaga pól \"id\" i \"title\".")
            }
            if (!timelineIds.add(id)) {
                return ImportValidationResult.Invalid("Zduplikowane ID wydarzenia osi czasu: $id.")
            }
            val rawLink = if (obj.isNull("linkedChapterId")) null else obj.optString("linkedChapterId", "").trim()
            val validLink = rawLink?.takeIf { it in chapterIds }
            timelineEvents += TimelineEventEntity(
                id = id,
                dateLabel = dateLabel.ifEmpty { "Bez daty" },
                title = title,
                description = obj.optString("description", ""),
                linkedChapterId = validLink,
                orderIndex = obj.optInt("orderIndex", i)
            )
        }

        return ImportValidationResult.Valid(
            BookBackupPayload(
                schemaVersion = schemaVersion,
                bookTitle = bookTitle,
                bookSubtitle = bookSubtitle,
                bookAuthor = bookAuthor,
                bookGenre = bookGenre,
                bookStatus = bookStatus,
                coverColorHex = coverColorHex,
                bookWordGoal = bookWordGoal,
                dailyWordGoal = dailyWordGoal,
                chapters = chapters,
                scenes = scenes,
                bibleEntries = bibleEntries,
                timelineEvents = timelineEvents
            )
        )
    }
}
