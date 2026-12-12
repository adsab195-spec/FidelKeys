package app.fidelkeys.core

/**
 * Emoji lookup by name / keyword ("fire" -> 🔥, "heart" -> ❤️ 💛 ...), for the suggestion bar.
 *
 * Data lines: `emoji <TAB> name <TAB> space separated keywords` in Unicode chart order (see tools/build_emoji.py).
 * Built once, read-only afterwards, so it can be filled on a background thread and shared.
 */
class EmojiIndex(lines: Iterable<String>) {
    private class Entry(val emoji: String, val name: String, val nameWords: List<String>, val keywords: List<String>, val order: Int)

    private val entries = ArrayList<Entry>()
    /** Every searchable word (name words, keywords) -> entries that carry it. */
    private val byWord = HashMap<String, MutableList<Entry>>()
    private val sortedWords: List<String>

    /** Lets the host drop emoji its font cannot draw (a phone that predates them would show an empty box). */
    @Volatile var isSupported: (String) -> Boolean = { true }

    init {
        for ((i, line) in lines.withIndex()) {
            val f = line.split('\t')
            if (f.size < 2 || f[0].isEmpty()) continue
            val nameWords = f[1].split(' ').filter { it.isNotEmpty() }
            val keywords = f.getOrNull(2)?.split(' ')?.filter { it.isNotEmpty() }.orEmpty()
            val e = Entry(f[0], f[1], nameWords, keywords, i)
            entries += e
            for (w in (nameWords + keywords).toSet()) byWord.getOrPut(w) { ArrayList() } += e
        }
        sortedWords = byWord.keys.sorted()
    }

    val size: Int get() = entries.size

    /**
     * Emoji for the word being typed. Whole-word matches come first (name before keyword), and with [prefix] on, words that
     * merely start with what was typed follow ("fir" -> 🔥 🚒 ...). Words under 2 letters never match.
     */
    fun search(typed: String, limit: Int, prefix: Boolean = false): List<String> {
        val q = typed.lowercase().trim('\'')
        if (q.length < 2 || limit <= 0) return emptyList()
        val scored = HashMap<Entry, Int>()
        fun hit(e: Entry, score: Int) { val old = scored[e]; if (old == null || score < old) scored[e] = score }
        for (e in byWord[q].orEmpty()) {
            hit(e, when {
                e.name == q -> 0
                q in e.nameWords -> 1
                else -> 2 // a keyword only
            })
        }
        if (prefix && q.length >= 3) {
            var i = sortedWords.binarySearch(q).let { if (it < 0) -it - 1 else it }
            var seen = 0
            while (i < sortedWords.size && sortedWords[i].startsWith(q) && seen < 40) {
                for (e in byWord.getValue(sortedWords[i])) hit(e, 5) // only a prefix
                i++; seen++
            }
        }
        val ok = isSupported
        return scored.entries
            .sortedWith(compareBy({ if (it.value == 0 || it.value == 5) it.value else 1 }, { popularRank(it.key.emoji) }, { it.value }, { it.key.nameWords.size }, { it.key.order }))
            .map { it.key.emoji }
            .filter { ok(it) }
            .take(limit)
    }

    fun name(emoji: String): String? = entries.firstOrNull { it.emoji == emoji }?.name

    companion object {
        /** The everyday favourites win ties inside a match tier (❤️ before 💟 for "heart"). */
        private val POPULAR: List<String> = listOf(
            "😂", "❤️", "🤣", "👍", "😭", "🙏", "😘", "🥰", "😍", "😊", "🎉", "😁", "💕", "🥺", "😅", "🔥", "☺️", "🤦", "♥️", "🤔",
            "😎", "😢", "💔", "🙄", "😉", "💖", "👏", "😋", "🤗", "✨", "💯", "🙌", "😀", "😃", "😄", "🥳", "🎂", "☕", "🍕", "🐶",
            "🐱", "🌹", "🎁", "⭐", "🌞", "👋", "😴", "🤝", "💪", "✅", "😡", "🤩", "🥹", "😱", "💩", "👀", "🚗", "🏠", "⚽", "🇪🇹",
        ).map { it.replace("\uFE0F", "") }
        private fun popularRank(emoji: String): Int {
            val i = POPULAR.indexOf(emoji.replace("\uFE0F", ""))
            return if (i < 0) Int.MAX_VALUE else i
        }

        /** True when [s] is a single emoji (or an emoji sequence), not a word. */
        fun isEmoji(s: String): Boolean {
            if (s.isEmpty() || s.length > 16) return false
            var i = 0
            var any = false
            while (i < s.length) {
                val cp = s.codePointAt(i)
                i += Character.charCount(cp)
                if (cp == 0x20E3) { any = true; continue }
                if (cp == 0x200D || cp == 0xFE0F || cp in 0x1F3FB..0x1F3FF) continue
                if (cp in 0x1F000..0x1FAFF || cp in 0x2190..0x2BFF || cp in 0x2600..0x27BF || cp == 0xA9 || cp == 0xAE || cp == 0x203C || cp == 0x2049 || cp == 0x2122 || cp == 0x2139 || cp in 0xE0020..0xE007F) any = true
                else if (cp in '0'.code..'9'.code || cp == '#'.code || cp == '*'.code) continue
                else return false
            }
            return any
        }
    }
}
