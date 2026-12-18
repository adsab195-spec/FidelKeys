package app.fidelkeys.core

/**
 * Kaomoji (Japanese-style text faces such as ¯\_(ツ)_/¯) by category and by keyword.
 *
 * Data lines: `category <TAB> kaomoji <TAB> space separated keywords` (see tools/build_kaomoji.py). The category carries its
 * own icon ("😊 Happy"). Built once, read-only afterwards.
 */
class KaomojiIndex(lines: Iterable<String>) {
    class Entry(val category: String, val text: String, val keywords: List<String>)

    private val entries = ArrayList<Entry>()
    private val byWord = HashMap<String, MutableList<Entry>>()
    private val texts = HashSet<String>()
    private val cats = LinkedHashMap<String, MutableList<String>>()

    init {
        for (line in lines) {
            val f = line.split('\t')
            if (f.size < 2 || f[0].isEmpty() || f[1].isEmpty()) continue
            val kw = f.getOrNull(2)?.split(' ')?.filter { it.isNotEmpty() }.orEmpty()
            val e = Entry(f[0], f[1], kw)
            entries += e
            texts += e.text
            cats.getOrPut(e.category) { ArrayList() } += e.text
            for (w in kw.toSet()) byWord.getOrPut(w) { ArrayList() } += e
        }
    }

    val size: Int get() = entries.size

    /** Category titles in file order, e.g. "😊 Happy". */
    val categories: List<String> get() = cats.keys.toList()

    fun inCategory(category: String): List<String> = cats[category].orEmpty()

    /** True when [s] is exactly one of the kaomoji in the list (used to tell a picked suggestion from a word). */
    fun isKaomoji(s: String): Boolean = s in texts

    /** Kaomoji whose keyword is exactly the typed word ("shrug", "cry", "love" ...). Needs at least 2 letters. */
    fun search(typed: String, limit: Int): List<String> {
        val q = typed.lowercase().trim('\'')
        if (q.length < 2 || limit <= 0) return emptyList()
        return byWord[q].orEmpty().map { it.text }.distinct().take(limit)
    }
}
