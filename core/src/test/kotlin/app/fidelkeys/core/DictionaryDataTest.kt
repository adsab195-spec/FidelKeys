package app.fidelkeys.core

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Sanity checks on the generated dictionaries in app/src/main/assets/dict (skipped if the files are not there). */
class DictionaryDataTest {
    private fun asset(name: String): List<String>? =
        listOf("../app/src/main/assets/dict/$name", "app/src/main/assets/dict/$name").map(::File).firstOrNull { it.exists() }
            ?.readLines(Charsets.UTF_8)

    private fun predictor(): Predictor? {
        val am = asset("am_words.txt") ?: return null
        return Predictor().apply {
            loadBase(Lang.AM, am, asset("am_bigrams.txt").orEmpty())
            loadBase(Lang.EN, asset("en_words.txt").orEmpty())
        }
    }

    @Test fun amharicDictionaryIsLargeAndFindsCommonWords() {
        val p = predictor() ?: return
        assertTrue((asset("am_words.txt")?.size ?: 0) > 50_000)
        assertTrue(p.suggest(Lang.AM, s(0x1230, 0x120B)).contains(s(0x1230, 0x120B, 0x121D)), "ሰላ -> ሰላም")
        assertTrue(p.isKnown(Lang.AM, s(0x1206, 0x1290)), "ሆነ")
        assertTrue(p.suggest(Lang.AM, s(0x12BE)).contains(s(0x1206, 0x1290)), "ኾ -> ሆነ (old spelling)")
    }

    @Test fun suggestionsContainNoHomophoneDuplicates() {
        val p = predictor() ?: return
        for (prefix in listOf(s(0x1230), s(0x1220), s(0x12A0), s(0x1200), s(0x1218))) {
            val r = p.suggest(Lang.AM, prefix, limit = 8)
            assertEquals(r.map(Fidel::homophoneKey).toSet().size, r.size, "duplicates for $r")
        }
    }

    @Test fun englishVocabularyGrew() {
        val p = predictor() ?: return
        assertTrue(p.isKnown(Lang.EN, "abandon"))
        assertTrue(p.suggest(Lang.EN, "hel").contains("hello"))
    }
}
