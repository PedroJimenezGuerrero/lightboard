package dev.lightboard.keyboard

import dev.lightboard.keyboard.KeyAction.Delete
import dev.lightboard.keyboard.KeyAction.NextLanguage
import dev.lightboard.keyboard.KeyAction.Shift
import dev.lightboard.keyboard.KeyAction.ShowImePicker
import dev.lightboard.keyboard.KeyAction.Text
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test

class TouchTrackerTest {
    private val actions = mutableListOf<KeyAction>()
    private val shiftEvents = mutableListOf<String>()
    private var popup: PopupModel? = null
    private var onTyped = {}
    private var pressed = emptySet<PlacedKey>()

    private val touched = mutableListOf<KeyAction>()
    private var actionsAtTouch = 0

    private val listener = object : TouchTracker.Listener {
        override fun onKeyDown(key: PlacedKey) {
            touched.add(key.key.action)
            actionsAtTouch = actions.size
        }
        override fun onPressedKeysChanged(keys: Set<PlacedKey>) { pressed = keys }
        override fun onAction(action: KeyAction) {
            actions.add(action)
            onTyped()
        }
        override fun onShiftDown() { shiftEvents.add("down") }
        override fun onShiftUp() { shiftEvents.add("up") }
        override fun onPopupChanged(key: PlacedKey?, popup: PopupModel?, selected: Int) {
            this@TouchTrackerTest.popup = popup
        }
    }

    private val geometry = File("src/main/assets").let { assets ->
        val popups = LayoutParser.parsePopups(File(assets, "popups/es.txt").readText())
        KeyboardGeometry(
            LayoutParser.parse("q", File(assets, "layouts/qwerty_es.txt").readText(), popups), 1000f, 400f)
    }
    private val scheduler = FakeScheduler()
    private val tracker = TouchTracker(scheduler, listener).also { it.geometry = geometry }

    private fun find(action: KeyAction) = geometry.keys.first { it.key.action == action }
    private fun x(action: KeyAction) = find(action).let { (it.left + it.right) / 2 }
    private fun y(action: KeyAction) = find(action).let { (it.top + it.bottom) / 2 }
    private fun down(id: Int, action: KeyAction) = tracker.down(id, x(action), y(action))
    private fun down(id: Int, text: String) = down(id, Text(text))
    private fun up(id: Int, action: KeyAction) = tracker.up(id, x(action), y(action))
    private fun up(id: Int, text: String) = up(id, Text(text))

    @Test fun typesOnRelease() {
        down(0, "a")
        assertEquals(emptyList<KeyAction>(), actions)
        up(0, "a")
        assertEquals(listOf<KeyAction>(Text("a")), actions)
        assertEquals(emptySet<PlacedKey>(), pressed)
    }

    @Test fun overlappingFingersKeepOrder() {
        down(0, "h"); down(1, "o"); up(1, "o"); up(0, "h")
        assertEquals(listOf<KeyAction>(Text("h"), Text("o")), actions)
    }

    @Test fun deleteRepeatsAndStops() {
        down(0, Delete); scheduler.advance(500); up(0, Delete); scheduler.advance(1000)
        assertEquals(3, actions.size) // at 400, 450 and 500 ms
    }

    @Test fun cancelStopsRepeatAndTypesNothing() {
        down(0, Delete); down(1, "a"); tracker.cancelAll(); scheduler.advance(1000)
        assertEquals(listOf<KeyAction>(Delete), actions)
    }

    @Test fun cancelReleasesShift() {
        down(0, Shift); tracker.cancelAll()
        assertEquals(listOf("down", "up"), shiftEvents)
    }

    @Test fun longPressTypesFirstOption() {
        down(0, "a"); scheduler.advance(300); up(0, "a")
        assertEquals(listOf<KeyAction>(Text("á")), actions)
    }

    @Test fun longPressSelectsBySliding() {
        down(0, "a"); scheduler.advance(300)
        tracker.move(0, x(Text("a")) + 100f, y(Text("a")))
        tracker.up(0, x(Text("a")) + 100f, y(Text("a")))
        assertEquals(listOf<KeyAction>(Text("à")), actions)
        assertEquals(null, popup)
    }

    @Test fun rightHalfPopupOpensLeftwards() {
        down(0, "o"); scheduler.advance(300)
        assertEquals(true, popup?.mirrored)
    }

    @Test fun longPressOnLanguageOpensPicker() {
        down(0, NextLanguage); scheduler.advance(300); up(0, NextLanguage)
        assertEquals(listOf<KeyAction>(ShowImePicker), actions)
    }

    @Test fun smallDriftKeepsKey() {
        down(0, "g")
        tracker.move(0, x(Text("g")) + 60f, y(Text("g")))
        tracker.up(0, x(Text("g")) + 60f, y(Text("g")))
        assertEquals(listOf<KeyAction>(Text("g")), actions)
    }

    @Test fun largeDriftChangesKey() {
        down(0, "g")
        tracker.move(0, x(Text("g")) + 100f, y(Text("g")))
        tracker.up(0, x(Text("g")) + 100f, y(Text("g")))
        assertEquals(listOf<KeyAction>(Text("h")), actions)
    }

    @Test fun upForUnknownPointerIsIgnored() {
        tracker.up(7, 1f, 1f)
        assertEquals(emptyList<KeyAction>(), actions)
    }

    @Test fun layoutSwitchWhileFlushingKeepsTheNewFinger() {
        val next = KeyboardGeometry(LayoutParser.parse("n", "z"), 1000f, 400f)
        onTyped = { if (actions.size == 1) tracker.geometry = next }
        down(0, KeyAction.Space); down(1, "o"); up(1, "o"); up(0, KeyAction.Space)
        assertEquals(listOf(KeyAction.Space, Text("o")), actions)
    }

    @Test fun pageKeyActsOnPressSoTheNextFingerIsNotLost() {
        val symbols = KeyboardGeometry(LayoutParser.parse("s", "1 2 3"), 1000f, 400f)
        onTyped = { if (actions.last() is KeyAction.SwitchPage) tracker.geometry = symbols }
        val page = KeyAction.SwitchPage(Page.SYMBOLS)
        down(0, page); tracker.down(1, 10f, 10f); up(0, page); tracker.up(1, 10f, 10f)
        assertEquals(listOf(page, Text("1")), actions)
    }

    @Test fun enterGoesOutBeforeTheNextFinger() {
        down(0, KeyAction.Enter); down(1, "b"); up(1, "b"); up(0, KeyAction.Enter)
        assertEquals(listOf(KeyAction.Enter, Text("b")), actions)
    }

    @Test fun languageKeyDoesNotLoseTheNextFinger() {
        onTyped = { if (actions.last() == NextLanguage) tracker.geometry = KeyboardGeometry(geometry.layout, 1000f, 401f) }
        down(0, NextLanguage); down(1, "b"); up(0, NextLanguage); up(1, "b")
        assertEquals(listOf(NextLanguage, Text("b")), actions)
    }

    // Gestures. One letter is 100 px wide here.
    private fun slide(id: Int, action: KeyAction, dx: Float) = tracker.move(id, x(action) + dx, y(action))
    private fun upAt(id: Int, action: KeyAction, dx: Float) = tracker.up(id, x(action) + dx, y(action))

    @Test fun deleteTapDeletesOnRelease() {
        down(0, Delete)
        assertEquals(emptyList<KeyAction>(), actions)
        up(0, Delete)
        assertEquals(listOf<KeyAction>(Delete), actions)
    }

    @Test fun swipeFromDeleteSelectsThenDeletes() {
        down(0, Delete); slide(0, Delete, -70f); slide(0, Delete, -130f); upAt(0, Delete, -130f)
        scheduler.advance(1000)
        assertEquals(listOf(KeyAction.SelectWordsBackward(1), KeyAction.SelectWordsBackward(2),
            KeyAction.DeleteSelectedWords), actions)
    }

    @Test fun swipeBackToDeleteCancels() {
        down(0, Delete); slide(0, Delete, -70f); up(0, Delete)
        assertEquals(listOf<KeyAction>(KeyAction.SelectWordsBackward(1), KeyAction.SelectWordsBackward(0)), actions)
    }

    @Test fun cancelledDeleteSwipeDropsTheSelection() {
        down(0, Delete); slide(0, Delete, -70f); tracker.cancelAll()
        assertEquals(KeyAction.SelectWordsBackward(0), actions.last())
    }

    @Test fun slidingSpaceMovesCursor() {
        down(0, KeyAction.Space); slide(0, KeyAction.Space, 151f); slide(0, KeyAction.Space, 91f)
        upAt(0, KeyAction.Space, 91f)
        assertEquals(listOf<KeyAction>(KeyAction.MoveCursor(3), KeyAction.MoveCursor(-2)), actions)
    }

    @Test fun sloppySpaceStillTypesSpace() {
        down(0, KeyAction.Space); slide(0, KeyAction.Space, 50f); upAt(0, KeyAction.Space, 50f)
        assertEquals(listOf<KeyAction>(KeyAction.Space), actions)
    }

    @Test fun fingerAfterDeleteKeepsOrder() {
        down(0, Delete); down(1, "a"); up(0, Delete); up(1, "a")
        assertEquals(listOf(Delete, Text("a")), actions)
    }

    @Test fun letterPressedUnderShiftGoesOutBeforeShiftIsReleased() {
        val order = mutableListOf<String>()
        onTyped = { order.add("letter after ${shiftEvents.size}") }
        down(0, Shift); down(1, "b"); up(0, Shift); up(1, "b")
        assertEquals(listOf("letter after 1"), order)
    }

    @Test fun driftBeforeLongPressKeepsFirstOption() {
        down(0, "a"); tracker.move(0, x(Text("a")) + 65f, y(Text("a"))); scheduler.advance(300)
        tracker.up(0, x(Text("a")) + 66f, y(Text("a")))
        assertEquals(listOf<KeyAction>(Text("á")), actions)
    }

    @Test fun everyFingerIsReportedOnceAndBeforeAnythingIsTyped() {
        val page = KeyAction.SwitchPage(Page.SYMBOLS)
        down(0, "a"); tracker.move(0, x(Text("d")), y(Text("d")))
        down(1, page)
        assertEquals(listOf(Text("a"), page), touched)
        assertEquals(0, actionsAtTouch) // the vibration must not wait for the pending "d"
        assertEquals(listOf(Text("d"), page), actions)
    }
}
