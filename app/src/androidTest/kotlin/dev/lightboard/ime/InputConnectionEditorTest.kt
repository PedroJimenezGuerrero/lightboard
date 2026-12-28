package dev.lightboard.ime

import android.text.InputType
import android.view.KeyEvent
import android.view.inputmethod.EditorInfo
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
}
