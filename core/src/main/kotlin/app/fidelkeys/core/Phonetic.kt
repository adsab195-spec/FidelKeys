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
        "ts" to 0x1338, "x" to 0x1328, "c" to 0x1278,
    )
    private const val GLOTTAL = 0x12A0 // አ

    /** Swapped to its ejective / alternate twin when searching (ተ~ጠ, ቸ~ጨ, ፐ~ጰ, ሰ~ጸ). */
    private val TWINS = mapOf(0x1270 to 0x1320, 0x1278 to 0x1328, 0x1350 to 0x1330, 0x1230 to 0x1338)

    private fun isVowel(c: Char) = c in "aeiou"

    private class Tok(val base: Int, val order: Int)

    private fun tokenize(latin: String): List<Tok> {
        val s = latin.lowercase().filter { it in 'a'..'z' || it == '\'' }
        val out = ArrayList<Tok>()
        var i = 0
        while (i < s.length) {
            val c = s[i]
            if (c == '\'') { i++; continue }
            if (isVowel(c)) { // vowel with no consonant: glottal stop carrier
                val (o, n) = vowel(s, i, initial = out.isEmpty())
                out += Tok(GLOTTAL, o); i += n; continue
            }
            val two = if (i + 1 < s.length) s.substring(i, i + 2) else ""
            val key = if (two in C) two else c.toString()
            val base = C[key]
            if (base == null) { i++; continue }
            i += key.length
            if (i < s.length && isVowel(s[i])) {
                val (o, n) = vowel(s, i, initial = false)
                out += Tok(base, o); i += n
            } else out += Tok(base, 5) // bare consonant -> sixth order (ህ ን ም)
        }
        return out
    }

    /** (order, chars consumed). Orders: 0 ä, 1 u, 2 i, 3 a, 4 e, 5 ə, 6 o. */
    private fun vowel(s: String, i: Int, initial: Boolean): Pair<Int, Int> {
        val c = s[i]
        val dbl = i + 1 < s.length && s[i + 1] == c
        return when (c) {
            'a' -> if (dbl) 3 to 2 else if (initial) 0 to 1 else 3 to 1 // "a" after a consonant is the a-order (ና)
            'e' -> if (dbl) 2 to 2 else if (initial) 5 to 1 else 0 to 1
            'i' -> 2 to 1
            'o' -> if (dbl) 1 to 2 else 6 to 1
            else -> 1 to 1 // u
        }
    }

    private fun render(t: List<Tok>, swapAt: Int = -1): String {
        val sb = StringBuilder()
        t.forEachIndexed { i, k ->
            val base = if (i == swapAt) TWINS[k.base] ?: k.base else k.base
            val order = k.order
            // ሀ ... ፐ: 8 consecutive code points, so order is plain arithmetic
            sb.append((base + order).toChar())
        }
        return sb.toString()
    }

    /** Deterministic transliteration (best guess, no dictionary). Empty if [latin] has no usable letters. */
    fun transliterate(latin: String): String {
        val t = tokenize(latin)
        // Colloquial "-gn" ending (negn -> ነኝ) is handled by the "gn" digraph; the last bare consonant stays sixth order.
        return render(t)
    }

    fun isLatinWord(w: String) = w.isNotEmpty() && w.all { it in 'a'..'z' || it in 'A'..'Z' }

    /**
     * Ranked Amharic candidates for a typed Latin [word]. Dictionary words first (frequency + bigram context via
     * [Predictor]), then the plain transliteration as a last resort so something is always offered.
     */
    fun candidates(predictor: Predictor, word: String, prev: String = "", limit: Int = 6): List<String> {
        val t = tokenize(word)
        if (t.isEmpty()) return emptyList()
        val primary = render(t)
        val out = LinkedHashSet<String>()
        // exact-ish spelling first, then one-consonant ejective variants
        val variants = listOf(primary) + t.indices.filter { TWINS.containsKey(t[it].base) }.map { render(t, it) }
        for (v in variants) {
            for (w in predictor.suggest(Lang.AM, v, prev, limit)) out += w
            if (out.size >= limit) break
        }
        // An exact dictionary hit for the primary spelling always wins over looser matches.
        val list = out.toMutableList()
        if (predictor.isKnown(Lang.AM, primary)) { list.remove(primary); list.add(0, primary) }
        else if (list.isEmpty()) list += primary
        return list.take(limit)
    }
}
