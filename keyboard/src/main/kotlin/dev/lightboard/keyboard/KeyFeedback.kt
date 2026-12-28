package dev.lightboard.keyboard

import android.media.AudioManager
import android.view.HapticFeedbackConstants
import android.view.View

/**
 * Vibration and sound of the keys. performHapticFeedback needs no permission and obeys the
 * system's touch vibration setting.
 */
class KeyFeedback(private val view: View) {
    var vibrate = true
    var sound = false

    private val audio = view.context.getSystemService(AudioManager::class.java)

    fun keyPress(action: KeyAction) {
        haptic(HapticFeedbackConstants.KEYBOARD_TAP)
        if (!sound) return
        audio.playSoundEffect(when (action) {
            KeyAction.Delete -> AudioManager.FX_KEYPRESS_DELETE
            KeyAction.Enter -> AudioManager.FX_KEYPRESS_RETURN
            KeyAction.Space -> AudioManager.FX_KEYPRESS_SPACEBAR
            else -> AudioManager.FX_KEYPRESS_STANDARD
        }, SYSTEM_VOLUME)
    }

    fun longPress() = haptic(HapticFeedbackConstants.LONG_PRESS)

    fun gestureStep() = haptic(HapticFeedbackConstants.CLOCK_TICK)

    private fun haptic(kind: Int) {
        if (vibrate) view.performHapticFeedback(kind)
    }

    private companion object {
        const val SYSTEM_VOLUME = -1f
    }
}
