package app.fidelkeys

import android.content.Context
import app.fidelkeys.core.Lang
import app.fidelkeys.core.Predictor
import app.fidelkeys.core.UserWordStore
import java.io.File

/** Builds the single shared [Predictor] (dictionaries from assets + learned words from disk). */
object Engine {
    @Volatile private var predictor: Predictor? = null

    fun predictor(context: Context): Predictor =
        predictor ?: synchronized(this) { predictor ?: build(context.applicationContext).also { predictor = it } }

    private fun build(ctx: Context): Predictor {
        val p = Predictor(FileStore(File(ctx.filesDir, "user_words.tsv")))
        p.loadWords(Lang.AM, lines(ctx, "dict/am_words.txt"))
        p.loadWords(Lang.EN, lines(ctx, "dict/en_words.txt"))
        p.loadBigrams(Lang.AM, lines(ctx, "dict/am_bigrams.txt"))
        p.loadBigrams(Lang.EN, lines(ctx, "dict/en_bigrams.txt"))
        p.loadUserData()
        return p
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
