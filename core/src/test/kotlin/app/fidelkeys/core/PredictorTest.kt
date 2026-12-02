package app.fidelkeys.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PredictorTest {
    private val selam = s(0x1230, 0x120B, 0x121D) // ሰላም

    private fun predictor() = Predictor().apply {
        loadWords(Lang.AM, listOf("$selam 100"))
        loadWords(Lang.EN, listOf("the 1000", "hello 500", "help 300"))
        loadBigrams(Lang.EN, listOf("hello world 10"))
    }

    @Test fun prefixAm() = assertTrue(predictor().suggest(Lang.AM, s(0x1230, 0x120B)).contains(selam))

    @Test fun homophoneSpellingStillFindsWord() =
        assertTrue(predictor().suggest(Lang.AM, s(0x1220, 0x120B)).contains(selam)) // ሠላ

    @Test fun skeletonTierIgnoresVowelOrder() =
        assertTrue(predictor().suggest(Lang.AM, s(0x1231, 0x120B)).contains(selam)) // ሱላ

    @Test fun englishAutocorrectTransposition() = assertEquals("the", predictor().autocorrect(Lang.EN, "teh"))
    @Test fun englishKnownWordNotCorrected() = assertNull(predictor().autocorrect(Lang.EN, "hello"))
    @Test fun amharicNeverAutocorrected() = assertNull(predictor().autocorrect(Lang.AM, s(0x1220, 0x120B, 0x121D)))

    @Test fun nextWordFromBigram() = assertEquals(listOf("world"), predictor().nextWords(Lang.EN, "Hello"))

    @Test fun caseIsPreserved() = assertEquals("Hello", predictor().suggest(Lang.EN, "Hel").first())

    @Test fun learnsNewWords() {
        val p = predictor()
        p.learn(Lang.EN, "abebe"); p.learn(Lang.EN, "abebe")
        assertEquals("abebe", p.suggest(Lang.EN, "abe").first())
        p.clearUserData()
        assertTrue(p.suggest(Lang.EN, "abe").isEmpty())
    }
}
