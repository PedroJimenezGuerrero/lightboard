package dev.lightboard.keyboard

import java.util.Locale

enum class ShiftState { OFF, ON, LOCKED }

class ShiftController {
    var state = ShiftState.OFF
        private set
    private var lastDownMs = 0L
    private var held = false
    private var typedWhileHeld = false

    fun onShiftDown(timeMs: Long) {
        state = when {
            state == ShiftState.OFF -> ShiftState.ON
            state == ShiftState.ON && timeMs - lastDownMs <= TouchTracker.DOUBLE_TAP_MS -> ShiftState.LOCKED
            else -> ShiftState.OFF
        }
        lastDownMs = timeMs
        held = true
        typedWhileHeld = false
    }

    fun onShiftUp() {
        held = false
        if (typedWhileHeld && state == ShiftState.ON) state = ShiftState.OFF
    }

    fun onTextTyped() {
        if (held) typedWhileHeld = true
        else if (state == ShiftState.ON) state = ShiftState.OFF
    }

    fun reset() {
        state = ShiftState.OFF
        held = false
    }
}

/** Keeps the original when upper-casing changes its length (ß would become SS). */
fun String.shifted(state: ShiftState, locale: Locale): String =
    if (state == ShiftState.OFF) this else uppercase(locale).takeIf { it.length == length } ?: this
