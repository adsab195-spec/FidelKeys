package app.fidelkeys.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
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

    // ---- indexed lookup / large dictionary behaviour ------------------------------------------------------------

    private val sera = s(0x1230, 0x122B)   // ሰራ
    private val seraOld = s(0x1220, 0x122B) // ሠራ  (same word, etymological spelling)

    @Test fun homophoneSpellingsAreShownOnce() {
        val p = Predictor().apply { loadWords(Lang.AM, listOf("$sera 100", "$seraOld 40")) }
        assertEquals(listOf(sera), p.suggest(Lang.AM, s(0x1230))) // typed ሰ -> only the better-ranked spelling
    }

    @Test fun typedSpellingWinsItsOwnGroup() {
        val p = Predictor().apply { loadWords(Lang.AM, listOf("$sera 100", "$seraOld 40")) }
        assertEquals(listOf(seraOld), p.suggest(Lang.AM, s(0x1220))) // typed ሠ -> the ሠ spelling, not ሰራ
    }

    @Test fun oldOrthographyKhSeriesFindsModernSpelling() {
        val hone = s(0x1206, 0x1290)       // ሆነ
        val p = Predictor().apply { loadWords(Lang.AM, listOf("$hone 100")) }
        assertTrue(p.suggest(Lang.AM, s(0x12BE)).contains(hone)) // typed ኾ (old orthography)
    }

    @Test fun lookupsAreOrderedByFrequencyWithinTier() {
        val p = Predictor().apply { loadWords(Lang.EN, listOf("tab 5", "table 500", "tablet 50", "tabs 20")) }
        assertEquals(listOf("table", "tablet", "tabs", "tab"), p.suggest(Lang.EN, "tab", limit = 4))
    }

    @Test fun wordsLearnedAfterFreezeAreFound() {
        val p = predictor()
        p.suggest(Lang.EN, "he")                                  // forces the index to be built
        p.learn(Lang.EN, "heracles"); p.learn(Lang.EN, "heracles")
        assertEquals("heracles", p.suggest(Lang.EN, "hera").first())
        assertTrue(p.isKnown(Lang.EN, "Heracles"))
    }

    @Test fun learnedWordsSurviveReloadingTheBaseDictionary() {
        val p = predictor()
        p.learn(Lang.EN, "zebulon"); p.learn(Lang.EN, "zebulon")
        p.loadBase(Lang.EN, listOf("zebra 60", "zero 50"), listOf("zero one 5"))
        assertEquals("zebulon", p.suggest(Lang.EN, "zeb").first())
        assertEquals(listOf("one"), p.nextWords(Lang.EN, "zero"))
        assertFalse(p.isKnown(Lang.EN, "hello")) // old base is gone
    }

    @Test fun clearingUserDataAfterFreezeRemovesLearnedWords() {
        val p = predictor()
        p.learn(Lang.EN, "abebe"); p.learn(Lang.EN, "abebe")
        p.suggest(Lang.EN, "abe")                // freeze with the learned word inside the arrays
        p.clearUserData()
        assertTrue(p.suggest(Lang.EN, "abe").isEmpty())
        assertFalse(p.isKnown(Lang.EN, "abebe"))
    }

    @Test fun fuzzyEnglishSkipsRareHeadwords() {
        val p = Predictor().apply { loadWords(Lang.EN, listOf("receive 500", "recessive 3")) }
        assertEquals(listOf("receive"), p.suggest(Lang.EN, "recieve")) // transposition -> common word only
    }
}
