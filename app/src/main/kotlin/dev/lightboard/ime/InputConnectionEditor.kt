package dev.lightboard.ime

import android.os.SystemClock
import android.text.InputType
import android.view.KeyCharacterMap
import android.view.KeyEvent
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.ExtractedText
import android.view.inputmethod.ExtractedTextRequest
import android.view.inputmethod.InputConnection
import android.icu.text.BreakIterator
import dev.lightboard.keyboard.EnterKind
import kotlin.math.abs

/** Edits through the target app's InputConnection. Every call tolerates a missing connection. */
class InputConnectionEditor(
    private val connection: () -> InputConnection?,
    private val editorInfo: () -> EditorInfo?,
) : Editor {

    private var wordsToDelete = 0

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

    override fun moveCursor(steps: Int) {
        val ic = connection() ?: return
        val field = extracted(ic) ?: return moveWithArrows(ic, steps)
        val breaks = BreakIterator.getCharacterInstance().apply { setText(field.text.toString()) }
        var position = if (steps < 0) minOf(field.selectionStart, field.selectionEnd)
            else maxOf(field.selectionStart, field.selectionEnd)
        repeat(abs(steps)) {
            val next = if (steps < 0) breaks.preceding(position) else breaks.following(position)
            if (next != BreakIterator.DONE) position = next
        }
        ic.setSelection(field.startOffset + position, field.startOffset + position)
    }

    private fun moveWithArrows(ic: InputConnection, steps: Int) {
        // At the end of the text an arrow would move the focus to another field.
        val ahead = if (steps < 0) ic.getTextBeforeCursor(1, 0) else ic.getTextAfterCursor(1, 0)
        if (editorInfo()?.inputType != InputType.TYPE_NULL && ahead?.isEmpty() == true) return
        repeat(abs(steps)) {
            sendKey(ic, if (steps < 0) KeyEvent.KEYCODE_DPAD_LEFT else KeyEvent.KEYCODE_DPAD_RIGHT)
        }
    }

    override fun selectWordsBackward(words: Int) {
        wordsToDelete = words
        val ic = connection() ?: return
        val field = extracted(ic) ?: return // no preview, deleteSelectedWords counts the words itself
        val end = maxOf(field.selectionStart, field.selectionEnd)
        ic.setSelection(field.startOffset + wordsStart(field.text, end, words), field.startOffset + end)
    }

    override fun deleteSelectedWords() {
        val ic = connection() ?: return
        if (!ic.getSelectedText(0).isNullOrEmpty()) {
            ic.commitText("", 1)
            return
        }
        val before = ic.getTextBeforeCursor(WORDS_WINDOW, 0)
        if (before.isNullOrEmpty()) return deleteBackward()
        ic.deleteSurroundingText(before.length - wordsStart(before, before.length, wordsToDelete), 0)
    }

    override fun needsCapital(): Boolean {
        val type = editorInfo()?.inputType ?: return false
        // In other classes the capital flags mean something else (signed or decimal numbers).
        if (type and InputType.TYPE_MASK_CLASS != InputType.TYPE_CLASS_TEXT) return false
        return connection()?.getCursorCapsMode(type).let { it != null && it != 0 }
    }

    override fun textBefore(count: Int): String =
        connection()?.getTextBeforeCursor(count, 0)?.toString().orEmpty()

    override fun replaceBefore(count: Int, text: String) {
        val ic = connection() ?: return
        ic.beginBatchEdit()
        ic.deleteSurroundingText(count, 0)
        ic.commitText(text, 1)
        ic.endBatchEdit()
    }

    /** Null when the editor does not say what its text and selection are. */
    private fun extracted(ic: InputConnection): ExtractedText? {
        if (editorInfo()?.inputType == InputType.TYPE_NULL) return null
        return ic.getExtractedText(ExtractedTextRequest(), 0)
            ?.takeIf { it.text != null && it.selectionStart in 0..it.text.length && it.selectionEnd in 0..it.text.length }
    }

    /** A word takes the spaces after it, so repeated deletes leave no stray gaps. */
    private fun wordsStart(text: CharSequence, end: Int, words: Int): Int {
        var start = end
        repeat(words) {
            while (start > 0 && text[start - 1].isWhitespace()) start--
            while (start > 0 && !text[start - 1].isWhitespace()) start--
        }
        return start
    }

    private fun sendKey(ic: InputConnection, code: Int) {
        val now = SystemClock.uptimeMillis()
        for (action in intArrayOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP)) {
            ic.sendKeyEvent(KeyEvent(
                now, SystemClock.uptimeMillis(), action, code, 0, 0, KeyCharacterMap.VIRTUAL_KEYBOARD, 0,
                KeyEvent.FLAG_SOFT_KEYBOARD or KeyEvent.FLAG_KEEP_TOUCH_MODE))
        }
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
        const val WORDS_WINDOW = 1000
    }
}
