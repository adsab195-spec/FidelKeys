package app.fidelkeys

import android.content.Context
import app.fidelkeys.core.EmojiIndex
import app.fidelkeys.core.KaomojiIndex
import app.fidelkeys.core.Lang
import app.fidelkeys.core.Predictor
import app.fidelkeys.core.UserWordStore
import java.io.File

/**
 * Builds the single shared [Predictor]. The keyboard appears immediately: learned words load synchronously (tiny), while the
 * large dictionaries (140k Amharic words) are parsed and indexed on a background thread and swapped in when ready.
 * Until then suggestions come from learned words only.
 */
object Engine {
    @Volatile private var predictor: Predictor? = null
    @Volatile var dictionariesReady: Boolean = false
        private set

    fun predictor(context: Context): Predictor =
        predictor ?: synchronized(this) { predictor ?: build(context.applicationContext).also { predictor = it } }

    private fun build(ctx: Context): Predictor {
        val p = Predictor(FileStore(File(ctx.filesDir, "user_words.tsv")))
        p.loadUserData()
        Thread({
            runCatching {
                p.loadBase(Lang.AM, lines(ctx, "dict/am_words.txt"), lines(ctx, "dict/am_bigrams.txt"))
                p.loadBase(Lang.EN, lines(ctx, "dict/en_words.txt"), lines(ctx, "dict/en_bigrams.txt"))
                dictionariesReady = true
            }
        }, "fidel-dictionaries").apply { priority = Thread.MIN_PRIORITY; start() }
        return p
    }

    @Volatile private var emojis: EmojiIndex? = null

    /** Emoji names + keywords (90 KB, parsed in a few ms). Null if the asset can't be read, so typing never depends on it. */
    fun emojiIndex(context: Context): EmojiIndex? = emojis ?: synchronized(this) {
        emojis ?: runCatching {
            EmojiIndex(lines(context.applicationContext, "dict/emoji.tsv")).also { it.isSupported = EmojiSupport::canDraw }
        }.getOrNull().also { emojis = it }
    }

    @Volatile private var kaomojis: KaomojiIndex? = null

    /** Kaomoji by category + keyword (~15 KB, parsed in a few ms). Null if the asset can't be read. */
    fun kaomojiIndex(context: Context): KaomojiIndex? = kaomojis ?: synchronized(this) {
        kaomojis ?: runCatching { KaomojiIndex(lines(context.applicationContext, "dict/kaomoji.tsv")) }
            .getOrNull().also { kaomojis = it }
    }

    private fun lines(ctx: Context, path: String): List<String> =
        ctx.assets.open(path).bufferedReader(Charsets.UTF_8).use { it.readLines() }

    private class FileStore(private val file: File) : UserWordStore {
        override fun load(): List<String> = if (file.exists()) file.readLines(Charsets.UTF_8) else emptyList()
        override fun save(lines: List<String>) {
            val tmp = File(file.parentFile, file.name + ".tmp")
            tmp.writeText(lines.joinToString("\n"), Charsets.UTF_8)
            tmp.renameTo(file)
        }
    }
}
