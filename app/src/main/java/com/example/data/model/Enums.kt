package com.example.data.model

enum class SceneStatus(val key: String, val label: String) {
    DRAFT("draft", "Szkic"),
    IN_PROGRESS("in_progress", "W trakcie"),
    DONE("done", "Gotowe");

    companion object {
        fun fromKey(key: String?): SceneStatus =
            entries.firstOrNull { it.key == key } ?: DRAFT
    }
}

enum class BookStatus(val key: String, val label: String) {
    DRAFT("draft", "Szkic"),
    IN_PROGRESS("in_progress", "W trakcie"),
    EDITING("editing", "Redakcja"),
    DONE("done", "Gotowe");

    companion object {
        fun fromKey(key: String?): BookStatus =
            entries.firstOrNull { it.key == key } ?: DRAFT
    }
}

enum class BibleCategory(val key: String, val label: String, val singular: String) {
    CHARACTER("character", "Postacie", "Postać"),
    PLACE("place", "Miejsca", "Miejsce"),
    FACTION("faction", "Frakcje", "Frakcja"),
    ITEM("item", "Przedmioty", "Przedmiot"),
    RULE("rule", "Zasady", "Zasada świata");

    companion object {
        fun fromKey(key: String?): BibleCategory =
            entries.firstOrNull { it.key == key } ?: CHARACTER
    }
}

enum class MainTab(val label: String) {
    SHELF("Półka"),
    CHAPTERS("Rozdziały"),
    BIBLE("Biblia"),
    TOOLS("Narzędzia"),
    EXPORT("Eksport")
}

data class CoverPaletteOption(val name: String, val argbHex: Long)

val BOOK_COVER_PALETTE = listOf(
    CoverPaletteOption("Koniak", 0xFF8C4C1CL),
    CoverPaletteOption("Burgund", 0xFF6E2630L),
    CoverPaletteOption("Butelkowy", 0xFF284D3FL),
    CoverPaletteOption("Granat", 0xFF243852L),
    CoverPaletteOption("Terakota", 0xFF9C4B33L),
    CoverPaletteOption("Łupek", 0xFF344E5CL),
    CoverPaletteOption("Śliwka", 0xFF53334FL),
    CoverPaletteOption("Grafit", 0xFF3D3833L)
)
