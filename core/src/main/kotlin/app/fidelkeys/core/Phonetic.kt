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
        "ts" to 0x1338, "x" to 0x1238, "c" to 0x1278, "th" to 0x1270, "ph" to 0x1348,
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
            // English-style glide: "tio" / "pia" = ት+ዮ / ፕ+ያ (Ethiopia -> ኢትዮጵያ)
            if (i + 1 < s.length && s[i].lowercaseChar() == 'i' && s[i + 1].lowercaseChar() in "aou" ) {
                out += Tok(base, 5); i++
                val (o, n) = vowel(s, i, initial = false, eAsFirst, prevH = false)
                out += Tok(0x12E8, o); i += n
                continue
            }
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

    // ---- closeness scoring: how far is a dictionary word from what the person actually typed? ----
    private fun groupOf(b: Int): Set<Int> = setOf(b) + (ALTS[b] ?: emptyList()) + ALTS.filter { b in it.value }.keys

    /** Cost of a vowel-order mismatch (candidate order [oa] vs typed order [ob]); some are common, easy slips. */
    private fun orderCost(oa: Int, ob: Int, glottal: Boolean): Double = when {
        oa == ob -> 0.0
        ob == 4 && (oa == 0 || oa == 5) -> 0.4          // typed "e": usually means ä or ə
        (ob == 2 || ob == 1) && oa == 5 -> 1.5          // typed "i" / "u" where the word has a bare consonant
        glottal -> 0.5                                  // initial vowels (አ ኢ እ ኦ) are easily mixed up
        else -> 2.0
    }

    /** Cost of one letter: same letter 0, same family (other twin) 1 + vowel cost, same consonant: vowel cost, different 6. */
    private fun letterCost(a: Char, b: Char): Double {
        if (a == b) return 0.0
        val ca = a.code; val cb = b.code
        if (ca !in 0x1200..0x137F || cb !in 0x1200..0x137F) return 6.0
        val ba = ca - (ca - 0x1200) % 8; val bb = cb - (cb - 0x1200) % 8
        val oa = ca - ba; val ob = cb - bb
        return when {
            ba == bb -> orderCost(oa, ob, ba == 0x12A0)
            bb in groupOf(ba) -> 1.0 + orderCost(oa, ob, false)
            else -> 6.0
        }
    }

    private fun cost(w: String, ref: String): Double {
        var c = 0.0
        for (i in ref.indices) c += if (i < w.length) letterCost(w[i], ref[i]) else 6.0
        return c + 0.7 * maxOf(0, w.length - ref.length) // a longer word is a completion, not what was typed
    }

    /** What the person's own spelling (the rules, literally) is worth next to a dictionary word. */
    private const val LITERAL_COST = 3.0

    /**
     * Ranked Amharic candidates for a typed Latin [word]. Dictionary words are gathered with several spellings, then ranked by how
     * closely they match what was typed (vowels count!), then by the dictionary's own order (frequency + bigram context).
     * A word that is far from the typed spelling loses to the literal transliteration, so `Qattera` gives ቃጤራ, not ቁጥር,
     * while loose spellings like `dehina` still find ደህና.
     */
    fun candidates(predictor: Predictor, word: String, prev: String = "", limit: Int = 6, memory: Map<String, String> = emptyMap()): List<String> {
        val t = tokenize(word)
        if (t.isEmpty()) return emptyList()
        val primary = render(t)
        val loose = render(tokenize(word, eAsFirst = true))
        // a doubled letter may also be a genuine double consonant, so those readings come after the special letters
        val plain = render(tokenize(word, doubling = false))
        val plainLoose = render(tokenize(word, eAsFirst = true, doubling = false))
        val variants = (listOf(primary, loose, plain, plainLoose) +
            t.indices.flatMap { i -> ALTS[t[i].base].orEmpty().map { render(t, i, it) } }).distinct()
        val pool = LinkedHashSet<String>()
        for (v in variants) {
            for (w in predictor.suggest(Lang.AM, v, prev, 8)) pool += w
            if (pool.size >= 60) break
        }
        // closeness to the typed spelling, minus a bonus for common words (so the usual word wins close calls)
        fun score(w: String) = minOf(cost(w, primary), cost(w, loose) + 0.5, cost(w, plain) + 1.0, cost(w, plainLoose) + 1.5) -
            minOf(0.6, 0.06 * Math.log(1.0 + predictor.frequency(Lang.AM, w)))
        val ranked = pool.toMutableList()
        if (primary !in pool) ranked += primary
        val scored = ranked.map { it to (if (it == primary && it !in pool) LITERAL_COST else score(it)) }
        val result = scored.sortedBy { it.second }.map { it.first } // stable: ties keep dictionary order
        // a spelling the person chose before for this exact typing always comes first
        val remembered = memory[word.lowercase()]
        return (if (remembered != null) listOf(remembered) + result.filter { it != remembered } else result).take(limit)
    }
}
