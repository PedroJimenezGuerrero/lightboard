package dev.lightboard.ime

import android.content.res.AssetManager
import dev.lightboard.keyboard.Key
import dev.lightboard.keyboard.KeyAction
import dev.lightboard.keyboard.KeyboardLayout
import dev.lightboard.keyboard.LayoutParser
import dev.lightboard.keyboard.Page
import dev.lightboard.keyboard.replacingText

/** Loads the layout files and adapts the letter page to the kind of field. */
class LayoutRepository(private val assets: AssetManager) {
    private data class Request(val language: Language, val page: Page, val field: FieldKind, val numberRow: Boolean)

    private val cache = HashMap<Request, KeyboardLayout>()
    private val popups = HashMap<Language, Map<String, List<String>>>()

    /** [numberRow] only affects the letters: the other pages already have digits. */
    fun get(language: Language, page: Page, field: FieldKind, numberRow: Boolean = false): KeyboardLayout =
        cache.getOrPut(Request(language, page, field, numberRow)) {
            val layout = build(language, page, field)
            if (numberRow && page == Page.LETTERS) layout.withNumberRow() else layout
        }

    private fun KeyboardLayout.withNumberRow(): KeyboardLayout {
        val digits = "1234567890".map { it.toString() }
        val letters = rows.map { row -> row.map { it.copy(popups = it.popups - digits.toSet()) } }
        return copy(rows = listOf(digits.map { Key(KeyAction.Text(it)) }) + letters)
    }

    private fun build(language: Language, page: Page, field: FieldKind): KeyboardLayout {
        val name = when (page) {
            Page.LETTERS -> "qwerty_${language.tag}"
            Page.SYMBOLS -> "symbols_${language.tag}"
            Page.SYMBOLS_SHIFT -> "symbols_shift"
            Page.NUMBER -> "number"
            Page.PHONE -> "phone"
        }
        // Number fields reject the letter options: a slow press on "." would type "?" and be lost.
        val popups = if (page == Page.NUMBER || page == Page.PHONE) emptyMap() else popupsFor(language)
        val layout = LayoutParser.parse(name, read("layouts/$name.txt"), popups)
        if (page != Page.LETTERS) return layout
        return when (field) {
            FieldKind.EMAIL -> layout.replacingText(",", "@")
            FieldKind.URL -> layout
                .replacingText(",", "/")
                .replacingText(".", ".", listOf(".com", ".es", ".org", ".net"))
            else -> layout
        }
    }

    private fun popupsFor(language: Language) = popups.getOrPut(language) {
        LayoutParser.parsePopups(read("popups/${language.tag}.txt"))
    }

    private fun read(path: String): String = assets.open(path).bufferedReader().use { it.readText() }
}
