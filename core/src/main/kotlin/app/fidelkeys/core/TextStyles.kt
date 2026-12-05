package app.fidelkeys.core

/** English "fonts": Unicode lookalike alphabets (𝗕𝗼𝗹𝗱, 𝘐𝘵𝘢𝘭𝘪𝘤, 𝓢𝓬𝓻𝓲𝓹𝓽 ...). They are real characters, so they work in any app. Letters only. */
object TextStyles {
    private class S(val name: String, val upper: Int, val lower: Int)
    private val styles = listOf(
        S("Normal", 0, 0), S("Bold", 0x1D5D4, 0x1D5EE), S("Italic", 0x1D608, 0x1D622), S("Bold Italic", 0x1D63C, 0x1D656),
        S("Serif Bold", 0x1D400, 0x1D41A), S("Script", 0x1D4D0, 0x1D4EA), S("Gothic", 0x1D56C, 0x1D586),
        S("Mono", 0x1D670, 0x1D68A), S("Circled", 0x24B6, 0x24D0), S("Wide", 0xFF21, 0xFF41),
    )
    val names: List<String> get() = styles.map { it.name }

    fun apply(style: Int, text: String): String {
        val s = styles.getOrNull(style) ?: return text
        if (style == 0) return text
        val sb = StringBuilder()
        for (ch in text) when (ch) {
            in 'A'..'Z' -> sb.appendCodePoint(s.upper + (ch - 'A'))
            in 'a'..'z' -> sb.appendCodePoint(s.lower + (ch - 'a'))
            else -> sb.append(ch)
        }
        return sb.toString()
    }
}
