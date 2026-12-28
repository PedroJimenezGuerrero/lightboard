package dev.lightboard.ime

import org.junit.Assert.assertEquals
import org.junit.Test

class ThemesTest {
    @Test fun systemModeFollowsTheSystemAndTheOthersDoNot() {
        assertEquals(listOf(false, true), listOf(false, true).map { isDark(ThemeMode.SYSTEM, it) })
        assertEquals(listOf(false, false), listOf(false, true).map { isDark(ThemeMode.LIGHT, it) })
        assertEquals(listOf(true, true), listOf(false, true).map { isDark(ThemeMode.DARK, it) })
    }
}
