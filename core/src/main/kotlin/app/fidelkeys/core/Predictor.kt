package app.fidelkeys.core

import kotlin.math.abs

enum class Lang { AM, EN }

/** Persistence hook so the engine stays platform independent. */
interface UserWordStore {
    fun load(): List<String>
    fun save(lines: List<String>)
}

/**
 * Per-language dictionaries (independent models), bigram next-word prediction,
 * learned user words, typo tolerance (English) and homophone tolerance (Amharic).
 *
 * Lookup is a linear scan over entries: fast enough (<2 ms) for ~50k words. For much larger
 * dictionaries swap [LangModel.suggest] for a trie/FST; the public API stays the same.
 */
class Predictor(private val store: UserWordStore? = null) {
    private val models = mapOf(Lang.AM to LangModel(Lang.AM), Lang.EN to LangModel(Lang.EN))
    private var unsaved = 0

    /** Lines: `word [frequency]`. `#` starts a comment. */
    fun loadWords(lang: Lang, lines: Iterable<String>) {
        val m = models.getValue(lang)
        for (line in lines) {
            val p = splitLine(line) ?: continue
            m.add(p[0], p.getOrNull(1)?.toIntOrNull() ?: 1)
        }
    }

    /** Lines: `previous next [count]`. */
    fun loadBigrams(lang: Lang, lines: Iterable<String>) {
        val m = models.getValue(lang)
        for (line in lines) {
            val p = splitLine(line) ?: continue
            if (p.size < 2) continue
            m.bigrams.getOrPut(m.norm(p[0])) { HashMap() }
                .merge(m.norm(p[1]), p.getOrNull(2)?.toIntOrNull() ?: 1, Int::plus)
        }
    }

    fun loadUserData() {
        val lines = store?.load() ?: return
        for (line in lines) {
            val f = line.split('\t')
            val lang = runCatching { Lang.valueOf(f.getOrNull(1) ?: "") }.getOrNull() ?: continue
            val m = models.getValue(lang)
            when (f[0]) {
                "W" -> if (f.size >= 4) {
                    val n = f[3].toIntOrNull() ?: continue
                    m.userWords[f[2]] = n; m.add(f[2], n * BOOST)
                }
                "B" -> if (f.size >= 5) {
                    val n = f[4].toIntOrNull() ?: continue
                    m.userBigrams.getOrPut(f[2]) { HashMap() }[f[3]] = n
                    m.bigrams.getOrPut(f[2]) { HashMap() }.merge(f[3], n * BOOST, Int::plus)
                }
            }
        }
    }

    fun suggest(lang: Lang, prefix: String, prev: String = "", limit: Int = 5): List<String> =
        models.getValue(lang).suggest(prefix, prev, limit)

    fun nextWords(lang: Lang, prev: String, limit: Int = 5): List<String> =
        models.getValue(lang).next(prev, limit)

    /** English only: returns a correction for an unknown word, or null. */
    fun autocorrect(lang: Lang, word: String): String? =
        if (lang == Lang.EN) models.getValue(lang).autocorrect(word) else null

    fun isKnown(lang: Lang, word: String): Boolean = models.getValue(lang).let { it.norm(word) in it.index }

    fun learn(lang: Lang, word: String, prev: String = "") {
        val m = models.getValue(lang)
        val w = m.norm(word)
        if (w.length < 2 || !w.any { it.isLetter() }) return
        m.add(w, BOOST)
        m.userWords.merge(w, 1, Int::plus)
        if (prev.isNotEmpty()) {
            val p = m.norm(prev)
            m.bigrams.getOrPut(p) { HashMap() }.merge(w, BOOST, Int::plus)
            m.userBigrams.getOrPut(p) { HashMap() }.merge(w, 1, Int::plus)
        }
        if (++unsaved >= 20) flush()
    }

    fun flush() {
        val s = store ?: return
        if (unsaved == 0) return
        unsaved = 0
        val out = ArrayList<String>()
        for ((lang, m) in models) {
            m.userWords.forEach { (w, n) -> out += "W\t$lang\t$w\t$n" }
            m.userBigrams.forEach { (p, map) -> map.forEach { (n, c) -> out += "B\t$lang\t$p\t$n\t$c" } }
        }
        s.save(out)
    }

    fun clearUserData() {
        for (m in models.values) {
            m.userWords.forEach { (w, n) -> m.index[w]?.let { it.freq -= n * BOOST } }
            m.userBigrams.forEach { (p, map) ->
                map.forEach { (n, c) ->
                    m.bigrams[p]?.let { b -> b.merge(n, -c * BOOST, Int::plus); if ((b[n] ?: 0) <= 0) b.remove(n) }
                }
            }
            m.entries.removeAll { it.freq <= 0 }
            m.index.keys.retainAll(m.entries.map { it.word }.toSet())
            m.userWords.clear(); m.userBigrams.clear()
        }
        unsaved = 1
        flush()
    }

    private fun splitLine(line: String): List<String>? {
        val t = line.trim()
        if (t.isEmpty() || t.startsWith("#")) return null
        return t.split(' ', '\t').filter { it.isNotEmpty() }
    }

    private class Entry(val word: String, var freq: Int, val k1: String, val k2: String)
    private class Cand(val e: Entry, val tier: Int, val score: Int)

    private class LangModel(val lang: Lang) {
        val entries = ArrayList<Entry>()
        val index = HashMap<String, Entry>()
        val bigrams = HashMap<String, HashMap<String, Int>>()
        val userWords = HashMap<String, Int>()
        val userBigrams = HashMap<String, HashMap<String, Int>>()

        fun norm(w: String) = if (lang == Lang.EN) w.lowercase() else w

        fun add(word: String, freq: Int) {
            val w = norm(word)
            if (w.isEmpty()) return
            val e = index[w]
            if (e != null) { e.freq += freq; return }
            val ne = if (lang == Lang.AM) Entry(w, freq, Fidel.homophoneKey(w), Fidel.skeletonKey(w)) else Entry(w, freq, w, w)
            entries += ne; index[w] = ne
        }

        fun suggest(prefix: String, prev: String, limit: Int): List<String> {
            if (prefix.isEmpty()) return emptyList()
            val p = norm(prefix)
            val k1 = if (lang == Lang.AM) Fidel.homophoneKey(p) else p
            val k2 = if (lang == Lang.AM) Fidel.skeletonKey(p) else p
            val bg = bigrams[norm(prev)]
            val found = ArrayList<Cand>()
            for (e in entries) {
                val tier = when {
                    e.word.startsWith(p) -> 0
                    lang == Lang.AM && e.k1.startsWith(k1) -> 1
                    lang == Lang.AM && e.k2.startsWith(k2) -> 2
                    else -> continue
                }
                found += Cand(e, tier, e.freq + (bg?.get(e.word) ?: 0) * 4)
            }
            found.sortWith(compareBy<Cand> { it.tier }.thenByDescending { it.score })
            val out = LinkedHashSet<String>()
            for (c in found) { if (out.size >= limit) break; out += c.e.word }
            if (out.size < limit && lang == Lang.EN && p.length >= 3) {
                entries.asSequence()
                    .filter { abs(it.word.length - p.length) <= 2 && it.word !in out }
                    .filter { osaDistance(p, it.word.take(p.length)) <= 1 }
                    .sortedByDescending { it.freq }
                    .take(limit - out.size)
                    .forEach { out += it.word }
            }
            return out.map { matchCase(prefix, it) }
        }

        fun next(prev: String, limit: Int): List<String> {
            val m = bigrams[norm(prev)] ?: return emptyList()
            return m.entries.sortedByDescending { it.value }.take(limit).map { it.key }
        }

        fun autocorrect(word: String): String? {
            val w = word.lowercase()
            if (w.length < 3 || w in index || w.any { !it.isLetter() && it != '\'' }) return null
            var best: Entry? = null
            for (e in entries) {
                if (abs(e.word.length - w.length) > 1 || e.freq < MIN_AUTOCORRECT_FREQ) continue
                if (osaDistance(w, e.word) == 1 && (best == null || e.freq > best.freq)) best = e
            }
            return best?.let { matchCase(word, it.word) }
        }
    }

    companion object {
        const val BOOST = 50
        const val MIN_AUTOCORRECT_FREQ = 50

        internal fun matchCase(typed: String, word: String): String = when {
            typed.length > 1 && typed.all { it.isUpperCase() } -> word.uppercase()
            typed.firstOrNull()?.isUpperCase() == true -> word.replaceFirstChar { it.uppercase() }
            else -> word
        }

        /** Optimal string alignment distance (Levenshtein + adjacent transposition). */
        internal fun osaDistance(a: String, b: String): Int {
            if (a == b) return 0
            val d = Array(a.length + 1) { IntArray(b.length + 1) }
            for (i in 0..a.length) d[i][0] = i
            for (j in 0..b.length) d[0][j] = j
            for (i in 1..a.length) for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                var v = minOf(d[i - 1][j] + 1, d[i][j - 1] + 1, d[i - 1][j - 1] + cost)
                if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) v = minOf(v, d[i - 2][j - 2] + 1)
                d[i][j] = v
            }
            return d[a.length][b.length]
        }
    }
}
