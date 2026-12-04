package app.fidelkeys.core

/** One option in the press-and-hold popup. */
data class Alt(val label: String, val action: KeyAction)

/**
 * What a key offers when the user presses and holds it. The first entry is the default (committed if the finger is
 * released without sliding). Pure Kotlin so it is unit-testable.
 */
object Alternates {
    private const val MAX = 7

    private fun words(s: String) = s.split(' ')

    private val EN_ACCENTS: Map<String, List<String>> = mapOf(
        "a" to "à á â ä ã å ā", "e" to "è é ê ë ē ę", "i" to "ì í î ï ī", "o" to "ò ó ô ö õ ø œ",
        "u" to "ù ú û ü ū", "c" to "ç ć č", "n" to "ñ ń", "s" to "ß š ś", "y" to "ý ÿ", "z" to "ž ź ż",
        "l" to "ł", "d" to "ð", "g" to "ğ",
    ).mapValues { words(it.value) }

    /** Domain endings offered only when the held "." key is in a browser address bar / URL field. */
    private val DOMAINS = words(".com .org .net .edu .gov .io")

    private val PUNCT: Map<String, List<String>> = mapOf(
        "," to "; : ' \" ፣ ፤", "." to "… ።", "፣" to "፤ ፥ ፦ ፧ ፨ ፡", "።" to "፣ ፤ ፡ ! ? …",
        "?" to "¿ ፧ ‽", "!" to "¡ ‼", "-" to "– — • _", "_" to "-", "'" to "‘ ’ ‚ ′", "\"" to "“ ” „ « »",
        "$" to "€ £ ¥ ¢ ₿", "=" to "≠ ≈ ≤ ≥", "+" to "± × ÷", "/" to "\\ | ÷", "(" to "[ { <", ")" to "] } >",
        "@" to "© ® ™", "&" to "§ ¶", "#" to "№ %", ":" to "; ፦", ";" to ": ፤", "*" to "† ‡ ★",
        "1" to "¹ ½ ⅓ ¼", "2" to "² ⅔", "3" to "³ ¾", "4" to "⁴", "0" to "° ∅ ⁰",
    ).mapValues { words(it.value) }

    /** Homophone / related letters that people reach for constantly. */
    private val AM_RELATED: Map<Char, String> = mapOf(
        'ሀ' to "ኀ ሐ", // ሀ -> ኀ ሐ
        'ሐ' to "ሀ ኀ", // ሐ -> ሀ ኀ
        'ሠ' to "ሰ",        // ሠ -> ሰ
        'ሰ' to "ሠ",        // ሰ -> ሠ
        'አ' to "ዐ",        // አ -> ዐ
        'ጸ' to "ፀ",        // ጸ -> ፀ
        'ደ' to "ዸ",        // ደ -> ዸ
        'ገ' to "ጘ",        // ገ -> ጘ
    )

    fun forKey(def: KeyDef, upper: Boolean = false, urlField: Boolean = false): List<Alt> {
        val out = ArrayList<Alt>()
        def.longPressAction?.let { out += Alt(labelOf(it), it) } // existing digit / syllable shortcut stays first

        when (val a = def.action) {
            is KeyAction.Syllable -> {
                AM_RELATED[a.base]?.let { s -> words(s).forEach { out += Alt(it, KeyAction.Syllable(it[0])) } }
                Fidel.labiovelarForms(a.base).forEach { out += Alt(it.toString(), KeyAction.Text(it.toString())) }
            }
            is KeyAction.Text -> {
                val key = a.text
                if (urlField && key == ".") return DOMAINS.map { Alt(it, KeyAction.Text(it)) }
                EN_ACCENTS[key.lowercase()]?.forEach { v ->
                    val shown = if (upper) v.uppercase().takeIf { it.length == v.length } ?: v else v
                    out += Alt(shown, KeyAction.Text(shown))
                }
                PUNCT[key]?.forEach { out += Alt(it, KeyAction.Text(it)) }
            }
            else -> {}
        }
        return out.distinctBy { it.label }.filter { it.label != def.label }.take(MAX)
    }

    private fun labelOf(a: KeyAction): String = when (a) {
        is KeyAction.Text -> a.text
        is KeyAction.Syllable -> a.base.toString()
        else -> ""
    }
}
