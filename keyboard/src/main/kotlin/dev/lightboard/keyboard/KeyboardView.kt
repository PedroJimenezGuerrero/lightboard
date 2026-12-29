package dev.lightboard.keyboard

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.PopupWindow
import androidx.core.view.ViewCompat
import java.util.Locale

/** Draws one keyboard page and reports what the fingers do. Bottom padding is left empty. */
class KeyboardView(context: Context) : View(context) {
    interface Listener {
        fun onAction(action: KeyAction)
        fun onShiftDown(timeMs: Long)
        fun onShiftUp()
    }

    var listener: Listener? = null
    val feedback = KeyFeedback(this)

    /** Enlarges the pressed letter. Must be off in password fields. */
    var previewEnabled = true
        set(value) {
            field = value
            if (!value) hidePreviewNow()
        }
    /** The letter shown enlarged right now. */
    var previewedText: String? = null
        private set

    /** Rows the keyboard makes room for. Every page fills them, so switching pages does not resize it. */
    var rowCount = 4
        set(value) { if (field != value) { field = value; requestLayout() } }
    var heightPercent = 100
        set(value) { if (field != value) { field = value; requestLayout() } }

    private var layout: KeyboardLayout? = null
    private var shift = ShiftState.OFF
    private var enter = EnterKind.NEW_LINE
    private var spaceLabel = ""
    private var locale = Locale.ROOT
    var theme = KeyboardTheme.LIGHT
        private set

    private var geometry: KeyboardGeometry? = null
    private var pressed = emptySet<PlacedKey>()
    // Computed outside onDraw, which must not allocate.
    private var labels = emptyArray<String?>()
    private var hints = emptyArray<String?>()

    private val density = resources.displayMetrics.density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    private val icons = HashMap<Int, Drawable>()

    private val popupView = PopupView(context)
    private val popupWindow = PopupWindow(popupView).apply {
        isClippingEnabled = false // the first row's options sit above the keyboard
        isTouchable = false
    }

    private var previewKey: PlacedKey? = null
    private val clearPreview = Runnable {
        previewKey = null
        previewedText = null
        invalidate()
        strip.invalidate()
    }
    // The first row's enlarged keys stick out above the keyboard. Opening a window costs more than
    // a frame allows on slow phones, so it stays open while typing; touches go through it.
    private val strip = object : View(context) {
        override fun onDraw(canvas: Canvas) {
            previewKey?.takeIf { it.top == 0f }?.let { drawPreview(canvas, it, 0f) }
        }
    }
    private val stripWindow = PopupWindow(strip).apply {
        isClippingEnabled = false
        isTouchable = false
        animationStyle = 0
    }
    private val closeStrip = Runnable { stripWindow.dismiss() }

    private val handler = Handler(Looper.getMainLooper())
    private val scheduler = Scheduler { delayMs, block ->
        val task = Runnable { block() }
        handler.postDelayed(task, delayMs)
        Cancellable { handler.removeCallbacks(task) }
    }

    private val tracker = TouchTracker(scheduler, object : TouchTracker.Listener {
        override fun onKeyDown(key: PlacedKey) = feedback.keyPress(key.key.action)

        override fun onPressedKeysChanged(keys: Set<PlacedKey>) {
            val newest = keys.lastOrNull()
            if (newest != null && newest !in pressed && newest.key.action is KeyAction.Text) showPreview(newest)
            else if (previewKey !in keys) hidePreviewSoon()
            pressed = keys
            invalidate()
        }

        override fun onAction(action: KeyAction) {
            if (action is KeyAction.MoveCursor || action is KeyAction.SelectWordsBackward) feedback.gestureStep()
            if (action == KeyAction.ShowImePicker) feedback.longPress()
            listener?.onAction(
                if (action is KeyAction.Text) KeyAction.Text(action.value.shifted(shift, locale)) else action)
        }

        override fun onShiftDown() {
            listener?.onShiftDown(SystemClock.uptimeMillis())
        }

        override fun onShiftUp() {
            listener?.onShiftUp()
        }

        override fun onPopupChanged(key: PlacedKey?, popup: PopupModel?, selected: Int) {
            if (key == null || popup == null) popupWindow.dismiss() else showPopup(key, popup, selected)
        }
    }, popupItemWidth = { maxOf(it.right - it.left, popupView.widestLabel(it.key.popups) + 8 * density) })

    fun render(
        layout: KeyboardLayout, shift: ShiftState, enter: EnterKind, spaceLabel: String,
        locale: Locale, theme: KeyboardTheme,
    ) {
        val layoutChanged = layout != this.layout
        this.layout = layout
        this.shift = shift
        this.enter = enter
        this.spaceLabel = spaceLabel
        this.locale = locale
        this.theme = theme
        // Rebuilding the geometry cancels the fingers, so shift alone must not do it.
        if (layoutChanged) buildGeometry() else buildLabels()
        accessibility.invalidateRoot() // does nothing unless a screen reader is on
        invalidate()
    }

    fun cancelTouches() = tracker.cancelAll()

    // What TalkBack sees and does.
    private val accessibility = KeyAccessibility(this).also { ViewCompat.setAccessibilityDelegate(this, it) }

    internal val placedKeys: List<PlacedKey> get() = geometry?.keys.orEmpty()

    internal fun keyIndexAt(x: Float, y: Float): Int? = geometry?.let { it.keys.indexOf(it.keyAt(x, y)) }

    internal fun optionsOf(placed: PlacedKey): List<String> = placed.key.popups.map { it.shifted(shift, locale) }

    internal fun press(placed: PlacedKey) {
        val x = (placed.left + placed.right) / 2
        val y = (placed.top + placed.bottom) / 2
        tracker.down(ACCESSIBILITY_POINTER, x, y)
        tracker.up(ACCESSIBILITY_POINTER, x, y)
    }

    internal fun typeOption(option: String) {
        listener?.onAction(KeyAction.Text(option.shifted(shift, locale)))
    }

    internal fun spokenName(action: KeyAction): String = when (action) {
        is KeyAction.Text -> action.value.shifted(shift, locale)
        KeyAction.Space -> resources.getString(R.string.key_space, spaceLabel)
        KeyAction.Shift -> resources.getString(when (shift) {
            ShiftState.OFF -> R.string.key_shift
            ShiftState.ON -> R.string.key_shift_on
            ShiftState.LOCKED -> R.string.key_shift_lock
        })
        KeyAction.Delete -> resources.getString(R.string.key_delete)
        KeyAction.NextLanguage -> resources.getString(R.string.key_language)
        is KeyAction.SwitchPage -> resources.getString(when (action.page) {
            Page.SYMBOLS -> R.string.key_symbols
            Page.SYMBOLS_SHIFT -> R.string.key_symbols_shift
            else -> R.string.key_letters
        })
        KeyAction.Enter -> resources.getString(when (enter) {
            EnterKind.NEW_LINE -> R.string.key_enter
            EnterKind.GO -> R.string.key_go
            EnterKind.SEARCH -> R.string.key_search
            EnterKind.SEND -> R.string.key_send
            EnterKind.NEXT -> R.string.key_next
            EnterKind.PREVIOUS -> R.string.key_previous
            EnterKind.DONE -> R.string.key_done
        })
        else -> "" // gestures and the picker are not keys
    }

    override fun dispatchHoverEvent(event: MotionEvent): Boolean =
        accessibility.dispatchHoverEvent(event) || super.dispatchHoverEvent(event)

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val rows = rowCount * (ROW_DP * density * heightPercent / 100).toInt()
        val wanted = minOf(rows, resources.displayMetrics.heightPixels / 2) + paddingBottom
        setMeasuredDimension(
            MeasureSpec.getSize(widthMeasureSpec), resolveSize(wanted, heightMeasureSpec))
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        val current = geometry
        if (current == null || current.width != width.toFloat() ||
            current.height != (height - paddingBottom).toFloat()) buildGeometry()
    }

    private fun buildGeometry() {
        val layout = layout ?: return
        if (width == 0 || height <= paddingBottom) return
        val new = KeyboardGeometry(layout, width.toFloat(), (height - paddingBottom).toFloat())
        geometry = new
        pressed = emptySet()
        buildLabels()
        tracker.geometry = new
    }

    private fun buildLabels() {
        val keys = geometry?.keys ?: return
        labels = Array(keys.size) { i ->
            when (val action = keys[i].key.action) {
                is KeyAction.Text -> action.value.shifted(shift, locale)
                KeyAction.Space -> spaceLabel
                is KeyAction.SwitchPage -> when (action.page) {
                    Page.SYMBOLS -> "?123"
                    Page.SYMBOLS_SHIFT -> "=\\<"
                    else -> "ABC"
                }
                else -> null
            }
        }
        hints = Array(keys.size) { i -> keys[i].key.popups.firstOrNull { it.length == 1 && it[0].isDigit() } }
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(theme.background)
        val keys = geometry?.keys ?: return
        val gap = GAP_DP * density
        val radius = 6 * density
        for (i in keys.indices) {
            val placed = keys[i]
            val action = placed.key.action
            rect.set(placed.left + gap, placed.top + gap, placed.right - gap, placed.bottom - gap)
            paint.color = when {
                placed in pressed -> theme.pressedKey
                action == KeyAction.Enter -> theme.accent
                action is KeyAction.Text || action == KeyAction.Space -> theme.key
                else -> theme.specialKey
            }
            // Without borders only the keys that frame the bottom row keep their shape.
            val framed = theme.borders || placed in pressed ||
                action == KeyAction.Space || action == KeyAction.Enter || action is KeyAction.SwitchPage
            if (framed) canvas.drawRoundRect(rect, radius, radius, paint)

            val color = if (action == KeyAction.Enter && placed !in pressed) theme.onAccent else theme.text
            val label = labels[i]
            if (label != null) {
                paint.color = if (action == KeyAction.Space) theme.hint else color
                paint.textAlign = Paint.Align.CENTER
                paint.textSize = density *
                    if (action is KeyAction.Text) 22f else if (action == KeyAction.Space) 13f else 15f
                canvas.drawText(label, rect.centerX(), rect.centerY() - (paint.ascent() + paint.descent()) / 2, paint)
            } else {
                drawIcon(canvas, action, color)
            }
            hints[i]?.let {
                paint.color = theme.hint
                paint.textAlign = Paint.Align.RIGHT
                paint.textSize = 11 * density
                canvas.drawText(it, rect.right - 3 * density, rect.top + 12 * density, paint)
            }
        }
        previewKey?.takeIf { it.top > 0f }?.let { drawPreview(canvas, it, it.top - (it.bottom - it.top)) }
    }

    private fun drawIcon(canvas: Canvas, action: KeyAction, color: Int) {
        val id = when (action) {
            KeyAction.Shift -> when (shift) {
                ShiftState.OFF -> R.drawable.ic_shift
                ShiftState.ON -> R.drawable.ic_shift_on
                ShiftState.LOCKED -> R.drawable.ic_shift_lock
            }
            KeyAction.Delete -> R.drawable.ic_delete
            KeyAction.NextLanguage -> R.drawable.ic_language
            KeyAction.Enter -> when (enter) {
                EnterKind.NEW_LINE -> R.drawable.ic_enter_new_line
                EnterKind.GO -> R.drawable.ic_enter_go
                EnterKind.SEARCH -> R.drawable.ic_enter_search
                EnterKind.SEND -> R.drawable.ic_enter_send
                EnterKind.NEXT -> R.drawable.ic_enter_next
                EnterKind.PREVIOUS -> R.drawable.ic_enter_previous
                EnterKind.DONE -> R.drawable.ic_enter_done
            }
            else -> return
        }
        val icon = icons.getOrPut(id) { context.getDrawable(id)!!.mutate() }
        val half = (11 * density).toInt()
        val x = rect.centerX().toInt()
        val y = rect.centerY().toInt()
        icon.setTint(color)
        icon.setBounds(x - half, y - half, x + half, y + half)
        icon.draw(canvas)
    }

    private fun showPreview(key: PlacedKey) {
        if (!previewEnabled) return
        handler.removeCallbacks(clearPreview)
        previewKey = key
        previewedText = (key.key.action as KeyAction.Text).value.shifted(shift, locale)
        strip.invalidate()
        if (key.top > 0f || windowToken == null) return
        handler.removeCallbacks(closeStrip)
        if (stripWindow.isShowing) return
        val origin = IntArray(2).also(::getLocationInWindow)
        stripWindow.width = width
        stripWindow.height = key.bottom.toInt()
        stripWindow.showAtLocation(this, Gravity.NO_GRAVITY, origin[0], origin[1] - stripWindow.height)
    }

    /** Lingers a moment, so that a quick tap can be read. */
    private fun hidePreviewSoon() {
        if (previewKey == null) return
        handler.removeCallbacks(clearPreview)
        handler.postDelayed(clearPreview, PREVIEW_LINGER_MS)
        handler.removeCallbacks(closeStrip)
        handler.postDelayed(closeStrip, STRIP_LINGER_MS)
    }

    private fun hidePreviewNow() {
        handler.removeCallbacks(clearPreview)
        handler.removeCallbacks(closeStrip)
        clearPreview.run()
        closeStrip.run()
    }

    private fun drawPreview(canvas: Canvas, key: PlacedKey, top: Float) {
        val label = previewedText ?: return
        val radius = 8 * density
        rect.set(key.left, top, key.right, top + key.bottom - key.top)
        paint.color = theme.pressedKey
        canvas.drawRoundRect(rect, radius, radius, paint)
        paint.color = theme.text
        paint.textAlign = Paint.Align.CENTER
        paint.textSize = 30 * density
        canvas.drawText(label, rect.centerX(), rect.centerY() - (paint.ascent() + paint.descent()) / 2, paint)
    }

    private fun showPopup(key: PlacedKey, popup: PopupModel, selected: Int) {
        val width = (popup.itemWidth * popup.options.size).toInt()
        val height = (key.bottom - key.top).toInt()
        popupView.show(popup.options.map { it.shifted(shift, locale) }, selected, popup.mirrored, theme)
        if (popupWindow.isShowing || windowToken == null) return
        hidePreviewNow()
        feedback.longPress()
        val origin = IntArray(2).also(::getLocationInWindow)
        popupWindow.width = width
        popupWindow.height = height
        val x = if (popup.mirrored) popup.anchorX - width else popup.anchorX
        popupWindow.showAtLocation(
            this, Gravity.NO_GRAVITY, origin[0] + x.toInt(), origin[1] + key.top.toInt() - height)
    }

    @SuppressLint("ClickableViewAccessibility") // KeyAccessibility offers every key as a button
    override fun onTouchEvent(event: MotionEvent): Boolean {
        val index = event.actionIndex
        val id = event.getPointerId(index)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN ->
                tracker.down(id, event.getX(index), event.getY(index))
            MotionEvent.ACTION_MOVE ->
                for (i in 0 until event.pointerCount) tracker.move(event.getPointerId(i), event.getX(i), event.getY(i))
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP ->
                tracker.up(id, event.getX(index), event.getY(index))
            MotionEvent.ACTION_CANCEL -> tracker.cancelAll()
        }
        return true
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        requestApplyInsets() // not automatic for a view added to a window that is already showing
    }

    override fun onDetachedFromWindow() {
        cancelTouches()
        hidePreviewNow()
        super.onDetachedFromWindow()
    }

    private companion object {
        const val ROW_DP = 54
        const val GAP_DP = 3
        const val ACCESSIBILITY_POINTER = -1 // real fingers start at 0
        const val STRIP_LINGER_MS = 500L
        const val PREVIEW_LINGER_MS = 70L
    }
}
