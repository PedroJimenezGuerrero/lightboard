package dev.lightboard.keyboard

data class KeyboardTheme(
    val background: Int,
    val key: Int,
    val specialKey: Int,
    val pressedKey: Int,
    val accent: Int,
    val text: Int,
    val hint: Int,
    val onAccent: Int,
    val borders: Boolean = true,
) {
    companion object {
        private fun rgb(hex: Long) = (0xFF000000 or hex).toInt()

        val LIGHT = KeyboardTheme(
            rgb(0xECEFF4), rgb(0xFFFFFF), rgb(0xD3DAE4), rgb(0xBCC6D4),
            rgb(0x2F5DA8), rgb(0x1B1D21), rgb(0x5F6672), rgb(0xFFFFFF))
        val DARK = KeyboardTheme(
            rgb(0x1C1E22), rgb(0x34373D), rgb(0x272A2F), rgb(0x4A4E56),
            rgb(0xA9C5F7), rgb(0xE6E8EC), rgb(0xA4AAB5), rgb(0x0D2E63))
    }
}
