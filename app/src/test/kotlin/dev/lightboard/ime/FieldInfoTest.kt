package dev.lightboard.ime

import android.text.InputType
import android.view.inputmethod.EditorInfo
import dev.lightboard.keyboard.EnterKind
import org.junit.Assert.assertEquals
import org.junit.Test

class FieldInfoTest {
    private fun text(variation: Int) = InputType.TYPE_CLASS_TEXT or variation

    @Test fun numberFieldsIncludingPinUseNumberPad() {
        assertEquals(FieldKind.NUMBER, fieldKind(InputType.TYPE_CLASS_NUMBER))
        assertEquals(FieldKind.NUMBER, fieldKind(
            InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD))
    }

    @Test fun otherClasses() {
        assertEquals(FieldKind.TEXT, fieldKind(InputType.TYPE_CLASS_DATETIME)) // needs / and :
        assertEquals(FieldKind.PHONE, fieldKind(InputType.TYPE_CLASS_PHONE))
        assertEquals(FieldKind.TEXT, fieldKind(InputType.TYPE_NULL))
    }

    @Test fun textVariations() {
        assertEquals(FieldKind.EMAIL, fieldKind(text(InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS)))
        assertEquals(FieldKind.EMAIL, fieldKind(text(InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS)))
        assertEquals(FieldKind.URL, fieldKind(text(InputType.TYPE_TEXT_VARIATION_URI)))
    }

    @Test fun enterKey() {
        val type = InputType.TYPE_CLASS_TEXT
        assertEquals(EnterKind.SEND, enterKind(EditorInfo.IME_ACTION_SEND, type))
        assertEquals(EnterKind.NEW_LINE,
            enterKind(EditorInfo.IME_ACTION_SEND or EditorInfo.IME_FLAG_NO_ENTER_ACTION, type))
        assertEquals(EnterKind.NEW_LINE, enterKind(EditorInfo.IME_ACTION_NONE, type))
        assertEquals(EnterKind.NEW_LINE, enterKind(EditorInfo.IME_ACTION_UNSPECIFIED, type))
        assertEquals(EnterKind.NEW_LINE, enterKind(EditorInfo.IME_ACTION_SEND, InputType.TYPE_NULL))
    }

    @Test fun passwords() {
        for (variation in listOf(InputType.TYPE_TEXT_VARIATION_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD, InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD)) {
            assertEquals(true, isPassword(text(variation)))
        }
        assertEquals(true, isPassword(InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD))
        assertEquals(false, isPassword(text(0)))
        // Same bits as a number password, in another class.
        assertEquals(false, isPassword(text(InputType.TYPE_TEXT_VARIATION_URI)))
        assertEquals(false, isPassword(InputType.TYPE_CLASS_PHONE or InputType.TYPE_NUMBER_VARIATION_PASSWORD))
    }
}
