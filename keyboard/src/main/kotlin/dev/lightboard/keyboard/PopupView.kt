package dev.lightboard.keyboard

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.View

/** The row of long-press options. Touches stay on the keyboard; this only draws. */
@SuppressLint("ViewConstructor")
internal class PopupView(context: Context) : View(context) {
    private val density = resources.displayMetrics.density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = 22 * density
    }
    private val rect = RectF()
    private var labels = emptyList<String>()
    private var selected = 0
    private var mirrored = false
    private var theme = KeyboardTheme.LIGHT

    fun widestLabel(labels: List<String>): Float = labels.maxOf(paint::measureText)

    fun show(labels: List<String>, selected: Int, mirrored: Boolean, theme: KeyboardTheme) {
        this.labels = labels
        this.selected = selected
        this.mirrored = mirrored
        this.theme = theme
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val radius = 8 * density
        rect.set(0f, 0f, width.toFloat(), height.toFloat())
        paint.color = theme.specialKey
        canvas.drawRoundRect(rect, radius, radius, paint)
        val item = width.toFloat() / labels.size.coerceAtLeast(1)
        labels.forEachIndexed { index, label ->
            val left = (if (mirrored) labels.lastIndex - index else index) * item
            if (index == selected) {
                rect.set(left, 0f, left + item, height.toFloat())
                paint.color = theme.accent
                canvas.drawRoundRect(rect, radius, radius, paint)
            }
            paint.color = if (index == selected) theme.onAccent else theme.text
            canvas.drawText(label, left + item / 2, height / 2f - (paint.ascent() + paint.descent()) / 2, paint)
        }
    }
}
