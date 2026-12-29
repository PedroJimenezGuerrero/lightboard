package dev.lightboard.keyboard

import android.graphics.Rect
import android.os.Bundle
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Button
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat.AccessibilityActionCompat
import androidx.customview.widget.ExploreByTouchHelper

/**
 * Shows each drawn key to TalkBack as a button. Keys are marked as text entry, so TalkBack itself
 * types on lift or on double tap, as its user chose. What was typed is never announced from here.
 */
internal class KeyAccessibility(private val view: KeyboardView) : ExploreByTouchHelper(view) {
    override fun getVirtualViewAt(x: Float, y: Float): Int = view.keyIndexAt(x, y) ?: INVALID_ID

    override fun getVisibleVirtualViews(virtualViewIds: MutableList<Int>) {
        virtualViewIds.addAll(view.placedKeys.indices)
    }

    override fun onPopulateNodeForVirtualView(virtualViewId: Int, node: AccessibilityNodeInfoCompat) {
        val placed = view.placedKeys.getOrNull(virtualViewId)
        node.className = Button::class.java.name
        node.contentDescription = placed?.let { view.spokenName(it.key.action) } ?: " " // the helper demands one
        @Suppress("DEPRECATION") // the helper places nodes from their bounds in the parent
        node.setBoundsInParent(placed?.let {
            Rect(it.left.toInt(), it.top.toInt(), it.right.toInt(), it.bottom.toInt())
        } ?: Rect(0, 0, 1, 1))
        if (placed == null) return
        node.isTextEntryKey = true
        node.isClickable = true
        node.addAction(AccessibilityActionCompat.ACTION_CLICK)
        view.optionsOf(placed).zip(OPTION_IDS.toList()).forEach { (option, id) ->
            node.addAction(AccessibilityActionCompat(id, option))
        }
    }

    override fun onPerformActionForVirtualView(virtualViewId: Int, action: Int, arguments: Bundle?): Boolean {
        val placed = view.placedKeys.getOrNull(virtualViewId) ?: return false
        if (action == AccessibilityNodeInfo.ACTION_CLICK) {
            view.press(placed)
            return true
        }
        val option = placed.key.popups.getOrNull(OPTION_IDS.indexOf(action)) ?: return false
        view.typeOption(option)
        return true
    }

    private companion object {
        val OPTION_IDS = intArrayOf(
            R.id.popup_option_0, R.id.popup_option_1, R.id.popup_option_2, R.id.popup_option_3,
            R.id.popup_option_4, R.id.popup_option_5, R.id.popup_option_6, R.id.popup_option_7)
    }
}
