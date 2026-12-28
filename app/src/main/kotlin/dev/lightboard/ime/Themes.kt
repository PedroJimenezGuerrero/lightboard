package dev.lightboard.ime

import android.R.color
import android.content.Context
import android.os.Build
import androidx.annotation.RequiresApi
import dev.lightboard.keyboard.KeyboardTheme

fun isDark(mode: ThemeMode, systemDark: Boolean): Boolean = when (mode) {
    ThemeMode.SYSTEM -> systemDark
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

fun keyboardTheme(context: Context, preferences: Preferences, systemDark: Boolean): KeyboardTheme {
    val dark = isDark(preferences.theme, systemDark)
    val colors = when {
        preferences.dynamicColors && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> wallpaperTheme(context, dark)
        dark -> KeyboardTheme.DARK
        else -> KeyboardTheme.LIGHT
    }
    return colors.copy(borders = preferences.keyBorders)
}

/** The palette Android derives from the wallpaper. */
@RequiresApi(Build.VERSION_CODES.S)
private fun wallpaperTheme(context: Context, dark: Boolean) = if (dark) KeyboardTheme(
    background = context.getColor(color.system_neutral1_900),
    key = context.getColor(color.system_neutral1_800),
    specialKey = context.getColor(color.system_accent2_800),
    pressedKey = context.getColor(color.system_neutral2_600),
    accent = context.getColor(color.system_accent1_200),
    text = context.getColor(color.system_neutral1_50),
    hint = context.getColor(color.system_neutral2_200),
    onAccent = context.getColor(color.system_accent1_800),
) else KeyboardTheme(
    background = context.getColor(color.system_neutral1_50),
    key = context.getColor(color.system_neutral1_0),
    specialKey = context.getColor(color.system_accent2_100),
    pressedKey = context.getColor(color.system_accent2_200),
    accent = context.getColor(color.system_accent1_600),
    text = context.getColor(color.system_neutral1_900),
    hint = context.getColor(color.system_neutral2_700),
    onAccent = context.getColor(color.system_accent1_0),
)
