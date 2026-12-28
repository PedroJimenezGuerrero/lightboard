package dev.lightboard.keyboard

import android.os.SystemClock
import android.view.MotionEvent
import android.view.View.MeasureSpec
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.lightboard.keyboard.KeyAction.Text
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class KeyboardViewTest {
    private val actions = mutableListOf<KeyAction>()

    private fun onView(shift: ShiftState = ShiftState.OFF, block: (KeyboardView) -> Unit) {
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val view = KeyboardView(ApplicationProvider.getApplicationContext())
            view.listener = object : KeyboardView.Listener {
                override fun onAction(action: KeyAction) { actions.add(action) }
                override fun onShiftDown(timeMs: Long) = Unit
                override fun onShiftUp() = Unit
            }
            view.render(LayoutParser.parse("t", "a b"), shift, EnterKind.NEW_LINE, "", Locale.ENGLISH,
                KeyboardTheme.LIGHT)
            view.measure(
                MeasureSpec.makeMeasureSpec(1080, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(800, MeasureSpec.EXACTLY))
            view.layout(0, 0, 1080, 800)
            block(view)
        }
    }

    /** Sends an event with one pointer per x position; pointer ids are the list indices. */
    private fun KeyboardView.touch(action: Int, vararg xs: Float, index: Int = 0) {
        val properties = Array(xs.size) { MotionEvent.PointerProperties().apply { id = it } }
        val coords = Array(xs.size) { MotionEvent.PointerCoords().apply { x = xs[it]; y = 400f } }
        val now = SystemClock.uptimeMillis()
        val event = MotionEvent.obtain(now, now,
            action or (index shl MotionEvent.ACTION_POINTER_INDEX_SHIFT),
            xs.size, properties, coords, 0, 0, 1f, 1f, 0, 0, 0, 0)
        dispatchTouchEvent(event)
        event.recycle()
    }

    @Test fun tapTypesKey() {
        onView {
            it.touch(MotionEvent.ACTION_DOWN, 200f)
            it.touch(MotionEvent.ACTION_UP, 200f)
        }
        assertEquals(listOf<KeyAction>(Text("a")), actions)
    }

    @Test fun twoFingersKeepOrder() {
        onView {
            it.touch(MotionEvent.ACTION_DOWN, 200f)
            it.touch(MotionEvent.ACTION_POINTER_DOWN, 200f, 800f, index = 1)
            it.touch(MotionEvent.ACTION_POINTER_UP, 200f, 800f, index = 1)
            it.touch(MotionEvent.ACTION_UP, 200f)
        }
        assertEquals(listOf<KeyAction>(Text("a"), Text("b")), actions)
    }

    @Test fun cancelledTouchTypesNothing() {
        onView {
            it.touch(MotionEvent.ACTION_DOWN, 200f)
            it.touch(MotionEvent.ACTION_CANCEL, 200f)
        }
        assertEquals(emptyList<KeyAction>(), actions)
    }

    @Test fun shiftedKeyTypesUpperCase() {
        onView(ShiftState.ON) {
            it.touch(MotionEvent.ACTION_DOWN, 200f)
            it.touch(MotionEvent.ACTION_UP, 200f)
        }
        assertEquals(listOf<KeyAction>(Text("A")), actions)
    }
}
