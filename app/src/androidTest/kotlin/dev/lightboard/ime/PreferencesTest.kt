package dev.lightboard.ime

import android.content.Context
import androidx.core.graphics.ColorUtils
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PreferencesTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val prefs = context.getSharedPreferences("preferences-test", Context.MODE_PRIVATE)
    private val store = PreferenceStore(prefs)

    @After fun clean() { context.deleteSharedPreferences("preferences-test") }

    @Test fun savedValuesComeBack() {
        assertEquals(Preferences(), store.load())
        val changed = Preferences(
            theme = ThemeMode.DARK, dynamicColors = false, keyBorders = false, vibrate = false, sound = true,
            preview = false, numberRow = true, heightPercent = 120, autoCapitalize = false, doubleSpacePeriod = false)
        store.save(changed)
        assertEquals(changed, store.load())
    }

    @Test fun unusableValuesFallBackToTheDefault() {
        prefs.edit().putString("theme", "PURPLE").putInt("heightPercent", 900).commit()
        assertEquals(Preferences(), store.load())
    }

    @Test fun textIsReadableInEveryTheme() {
        for (dark in listOf(false, true)) for (dynamic in listOf(false, true)) {
            val theme = keyboardTheme(context, Preferences(dynamicColors = dynamic), dark)
            val pairs = mapOf(
                "key" to (theme.text to theme.key), "special" to (theme.text to theme.specialKey),
                "pressed" to (theme.text to theme.pressedKey), "borderless" to (theme.text to theme.background),
                "accent" to (theme.onAccent to theme.accent), "hint" to (theme.hint to theme.key))
            for ((name, colors) in pairs) {
                val contrast = ColorUtils.calculateContrast(colors.first, colors.second)
                assertTrue("dark=$dark dynamic=$dynamic $name: $contrast", contrast >= 4.5)
            }
        }
    }
}
