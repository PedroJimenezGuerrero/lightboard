package dev.lightboard.keyboard

import dev.lightboard.keyboard.ShiftState.LOCKED
import dev.lightboard.keyboard.ShiftState.OFF
import dev.lightboard.keyboard.ShiftState.ON
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class ShiftControllerTest {
    private val shift = ShiftController()

    private fun tap(at: Long) {
        shift.onShiftDown(at)
        shift.onShiftUp()
    }

    @Test fun oneTapShiftsOneLetter() {
        tap(0)
        assertEquals(ON, shift.state)
        shift.onTextTyped()
        assertEquals(OFF, shift.state)
    }

    @Test fun doubleTapLocksUntilNextTap() {
        tap(0); tap(200)
        assertEquals(LOCKED, shift.state)
        shift.onTextTyped()
        assertEquals(LOCKED, shift.state)
        tap(1000)
        assertEquals(OFF, shift.state)
    }

    @Test fun slowSecondTapTurnsOff() {
        tap(0); tap(301)
        assertEquals(OFF, shift.state)
    }

    @Test fun holdingShiftKeepsItOnUntilReleased() {
        shift.onShiftDown(0)
        shift.onTextTyped(); shift.onTextTyped()
        assertEquals(ON, shift.state)
        shift.onShiftUp()
        assertEquals(OFF, shift.state)
    }

    @Test fun resetTurnsOff() {
        tap(0); tap(100)
        shift.reset()
        assertEquals(OFF, shift.state)
    }

    @Test fun sharpSDoesNotBecomeTwoLetters() = assertEquals("ß", "ß".shifted(ON, Locale.ENGLISH))

    @Test fun enyeIsShifted() = assertEquals("Ñ", "ñ".shifted(ON, Locale.forLanguageTag("es")))

    @Test fun offLeavesTextAlone() = assertEquals("a", "a".shifted(OFF, Locale.ENGLISH))

    @Test fun autoShiftLastsOneLetter() {
        shift.setAuto(true)
        assertEquals(ON, shift.state)
        shift.onTextTyped()
        assertEquals(OFF, shift.state)
    }

    @Test fun autoShiftGoesAwayWhenTheCursorLeaves() {
        shift.setAuto(true); shift.setAuto(false)
        assertEquals(OFF, shift.state)
    }

    @Test fun autoNeverTouchesAManualShiftOrTheLock() {
        tap(0); shift.setAuto(false)
        assertEquals(ON, shift.state)
        tap(100); shift.setAuto(false); shift.setAuto(true); shift.onTextTyped()
        assertEquals(LOCKED, shift.state)
    }

    @Test fun turningAutoShiftOffStaysOffUntilSomethingIsTyped() {
        shift.setAuto(true); tap(5000); shift.setAuto(true)
        assertEquals(OFF, shift.state)
        shift.onTextTyped(); shift.setAuto(true)
        assertEquals(ON, shift.state)
    }

    @Test fun doubleTapLocksFromAutoShiftToo() {
        shift.setAuto(true); tap(5000); tap(5200)
        assertEquals(LOCKED, shift.state)
    }
}
