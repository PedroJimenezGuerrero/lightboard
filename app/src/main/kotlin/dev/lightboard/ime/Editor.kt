package dev.lightboard.ime

import dev.lightboard.keyboard.EnterKind

/** Writes into the app the user is typing in. */
interface Editor {
    fun commitText(text: String)
    fun deleteBackward()
    fun performEnter(kind: EnterKind)
    /** Moves by visible characters and stops at the ends of the text. */
    fun moveCursor(steps: Int)
    /** Selects the [words] before the cursor; 0 leaves the cursor where it was. */
    fun selectWordsBackward(words: Int)
    fun deleteSelectedWords()
    /** Whether the field wants a capital letter at the cursor. */
    fun needsCapital(): Boolean
    fun textBefore(count: Int): String
    fun replaceBefore(count: Int, text: String)
}
