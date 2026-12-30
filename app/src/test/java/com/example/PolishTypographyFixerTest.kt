package com.example

import com.example.data.PolishTypographyFixer
import com.example.data.TypographyRules
import com.example.data.db.SceneEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PolishTypographyFixerTest {

    @Test
    fun fixesSpacingWhileKeepingDecimalsAndAbbreviations() {
        val input = "Liczba 3,14 jest ważna ,np.w 2025 r.i tzn.teraz !Koniec ?"
        val result = PolishTypographyFixer.applyAutoRules(
            input,
            TypographyRules(
                fixPunctuationSpacing = true,
                normalizeWhitespace = false,
                polishQuotes = false,
                fixDashes = false,
                ellipsis = false,
                capitalizeSentences = false
            )
        )
        assertTrue(result.text.contains("3,14"))
        assertTrue(result.text.contains("ważna, np.w") || result.text.contains("ważna, np."))
        assertTrue(result.text.contains("r.i") || result.text.contains("2025 r."))
        assertTrue(result.text.contains("! Koniec?"))
        assertTrue(result.fixCount >= 4)
    }

    @Test
    fun replacesQuotesDashesEllipsisAndWhitespaceSafely() {
        val input = "- Cześć  ,  \"stary druhu\" - powiedział...   \n\n\n---\n\nDalej."
        val result = PolishTypographyFixer.applyAutoRules(
            input,
            TypographyRules(
                fixPunctuationSpacing = true,
                normalizeWhitespace = true,
                polishQuotes = true,
                fixDashes = true,
                ellipsis = true,
                capitalizeSentences = false
            )
        )
        assertTrue(result.text.startsWith("– Cześć, „stary druhu” – powiedział…"))
        assertTrue(result.text.contains("---"))
        assertFalse(result.text.contains("\n\n\n"))
        assertTrue(result.fixCount >= 6)
    }

    @Test
    fun optionalCapitalizationSkipsAbbreviations() {
        val input = "został tam np. jan. potem wyszedł! szybko pobiegł."
        val result = PolishTypographyFixer.applyAutoRules(
            input,
            TypographyRules(
                fixPunctuationSpacing = false,
                normalizeWhitespace = false,
                polishQuotes = false,
                fixDashes = false,
                ellipsis = false,
                capitalizeSentences = true
            )
        )
        assertTrue(result.text.contains("np. jan"))
        assertTrue(result.text.contains("jan. Potem"))
        assertTrue(result.text.contains("! Szybko"))
    }

    @Test
    fun detectsAndSafelyInsertsMissingCommas() {
        val text = "Wiedział że to prawda, ale poszedł ponieważ musiał."
        val scene = SceneEntity(id = "s1", chapterId = "c1", title = "Scena", content = text)
        val suggestions = PolishTypographyFixer.detectCommaSuggestions(scene, "Rozdział 1", text)

        assertTrue(suggestions.any { it.conjunction == "że" })
        assertTrue(suggestions.any { it.conjunction == "ponieważ" })
        assertFalse(suggestions.any { it.conjunction == "ale" }) // already preceded by comma

        val ze = suggestions.first { it.conjunction == "że" }
        val updated = PolishTypographyFixer.insertCommaSafely(text, ze)
        assertNotNull(updated)
        assertEquals("Wiedział, że to prawda, ale poszedł ponieważ musiał.", updated)
    }
}
