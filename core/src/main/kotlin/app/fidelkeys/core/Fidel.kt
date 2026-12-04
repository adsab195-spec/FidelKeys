package app.fidelkeys.core

/**
 * Ethiopic (Ge'ez) script helpers. Pure Kotlin, no Android dependencies.
 *
 * Unicode lays out most fidel as rows of 8 consecutive code points:
 *   base+0 ä, +1 u, +2 i, +3 a, +4 e, +5 ə, +6 o, +7 wa-form
 * e.g. ለ(U+1208) ሉ ሊ ላ ሌ ል ሎ ሏ(U+120F)
 * So the vowel mapping is arithmetic, no table needed.
 */
object Fidel {
    val ORDER_NAMES = listOf("ä", "u", "i", "a", "e", "ə", "o", "wa")

    private const val BLOCK_START = 0x1200
    private const val BLOCK_END = 0x1357

    fun isRegularBase(c: Char): Boolean =
        c.code in BLOCK_START..BLOCK_END && (c.code - BLOCK_START) % 8 == 0

    /** The 8 forms of a base consonant (first order first). */
    fun forms(base: Char): List<Char> {
        if (!isRegularBase(base)) return listOf(base)
        // For ቀ ከ ገ ኀ the 8th grid cell (ቇ ኯ ጏ ኏) is a rarely used form; show the labialized "a" instead (ቋ ኳ ጓ ኋ).
        val lab = LABIOVELARS[base]
        // Skip unassigned cells (e.g. U+12BF after ኸ): they would show as an empty box.
        return List(8) { i -> if (i == 7 && lab != null) lab[2] else (base.code + i).toChar() }
            .filter { Character.isDefined(it) && it.code != 0x12BF }
    }

    /** Labiovelar series (qʷ, kʷ, gʷ, ḥʷ) live outside the regular 8-grid: ä i a e ə. */
    private val LABIOVELARS: Map<Char, List<Char>> = mapOf(
        '\u1240' to listOf('\u1248', '\u124A', '\u124B', '\u124C', '\u124D'), // ቀ -> ቈ ቊ ቋ ቌ ቍ
        '\u12A8' to listOf('\u12B0', '\u12B2', '\u12B3', '\u12B4', '\u12B5'), // ከ -> ኰ ኲ ኳ ኴ ኵ
        '\u1308' to listOf('\u1310', '\u1312', '\u1313', '\u1314', '\u1315'), // ገ -> ጐ ጒ ጓ ጔ ጕ
        '\u1280' to listOf('\u1288', '\u128A', '\u128B', '\u128C', '\u128D'), // ኀ -> ኈ ኊ ኋ ኌ ኍ
    )

    fun labiovelarForms(base: Char): List<Char> = LABIOVELARS[base] ?: emptyList()
    fun hasLabiovelars(base: Char): Boolean = base in LABIOVELARS

    // ---- Phonetic tolerance -------------------------------------------------
    // Amharic has homophone letters (ሀ/ሐ/ኀ/ኸ, ሰ/ሠ, አ/ዐ, ጸ/ፀ) that people mix up constantly, and older texts write
    // ኾነ/ኹሉ where modern text writes ሆነ/ሁሉ. Labialized ቈ ኰ ጐ ኈ are routinely typed as ቆ ኮ ጎ ኆ (see the Girma Getahun
    // homonym list: መንጎል ~ መንጐል, ሓያ ~ ኻያ). Dictionary lookup uses folded keys so any spelling finds the right word.

    /** Returns [s] itself (no allocation) when nothing folds, which is the common case for dictionary words. */
    fun homophoneKey(s: String): String {
        var out: CharArray? = null
        for (i in s.indices) {
            val f = fold(s[i])
            if (f != s[i]) { if (out == null) out = s.toCharArray(); out[i] = f }
        }
        return if (out == null) s else String(out)
    }

    /** Also ignores the vowel order: typing ሱላ still finds ሰላም (lowest-ranked tier). */
    fun skeletonKey(s: String): String {
        val out = CharArray(s.length)
        for (i in s.indices) out[i] = firstOrder(fold(s[i]))
        return String(out)
    }

    private fun fold(c: Char): Char {
        var code = c.code
        if (code < BLOCK_START || code > BLOCK_END) return c
        code = when (code) {          // labialized first orders -> plain 6th order (ቈ->ቆ ኰ->ኮ ጐ->ጎ ኈ->ኆ)
            0x1248 -> 0x1246
            0x12B0 -> 0x12AE
            0x1310 -> 0x130E
            0x1288 -> 0x1286
            else -> code
        }
        val i = code - BLOCK_START
        val group = i / 8
        val order = i % 8
        val g = when (group) {
            2, 16, 23 -> 0   // ሐ ኀ ኸ -> ሀ
            4 -> 6           // ሠ -> ሰ
            26 -> 20         // ዐ -> አ
            40 -> 39         // ፀ -> ጸ
            else -> group
        }
        return (BLOCK_START + g * 8 + order).toChar()
    }

    private fun firstOrder(c: Char): Char {
        val code = c.code
        if (code < BLOCK_START || code > BLOCK_END) return c
        return (BLOCK_START + (code - BLOCK_START) / 8 * 8).toChar()
    }

    // ---- Punctuation --------------------------------------------------------
    val PUNCTUATION: List<Char> = (0x1361..0x1368).map { it.toChar() } // ፡ ። ፣ ፤ ፥ ፦ ፧ ፨
}

/** Ethiopic numerals (፩ ፪ ... ፲ ፳ ... ፻ ፼). They are not positional, so conversion is rule based. */
object EthiopicNumerals {
    private const val ONES = 0x1369
    private const val TENS = 0x1372
    private const val HUNDRED = 0x137B
    private const val TEN_THOUSAND = 0x137C

    fun digit(d: Int): Char = (ONES + d - 1).toChar() // d in 1..9

    /** Supports 1..999,999. Anything else is returned unchanged as Western digits. */
    fun fromInt(n: Int): String {
        if (n <= 0 || n >= 1_000_000) return n.toString()
        val groups = ArrayList<Int>()
        var rest = n
        while (rest > 0) { groups += rest % 100; rest /= 100 }
        val sb = StringBuilder()
        for (gi in groups.indices.reversed()) {
            val v = groups[gi]
            if (v == 0) continue
            val leading = gi == groups.lastIndex
            if (!(v == 1 && gi > 0 && leading)) sb.append(pair(v)) // ፻ not ፩፻, ፼ not ፩፼
            if (gi > 0) sb.append((if (gi % 2 == 1) HUNDRED else TEN_THOUSAND).toChar())
        }
        return sb.toString()
    }

    private fun pair(v: Int): String {
        val t = v / 10
        val o = v % 10
        return buildString {
            if (t > 0) append((TENS + t - 1).toChar())
            if (o > 0) append((ONES + o - 1).toChar())
        }
    }
}
