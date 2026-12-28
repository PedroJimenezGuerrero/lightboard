package dev.lightboard.keyboard

import org.junit.Assert.assertEquals
import org.junit.Test

class PopupModelTest {
    private val options = listOf("a", "b", "c")

    @Test fun opensToTheRight() {
        val popup = PopupModel(options, anchorX = 100f, itemWidth = 10f, mirrored = false)
        assertEquals(listOf(0, 1, 2, 0), listOf(100f, 111f, 999f, 0f).map(popup::indexAt))
    }

    @Test fun mirroredOpensToTheLeft() {
        val popup = PopupModel(options, anchorX = 100f, itemWidth = 10f, mirrored = true)
        assertEquals(listOf(0, 1, 2), listOf(100f, 89f, 0f).map(popup::indexAt))
    }
}
