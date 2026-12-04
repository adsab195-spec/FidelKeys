package app.fidelkeys.core

enum class Layer { AMHARIC, ENGLISH, SYMBOLS, EMOJI, CLIPBOARD }
enum class ShiftState { OFF, ONCE, LOCKED }
enum class KeyKind { LETTER, FUNCTION, ACCENT, SPACE, SPACER }

sealed interface KeyAction {
    /** A fidel base consonant. Commits the 1st order and opens the vowel strip. */
    data class Syllable(val base: Char) : KeyAction
    data class Text(val text: String) : KeyAction
    data class ToLayer(val layer: Layer) : KeyAction
    data object Backspace : KeyAction
    data object Space : KeyAction
    data object Enter : KeyAction
    data object Shift : KeyAction
    data object ToggleLanguage : KeyAction
    data object ToggleSymbolPage : KeyAction
    data object ToggleDigits : KeyAction
    data object ConvertNumeral : KeyAction
    data object BackToLetters : KeyAction
    data object None : KeyAction
}

data class KeyDef(
    val action: KeyAction,
    val label: String,
    val weight: Float = 1f,
    val kind: KeyKind = KeyKind.LETTER,
    val longPressAction: KeyAction? = null,
    val hint: String? = null,
    val id: String = label,
)

data class KeyboardState(
    val layer: Layer = Layer.AMHARIC,
    /** Last letter layout; target of the "back to letters" key and source of the prediction language. */
    val letterLayer: Layer = Layer.AMHARIC,
    val shift: ShiftState = ShiftState.OFF,
    val symbolPage: Int = 0,
    val ethiopicDigits: Boolean = false,
    val pendingBase: Char? = null,
    val showLabiovelars: Boolean = false,
    /** True once a form was picked from the strip: the strip stays open and further picks are appended. */
    val stripSticky: Boolean = false,
    val suggestions: List<String> = emptyList(),
) {
    val language: Lang get() = if (letterLayer == Layer.ENGLISH) Lang.EN else Lang.AM
    val vowelForms: List<Char>
        get() = pendingBase?.let { if (showLabiovelars) Fidel.labiovelarForms(it) else Fidel.forms(it) } ?: emptyList()
}

fun KeyDef.labelFor(s: KeyboardState): String {
    val single = label.length == 1 && action is KeyAction.Text
    return when {
        single && s.ethiopicDigits && label[0] in '1'..'9' -> EthiopicNumerals.digit(label[0] - '0').toString()
        single && s.layer == Layer.ENGLISH && s.shift != ShiftState.OFF && label[0].isLetter() -> label.uppercase()
        action is KeyAction.Shift -> if (s.shift == ShiftState.LOCKED) "⇪" else "⇧"
        else -> label
    }
}

/** All layouts are built once at class-load time: zero allocation per keystroke. */
object Layouts {
    private fun syl(cp: Int, alt: Int? = null) = KeyDef(
        action = KeyAction.Syllable(cp.toChar()),
        label = cp.toChar().toString(),
        id = "s$cp",
        longPressAction = alt?.let { KeyAction.Syllable(it.toChar()) },
        // Corner hint = what a long press offers first: the homophone, else the labialized form (ቀ -> ቈ, ከ -> ኰ).
        // No corner hint: the extra forms stay available on long press, keeping the keys clean.
    )

    private fun txt(s: String, weight: Float = 1f, kind: KeyKind = KeyKind.LETTER, id: String = "t$s") =
        KeyDef(KeyAction.Text(s), s, weight, kind, id = id)

    private fun en(c: String, digit: String?) = KeyDef(
        KeyAction.Text(c), c, id = "e$c",
        longPressAction = digit?.let { KeyAction.Text(it) }, hint = digit,
    )

    private fun fn(id: String, label: String, action: KeyAction, weight: Float = 1f, kind: KeyKind = KeyKind.FUNCTION) =
        KeyDef(action, label, weight, kind, id = id)

    private fun spacer(id: String, w: Float) = KeyDef(KeyAction.None, "", w, KeyKind.SPACER, id = id)

    private val backspace = fn("bksp", "⌫", KeyAction.Backspace)
    private val enter = fn("enter", "↵", KeyAction.Enter, 1.3f, KeyKind.ACCENT)

    /** Strip shown above the Amharic grid when no fidel is pending (like the reference screenshot). */
    val amharicPunctuation: List<KeyDef> =
        Fidel.PUNCTUATION.map { txt(it.toString()) } + txt("?")

    /** Extra symbols for the symbols layer (the ones not on its two pages). */
    val extraSymbols: List<KeyDef> = "%~^|\\€£¥•".map { txt(it.toString()) }

    /** Compact 1-0 row shown above the letters (long-press still offers fractions / superscripts). */
    val numberRow: List<KeyDef> = "1234567890".map { txt(it.toString(), id = "n$it") }

    val amharic: List<List<KeyDef>> = listOf(
        listOf(0x1200 to 0x1280, 0x1208 to null, 0x1210 to null, 0x1218 to null, 0x1220 to null, 0x1228 to null,
            0x1230 to null, 0x1238 to null, 0x1240 to null, 0x1260 to null, 0x1268 to null).map { syl(it.first, it.second) },
        listOf(0x1270 to null, 0x1278 to null, 0x12E8 to null, 0x1290 to null, 0x1298 to null, 0x12A0 to 0x12D0,
            0x12A8 to null, 0x12B8 to null, 0x12C8 to null, 0x12D8 to null, 0x12E0 to null).map { syl(it.first, it.second) },
        // One function-styled punctuation key: tap = ።, long press = ፣ ፤ ፡ ...
        listOf(fn("punct", "።", KeyAction.Text("።"), 1.2f)) +
        listOf(0x12F0 to 0x12F8, 0x1300 to null, 0x1308 to 0x1318, 0x1320 to null, 0x1328 to null, 0x1330 to null,
            0x1338 to 0x1340, 0x1348 to null, 0x1350 to null).map { syl(it.first, it.second) } +
            fn("bksp", "⌫", KeyAction.Backspace, 1.3f),
        listOf(
            fn("sym", "?12", KeyAction.ToLayer(Layer.SYMBOLS), 1.2f),
            fn("lang", "EN", KeyAction.ToggleLanguage, 1.0f),
            // homophone letters are real keys too, so nobody has to long-press for them
            syl(0x1340),
            KeyDef(KeyAction.Space, "አማርኛ", 4.4f, KeyKind.SPACE, id = "space"),
            syl(0x12D0), syl(0x1280),
            enter,
        ),
    )

    val english: List<List<KeyDef>> = listOf(
        "qwertyuiop".map { en(it.toString(), null) },
        listOf(spacer("l1", 0.5f)) + "asdfghjkl".map { en(it.toString(), null) } + spacer("r1", 0.5f),
        listOf(fn("shift", "⇧", KeyAction.Shift, 1.5f)) + "zxcvbnm".map { en(it.toString(), null) } +
            fn("bksp", "⌫", KeyAction.Backspace, 1.5f),
        listOf(
            // Symmetric: 3.2 of weight on each side of the space bar, so its label sits exactly in the middle
            // of the screen (above the system home button).
            fn("sym", "?12", KeyAction.ToLayer(Layer.SYMBOLS), 1.2f),
            fn("lang", "ሀለ", KeyAction.ToggleLanguage, 1f),
            txt(","),
            KeyDef(KeyAction.Space, "English", 3.6f, KeyKind.SPACE, id = "space"),
            txt("."),
            fn("enter", "↵", KeyAction.Enter, 2.2f, KeyKind.ACCENT),
        ),
    )

    private val digitCols = listOf(
        listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"),
    )

    private fun symbolPage(left: List<List<String>>, toggleLabel: String): List<List<KeyDef>> {
        val right = listOf(txt("?"), txt("!"), backspace)
        return (0 until 3).map { r ->
            val l = left[r].map { if (it == "§") fn("symPage", toggleLabel, KeyAction.ToggleSymbolPage) else txt(it) }
            l + digitCols[r].map { txt(it) } + right[r]
        } + listOf(
            listOf(
                fn("abc", "ሀለ", KeyAction.BackToLetters),
                txt("\""),
                KeyDef(KeyAction.Space, "", 3f, KeyKind.SPACE, id = "space"),
                txt(","), txt("0"), txt("."),
                fn("enter", "↵", KeyAction.Enter, 1f, KeyKind.ACCENT),
            )
        )
    }

    /** Two pages: punctuation block on the left, numpad on the right (like the reference). */
    val symbols: List<List<List<KeyDef>>> = listOf(
        symbolPage(
            listOf(
                listOf("#", "(", ")", "-", "_"),
                listOf("@", "&", "$", "=", "+"),
                listOf("§", "'", ";", ":", "/"),
            ), "=<"
        ),
        symbolPage(
            listOf(
                listOf("~", "`", "|", "^", "\\"),
                listOf("<", ">", "{", "}", "["),
                listOf("§", "]", "€", "£", "*"),
            ), "#("
        ),
    )
}
