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
 * Dictionaries are frozen into sorted arrays (by word, and for Amharic by homophone key and by vowel-less skeleton key),
 * so a prefix lookup is a binary search plus a scan of just the matching range, which keeps 100k+ word lists fast.
 * Words learned at runtime live in a small side list that is scanned linearly.
 *
 * Thread model: all lookups and learning happen on one thread (the IME's main thread). [loadBase] may be called from a
 * background thread: it builds a complete model off to the side and swaps it in atomically, carrying learned data over.
 */
class Predictor(private val store: UserWordStore? = null) {
    private val lock = Any()
    @Volatile private var models: Map<Lang, LangModel> = mapOf(Lang.AM to LangModel(Lang.AM), Lang.EN to LangModel(Lang.EN))
    private var unsaved = 0

    private fun model(lang: Lang): LangModel = models.getValue(lang)

    /** Lines: `word [frequency]`. `#` starts a comment. */
    fun loadWords(lang: Lang, lines: Iterable<String>) = fillWords(model(lang), lines)

    /** Lines: `previous next [count]`. */
    fun loadBigrams(lang: Lang, lines: Iterable<String>) = fillBigrams(model(lang), lines)

    /**
     * Replaces the dictionary of [lang] with [words] (+ optional [bigramLines]). Safe to call from a background thread
     * while the keyboard is in use; words the user has already taught the keyboard are kept.
     */
    fun loadBase(lang: Lang, words: Iterable<String>, bigramLines: Iterable<String> = emptyList()) {
        val fresh = LangModel(lang)
        fillWords(fresh, words)
        fillBigrams(fresh, bigramLines)
        fresh.freeze()
        synchronized(lock) {
            val old = model(lang)
            old.userWords.forEach { (w, n) -> fresh.userWords[w] = n; fresh.add(w, n * BOOST) }
            old.userBigrams.forEach { (p, map) ->
                map.forEach { (n, c) ->
                    fresh.userBigrams.getOrPut(p) { HashMap() }[n] = c
                    fresh.bigrams.getOrPut(p) { HashMap() }.merge(n, c * BOOST, Int::plus)
                }
            }
            models = models + (lang to fresh)
        }
    }

    private fun fillWords(m: LangModel, lines: Iterable<String>) {
        for (line in lines) {
            val p = splitLine(line) ?: continue
            m.add(p[0], p.getOrNull(1)?.toIntOrNull() ?: 1)
        }
    }

    private fun fillBigrams(m: LangModel, lines: Iterable<String>) {
        for (line in lines) {
            val p = splitLine(line) ?: continue
            if (p.size < 2) continue
            m.bigrams.getOrPut(m.norm(p[0])) { HashMap() }
                .merge(m.norm(p[1]), p.getOrNull(2)?.toIntOrNull() ?: 1, Int::plus)
        }
    }

    fun loadUserData() = synchronized(lock) {
        val lines = store?.load() ?: return
        for (line in lines) {
            val f = line.split('\t')
            val lang = runCatching { Lang.valueOf(f.getOrNull(1) ?: "") }.getOrNull() ?: continue
            val m = model(lang)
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
        model(lang).suggest(prefix, prev, limit)

    fun nextWords(lang: Lang, prev: String, limit: Int = 5): List<String> =
        model(lang).next(prev, limit)

    /** English only: returns a correction for an unknown word, or null. */
    fun autocorrect(lang: Lang, word: String): String? =
        if (lang == Lang.EN) model(lang).autocorrect(word) else null

    /** How often a word is used (dictionary count + what the person typed); 0 if unknown. */
    fun frequency(lang: Lang, word: String): Int = model(lang).let { it.index[it.norm(word)]?.freq ?: 0 }

    fun isKnown(lang: Lang, word: String): Boolean = model(lang).let { (it.index[it.norm(word)]?.freq ?: 0) > 0 }

    fun learn(lang: Lang, word: String, prev: String = "") = synchronized(lock) {
        val m = model(lang)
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

    fun flush() = synchronized(lock) {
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

    fun clearUserData() = synchronized(lock) {
        for (m in models.values) m.clearUser()
        unsaved = 1
        flush()
    }

    private fun splitLine(line: String): List<String>? {
        val t = line.trim()
        if (t.isEmpty() || t.startsWith("#")) return null
        return t.split(' ', '\t').filter { it.isNotEmpty() }
    }

    private class Entry(val word: String, var freq: Int, val k1: String, val k2: String)
    private class Cand(val e: Entry, val score: Int)

    private class LangModel(val lang: Lang) {
        val index = HashMap<String, Entry>()
        val bigrams = HashMap<String, HashMap<String, Int>>()
        val userWords = HashMap<String, Int>()
        val userBigrams = HashMap<String, HashMap<String, Int>>()

        private val staging = ArrayList<Entry>()      // added before freeze()
        private val extras = ArrayList<Entry>()       // added after freeze() (learned words); scanned linearly
        private var frozen = false
        private var byWord: Array<Entry> = emptyArray()
        private var byK1: Array<Entry> = emptyArray()
        private var byK2: Array<Entry> = emptyArray()

        fun norm(w: String) = if (lang == Lang.EN) w.lowercase() else w

        fun add(word: String, freq: Int) {
            val w = norm(word)
            if (w.isEmpty()) return
            val e = index[w]
            if (e != null) { e.freq += freq; return }
            val ne = if (lang == Lang.AM) Entry(w, freq, Fidel.homophoneKey(w), Fidel.skeletonKey(w)) else Entry(w, freq, w, w)
            index[w] = ne
            if (frozen) extras += ne else staging += ne
        }

        /** Sorts the staged entries into the lookup arrays. Idempotent; called lazily by the first lookup. */
        fun freeze() {
            if (frozen) return
            val all = staging.toTypedArray()
            staging.clear()
            byWord = all.also { it.sortBy { e -> e.word } }
            if (lang == Lang.AM) {
                byK1 = all.copyOf().also { it.sortBy { e -> e.k1 } }
                byK2 = all.copyOf().also { it.sortBy { e -> e.k2 } }
            }
            frozen = true
        }

        fun clearUser() {
            userWords.forEach { (w, n) -> index[w]?.let { it.freq -= n * BOOST } }
            userBigrams.forEach { (p, map) ->
                map.forEach { (n, c) ->
                    bigrams[p]?.let { b -> b.merge(n, -c * BOOST, Int::plus); if ((b[n] ?: 0) <= 0) b.remove(n) }
                }
            }
            val dead = (extras + staging).filter { it.freq <= 0 }
            extras.removeAll(dead.toSet()); staging.removeAll(dead.toSet())
            // Frozen entries whose only weight was learned stay in the arrays at freq <= 0; lookups skip them.
            index.entries.removeAll { it.value.freq <= 0 }
            userWords.clear(); userBigrams.clear()
        }

        /** Entries of [arr] (sorted by [key]) whose key starts with [prefix]. */
        private inline fun forPrefix(arr: Array<Entry>, prefix: String, key: (Entry) -> String, action: (Entry) -> Unit) {
            var lo = 0
            var hi = arr.size
            while (lo < hi) {                       // first index with key >= prefix
                val mid = (lo + hi) ushr 1
                if (key(arr[mid]) < prefix) lo = mid + 1 else hi = mid
            }
            var i = lo
            while (i < arr.size && key(arr[i]).startsWith(prefix)) { action(arr[i]); i++ }
        }

        fun suggest(prefix: String, prev: String, limit: Int): List<String> {
            if (prefix.isEmpty()) return emptyList()
            freeze()
            val p = norm(prefix)
            val k1 = if (lang == Lang.AM) Fidel.homophoneKey(p) else p
            val k2 = if (lang == Lang.AM) Fidel.skeletonKey(p) else p
            val bg = bigrams[norm(prev)]
            val seen = HashSet<Entry>()
            val groups = HashSet<String>()          // one spelling per homophone group (ሥራ / ሰራ), best tier+score wins
            val out = ArrayList<String>()

            fun tier(collect: ((Entry) -> Unit) -> Unit) {
                val found = ArrayList<Cand>()
                collect { e ->
                    if (e.freq > 0 && seen.add(e)) found += Cand(e, e.freq + (bg?.get(e.word) ?: 0) * 4)
                }
                found.sortByDescending { it.score }
                for (c in found) {
                    if (out.size >= limit) break
                    if (groups.add(c.e.k1)) out += c.e.word
                }
            }

            tier { f ->
                forPrefix(byWord, p, { it.word }, f)
                for (e in extras) if (e.word.startsWith(p)) f(e)
            }
            if (lang == Lang.AM && out.size < limit) {
                tier { f ->
                    forPrefix(byK1, k1, { it.k1 }, f)
                    for (e in extras) if (e.k1.startsWith(k1)) f(e)
                }
            }
            if (lang == Lang.AM && out.size < limit) {
                tier { f ->
                    forPrefix(byK2, k2, { it.k2 }, f)
                    for (e in extras) if (e.k2.startsWith(k2)) f(e)
                }
            }
            if (out.size < limit && lang == Lang.EN && p.length >= 3) {
                val have = out.toHashSet()
                allEntries().asSequence()
                    .filter { it.freq >= MIN_FUZZY_FREQ && abs(it.word.length - p.length) <= 2 && it.word !in have }
                    .filter { osaDistance(p, it.word.take(p.length)) <= 1 }
                    .sortedByDescending { it.freq }
                    .take(limit - out.size)
                    .forEach { out += it.word }
            }
            return out.map { matchCase(prefix, it) }
        }

        private fun allEntries(): Sequence<Entry> = byWord.asSequence() + extras.asSequence()

        fun next(prev: String, limit: Int): List<String> {
            val m = bigrams[norm(prev)] ?: return emptyList()
            return m.entries.sortedByDescending { it.value }.take(limit).map { it.key }
        }

        fun autocorrect(word: String): String? {
            freeze()
            val w = word.lowercase()
            if (w.length < 3 || (index[w]?.freq ?: 0) > 0 || w.any { !it.isLetter() && it != '\'' }) return null
            // Deliberately conservative: a wrong "fix" looks like the keyboard ate your letters (amen -> men, hmm -> him).
            //  - 3-letter words only get a fix for a swapped pair (teh -> the); anything shorter is too ambiguous
            //  - the fix is never shorter than what was typed, so letters are never removed
            //  - a substitution/insertion must keep the first letter (people rarely miss the first key)
            var best: Entry? = null
            for (e in allEntries()) {
                if (e.word.length < w.length || e.word.length - w.length > 1 || e.freq < MIN_AUTOCORRECT_FREQ) continue
                if (osaDistance(w, e.word) != 1) continue
                val swap = e.word.length == w.length && w.toCharArray().sorted() == e.word.toCharArray().sorted()
                if (w.length == 3 && !swap) continue
                if (!swap && w[0] != e.word[0]) continue
                if (best == null || e.freq > best.freq) best = e
            }
            return best?.let { matchCase(word, it.word) }
        }
    }

    companion object {
        const val BOOST = 50
        const val MIN_AUTOCORRECT_FREQ = 50
        /** English fuzzy (typo) suggestions only draw from common words, not the rare technical headwords. */
        const val MIN_FUZZY_FREQ = 8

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
