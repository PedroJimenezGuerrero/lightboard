package dev.lightboard.keyboard

import java.util.Locale

enum class ShiftState { OFF, ON, LOCKED }

class ShiftController {
    var state = ShiftState.OFF
        private set
    private var lastDownMs = 0L
    private var held = false
    private var typedWhileHeld = false
    private var auto = false // the current ON came from setAuto
    private var autoRejected = false // the user turned it off; wait for the next letter
    private var autoTapped = false // the last tap turned an automatic shift off

    fun onShiftDown(timeMs: Long) {
        val quick = timeMs - lastDownMs <= TouchTracker.DOUBLE_TAP_MS
        val wasAuto = auto
        state = when {
            // A double tap locks, whether it started from off or from an automatic shift.
            quick && (state == ShiftState.ON && !auto || state == ShiftState.OFF && autoTapped) -> ShiftState.LOCKED
            state == ShiftState.OFF -> ShiftState.ON
            else -> ShiftState.OFF
        }
        auto = false
        autoTapped = wasAuto
        autoRejected = state == ShiftState.OFF
        lastDownMs = timeMs
        held = true
        typedWhileHeld = false
    }

    fun onShiftUp() {
        held = false
        if (typedWhileHeld && state == ShiftState.ON) state = ShiftState.OFF
    }

    /** Whether the text at the cursor wants a capital. Never overrides what the user chose. */
    fun setAuto(on: Boolean) {
        if (on && state == ShiftState.OFF && !autoRejected && !held) {
            state = ShiftState.ON
            auto = true
        } else if (!on && auto) {
            state = ShiftState.OFF
            auto = false
        }
    }

    fun onTextTyped() {
        auto = false
        autoRejected = false
        autoTapped = false
        if (held) typedWhileHeld = true
        else if (state == ShiftState.ON) state = ShiftState.OFF
    }

    fun reset() {
        state = ShiftState.OFF
        held = false
        auto = false
        autoRejected = false
        autoTapped = false
    }
}

/** Keeps the original when upper-casing changes its length (ß would become SS). */
fun String.shifted(state: ShiftState, locale: Locale): String =
    if (state == ShiftState.OFF) this else uppercase(locale).takeIf { it.length == length } ?: this
