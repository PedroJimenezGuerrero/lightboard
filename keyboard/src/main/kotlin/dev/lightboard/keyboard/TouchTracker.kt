package dev.lightboard.keyboard

import kotlin.math.abs

fun interface Cancellable { fun cancel() }

fun interface Scheduler { fun postDelayed(delayMs: Long, block: () -> Unit): Cancellable }

/** Turns fingers into keyboard actions. */
class TouchTracker(
    private val scheduler: Scheduler,
    private val listener: Listener,
    private val popupItemWidth: (PlacedKey) -> Float = { it.right - it.left },
) {
    interface Listener {
        /** A finger landed. Comes before any pending key is typed. */
        fun onKeyDown(key: PlacedKey)
        fun onPressedKeysChanged(keys: Set<PlacedKey>)
        fun onAction(action: KeyAction)
        fun onShiftDown()
        fun onShiftUp()
        fun onPopupChanged(key: PlacedKey?, popup: PopupModel?, selected: Int)
    }

    private class Pointer(var key: PlacedKey, var x: Float) {
        var startX = x // where it landed on the key, or where its popup opened
        var sliding = false // space or delete turned into a gesture
        var steps = 0
        var timer: Cancellable? = null
        var popup: PopupModel? = null
        var selected = 0
        var done = false // already emitted: releasing does nothing
    }

    private val pointers = LinkedHashMap<Int, Pointer>()

    var geometry: KeyboardGeometry? = null
        set(value) {
            cancelAll()
            field = value
        }

    fun down(pointerId: Int, x: Float, y: Float) {
        val geometry = geometry ?: return
        release(pointerId, emit = false)
        val key = geometry.keyAt(x, y) // on the layout the user was looking at
        listener.onKeyDown(key)
        // Fast typing overlaps fingers: whatever is pending goes out first, to keep the order.
        // A copy, because an action may switch the layout and cancel every finger.
        pointers.values.toList().forEach(::flush)
        val pointer = Pointer(key, x)
        if (pointer.key.key.action is KeyAction.SwitchPage) {
            // On press, so the next finger already lands on the new page.
            listener.onAction(pointer.key.key.action)
            return
        }
        pointers[pointerId] = pointer
        notifyPressed()
        when (pointer.key.key.action) {
            KeyAction.Delete -> startRepeat(pointer)
            KeyAction.Shift -> listener.onShiftDown()
            else -> startLongPress(pointer)
        }
    }

    fun move(pointerId: Int, x: Float, y: Float) {
        val pointer = pointers[pointerId] ?: return
        if (pointer.done) return
        pointer.x = x
        val popup = pointer.popup
        if (popup != null) {
            // The finger may already be off the first option when the popup opens.
            if (pointer.selected == 0 && abs(x - pointer.startX) < popup.itemWidth * SLACK) return
            val selected = popup.indexAt(x)
            if (selected != pointer.selected) {
                pointer.selected = selected
                listener.onPopupChanged(pointer.key, popup, selected)
            }
            return
        }
        val current = pointer.key
        if (current.key.action == KeyAction.Space || current.key.action == KeyAction.Delete) return slide(pointer)
        val slack = (current.right - current.left) * SLACK
        val inside = x >= current.left - slack && x <= current.right + slack &&
            y >= current.top - slack && y <= current.bottom + slack
        if (inside || !current.isTyping()) return
        val next = geometry?.keyAt(x, y) ?: return
        if (next == current || !next.isTyping()) return
        pointer.timer?.cancel()
        pointer.key = next
        pointer.startX = x
        notifyPressed()
        startLongPress(pointer)
    }

    fun up(pointerId: Int, x: Float, y: Float) {
        move(pointerId, x, y)
        release(pointerId, emit = true)
    }

    private fun slide(pointer: Pointer) {
        val unit = geometry?.unit ?: return
        val distance = pointer.x - pointer.startX
        val delete = pointer.key.key.action == KeyAction.Delete
        val start = SLIDE_START * unit
        if (!pointer.sliding) {
            if (if (delete) distance > -start else abs(distance) < start) return
            pointer.sliding = true
            pointer.timer?.cancel()
        }
        val steps = when {
            delete -> if (distance > -start) 0 else 1 + ((-distance - start) / (WORD_STEP * unit)).toInt()
            distance > 0 -> ((distance - start) / (CURSOR_STEP * unit)).toInt().coerceAtLeast(0)
            else -> ((distance + start) / (CURSOR_STEP * unit)).toInt().coerceAtMost(0)
        }
        val change = steps - pointer.steps
        if (change == 0) return
        pointer.steps = steps
        listener.onAction(if (delete) KeyAction.SelectWordsBackward(steps) else KeyAction.MoveCursor(change))
    }

    fun cancelAll() {
        pointers.keys.toList().forEach { release(it, emit = false) }
    }

    private fun release(pointerId: Int, emit: Boolean) {
        val pointer = pointers.remove(pointerId) ?: return
        pointer.timer?.cancel()
        val action = pointer.key.key.action
        if (action == KeyAction.Shift) {
            // Letters pressed under shift go out while it still applies.
            if (emit) pointers.values.filter { it.key.isTyping() && !it.sliding && it.popup == null }.forEach(::flush)
            listener.onShiftUp()
        } else if (!pointer.done) {
            if (emit) commit(pointer)
            else if (action == KeyAction.Delete && pointer.steps > 0) listener.onAction(KeyAction.SelectWordsBackward(0))
        }
        if (pointer.popup != null) listener.onPopupChanged(null, null, 0)
        notifyPressed()
    }

    private fun flush(pointer: Pointer) {
        val action = pointer.key.key.action
        val pending = pointer.key.isTyping() || action == KeyAction.Enter ||
            action == KeyAction.NextLanguage || action == KeyAction.Delete
        if (pointer.done || !pending) return
        pointer.timer?.cancel()
        commit(pointer)
        if (pointer.popup != null) {
            pointer.popup = null
            listener.onPopupChanged(null, null, 0)
        }
    }

    private fun commit(pointer: Pointer) {
        pointer.done = true
        if (pointer.sliding) {
            if (pointer.key.key.action == KeyAction.Delete && pointer.steps > 0) {
                listener.onAction(KeyAction.DeleteSelectedWords)
            }
            return
        }
        val popup = pointer.popup
        listener.onAction(
            if (popup != null) KeyAction.Text(popup.options[pointer.selected]) else pointer.key.key.action)
    }

    private fun startLongPress(pointer: Pointer) {
        val key = pointer.key
        val language = key.key.action == KeyAction.NextLanguage
        if (!language && key.key.popups.isEmpty()) return
        pointer.timer = scheduler.postDelayed(LONG_PRESS_MS) {
            if (language) {
                pointer.done = true
                listener.onAction(KeyAction.ShowImePicker)
            } else {
                // Keys on the right half open leftwards so the options stay on screen.
                val mirrored = (key.left + key.right) / 2 > (geometry?.width ?: 0f) / 2
                val popup = PopupModel(
                    key.key.popups, if (mirrored) key.right else key.left, popupItemWidth(key), mirrored)
                pointer.popup = popup
                pointer.selected = 0
                pointer.startX = pointer.x
                listener.onPopupChanged(key, popup, 0)
            }
        }
    }

    private fun startRepeat(pointer: Pointer, delayMs: Long = REPEAT_START_MS) {
        pointer.timer = scheduler.postDelayed(delayMs) {
            pointer.done = true // releasing no longer deletes
            startRepeat(pointer, REPEAT_INTERVAL_MS) // first, so the action can cancel it
            listener.onAction(KeyAction.Delete)
        }
    }

    private fun PlacedKey.isTyping() = key.action is KeyAction.Text || key.action == KeyAction.Space

    private fun notifyPressed() = listener.onPressedKeysChanged(pointers.values.map { it.key }.toSet())

    companion object {
        const val LONG_PRESS_MS = 300L
        const val REPEAT_START_MS = 400L
        const val REPEAT_INTERVAL_MS = 50L
        const val DOUBLE_TAP_MS = 300L
        private const val SLACK = 0.25f
        // In letter widths.
        private const val SLIDE_START = 0.6f
        private const val WORD_STEP = 0.6f
        private const val CURSOR_STEP = 0.3f
    }
}
