package dev.lightboard.keyboard

import dev.lightboard.keyboard.KeyAction.Text
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BundledLayoutsTest {
    private val assets = File("src/main/assets")

    private fun popups(lang: String) = LayoutParser.parsePopups(File(assets, "popups/$lang.txt").readText())

    private fun layout(name: String, lang: String = "es") =
        LayoutParser.parse(name, File(assets, "layouts/$name.txt").readText(), popups(lang))

    private val tenColumns = listOf("qwerty_es", "qwerty_en", "symbols_es", "symbols_en", "symbols_shift")

    private fun KeyboardLayout.texts() = rows.flatten().mapNotNull { (it.action as? Text)?.value }

    @Test fun rowsFitTenColumns() {
        for (name in tenColumns) {
            val widths = layout(name).rows.map { row -> row.map { it.width }.sum() }
            assertTrue("$name $widths", widths.all { it <= 10f })
            assertEquals(name, 10f, widths.last(), 0.001f)
        }
    }

    @Test fun popupsFitOnScreen() {
        for (lang in listOf("es", "en")) {
            assertTrue(popups(lang).values.all { it.size <= 6 })
            assertTrue(layout("qwerty_$lang", lang).rows.flatten().all { it.popups.size <= 6 })
        }
    }

    @Test fun onlySpanishHasEnye() {
        assertTrue("ñ" in layout("qwerty_es").texts())
        assertFalse("ñ" in layout("qwerty_en", "en").texts())
    }

    @Test fun spanishPunctuationAndAccents() {
        val es = popups("es")
        assertTrue("¿" in es.getValue("?"))
        assertTrue("¡" in es.getValue("!"))
        assertTrue(es.getValue("u").containsAll(listOf("ú", "ü")))
    }
}
