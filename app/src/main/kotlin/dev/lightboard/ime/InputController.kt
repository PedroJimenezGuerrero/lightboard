package dev.lightboard.ime

import dev.lightboard.keyboard.EnterKind
import dev.lightboard.keyboard.KeyAction
import dev.lightboard.keyboard.Page
import dev.lightboard.keyboard.ShiftController
import dev.lightboard.keyboard.ShiftState

enum class Language(val tag: String, val displayName: String) { ES("es", "Español"), EN("en", "English") }

data class KeyboardState(
    val language: Language,
    val page: Page,
    val shift: ShiftState,
    val field: FieldKind,
    val enter: EnterKind,
) {
    /** Shift applies to letters; symbols such as π have an upper case too, but nobody wants it. */
    val textShift get() = if (page == Page.LETTERS) shift else ShiftState.OFF
}

/** What the keyboard shows and what each key does. */
class InputController(
    private val editor: Editor,
    initialLanguage: Language,
    private val clock: () -> Long,
    private val onState: (KeyboardState) -> Unit,
) {
    private val shift = ShiftController()
    private var language = initialLanguage
    private var page = Page.LETTERS
    private var field = FieldKind.TEXT
    private var enter = EnterKind.NEW_LINE
    private var typedSymbol = false
    private var lastSpaceMs: Long? = null // null unless the last key was a space

    var autoCapitalize = true
    var doubleSpacePeriod = true

    val state get() = KeyboardState(language, page, shift.state, field, enter)
    private var reported = state

    fun startInput(field: FieldKind, enter: EnterKind) {
        this.field = field
        this.enter = enter
        shift.reset()
        switchTo(when (field) {
            FieldKind.NUMBER -> Page.NUMBER
            FieldKind.PHONE -> Page.PHONE
            else -> Page.LETTERS
        })
        lastSpaceMs = null
        onCursorMoved()
    }

    /** The text or the cursor changed, by our keys or by the app. */
    fun onCursorMoved() {
        shift.setAuto(autoCapitalize && editor.needsCapital())
        report()
    }

    fun onAction(action: KeyAction) {
        val previousSpace = lastSpaceMs
        lastSpaceMs = null
        when (action) {
            is KeyAction.Text -> {
                editor.commitText(action.value)
                shift.onTextTyped()
                if (page == Page.SYMBOLS || page == Page.SYMBOLS_SHIFT) typedSymbol = true
            }
            KeyAction.Space -> {
                if (endsSentence(previousSpace)) {
                    editor.replaceBefore(1, ". ")
                } else {
                    editor.commitText(" ")
                    lastSpaceMs = clock()
                }
                if (typedSymbol) switchTo(Page.LETTERS)
            }
            KeyAction.Delete -> editor.deleteBackward()
            is KeyAction.MoveCursor -> editor.moveCursor(action.steps)
            is KeyAction.SelectWordsBackward -> editor.selectWordsBackward(action.words)
            KeyAction.DeleteSelectedWords -> editor.deleteSelectedWords()
            KeyAction.Enter -> editor.performEnter(enter)
            KeyAction.NextLanguage -> language = Language.entries[(language.ordinal + 1) % Language.entries.size]
            is KeyAction.SwitchPage -> switchTo(action.page)
            KeyAction.Shift, KeyAction.ShowImePicker -> Unit // shift has its own calls, picker is the service's
        }
        report()
    }

    /** Two quick spaces after a word become a period. */
    private fun endsSentence(previousSpaceMs: Long?): Boolean {
        if (!doubleSpacePeriod || field != FieldKind.TEXT) return false
        if (previousSpaceMs == null || clock() - previousSpaceMs >= DOUBLE_SPACE_MS) return false
        val before = editor.textBefore(2)
        return before.length == 2 && before[0].isLetterOrDigit() && before[1] == ' '
    }

    fun onShiftDown(timeMs: Long) {
        shift.onShiftDown(timeMs)
        report()
    }

    fun onShiftUp() {
        shift.onShiftUp()
        report()
    }

    private fun switchTo(page: Page) {
        this.page = page
        typedSymbol = false
    }

    private fun report() {
        if (state == reported) return
        reported = state
        onState(reported)
    }

    private companion object {
        const val DOUBLE_SPACE_MS = 800L
    }
}
