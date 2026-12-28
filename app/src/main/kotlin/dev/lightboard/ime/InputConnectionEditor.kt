package dev.lightboard.ime

import android.text.InputType
import android.view.KeyEvent
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.icu.text.BreakIterator
import dev.lightboard.keyboard.EnterKind

/** Edits through the target app's InputConnection. Every call tolerates a missing connection. */
class InputConnectionEditor(
    private val connection: () -> InputConnection?,
    private val editorInfo: () -> EditorInfo?,
) : Editor {

    override fun commitText(text: String) {
        connection()?.commitText(text, 1)
    }

    override fun deleteBackward() {
        val ic = connection() ?: return
        val selected = ic.getSelectedText(0)
        if (!selected.isNullOrEmpty()) {
            ic.commitText("", 1)
            return
        }
        if (editorInfo()?.inputType == InputType.TYPE_NULL) return sendKey(ic, KeyEvent.KEYCODE_DEL)
        val before = ic.getTextBeforeCursor(WINDOW, 0)?.toString() ?: return sendKey(ic, KeyEvent.KEYCODE_DEL)
        // Nothing to delete here, but code boxes and list items react to the key itself.
        if (before.isEmpty()) return sendKey(ic, KeyEvent.KEYCODE_DEL)
        // Deletes one user-perceived character, so emoji sequences go in one press.
        val breaks = BreakIterator.getCharacterInstance().apply { setText(before) }
        val start = breaks.preceding(before.length).takeIf { it != BreakIterator.DONE } ?: before.length - 1
        ic.deleteSurroundingText(before.length - start, 0)
    }

    override fun performEnter(kind: EnterKind) {
        val ic = connection() ?: return
        val multiline = editorInfo()?.let { it.inputType and InputType.TYPE_TEXT_FLAG_MULTI_LINE != 0 } ?: false
        when (kind) {
            EnterKind.NEW_LINE ->
                if (multiline) ic.commitText("\n", 1) else sendKey(ic, KeyEvent.KEYCODE_ENTER)
            else -> ic.performEditorAction(kind.actionCode())
        }
    }

    private fun sendKey(ic: InputConnection, code: Int) {
        ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
        ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
    }

    private fun EnterKind.actionCode(): Int = when (this) {
        EnterKind.GO -> EditorInfo.IME_ACTION_GO
        EnterKind.SEARCH -> EditorInfo.IME_ACTION_SEARCH
        EnterKind.SEND -> EditorInfo.IME_ACTION_SEND
        EnterKind.NEXT -> EditorInfo.IME_ACTION_NEXT
        EnterKind.PREVIOUS -> EditorInfo.IME_ACTION_PREVIOUS
        EnterKind.DONE -> EditorInfo.IME_ACTION_DONE
        EnterKind.NEW_LINE -> EditorInfo.IME_ACTION_NONE
    }

    private companion object {
        const val WINDOW = 64
    }
}
