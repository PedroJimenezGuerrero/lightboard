package dev.lightboard.keyboard

fun interface Cancellable { fun cancel() }

fun interface Scheduler { fun postDelayed(delayMs: Long, block: () -> Unit): Cancellable }

/** Turns fingers into keyboard actions. */
class TouchTracker(private val scheduler: Scheduler, private val listener: Listener) {
    interface Listener {
        fun onPressedKeysChanged(keys: Set<PlacedKey>)
        fun onAction(action: KeyAction)
        fun onShiftDown()
        fun onShiftUp()
        fun onPopupChanged(key: PlacedKey?, popup: PopupModel?, selected: Int)
    }

    private class Pointer(var key: PlacedKey) {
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
        // Fast typing overlaps fingers: whatever is pending goes out first, to keep the order.
        // A copy, because an action may switch the layout and cancel every finger.
        pointers.values.toList().forEach(::flush)
        val pointer = Pointer(geometry.keyAt(x, y)) // the layout the user was looking at
        if (pointer.key.key.action is KeyAction.SwitchPage) {
            // On press, so the next finger already lands on the new page.
            listener.onAction(pointer.key.key.action)
            return
        }
        pointers[pointerId] = pointer
        notifyPressed()
        when (pointer.key.key.action) {
            KeyAction.Delete -> repeatDelete(pointer, REPEAT_START_MS)
            KeyAction.Shift -> listener.onShiftDown()
            else -> startLongPress(pointer)
        }
    }

    fun move(pointerId: Int, x: Float, y: Float) {
        val pointer = pointers[pointerId] ?: return
        if (pointer.done) return
        val popup = pointer.popup
        if (popup != null) {
            val selected = popup.indexAt(x)
            if (selected != pointer.selected) {
                pointer.selected = selected
                listener.onPopupChanged(pointer.key, popup, selected)
            }
            return
        }
        val current = pointer.key
        val slack = (current.right - current.left) * SLACK
        val inside = x >= current.left - slack && x <= current.right + slack &&
            y >= current.top - slack && y <= current.bottom + slack
        if (inside || !current.isTyping()) return
        val next = geometry?.keyAt(x, y) ?: return
        if (next == current || !next.isTyping()) return
        pointer.timer?.cancel()
        pointer.key = next
        notifyPressed()
        startLongPress(pointer)
    }

    fun up(pointerId: Int, x: Float, y: Float) {
        move(pointerId, x, y)
        release(pointerId, emit = true)
    }

    fun cancelAll() {
        pointers.keys.toList().forEach { release(it, emit = false) }
    }

    private fun release(pointerId: Int, emit: Boolean) {
        val pointer = pointers.remove(pointerId) ?: return
        pointer.timer?.cancel()
        val action = pointer.key.key.action
        if (action == KeyAction.Shift) listener.onShiftUp()
        else if (emit && !pointer.done && action != KeyAction.Delete) commit(pointer)
        if (pointer.popup != null) listener.onPopupChanged(null, null, 0)
        notifyPressed()
    }

    private fun flush(pointer: Pointer) {
        val action = pointer.key.key.action
        val pending = pointer.key.isTyping() || action == KeyAction.Enter || action == KeyAction.NextLanguage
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
                    key.key.popups, if (mirrored) key.right else key.left, key.right - key.left, mirrored)
                pointer.popup = popup
                pointer.selected = 0
                listener.onPopupChanged(key, popup, 0)
            }
        }
    }

    private fun repeatDelete(pointer: Pointer, delayMs: Long) {
        if (delayMs == REPEAT_START_MS) listener.onAction(KeyAction.Delete)
        pointer.timer = scheduler.postDelayed(delayMs) {
            listener.onAction(KeyAction.Delete)
            repeatDelete(pointer, REPEAT_INTERVAL_MS)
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
    }
}
