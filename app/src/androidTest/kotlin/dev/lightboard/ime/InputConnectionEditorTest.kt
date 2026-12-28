package dev.lightboard.ime

import android.text.InputType
import android.view.KeyEvent
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.ExtractedText
import android.view.inputmethod.ExtractedTextRequest
import android.view.inputmethod.InputConnectionWrapper
import android.widget.EditText
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.lightboard.keyboard.EnterKind
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class InputConnectionEditorTest {
    private fun field(
        inputType: Int = InputType.TYPE_CLASS_TEXT,
        block: (EditText, InputConnectionEditor) -> Unit,
    ) {
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val edit = EditText(ApplicationProvider.getApplicationContext())
            edit.inputType = inputType
            val info = EditorInfo().apply { this.inputType = inputType }
            val editor = InputConnectionEditor({ edit.onCreateInputConnection(info) }, { info })
            block(edit, editor)
        }
    }

    private fun typed(editor: InputConnectionEditor, text: String) = editor.commitText(text)

    @Test fun deletesOneLetter() = field { edit, editor ->
        typed(editor, "hola"); editor.deleteBackward()
        assertEquals("hol", edit.text.toString())
    }

    @Test fun deletesWholeEmojiSequences() = field { edit, editor ->
        val samples = listOf("👨‍👩‍👧‍👦", "🇪🇸", "👍🏽")
        for (sample in samples) {
            edit.setText("a$sample")
            edit.setSelection(edit.text.length)
            editor.deleteBackward()
            assertEquals("for $sample", "a", edit.text.toString())
        }
    }

    @Test fun deletesSelection() = field { edit, editor ->
        edit.setText("hola mundo")
        edit.setSelection(5, 10)
        editor.deleteBackward()
        assertEquals("hola ", edit.text.toString())
    }

    @Test fun deleteOnEmptyFieldDoesNotThrow() = field { edit, editor ->
        editor.deleteBackward()
        assertEquals("", edit.text.toString())
    }

    @Test fun missingConnectionDoesNotThrow() {
        val editor = InputConnectionEditor({ null }, { null })
        editor.commitText("a"); editor.deleteBackward(); editor.performEnter(EnterKind.SEND)
    }

    @Test fun newLineInMultilineField() = field(
        InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
    ) { edit, editor ->
        editor.performEnter(EnterKind.NEW_LINE)
        assertEquals("\n", edit.text.toString())
    }

    @Test fun sendRunsEditorAction() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val edit = EditText(ApplicationProvider.getApplicationContext())
            var received = -1
            edit.setOnEditorActionListener { _, actionId, _ -> received = actionId; true }
            val info = EditorInfo()
            InputConnectionEditor({ edit.onCreateInputConnection(info) }, { info }).performEnter(EnterKind.SEND)
            assertEquals(EditorInfo.IME_ACTION_SEND, received)
        }
    }

    @Test fun deleteWithNothingBeforeCursorReachesTheApp() = field { edit, _ ->
        val keys = mutableListOf<Int>()
        val info = EditorInfo().apply { inputType = InputType.TYPE_CLASS_TEXT }
        val connection = object : InputConnectionWrapper(edit.onCreateInputConnection(info), false) {
            override fun sendKeyEvent(event: KeyEvent): Boolean = keys.add(event.keyCode)
        }
        InputConnectionEditor({ connection }, { info }).deleteBackward()
        assertEquals(listOf(KeyEvent.KEYCODE_DEL, KeyEvent.KEYCODE_DEL), keys)
    }

    private fun EditText.fill(text: String) { setText(text); setSelection(text.length) }

    @Test fun deletesSelectedWords() = field { edit, editor ->
        edit.fill("hola mundo")
        editor.selectWordsBackward(1)
        assertEquals(5 to 10, edit.selectionStart to edit.selectionEnd)
        editor.deleteSelectedWords()
        assertEquals("hola ", edit.text.toString())
        edit.fill("hola mundo ")
        editor.selectWordsBackward(1); editor.selectWordsBackward(9); editor.deleteSelectedWords()
        assertEquals("", edit.text.toString())
    }

    @Test fun goingBackToZeroWordsLeavesTextAlone() = field { edit, editor ->
        edit.fill("hola mundo")
        editor.selectWordsBackward(2); editor.selectWordsBackward(0)
        assertEquals("hola mundo", edit.text.toString())
        assertEquals(10 to 10, edit.selectionStart to edit.selectionEnd)
    }

    @Test fun cursorSkipsWholeEmojiAndStopsAtTheEnds() = field { edit, editor ->
        edit.fill("a👍🏽")
        editor.moveCursor(-1)
        assertEquals(1, edit.selectionStart)
        editor.moveCursor(-99)
        assertEquals(0, edit.selectionStart)
        editor.moveCursor(2)
        assertEquals(edit.text.length, edit.selectionStart)
        editor.moveCursor(99)
        assertEquals(edit.text.length, edit.selectionStart)
    }

    /** Some editors never describe their text; the gestures must still work there. */
    private fun withoutExtractedText(edit: EditText, keys: MutableList<KeyEvent>): InputConnectionEditor {
        val info = EditorInfo().apply { inputType = InputType.TYPE_CLASS_TEXT }
        val connection = object : InputConnectionWrapper(edit.onCreateInputConnection(info), false) {
            override fun getExtractedText(request: ExtractedTextRequest?, flags: Int): ExtractedText? = null
            override fun sendKeyEvent(event: KeyEvent): Boolean = keys.add(event)
        }
        return InputConnectionEditor({ connection }, { info })
    }

    @Test fun gesturesWorkWithoutExtractedText() = field { edit, _ ->
        val keys = mutableListOf<KeyEvent>()
        val editor = withoutExtractedText(edit, keys)
        edit.fill("uno dos tres")
        editor.selectWordsBackward(2)
        assertEquals("uno dos tres", edit.text.toString())
        editor.deleteSelectedWords()
        assertEquals("uno ", edit.text.toString())
        editor.moveCursor(1) // already at the end: the arrow would leave the field
        assertEquals(0, keys.size)
        editor.moveCursor(-1)
        assertEquals(KeyEvent.KEYCODE_DPAD_LEFT, keys.first().keyCode)
        val flags = KeyEvent.FLAG_SOFT_KEYBOARD or KeyEvent.FLAG_KEEP_TOUCH_MODE
        assertEquals(flags, keys.first().flags and flags)
    }
}
