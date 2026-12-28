package dev.lightboard.keyboard

data class PlacedKey(val key: Key, val left: Float, val top: Float, val right: Float, val bottom: Float)

/** Key positions for a view of [width] x [height] pixels. Short rows are centred. */
class KeyboardGeometry(val layout: KeyboardLayout, val width: Float, val height: Float) {
    private val rowHeight = height / layout.rows.size

    /** Width of one letter key. */
    val unit = width / layout.rows.maxOf { row -> row.map { it.width }.sum() }

    private val rows: List<List<PlacedKey>> = run {
        layout.rows.mapIndexed { index, row ->
            var x = (width - row.map { it.width }.sum() * unit) / 2
            row.map { key ->
                val left = x
                x += key.width * unit
                PlacedKey(key, left, index * rowHeight, x, (index + 1) * rowHeight)
            }
        }
    }

    val keys: List<PlacedKey> = rows.flatten()

    /** Never misses: gaps, margins and out-of-bounds touches go to the closest key. */
    fun keyAt(x: Float, y: Float): PlacedKey {
        val row = rows[(y / rowHeight).toInt().coerceIn(0, rows.lastIndex)]
        return row.minBy { maxOf(it.left - x, x - it.right, 0f) }
    }
}
