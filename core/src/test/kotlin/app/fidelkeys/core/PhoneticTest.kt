package app.fidelkeys.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PhoneticTest {
    private val predictor = Predictor().apply { loadWords(Lang.AM, listOf("ደህና 500", "ነኝ 900", "ሰላም 800")) }

    @Test fun transliterates() {
        assertEquals("ሰላም", Phonetic.transliterate("sElam"))
        assertEquals("ሀሁሂሃሄህሆ", Phonetic.transliterate("hAhuhihahehho"))
        assertEquals("ከኳሟሷሯሿጯቿ", listOf("kE", "kua", "mua", "sua", "rua", "xua", "Chua", "chua").joinToString("") { Phonetic.transliterate(it) })
        assertEquals("ነኝ", Phonetic.transliterate("nEgn"))
    }

    @Test fun easySpecialLetters() {
        // apostrophe after the consonant works anywhere, including the first letter
        assertEquals("ጠጰኸዠ", listOf("t'E", "p'E", "k'E", "z'E").joinToString("") { Phonetic.transliterate(it) })
        // capital T P K Z inside a word
        assertEquals("አጠጰኸዠ", Phonetic.transliterate("aTEPEKEZE"))
    }

    @Test fun doubleLetterGivesSpecialTwin() {
        assertEquals("ጠጰኸዠጨጸ", listOf("ttE", "ppE", "kkE", "zzE", "ccE", "ssE").joinToString("") { Phonetic.transliterate(it) })
        assertEquals("ጣ", Phonetic.transliterate("tta"))
    }

    @Test fun closeWordsBeatLooseOnesAndLiteralBeatsFarOnes() {
        val pr = Predictor().apply { loadWords(Lang.AM, listOf("ቁጥር 900", "ጠፋች 800", "ጣፋጭ 300", "ደህና 500")) }
        assertEquals("ጣፋጭ", Phonetic.candidates(pr, "Ttafach").first())   // not ጠፋች
        assertEquals("ቃጤራ", Phonetic.candidates(pr, "Qattera").first())   // not ቁጥር
        assertEquals("ደህና", Phonetic.candidates(pr, "dehina").first())
    }

    @Test fun englishSpellingOfEthiopia() {
        val pr = Predictor().apply { loadWords(Lang.AM, listOf("ኢትዮጵያ 900", "እትዮጵያዊ 100")) }
        assertEquals("ኢትዮጵያ", Phonetic.candidates(pr, "Ethiopia").first())
    }

    @Test fun rememberedChoiceComesFirst() {
        val pr = Predictor().apply { loadWords(Lang.AM, listOf("መሬትን 900", "መረጠን 300")) }
        assertEquals("መረጠን", Phonetic.candidates(pr, "mereten", memory = mapOf("mereten" to "መረጠን")).first())
    }

    @Test fun looseSpellingFindsDictionaryWord() {
        assertEquals("ደህና", Phonetic.candidates(predictor, "dehina").first())
        assertEquals("ነኝ", Phonetic.candidates(predictor, "negn").first())
    }

    @Test fun controllerConvertsOnSpaceAndBackspaceRestoresLatin() {
        val sink = FakeSink()
        val c = KeyboardController(sink, predictor) { 1000L }
        c.onKey(KeyAction.ToLayer(Layer.ENGLISH)); c.phoneticEnabled = true
        "dehina".forEach { c.onKey(KeyAction.Text(it.toString())) }
        assertEquals("Dehina", c.state.suggestions.first()) // English layer auto-capitalizes the first letter
        c.onKey(KeyAction.Space)
        assertEquals("ደህና ", sink.text.toString())
        c.onKey(KeyAction.Backspace)
        assertTrue(sink.text.toString().startsWith("Dehina"))
    }

    @Test fun offMeansRawLatin() {
        val sink = FakeSink()
        val c = KeyboardController(sink, predictor) { 1000L }
        c.onKey(KeyAction.ToLayer(Layer.ENGLISH))
        "dehina".forEach { c.onKey(KeyAction.Text(it.toString())) }
        c.onKey(KeyAction.Space)
        assertEquals("Dehina ", sink.text.toString())
    }
}
