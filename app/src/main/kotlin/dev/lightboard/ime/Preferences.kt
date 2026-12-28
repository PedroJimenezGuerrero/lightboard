package dev.lightboard.ime

import android.content.SharedPreferences

enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class Preferences(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColors: Boolean = true,
    val keyBorders: Boolean = true,
    val vibrate: Boolean = true,
    val sound: Boolean = false,
    val preview: Boolean = true,
    val numberRow: Boolean = false,
    val heightPercent: Int = 100,
    val autoCapitalize: Boolean = true,
    val doubleSpacePeriod: Boolean = true,
) {
    companion object {
        val HEIGHTS = 80..130
    }
}

/** Unknown or out-of-range values load as the default. */
class PreferenceStore(private val prefs: SharedPreferences) {
    fun load(): Preferences {
        val default = Preferences()
        return Preferences(
            theme = ThemeMode.entries.firstOrNull { it.name == prefs.getString("theme", null) } ?: default.theme,
            dynamicColors = prefs.getBoolean("dynamicColors", default.dynamicColors),
            keyBorders = prefs.getBoolean("keyBorders", default.keyBorders),
            vibrate = prefs.getBoolean("vibrate", default.vibrate),
            sound = prefs.getBoolean("sound", default.sound),
            preview = prefs.getBoolean("preview", default.preview),
            numberRow = prefs.getBoolean("numberRow", default.numberRow),
            heightPercent = prefs.getInt("heightPercent", default.heightPercent)
                .takeIf { it in Preferences.HEIGHTS } ?: default.heightPercent,
            autoCapitalize = prefs.getBoolean("autoCapitalize", default.autoCapitalize),
            doubleSpacePeriod = prefs.getBoolean("doubleSpacePeriod", default.doubleSpacePeriod),
        )
    }

    fun save(p: Preferences) {
        prefs.edit()
            .putString("theme", p.theme.name)
            .putBoolean("dynamicColors", p.dynamicColors)
            .putBoolean("keyBorders", p.keyBorders)
            .putBoolean("vibrate", p.vibrate)
            .putBoolean("sound", p.sound)
            .putBoolean("preview", p.preview)
            .putBoolean("numberRow", p.numberRow)
            .putInt("heightPercent", p.heightPercent)
            .putBoolean("autoCapitalize", p.autoCapitalize)
            .putBoolean("doubleSpacePeriod", p.doubleSpacePeriod)
            .apply()
    }
}
