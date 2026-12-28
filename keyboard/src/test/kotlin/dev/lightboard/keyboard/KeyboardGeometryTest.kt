package dev.lightboard.keyboard

import dev.lightboard.keyboard.KeyAction.Text
import org.junit.Assert.assertEquals
import org.junit.Test

class KeyboardGeometryTest {
    private val geometry = KeyboardGeometry(LayoutParser.parse("t", "a b\nc"), 200f, 100f)

    @Test fun shortRowIsCentered() = assertEquals(50f, geometry.keys[2].left)

    @Test fun touchInMarginGoesToNearestKey() =
        assertEquals(Text("c"), geometry.keyAt(5f, 75f).key.action)

    @Test fun touchOutsideIsClamped() =
        assertEquals(Text("b"), geometry.keyAt(999f, -20f).key.action)
}
