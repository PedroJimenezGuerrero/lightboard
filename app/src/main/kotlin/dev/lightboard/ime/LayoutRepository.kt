package dev.lightboard.ime

import android.content.res.AssetManager
import dev.lightboard.keyboard.KeyboardLayout
import dev.lightboard.keyboard.LayoutParser
import dev.lightboard.keyboard.Page
import dev.lightboard.keyboard.replacingText

/** Loads the layout files and adapts the letter page to the kind of field. */
class LayoutRepository(private val assets: AssetManager) {
    private val cache = HashMap<Triple<Language, Page, FieldKind>, KeyboardLayout>()
    private val popups = HashMap<Language, Map<String, List<String>>>()

    fun get(language: Language, page: Page, field: FieldKind): KeyboardLayout =
        cache.getOrPut(Triple(language, page, field)) { build(language, page, field) }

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
