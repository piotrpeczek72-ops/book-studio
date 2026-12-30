package com.example

import com.example.data.DiffEngine
import com.example.data.DiffType
import com.example.data.EpubHtmlExporter
import com.example.data.ProofreadAnalyzer
import com.example.data.db.BibleEntryEntity
import com.example.data.db.ChapterEntity
import com.example.data.db.SceneEntity
import com.example.data.db.TimelineEventEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream

class StudioExtensionsTest {

    @Test
    fun diffEngineDetectsAddedRemovedAndEqualLines() {
        val oldText = "Linia 1\nLinia stara\nLinia 3"
        val newText = "Linia 1\nLinia nowa\nLinia 3\nLinia 4"
        val diff = DiffEngine.computeLineDiff(oldText, newText)

        assertEquals(2, diff.addedCount)
        assertEquals(1, diff.removedCount)
        assertTrue(diff.lines.any { it.type == DiffType.REMOVED && it.text == "Linia stara" })
        assertTrue(diff.lines.any { it.type == DiffType.ADDED && it.text == "Linia nowa" })
        assertTrue(diff.lines.any { it.type == DiffType.ADDED && it.text == "Linia 4" })
        assertTrue(diff.lines.any { it.type == DiffType.EQUAL && it.text == "Linia 1" })
    }

    @Test
    fun proofreadAnalyzerStripsMarkdownAndFlagsIssues() {
        val md = "# Tytuł\n**Ważne**  zdanie z  podwójną spacją i bardzo długie zdanie, " +
            "które ciągnie się bez końca i opisuje kolejne szczegóły, miejsca, zdarzenia, " +
            "postacie, rozmowy, wspomnienia, emocje, dźwięki wiatru za oknem, cienie na ścianach " +
            "i wszystkie detale nocy, aż w końcu osiąga zdecydowanie za dużą liczbę słów w jednym zdaniu."

        val report = ProofreadAnalyzer.analyze(md)
        assertFalse(report.plainText.contains("#"))
        assertFalse(report.plainText.contains("**"))
        assertTrue(report.doubleSpaces.size >= 2)
        assertTrue(report.orphans.isNotEmpty())
        assertEquals(1, report.longSentences.size)
    }

    @Test
    fun epubExporterCreatesValidArchiveWithStoredMimetypeFirst() {
        val ch = ChapterEntity(id = "c1", title = "Rozdział pierwszy", summary = "Start", orderIndex = 0)
        val sc = SceneEntity(
            id = "s1",
            chapterId = "c1",
            title = "Scena 1",
            content = "To jest **pierwszy** akapit z polskimi znakami: ąćęłńóśźż."
        )
        val bib = listOf(BibleEntryEntity(id = "b1", name = "Jan", category = "character", description = "Bohater"))
        val tl = listOf(TimelineEventEntity(id = "t1", dateLabel = "Dzień 1", title = "Początek", linkedChapterId = "c1"))

        val html = EpubHtmlExporter.buildPrintableHtml(
            bookTitle = "Moja Powieść",
            bookAuthor = "Autor",
            chapters = listOf(ch),
            scenes = listOf(sc),
            bibleEntries = bib,
            timelineEvents = tl,
            includeBibleAnnex = true,
            includeTimelineAnnex = true,
            includeBeatsAndNotes = false
        )
        assertTrue(html.contains("page-break-before: always"))
        assertTrue(html.contains("Moja Powieść"))
        assertTrue(html.contains("<strong>pierwszy</strong>"))

        val epubBytes = EpubHtmlExporter.buildEpubBytes(
            bookTitle = "Moja Powieść",
            bookAuthor = "Autor",
            chapters = listOf(ch),
            scenes = listOf(sc),
            bibleEntries = bib,
            timelineEvents = tl,
            includeBibleAnnex = true,
            includeTimelineAnnex = true,
            includeBeatsAndNotes = false
        )
        assertTrue(epubBytes.isNotEmpty())

        val entries = mutableListOf<Pair<String, Int>>()
        ZipInputStream(ByteArrayInputStream(epubBytes)).use { zis ->
            var entry: ZipEntry? = zis.nextEntry
            while (entry != null) {
                entries += entry.name to entry.method
                entry = zis.nextEntry
            }
        }
        assertTrue(entries.isNotEmpty())
        assertEquals("mimetype", entries.first().first)
        assertEquals(ZipEntry.STORED, entries.first().second)
        val names = entries.map { it.first }.toSet()
        assertTrue("META-INF/container.xml" in names)
        assertTrue("OEBPS/content.opf" in names)
        assertTrue("OEBPS/nav.xhtml" in names)
        assertTrue("OEBPS/ch_001.xhtml" in names)
        assertTrue("OEBPS/bible.xhtml" in names)
        assertTrue("OEBPS/timeline.xhtml" in names)
    }
}
