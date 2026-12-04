package app.fidelkeys.core

/**
 * Phonetic Latin -> Amharic ("dehina negn" -> "ደህና ነኝ").
 *
 * Step 1: [transliterate] turns Latin letters into fidel with a simple deterministic scheme.
 * Step 2: [candidates] looks that spelling up in the Amharic dictionary. The dictionary lookup already tolerates
 * homophones and wrong vowel orders (skeleton tier), so loose spellings like "dehina" still find ደህና.
 * Bigram context (the previous word) is passed through, so the likelier word in context ranks first.
 */
object Phonetic {
    // consonant -> base code point (first order, "ä")
    private val C: Map<String, Int> = mapOf(
        "h" to 0x1200, "l" to 0x1208, "m" to 0x1218, "r" to 0x1228, "s" to 0x1230, "sh" to 0x1238,
        "q" to 0x1240, "b" to 0x1260, "v" to 0x1268, "t" to 0x1270, "ch" to 0x1278, "n" to 0x1290,
        "ny" to 0x1298, "gn" to 0x1298, "k" to 0x12A8, "kh" to 0x12B8, "w" to 0x12C8, "z" to 0x12D8, "zh" to 0x12E0,
        "y" to 0x12E8, "d" to 0x12F0, "j" to 0x1300, "g" to 0x1308, "f" to 0x1348, "p" to 0x1350,
        "ts" to 0x1338, "x" to 0x1238, "c" to 0x1278,
    )
    private const val GLOTTAL = 0x12A0 // አ

    /** Ejective / alternate twins, swapped one at a time when searching (ተ~ጠ, ቸ~ጨ, ፐ~ጰ, ሰ~ጸ). */
    private val ALTS: Map<Int, List<Int>> = mapOf(
        0x1200 to listOf(0x1210, 0x1280),   // ሀ ~ ሐ ~ ኀ  (the dictionary decides; ሀ is the default)
        0x1230 to listOf(0x1220, 0x1338),   // ሰ ~ ሠ, ጸ
        0x12A0 to listOf(0x12D0),           // አ ~ ዐ
        0x12A8 to listOf(0x12B8), 0x12D8 to listOf(0x12E0), // ከ ~ ኸ, ዘ ~ ዠ
        0x12B8 to listOf(0x12A8), 0x12E0 to listOf(0x12D8),
        0x1270 to listOf(0x1320), 0x1278 to listOf(0x1328), 0x1350 to listOf(0x1330),
        0x1320 to listOf(0x1270), 0x1328 to listOf(0x1278), 0x1330 to listOf(0x1350), 0x1338 to listOf(0x1230, 0x1340),
    )

    /** Apostrophe after a consonant picks its "special" twin: t' p' k' z' ch' s' h' = ጠ ጰ ኸ ዠ ጨ ጸ ሐ. */
    private val APOS: Map<String, Int> = mapOf(
        "t" to 0x1320, "p" to 0x1330, "k" to 0x12B8, "z" to 0x12E0, "ch" to 0x1328, "s" to 0x1338, "h" to 0x1210,
    )

    /** Double the letter for its strong twin: tt pp kk zz cc ss = ጠ ጰ ኸ ዠ ጨ ጸ (no apostrophe or Shift needed). */
    private val DOUBLE: Map<Char, Int> = mapOf(
        't' to 0x1320, 'p' to 0x1330, 'k' to 0x12B8, 'z' to 0x12E0, 'c' to 0x1328, 's' to 0x1338,
    )

    private fun isVowel(c: Char) = c.lowercaseChar() in "aeiou"

    private class Tok(val base: Int, val order: Int)

    /**
     * The spelling rules (case matters):
     *   hA hu hi ha he h ho  ->  ሀ ሁ ሂ ሃ ሄ ህ ሆ      (bare consonant = 6th order)
     *   first order: "hA" for the ሀ family, capital "E" for every other letter (kE = ከ, sE = ሰ)
     *   ሀ / ሐ / ኀ are all spelled "h": ሀ is the default, the dictionary picks the right one
     *   kua mua sua rua xua chua Chua  ->  ኳ ሟ ሷ ሯ ሿ ቿ ጯ   (consonant + "ua" = labialized / 8th form)
     *   ch = ቸ, Ch = ጨ, x = ሸ, and capital T S P (inside a word) = ጠ ጸ ጰ.
     * A capital first letter is just auto-capitalization, so it counts as lowercase (except "Ch").
     * [eAsFirst]: read a lowercase "e" as first order (dehina -> ደ…), the way most people actually type it.
     */
    private fun tokenize(latin: String, eAsFirst: Boolean = false, doubling: Boolean = true): List<Tok> {
        val s = latin.filter { it in 'a'..'z' || it in 'A'..'Z' || it == '\'' }
        val out = ArrayList<Tok>()
        var i = 0
        while (i < s.length) {
            val c = s[i]
            if (c == '\'') { i++; continue }
            if (isVowel(c)) { // vowel with no consonant: glottal stop carrier
                val (o, n) = vowel(s, i, initial = out.isEmpty(), eAsFirst)
                out += Tok(GLOTTAL, o); i += n; continue
            }
            val lc = c.lowercaseChar()
            val lower = if (i + 1 < s.length) "" + lc + s[i + 1].lowercaseChar() else ""
            var key = if (lower in C) lower else lc.toString()
            val b0 = C[key]
            if (b0 == null) { i++; continue }
            var base: Int = b0
            if (c.isUpperCase()) {
                if (key == "ch") base = 0x1328 // Ch = ጨ (even at the start of a word)
                else if (i > 0) base = when (key) { "t" -> 0x1320; "s" -> 0x1338; "p" -> 0x1330; "k" -> 0x12B8; "z" -> 0x12E0; else -> base }
            }
            i += key.length
            if (doubling && key.length == 1 && lc in DOUBLE && i < s.length && s[i].lowercaseChar() == lc) {
                base = DOUBLE[lc] ?: base; i++ // tt -> ጠ
            }
            if (i < s.length && s[i] == '\'') { base = APOS[key] ?: base; i++ }
            if (i < s.length && isVowel(s[i])) {
                val (o, n) = vowel(s, i, initial = false, eAsFirst, prevH = key == "h")
                out += Tok(base, o); i += n
            } else out += Tok(base, 5) // bare consonant -> sixth order (ህ ን ም)
        }
        return out
    }

    /** (order, chars consumed). Orders: 0 ä, 1 u, 2 i, 3 a, 4 e, 5 ə, 6 o, 7 labialized (wa). */
    private fun vowel(s: String, i: Int, initial: Boolean, eAsFirst: Boolean, prevH: Boolean = false): Pair<Int, Int> {
        val c = s[i]
        val lc = c.lowercaseChar()
        val dbl = i + 1 < s.length && s[i + 1].lowercaseChar() == lc
        if (!initial && c == 'E') return 0 to 1
        if (!initial && c == 'A' && prevH) return 0 to 1
        if (lc == 'u' && i + 1 < s.length && s[i + 1] == 'a') return 7 to 2
        return when (lc) {
            'a' -> if (dbl) 3 to 2 else if (initial) 0 to 1 else 3 to 1
            'e' -> if (dbl) 2 to 2 else if (initial) 5 to 1 else if (eAsFirst) 0 to 1 else 4 to 1
            'i' -> 2 to 1
            'o' -> if (dbl) 1 to 2 else 6 to 1
            else -> 1 to 1 // u
        }
    }

    private fun render(t: List<Tok>, swapAt: Int = -1, swapTo: Int = 0): String {
        val sb = StringBuilder()
        t.forEachIndexed { i, k ->
            val base = if (i == swapAt) swapTo else k.base
            if (k.order == 7) {
                // 8th form comes from Fidel.forms (ኳ for ከ, ሟ for መ ...); fall back to the a-order if the family has none
                sb.append(Fidel.forms(base.toChar()).getOrNull(7) ?: (base + 3).toChar())
            } else sb.append((base + k.order).toChar())
        }
        return sb.toString()
    }

    /** Deterministic transliteration (best guess, no dictionary). Empty if [latin] has no usable letters. */
    fun transliterate(latin: String): String {
        val t = tokenize(latin)
        // Colloquial "-gn" ending (negn -> ነኝ) is handled by the "gn" digraph; the last bare consonant stays sixth order.
        return render(t)
    }

    fun isLatinWord(w: String) =
        w.any { it in 'a'..'z' || it in 'A'..'Z' } && w.all { it in 'a'..'z' || it in 'A'..'Z' || it == '\'' }

    /**
     * Ranked Amharic candidates for a typed Latin [word]. Dictionary words first (frequency + bigram context via
     * [Predictor]), then the plain transliteration as a last resort so something is always offered.
     */
    fun candidates(predictor: Predictor, word: String, prev: String = "", limit: Int = 6): List<String> {
        val t = tokenize(word)
        if (t.isEmpty()) return emptyList()
        val primary = render(t)
        val te = tokenize(word, eAsFirst = true)
        val loose = render(te)
        val out = LinkedHashSet<String>()
        // the spelling rules first, then "e as first order", then one-consonant ejective swaps
        // a doubled letter may also be a genuine double consonant, so those readings come after the special letters
        val plain = render(tokenize(word, doubling = false))
        val plainLoose = render(tokenize(word, eAsFirst = true, doubling = false))
        val variants = (listOf(primary, loose, plain, plainLoose) + t.indices.flatMap { i -> ALTS[t[i].base].orEmpty().map { render(t, i, it) } }).distinct()
        for (v in variants) {
            for (w in predictor.suggest(Lang.AM, v, prev, limit)) out += w
            if (out.size >= limit) break
        }
        // An exact dictionary hit always wins over looser matches (rule spelling first).
        val list = out.toMutableList()
        val exact = listOf(primary, loose, plain, plainLoose).firstOrNull { predictor.isKnown(Lang.AM, it) }
        if (exact != null) { list.remove(exact); list.add(0, exact) }
        else if (list.isEmpty()) list += primary
        return list.take(limit)
    }
}
