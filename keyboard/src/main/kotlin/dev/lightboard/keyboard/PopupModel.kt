package dev.lightboard.keyboard

/** Long-press options laid out from [anchorX] to the right, or to the left when [mirrored]. */
class PopupModel(val options: List<String>, val anchorX: Float, val itemWidth: Float, val mirrored: Boolean) {
    fun indexAt(x: Float): Int {
        val distance = if (mirrored) anchorX - x else x - anchorX
        return (distance / itemWidth).toInt().coerceIn(0, options.lastIndex)
    }
}
