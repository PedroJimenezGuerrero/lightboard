package dev.lightboard.ime

import dev.lightboard.keyboard.EnterKind

/** Writes into the app the user is typing in. */
interface Editor {
    fun commitText(text: String)
    fun deleteBackward()
    fun performEnter(kind: EnterKind)
}
