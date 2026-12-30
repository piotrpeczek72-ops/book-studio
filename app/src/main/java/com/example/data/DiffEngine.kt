package com.example.data

import com.example.data.db.SceneEntity
import org.json.JSONArray
import org.json.JSONObject

enum class DiffType { EQUAL, ADDED, REMOVED }

data class DiffLine(
    val type: DiffType,
    val text: String
)

data class DiffResult(
    val lines: List<DiffLine>,
    val addedCount: Int,
    val removedCount: Int
)

data class SceneSnapshotData(
    val sceneId: String,
    val title: String,
    val beat: String,
    val notes: String,
    val content: String
)

data class ChapterSnapshotData(
    val chapterTitle: String,
    val chapterSummary: String,
    val scenes: List<SceneSnapshotData>
)

object DiffEngine {

    fun encodeSceneSnapshot(scene: SceneEntity): String {
        return JSONObject()
            .put("sceneId", scene.id)
            .put("title", scene.title)
            .put("beat", scene.beat)
            .put("notes", scene.notes)
            .put("content", scene.content)
            .toString()
    }

    fun decodeSceneSnapshot(json: String): SceneSnapshotData? {
        return try {
            val obj = JSONObject(json)
            SceneSnapshotData(
                sceneId = obj.optString("sceneId", ""),
                title = obj.optString("title", ""),
                beat = obj.optString("beat", ""),
                notes = obj.optString("notes", ""),
                content = obj.optString("content", "")
            )
        } catch (_: Exception) {
            null
        }
    }

    fun encodeChapterSnapshot(
        chapterTitle: String,
        chapterSummary: String,
        scenes: List<SceneEntity>
    ): String {
        val scenesArr = JSONArray()
        scenes.sortedBy { it.orderIndex }.forEach { sc ->
            scenesArr.put(
                JSONObject()
                    .put("sceneId", sc.id)
                    .put("title", sc.title)
                    .put("beat", sc.beat)
                    .put("notes", sc.notes)
                    .put("content", sc.content)
            )
        }
        return JSONObject()
            .put("chapterTitle", chapterTitle)
            .put("chapterSummary", chapterSummary)
            .put("scenes", scenesArr)
            .toString()
    }

    fun decodeChapterSnapshot(json: String): ChapterSnapshotData? {
        return try {
            val obj = JSONObject(json)
            val arr = obj.optJSONArray("scenes") ?: JSONArray()
            val scenes = buildList {
                for (i in 0 until arr.length()) {
                    val s = arr.optJSONObject(i) ?: continue
                    add(
                        SceneSnapshotData(
                            sceneId = s.optString("sceneId", ""),
                            title = s.optString("title", ""),
                            beat = s.optString("beat", ""),
                            notes = s.optString("notes", ""),
                            content = s.optString("content", "")
                        )
                    )
                }
            }
            ChapterSnapshotData(
                chapterTitle = obj.optString("chapterTitle", ""),
                chapterSummary = obj.optString("chapterSummary", ""),
                scenes = scenes
            )
        } catch (_: Exception) {
            null
        }
    }

    fun chapterDataToPlainText(data: ChapterSnapshotData): String =
        data.scenes.joinToString("\n\n---\n\n") { "### ${it.title}\n${it.content}" }

    fun scenesToPlainText(scenes: List<SceneEntity>): String =
        scenes.sortedBy { it.orderIndex }.joinToString("\n\n---\n\n") { "### ${it.title}\n${it.content}" }

    /**
     * Computes a line-by-line diff from [oldText] (snapshot) to [newText] (current)
     * using dynamic-programming LCS with a safe ceiling for very large manuscripts.
     */
    fun computeLineDiff(oldText: String, newText: String): DiffResult {
        val oldLines = if (oldText.isEmpty()) emptyList() else oldText.replace("\r\n", "\n").split("\n")
        val newLines = if (newText.isEmpty()) emptyList() else newText.replace("\r\n", "\n").split("\n")

        if (oldLines == newLines) {
            return DiffResult(
                lines = oldLines.map { DiffLine(DiffType.EQUAL, it) },
                addedCount = 0,
                removedCount = 0
            )
        }

        // Guard memory if manuscript chapter has hundreds of paragraphs
        val m = oldLines.size
        val n = newLines.size
        if (m.toLong() * n.toLong() > 160_000L) {
            return computeSimpleFallbackDiff(oldLines, newLines)
        }

        val dp = Array(m + 1) { IntArray(n + 1) }
        for (i in m - 1 downTo 0) {
            for (j in n - 1 downTo 0) {
                dp[i][j] = if (oldLines[i] == newLines[j]) {
                    dp[i + 1][j + 1] + 1
                } else {
                    maxOf(dp[i + 1][j], dp[i][j + 1])
                }
            }
        }

        val result = mutableListOf<DiffLine>()
        var i = 0
        var j = 0
        var added = 0
        var removed = 0
        while (i < m && j < n) {
            when {
                oldLines[i] == newLines[j] -> {
                    result += DiffLine(DiffType.EQUAL, oldLines[i])
                    i++
                    j++
                }
                dp[i + 1][j] >= dp[i][j + 1] -> {
                    result += DiffLine(DiffType.REMOVED, oldLines[i])
                    removed++
                    i++
                }
                else -> {
                    result += DiffLine(DiffType.ADDED, newLines[j])
                    added++
                    j++
                }
            }
        }
        while (i < m) {
            result += DiffLine(DiffType.REMOVED, oldLines[i])
            removed++
            i++
        }
        while (j < n) {
            result += DiffLine(DiffType.ADDED, newLines[j])
            added++
            j++
        }
        return DiffResult(result, added, removed)
    }

    private fun computeSimpleFallbackDiff(oldLines: List<String>, newLines: List<String>): DiffResult {
        val result = mutableListOf<DiffLine>()
        val maxLen = maxOf(oldLines.size, newLines.size)
        var added = 0
        var removed = 0
        for (idx in 0 until maxLen) {
            val o = oldLines.getOrNull(idx)
            val n = newLines.getOrNull(idx)
            when {
                o == n && o != null -> result += DiffLine(DiffType.EQUAL, o)
                else -> {
                    if (o != null) {
                        result += DiffLine(DiffType.REMOVED, o)
                        removed++
                    }
                    if (n != null) {
                        result += DiffLine(DiffType.ADDED, n)
                        added++
                    }
                }
            }
        }
        return DiffResult(result, added, removed)
    }
}
