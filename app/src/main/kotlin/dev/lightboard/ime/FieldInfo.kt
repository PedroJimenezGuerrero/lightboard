package dev.lightboard.ime

import android.text.InputType
import android.view.inputmethod.EditorInfo
import dev.lightboard.keyboard.EnterKind

enum class FieldKind { TEXT, EMAIL, URL, NUMBER, PHONE }

fun fieldKind(inputType: Int): FieldKind = when (inputType and InputType.TYPE_MASK_CLASS) {
    InputType.TYPE_CLASS_NUMBER -> FieldKind.NUMBER
    InputType.TYPE_CLASS_PHONE -> FieldKind.PHONE
    InputType.TYPE_CLASS_TEXT -> when (inputType and InputType.TYPE_MASK_VARIATION) {
        InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,
        InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS -> FieldKind.EMAIL
        InputType.TYPE_TEXT_VARIATION_URI -> FieldKind.URL
        else -> FieldKind.TEXT
    }
    else -> FieldKind.TEXT
}

fun isPassword(inputType: Int): Boolean {
    val variation = inputType and InputType.TYPE_MASK_VARIATION
    return when (inputType and InputType.TYPE_MASK_CLASS) {
        InputType.TYPE_CLASS_NUMBER -> variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD
        InputType.TYPE_CLASS_TEXT -> variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
            variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD ||
            variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
        else -> false
    }
}

fun enterKind(imeOptions: Int, inputType: Int): EnterKind {
    if (inputType == InputType.TYPE_NULL || imeOptions and EditorInfo.IME_FLAG_NO_ENTER_ACTION != 0) {
        return EnterKind.NEW_LINE
    }
    return when (imeOptions and EditorInfo.IME_MASK_ACTION) {
        EditorInfo.IME_ACTION_GO -> EnterKind.GO
        EditorInfo.IME_ACTION_SEARCH -> EnterKind.SEARCH
        EditorInfo.IME_ACTION_SEND -> EnterKind.SEND
        EditorInfo.IME_ACTION_NEXT -> EnterKind.NEXT
        EditorInfo.IME_ACTION_PREVIOUS -> EnterKind.PREVIOUS
        EditorInfo.IME_ACTION_DONE -> EnterKind.DONE
        else -> EnterKind.NEW_LINE
    }
}
