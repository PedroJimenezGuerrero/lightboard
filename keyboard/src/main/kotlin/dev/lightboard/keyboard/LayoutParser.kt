package dev.lightboard.keyboard

/**
 * Layout files: one row per line, keys separated by spaces. Special keys go in braces with an
 * optional width, such as {space} or {delete:1}. A lone brace is the character. No comments,
 * because # is a key. Popup files: the key followed by its options.
 */
object LayoutParser {
    private val special = mapOf(
        "shift" to (KeyAction.Shift to 1.5f),
        "delete" to (KeyAction.Delete to 1.5f),
        "enter" to (KeyAction.Enter to 1.5f),
        "space" to (KeyAction.Space to 4f),
        "language" to (KeyAction.NextLanguage to 1f),
        "symbols" to (KeyAction.SwitchPage(Page.SYMBOLS) to 1.5f),
        "symbols_shift" to (KeyAction.SwitchPage(Page.SYMBOLS_SHIFT) to 1.5f),
        "letters" to (KeyAction.SwitchPage(Page.LETTERS) to 1.5f),
    )

    private fun lines(text: String) =
        text.lineSequence().map { line -> line.split(' ').filter { it.isNotBlank() } }.filter { it.isNotEmpty() }

    fun parsePopups(text: String): Map<String, List<String>> =
        lines(text).associate { it.first() to it.drop(1) }

    fun parse(id: String, text: String, popups: Map<String, List<String>> = emptyMap()): KeyboardLayout =
        KeyboardLayout(id, lines(text).map { row -> row.map { parseKey(it, popups) } }.toList())

    private fun parseKey(token: String, popups: Map<String, List<String>>): Key {
        if (token.length < 3 || !token.startsWith('{') || !token.endsWith('}')) {
            return Key(KeyAction.Text(token), popups = popups[token].orEmpty())
        }
        val parts = token.substring(1, token.length - 1).split(':')
        val (action, width) = requireNotNull(special[parts[0]]) { "Unknown key $token" }
        return Key(action, parts.getOrNull(1)?.toFloat() ?: width)
    }
}
