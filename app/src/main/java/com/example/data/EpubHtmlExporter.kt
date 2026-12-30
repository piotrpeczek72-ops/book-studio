package com.example.data

import com.example.data.db.BibleEntryEntity
import com.example.data.db.ChapterEntity
import com.example.data.db.SceneEntity
import com.example.data.db.TimelineEventEntity
import com.example.data.model.BibleCategory
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object EpubHtmlExporter {

    fun buildPrintableHtml(
        bookTitle: String,
        bookSubtitle: String = "",
        bookAuthor: String = "",
        chapters: List<ChapterEntity>,
        scenes: List<SceneEntity>,
        bibleEntries: List<BibleEntryEntity>,
        timelineEvents: List<TimelineEventEntity>,
        includeBibleAnnex: Boolean,
        includeTimelineAnnex: Boolean,
        includeBeatsAndNotes: Boolean
    ): String {
        val safeTitle = escapeXml(bookTitle.ifBlank { "Bez tytułu" })
        val safeSubtitle = escapeXml(bookSubtitle)
        val safeAuthor = escapeXml(bookAuthor)
        val sortedChapters = chapters.sortedBy { it.orderIndex }
        val scenesByChapter = scenes.groupBy { it.chapterId }

        val sb = StringBuilder()
        sb.appendLine("<!DOCTYPE html>")
        sb.appendLine("<html lang=\"pl\">")
        sb.appendLine("<head>")
        sb.appendLine("  <meta charset=\"UTF-8\" />")
        sb.appendLine("  <meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\" />")
        sb.appendLine("  <title>$safeTitle</title>")
        sb.appendLine("  <style>")
        sb.appendLine("    @page { size: A5; margin: 18mm 16mm; }")
        sb.appendLine("    body { font-family: 'Literata', 'Georgia', 'Times New Roman', serif; font-size: 11pt; line-height: 1.62; color: #1E1A16; background: #FAF8F4; margin: 0 auto; max-width: 68ch; padding: 2rem 1.5rem; }")
        sb.appendLine("    .title-page { text-align: center; padding: 28vh 0 22vh; page-break-after: always; break-after: page; }")
        sb.appendLine("    .title-page h1 { font-size: 2.2rem; font-weight: 700; margin: 0 0 0.5rem; letter-spacing: -0.02em; }")
        sb.appendLine("    .title-page .subtitle { font-style: italic; color: #5C5248; margin: 0 0 1.4rem; font-size: 1.1rem; }")
        sb.appendLine("    .title-page .author { font-size: 1rem; letter-spacing: 0.08em; text-transform: uppercase; color: #4A4239; }")
        sb.appendLine("    .chapter { page-break-before: always; break-before: page; padding-top: 1.5rem; }")
        sb.appendLine("    .chapter h2 { font-size: 1.5rem; margin: 0 0 0.75rem; border-bottom: 1px solid #DDD5C7; padding-bottom: 0.4rem; }")
        sb.appendLine("    .scene-title { font-size: 1.05rem; color: #6B5E50; margin: 1.4rem 0 0.4rem; font-weight: 600; }")
        sb.appendLine("    .scene-meta { font-size: 0.85rem; font-style: italic; color: #75685A; margin: 0.2rem 0 0.8rem; }")
        sb.appendLine("    p { margin: 0 0 0.7rem; text-align: justify; hyphens: auto; }")
        sb.appendLine("    blockquote { margin: 0.8rem 1.4rem; padding-left: 0.9rem; border-left: 2px solid #9B6215; color: #463D34; font-style: italic; }")
        sb.appendLine("    .divider { text-align: center; color: #8D8173; letter-spacing: 0.5em; margin: 1.2rem 0; }")
        sb.appendLine("    .annex { page-break-before: always; break-before: page; padding-top: 1rem; }")
        sb.appendLine("    .bible-card { margin: 0.8rem 0 1.2rem; padding: 0.7rem 0.9rem; border-left: 2px solid #C8BFB0; background: #F4EFE6; }")
        sb.appendLine("    .note { font-size: 0.88rem; color: #665B4F; background: #F1ECE2; padding: 0.5rem 0.75rem; border-radius: 4px; margin: 0.6rem 0; }")
        sb.appendLine("    @media print { body { background: #FFFFFF; padding: 0; max-width: none; } .bible-card, .note { background: transparent; } }")
        sb.appendLine("  </style>")
        sb.appendLine("</head>")
        sb.appendLine("<body>")
        sb.appendLine("  <section class=\"title-page\">")
        sb.appendLine("    <h1>$safeTitle</h1>")
        if (safeSubtitle.isNotBlank()) sb.appendLine("    <p class=\"subtitle\">$safeSubtitle</p>")
        if (safeAuthor.isNotBlank()) sb.appendLine("    <p class=\"author\">$safeAuthor</p>")
        sb.appendLine("  </section>")

        sortedChapters.forEachIndexed { idx, chapter ->
            sb.appendLine("  <section class=\"chapter\" id=\"ch-${idx + 1}\">")
            sb.appendLine("    <h2>${escapeXml(chapter.title)}</h2>")
            if (includeBeatsAndNotes && chapter.summary.isNotBlank()) {
                sb.appendLine("    <blockquote>${escapeXml(chapter.summary)}</blockquote>")
            }
            val chScenes = scenesByChapter[chapter.id].orEmpty().sortedBy { it.orderIndex }
            chScenes.forEachIndexed { sIdx, scene ->
                if (chScenes.size > 1 && includeBeatsAndNotes) {
                    sb.appendLine("    <h3 class=\"scene-title\">${escapeXml(scene.title)}</h3>")
                } else if (sIdx > 0) {
                    sb.appendLine("    <div class=\"divider\">* * *</div>")
                }
                if (includeBeatsAndNotes && scene.beat.isNotBlank()) {
                    sb.appendLine("    <p class=\"scene-meta\">Plan sceny: ${escapeXml(scene.beat)}</p>")
                }
                if (scene.content.isNotBlank()) {
                    sb.append(markdownBodyToHtml(scene.content))
                }
                if (includeBeatsAndNotes && scene.notes.isNotBlank()) {
                    sb.appendLine("    <div class=\"note\">Uwagi: ${escapeXml(scene.notes.trim())}</div>")
                }
            }
            sb.appendLine("  </section>")
        }

        if (includeBibleAnnex && bibleEntries.isNotEmpty()) {
            sb.appendLine(buildBibleHtmlSection(chapters, bibleEntries, "annex"))
        }

        if (includeTimelineAnnex && timelineEvents.isNotEmpty()) {
            sb.appendLine(buildTimelineHtmlSection(chapters, timelineEvents, "annex"))
        }

        sb.appendLine("</body>")
        sb.appendLine("</html>")
        return sb.toString()
    }

    /**
     * Generates a standards-compliant EPUB 3 archive entirely client-side (zero network, zero libs).
     * Writes `mimetype` first with STORED compression and explicit CRC32 as required by the EPUB spec.
     */
    fun buildEpubBytes(
        bookTitle: String,
        bookSubtitle: String = "",
        bookAuthor: String = "",
        chapters: List<ChapterEntity>,
        scenes: List<SceneEntity>,
        bibleEntries: List<BibleEntryEntity>,
        timelineEvents: List<TimelineEventEntity>,
        includeBibleAnnex: Boolean,
        includeTimelineAnnex: Boolean,
        includeBeatsAndNotes: Boolean
    ): ByteArray {
        val cleanTitle = bookTitle.ifBlank { "Bez tytułu" }
        val cleanAuthor = bookAuthor.ifBlank { "Autor" }
        val bookUuid = "urn:uuid:${UUID.randomUUID()}"
        val modifiedIso = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }.format(Date())

        val sortedChapters = chapters.sortedBy { it.orderIndex }
        val scenesByChapter = scenes.groupBy { it.chapterId }

        data class EpubDoc(val id: String, val href: String, val title: String, val xhtml: String)

        val docs = mutableListOf<EpubDoc>()
        docs += EpubDoc(
            id = "titlepage",
            href = "title.xhtml",
            title = cleanTitle,
            xhtml = wrapXhtml(
                title = cleanTitle,
                body = buildString {
                    appendLine("<section class=\"title-page\">")
                    appendLine("  <h1>${escapeXml(cleanTitle)}</h1>")
                    if (bookSubtitle.isNotBlank()) {
                        appendLine("  <p class=\"subtitle\">${escapeXml(bookSubtitle)}</p>")
                    }
                    if (bookAuthor.isNotBlank()) {
                        appendLine("  <p class=\"author\">${escapeXml(bookAuthor)}</p>")
                    }
                    appendLine("</section>")
                }
            )
        )

        sortedChapters.forEachIndexed { idx, chapter ->
            val file = "ch_%03d.xhtml".format(idx + 1)
            val body = buildString {
                appendLine("<h2>${escapeXml(chapter.title)}</h2>")
                if (includeBeatsAndNotes && chapter.summary.isNotBlank()) {
                    appendLine("<blockquote>${escapeXml(chapter.summary)}</blockquote>")
                }
                val chScenes = scenesByChapter[chapter.id].orEmpty().sortedBy { it.orderIndex }
                chScenes.forEachIndexed { sIdx, scene ->
                    if (chScenes.size > 1 && includeBeatsAndNotes) {
                        appendLine("<h3>${escapeXml(scene.title)}</h3>")
                    } else if (sIdx > 0) {
                        appendLine("<p class=\"divider\">* * *</p>")
                    }
                    if (includeBeatsAndNotes && scene.beat.isNotBlank()) {
                        appendLine("<p class=\"scene-meta\">${escapeXml(scene.beat)}</p>")
                    }
                    if (scene.content.isNotBlank()) {
                        append(markdownBodyToHtml(scene.content))
                    }
                    if (includeBeatsAndNotes && scene.notes.isNotBlank()) {
                        appendLine("<p class=\"note\">Uwagi: ${escapeXml(scene.notes.trim())}</p>")
                    }
                }
            }
            docs += EpubDoc(
                id = "ch_${idx + 1}",
                href = file,
                title = chapter.title,
                xhtml = wrapXhtml(chapter.title, body)
            )
        }

        if (includeBibleAnnex && bibleEntries.isNotEmpty()) {
            docs += EpubDoc(
                id = "annex_bible",
                href = "bible.xhtml",
                title = "Aneks: Biblia świata",
                xhtml = wrapXhtml("Biblia świata", buildBibleHtmlSection(chapters, bibleEntries, "annex"))
            )
        }

        if (includeTimelineAnnex && timelineEvents.isNotEmpty()) {
            docs += EpubDoc(
                id = "annex_timeline",
                href = "timeline.xhtml",
                title = "Aneks: Oś czasu",
                xhtml = wrapXhtml("Oś czasu", buildTimelineHtmlSection(chapters, timelineEvents, "annex"))
            )
        }

        val css = """
            body { font-family: Georgia, serif; line-height: 1.55; margin: 1em; }
            .title-page { text-align: center; margin-top: 25%; }
            .subtitle { font-style: italic; color: #555; }
            .author { margin-top: 1.5em; text-transform: uppercase; letter-spacing: 0.08em; }
            h2 { margin-top: 1.2em; margin-bottom: 0.6em; }
            p { text-indent: 1.2em; margin: 0 0 0.35em; text-align: justify; }
            .divider { text-indent: 0; text-align: center; letter-spacing: 0.4em; margin: 1em 0; }
            blockquote { margin: 0.8em 1.2em; font-style: italic; }
            .scene-meta, .note { text-indent: 0; font-size: 0.9em; color: #555; }
            .bible-card { margin: 0.8em 0; padding-left: 0.7em; border-left: 2px solid #999; }
        """.trimIndent()

        val navXhtml = buildString {
            appendLine("<?xml version=\"1.0\" encoding=\"UTF-8\"?>")
            appendLine("<!DOCTYPE html>")
            appendLine("<html xmlns=\"http://www.w3.org/1999/xhtml\" xmlns:epub=\"http://www.idpf.org/2007/ops\" lang=\"pl\" xml:lang=\"pl\">")
            appendLine("<head><meta charset=\"UTF-8\"/><title>Spis treści</title></head>")
            appendLine("<body>")
            appendLine("  <nav epub:type=\"toc\" id=\"toc\">")
            appendLine("    <h1>Spis treści</h1>")
            appendLine("    <ol>")
            docs.forEach { doc ->
                appendLine("      <li><a href=\"${doc.href}\">${escapeXml(doc.title)}</a></li>")
            }
            appendLine("    </ol>")
            appendLine("  </nav>")
            appendLine("</body>")
            appendLine("</html>")
        }

        val tocNcx = buildString {
            appendLine("<?xml version=\"1.0\" encoding=\"UTF-8\"?>")
            appendLine("<ncx xmlns=\"http://www.daisy.org/z3986/2005/ncx/\" version=\"2005-1\">")
            appendLine("  <head>")
            appendLine("    <meta name=\"dtb:uid\" content=\"$bookUuid\"/>")
            appendLine("    <meta name=\"dtb:depth\" content=\"1\"/>")
            appendLine("    <meta name=\"dtb:totalPageCount\" content=\"0\"/>")
            appendLine("    <meta name=\"dtb:maxPageNumber\" content=\"0\"/>")
            appendLine("  </head>")
            appendLine("  <docTitle><text>${escapeXml(cleanTitle)}</text></docTitle>")
            appendLine("  <navMap>")
            docs.forEachIndexed { i, doc ->
                appendLine("    <navPoint id=\"np_${i + 1}\" playOrder=\"${i + 1}\">")
                appendLine("      <navLabel><text>${escapeXml(doc.title)}</text></navLabel>")
                appendLine("      <content src=\"${doc.href}\"/>")
                appendLine("    </navPoint>")
            }
            appendLine("  </navMap>")
            appendLine("</ncx>")
        }

        val contentOpf = buildString {
            appendLine("<?xml version=\"1.0\" encoding=\"UTF-8\"?>")
            appendLine("<package xmlns=\"http://www.idpf.org/2007/opf\" unique-identifier=\"bookid\" version=\"3.0\" xml:lang=\"pl\">")
            appendLine("  <metadata xmlns:dc=\"http://purl.org/dc/elements/1.1/\">")
            appendLine("    <dc:identifier id=\"bookid\">$bookUuid</dc:identifier>")
            appendLine("    <dc:title>${escapeXml(cleanTitle)}</dc:title>")
            appendLine("    <dc:creator>${escapeXml(cleanAuthor)}</dc:creator>")
            appendLine("    <dc:language>pl</dc:language>")
            appendLine("    <meta property=\"dcterms:modified\">$modifiedIso</meta>")
            appendLine("  </metadata>")
            appendLine("  <manifest>")
            appendLine("    <item id=\"style\" href=\"style.css\" media-type=\"text/css\"/>")
            appendLine("    <item id=\"nav\" href=\"nav.xhtml\" media-type=\"application/xhtml+xml\" properties=\"nav\"/>")
            appendLine("    <item id=\"ncx\" href=\"toc.ncx\" media-type=\"application/x-dtbncx+xml\"/>")
            docs.forEach { doc ->
                appendLine("    <item id=\"${doc.id}\" href=\"${doc.href}\" media-type=\"application/xhtml+xml\"/>")
            }
            appendLine("  </manifest>")
            appendLine("  <spine toc=\"ncx\">")
            docs.forEach { doc ->
                appendLine("    <itemref idref=\"${doc.id}\"/>")
            }
            appendLine("  </spine>")
            appendLine("</package>")
        }

        val containerXml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <container version="1.0" xmlns="urn:oasis:names:tc:opendocument:xmlns:container">
              <rootfiles>
                <rootfile full-path="OEBPS/content.opf" media-type="application/oebps-package+xml"/>
              </rootfiles>
            </container>
        """.trimIndent()

        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zip ->
            // 1. mimetype MUST be the first entry and MUST be STORED (uncompressed)
            val mimeBytes = "application/epub+zip".toByteArray(Charsets.US_ASCII)
            val crc = CRC32().apply { update(mimeBytes) }
            val mimeEntry = ZipEntry("mimetype").apply {
                method = ZipEntry.STORED
                size = mimeBytes.size.toLong()
                compressedSize = mimeBytes.size.toLong()
                this.crc = crc.value
            }
            zip.putNextEntry(mimeEntry)
            zip.write(mimeBytes)
            zip.closeEntry()

            fun writeUtf8Entry(path: String, content: String) {
                zip.putNextEntry(ZipEntry(path))
                zip.write(content.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }

            writeUtf8Entry("META-INF/container.xml", containerXml)
            writeUtf8Entry("OEBPS/style.css", css)
            writeUtf8Entry("OEBPS/nav.xhtml", navXhtml)
            writeUtf8Entry("OEBPS/toc.ncx", tocNcx)
            writeUtf8Entry("OEBPS/content.opf", contentOpf)
            docs.forEach { doc ->
                writeUtf8Entry("OEBPS/${doc.href}", doc.xhtml)
            }
        }
        return baos.toByteArray()
    }

    private fun wrapXhtml(title: String, body: String): String = buildString {
        appendLine("<?xml version=\"1.0\" encoding=\"UTF-8\"?>")
        appendLine("<!DOCTYPE html>")
        appendLine("<html xmlns=\"http://www.w3.org/1999/xhtml\" lang=\"pl\" xml:lang=\"pl\">")
        appendLine("<head>")
        appendLine("  <meta charset=\"UTF-8\"/>")
        appendLine("  <title>${escapeXml(title)}</title>")
        appendLine("  <link rel=\"stylesheet\" type=\"text/css\" href=\"style.css\"/>")
        appendLine("</head>")
        appendLine("<body>")
        appendLine(body)
        appendLine("</body>")
        appendLine("</html>")
    }

    private fun buildBibleHtmlSection(
        chapters: List<ChapterEntity>,
        bibleEntries: List<BibleEntryEntity>,
        sectionClass: String
    ): String = buildString {
        val chTitles = chapters.associate { it.id to it.title }
        appendLine("  <section class=\"$sectionClass\">")
        appendLine("    <h2>Aneks: Biblia świata</h2>")
        for (cat in BibleCategory.entries) {
            val items = bibleEntries.filter { it.category == cat.key }
            if (items.isEmpty()) continue
            appendLine("    <h3>${escapeXml(cat.label)}</h3>")
            items.forEach { entry ->
                appendLine("    <div class=\"bible-card\">")
                appendLine("      <h4>${escapeXml(entry.name)}</h4>")
                if (entry.currentState.isNotBlank()) {
                    appendLine("      <p><strong>Stan aktualny:</strong> ${escapeXml(entry.currentState)}</p>")
                }
                val tags = entry.tagsList()
                if (tags.isNotEmpty()) {
                    appendLine("      <p><strong>Tagi:</strong> ${escapeXml(tags.joinToString(", "))}</p>")
                }
                val linked = entry.linkedChapterIds().mapNotNull { chTitles[it] }
                if (linked.isNotEmpty()) {
                    appendLine("      <p><strong>Rozdziały:</strong> ${escapeXml(linked.joinToString("; "))}</p>")
                }
                if (entry.description.isNotBlank()) {
                    append(markdownBodyToHtml(entry.description))
                }
                appendLine("    </div>")
            }
        }
        appendLine("  </section>")
    }

    private fun buildTimelineHtmlSection(
        chapters: List<ChapterEntity>,
        timelineEvents: List<TimelineEventEntity>,
        sectionClass: String
    ): String = buildString {
        val chTitles = chapters.associate { it.id to it.title }
        appendLine("  <section class=\"$sectionClass\">")
        appendLine("    <h2>Aneks: Oś czasu</h2>")
        appendLine("    <ul>")
        timelineEvents.sortedBy { it.orderIndex }.forEach { ev ->
            val chNote = ev.linkedChapterId?.let { chTitles[it] }?.let { " <em>(${escapeXml(it)})</em>" }.orEmpty()
            appendLine("      <li><strong>${escapeXml(ev.dateLabel)}</strong> — ${escapeXml(ev.title)}$chNote")
            if (ev.description.isNotBlank()) {
                appendLine("        <br/>${escapeXml(ev.description)}")
            }
            appendLine("      </li>")
        }
        appendLine("    </ul>")
        appendLine("  </section>")
    }

    private fun markdownBodyToHtml(raw: String): String {
        val sb = StringBuilder()
        val lines = raw.replace("\r\n", "\n").split("\n")
        for (line in lines) {
            val trimmed = line.trim()
            when {
                trimmed.isEmpty() -> continue
                trimmed.matches(Regex("^[-*_]{3,}$")) -> {
                    sb.appendLine("    <p class=\"divider\">* * *</p>")
                }
                trimmed.startsWith(">") -> {
                    sb.appendLine("    <blockquote>${inlineMarkdownToHtml(trimmed.removePrefix(">").trim())}</blockquote>")
                }
                trimmed.startsWith("### ") -> {
                    sb.appendLine("    <h4>${inlineMarkdownToHtml(trimmed.removePrefix("### ").trim())}</h4>")
                }
                trimmed.startsWith("## ") -> {
                    sb.appendLine("    <h3>${inlineMarkdownToHtml(trimmed.removePrefix("## ").trim())}</h3>")
                }
                trimmed.startsWith("# ") -> {
                    sb.appendLine("    <h2>${inlineMarkdownToHtml(trimmed.removePrefix("# ").trim())}</h2>")
                }
                else -> {
                    sb.appendLine("    <p>${inlineMarkdownToHtml(trimmed)}</p>")
                }
            }
        }
        return sb.toString()
    }

    private fun inlineMarkdownToHtml(text: String): String {
        var escaped = escapeXml(text)
        escaped = escaped.replace(Regex("\\*\\*(.+?)\\*\\*"), "<strong>$1</strong>")
        escaped = escaped.replace(Regex("(?<!\\*)\\*(?!\\*)(.+?)(?<!\\*)\\*(?!\\*)"), "<em>$1</em>")
        escaped = escaped.replace(Regex("`([^`]+)`"), "<code>$1</code>")
        return escaped
    }

    fun escapeXml(input: String): String = input
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&#39;")
}
