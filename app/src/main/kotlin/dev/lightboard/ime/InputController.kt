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
    private val onState: (KeyboardState) -> Unit,
) {
    private val shift = ShiftController()
    private var language = initialLanguage
    private var page = Page.LETTERS
    private var field = FieldKind.TEXT
    private var enter = EnterKind.NEW_LINE
    private var typedSymbol = false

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
        report()
    }

    fun onAction(action: KeyAction) {
        when (action) {
            is KeyAction.Text -> {
                editor.commitText(action.value)
                shift.onTextTyped()
                if (page == Page.SYMBOLS || page == Page.SYMBOLS_SHIFT) typedSymbol = true
            }
            KeyAction.Space -> {
                editor.commitText(" ")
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
}
