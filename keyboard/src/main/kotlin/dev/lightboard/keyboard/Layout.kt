package dev.lightboard.keyboard

enum class Page { LETTERS, SYMBOLS, SYMBOLS_SHIFT, NUMBER, PHONE }

sealed interface KeyAction {
    data class Text(val value: String) : KeyAction
    data class SwitchPage(val page: Page) : KeyAction
    data object Shift : KeyAction
    data object Delete : KeyAction
    data object Enter : KeyAction
    data object Space : KeyAction
    data object NextLanguage : KeyAction
    data object ShowImePicker : KeyAction

    // Gestures: no key has these, sliding produces them.
    /** Negative is left. */
    data class MoveCursor(val steps: Int) : KeyAction
    /** Preview of what [DeleteSelectedWords] will delete; 0 clears it. */
    data class SelectWordsBackward(val words: Int) : KeyAction
    data object DeleteSelectedWords : KeyAction
}

/** [width] is in key units: 1 is one letter key. */
data class Key(val action: KeyAction, val width: Float = 1f, val popups: List<String> = emptyList())

data class KeyboardLayout(val id: String, val rows: List<List<Key>>)

fun KeyboardLayout.replacingText(from: String, to: String, popups: List<String>? = null): KeyboardLayout =
    copy(rows = rows.map { row ->
        row.map { key ->
            if (key.action != KeyAction.Text(from)) key
            else key.copy(action = KeyAction.Text(to), popups = popups ?: key.popups)
        }
    })
