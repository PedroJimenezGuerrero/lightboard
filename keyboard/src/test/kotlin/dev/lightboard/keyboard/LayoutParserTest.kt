package dev.lightboard.keyboard

import dev.lightboard.keyboard.KeyAction.Text
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class LayoutParserTest {
    @Test fun parsesTextAndSpecialKeys() {
        val l = LayoutParser.parse("t", "a { }\n{shift} {space:2}")
        assertEquals(listOf(Text("a"), Text("{"), Text("}")), l.rows[0].map { it.action })
        assertEquals(listOf(1.5f, 2f), l.rows[1].map { it.width })
    }

    @Test fun attachesPopups() {
        val p = LayoutParser.parsePopups("n ñ ń")
        assertEquals(listOf("ñ", "ń"), LayoutParser.parse("t", "n", p).rows[0][0].popups)
    }

    @Test fun rejectsUnknownSpecialKey() {
        assertThrows(IllegalArgumentException::class.java) { LayoutParser.parse("t", "{nope}") }
    }

    @Test fun replacesTextKey() {
        val l = LayoutParser.parse("t", ", .").replacingText(",", "@").replacingText(".", ".", listOf(".com"))
        assertEquals(listOf(Text("@"), Text(".")), l.rows[0].map { it.action })
        assertEquals(listOf(".com"), l.rows[0][1].popups)
    }
}
