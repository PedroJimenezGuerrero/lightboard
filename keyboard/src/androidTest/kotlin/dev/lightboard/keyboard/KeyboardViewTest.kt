package dev.lightboard.keyboard

import android.os.SystemClock
import android.view.MotionEvent
import android.view.View.MeasureSpec
import android.view.accessibility.AccessibilityNodeInfo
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
    private var shifts = 0

    private fun onView(shift: ShiftState = ShiftState.OFF, layout: KeyboardLayout = LayoutParser.parse("t", "a b"),
        block: (KeyboardView) -> Unit) {
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val view = KeyboardView(ApplicationProvider.getApplicationContext())
            view.listener = object : KeyboardView.Listener {
                override fun onAction(action: KeyAction) { actions.add(action) }
                override fun onShiftDown(timeMs: Long) { shifts++ }
                override fun onShiftUp() = Unit
            }
            view.render(layout, shift, EnterKind.NEW_LINE, "Español", Locale.ENGLISH,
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

    // TalkBack
    private val everyKind = LayoutParser.parse("t",
        "a b\n{shift} {delete} {enter}\n{space} {language} {symbols} {symbols_shift} {letters}",
        mapOf("a" to listOf("á", "à")))

    private fun KeyboardView.nodes(): List<AccessibilityNodeInfo> = List(10) {
        requireNotNull(accessibilityNodeProvider?.createAccessibilityNodeInfo(it)) { "no node for key $it" }
    }

    @Test fun everyKeyHasItsOwnName() = onView(layout = everyKind) { view ->
        val names = view.nodes().map { it.contentDescription?.toString().orEmpty() }
        assertEquals("$names", 10, names.filter { it.isNotBlank() }.toSet().size)
        assertEquals("a", names[0])
        assertEquals(true, view.nodes().all { it.isClickable })
    }

    @Test fun shiftedKeysAreNamedInUpperCase() = onView(ShiftState.ON, everyKind) { view ->
        assertEquals("A", view.nodes()[0].contentDescription)
    }

    @Test fun accessibilityClickPressesTheKey() {
        onView(layout = everyKind) { view ->
            for (key in listOf(0, 2, 3)) {
                view.accessibilityNodeProvider!!.performAction(key, AccessibilityNodeInfo.ACTION_CLICK, null)
            }
        }
        assertEquals(listOf(Text("a"), KeyAction.Delete), actions)
        assertEquals(1, shifts)
    }

    /** Without this, nobody using TalkBack could write an accent. */
    @Test fun longPressOptionsAreOfferedAsActions() {
        onView(layout = everyKind) { view ->
            val option = view.nodes()[0].actionList.first { it.label == "à" }
            view.accessibilityNodeProvider!!.performAction(0, option.id, null)
        }
        assertEquals(listOf<KeyAction>(Text("à")), actions)
    }
}
