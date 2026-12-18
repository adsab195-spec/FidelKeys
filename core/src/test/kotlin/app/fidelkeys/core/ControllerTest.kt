package app.fidelkeys.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FakeSink : TextSink {
    val text = StringBuilder()
    override fun commit(text: String) { this.text.append(text) }
    override fun deleteBefore(count: Int) { text.setLength(maxOf(0, text.length - count)) }
    override fun backspace() { if (text.isNotEmpty()) text.setLength(text.length - 1) }
    override fun textBefore(max: Int) = text.takeLast(max).toString()
    override fun sendEnter() { text.append('\n') }
    override fun moveCursor(delta: Int) {}
}

class ControllerTest {
    private var now = 1000L
    private val sink = FakeSink()
    private val predictor = Predictor().apply { loadWords(Lang.EN, listOf("the 1000")) }
    private val c = KeyboardController(sink, predictor) { now }

    private fun type(s: String) = s.forEach { c.onKey(KeyAction.Text(it.toString())) }

    @Test fun fidelThenVowel() {
        c.onKey(KeyAction.Syllable('\u1208'))               // ለ
        assertEquals("\u1208", sink.text.toString())
        assertEquals(8, c.state.vowelForms.size)
        c.onVowelPicked(c.state.vowelForms[1])              // ሉ
        assertEquals("\u1209", sink.text.toString())
        assertEquals('\u1208', c.state.pendingBase)         // strip stays open
    }

    @Test fun stripStaysOpenForRepeatedSyllables() {
        c.onKey(KeyAction.Syllable('\u1218'))               // መ
        val u = c.state.vowelForms[1]                       // ሙ
        c.onVowelPicked(u)                                  // replaces መ
        c.onVowelPicked(u)                                  // appends
        c.onVowelPicked(u)
        assertEquals("$u$u$u", sink.text.toString())
        assertEquals(8, c.state.vowelForms.size)
        val i = c.state.vowelForms[2]                       // ሚ
        c.onVowelPicked(i)
        assertEquals("$u$u$u$i", sink.text.toString())
        c.onSelectionChanged()                              // host reports the cursor after our own commit
        assertEquals('\u1218', c.state.pendingBase)
    }

    @Test fun stripClosesOnAnotherKeyAfterPicking() {
        c.onKey(KeyAction.Syllable('\u1218'))
        c.onVowelPicked(c.state.vowelForms[1])
        c.onKey(KeyAction.Space)
        assertNull(c.state.pendingBase)
        assertEquals(false, c.state.stripSticky)
    }

    @Test fun newConsonantAfterPickingStartsFreshStrip() {
        c.onKey(KeyAction.Syllable('\u1218'))
        c.onVowelPicked(c.state.vowelForms[1])              // ሙ
        c.onKey(KeyAction.Syllable('\u1208'))              // ለ
        assertEquals('\u1208', c.state.pendingBase)
        assertEquals(false, c.state.stripSticky)
        c.onVowelPicked(c.state.vowelForms[3])              // ላ replaces ለ, not appended
        assertEquals("\u1219\u120B", sink.text.toString())
    }

    @Test fun nextFidelReplacesPending() {
        c.onKey(KeyAction.Syllable('\u1208'))
        c.onKey(KeyAction.Syllable('\u1218'))
        assertEquals("\u1208\u1218", sink.text.toString())
        assertEquals('\u1218', c.state.pendingBase)
    }

    @Test fun movedCursorInvalidatesPending() {
        c.onKey(KeyAction.Syllable('\u1208'))
        sink.text.append("x")
        c.onSelectionChanged()
        assertNull(c.state.pendingBase)
    }

    @Test fun doubleSpacePeriodEnglish() {
        c.onKey(KeyAction.ToLayer(Layer.ENGLISH))   // auto-shift ONCE at start
        type("hi")
        c.onKey(KeyAction.Space); now += 100; c.onKey(KeyAction.Space)
        assertEquals("Hi. ", sink.text.toString())
    }

    @Test fun doubleSpaceUsesEthiopicFullStop() {
        c.onKey(KeyAction.Syllable('\u1208'))
        c.onKey(KeyAction.Space); now += 100; c.onKey(KeyAction.Space)
        assertEquals("\u1208\u1362 ", sink.text.toString())
    }

    @Test fun autocorrectAndUndo() {
        c.onKey(KeyAction.ToLayer(Layer.ENGLISH))
        type("teh")
        c.onKey(KeyAction.Space)
        assertEquals("The ", sink.text.toString())
        c.onKey(KeyAction.Backspace)
        assertEquals("Teh", sink.text.toString())
    }

    @Test fun suggestionReplacesTypedWord() {
        c.onKey(KeyAction.ToLayer(Layer.ENGLISH))
        type("th")
        c.onSuggestionPicked("the")
        assertEquals("the ", sink.text.toString())
    }

    @Test fun ethiopicDigitsAndConvert() {
        c.setEthiopicDigits(true)
        c.onKey(KeyAction.Text("3"))
        assertEquals("\u136B", sink.text.toString())
        c.setEthiopicDigits(false)
        sink.text.setLength(0)
        type("123"); c.onKey(KeyAction.ConvertNumeral)
        assertEquals("\u137B\u1373\u136B", sink.text.toString())
    }

    private val fireEmoji = EmojiIndex(listOf(
        "🔥\tfire\tflame",
        "🚒\tfire engine\tfiretruck",
        "🧯\tfire extinguisher\t",
    ))

    @Test fun emojiRunStaysUntilSpace() {
        c.emojis = fireEmoji
        c.onKey(KeyAction.ToLayer(Layer.ENGLISH))
        type("fire")
        assertTrue("🔥" in c.state.suggestions)
        c.onSuggestionPicked("🔥")                          // replaces the typed word
        assertEquals("🔥", sink.text.toString())
        c.onSelectionChanged()                              // host reports the cursor after our own commit
        assertTrue("🚒" in c.state.suggestions)             // the same emoji list is still in the bar
        c.onSuggestionPicked("🚒"); c.onSuggestionPicked("🚒"); c.onSuggestionPicked("🧯")   // many taps, no space needed
        assertEquals("🔥🚒🚒🧯", sink.text.toString())
        c.onKey(KeyAction.Space)                            // space ends the run
        assertEquals("🔥🚒🚒🧯 ", sink.text.toString())
        assertFalse("🚒" in c.state.suggestions)
    }

    @Test fun emojiRunEndsWhenTypingContinues() {
        c.emojis = fireEmoji
        c.onKey(KeyAction.ToLayer(Layer.ENGLISH))
        type("fire")
        c.onSuggestionPicked("🔥")
        c.onKey(KeyAction.Text("a"))
        assertEquals("🔥a", sink.text.toString())
        assertFalse("🚒" in c.state.suggestions)
    }

    @Test fun emojiRunEndsWhenCursorMovesAway() {
        c.emojis = fireEmoji
        c.onKey(KeyAction.ToLayer(Layer.ENGLISH))
        type("fire")
        c.onSuggestionPicked("🔥")
        sink.text.append("x")                               // something other than an emoji now precedes the cursor
        c.onSelectionChanged()
        assertFalse("🚒" in c.state.suggestions)
    }

    @Test fun wordsAreStillPickedNormallyAfterAnEmojiRun() {
        c.emojis = fireEmoji
        c.onKey(KeyAction.ToLayer(Layer.ENGLISH))
        type("fire")
        c.onSuggestionPicked("🔥")
        c.onKey(KeyAction.Space)
        type("th")
        c.onSuggestionPicked("the")
        assertEquals("🔥 the ", sink.text.toString())
    }

    private val shrug = "¯\\_(ツ)_/¯"

    @Test fun kaomojiOfferedByKeywordAndReplacesWord() {
        c.kaomoji = KaomojiIndex(listOf("🤷 Meh\t$shrug\tshrug idk"))
        c.onKey(KeyAction.ToLayer(Layer.ENGLISH))
        type("shrug")
        assertTrue(shrug in c.state.suggestions)
        c.onSuggestionPicked(shrug)
        assertEquals("$shrug ", sink.text.toString())
    }

    @Test fun kaomojiComesAfterWordsAndEmoji() {
        c.emojis = fireEmoji
        c.kaomoji = KaomojiIndex(listOf("🤷 Meh\t$shrug\tfire"))
        c.onKey(KeyAction.ToLayer(Layer.ENGLISH))
        type("fire")
        val s = c.state.suggestions
        assertEquals(shrug, s.last())
        assertTrue(s.indexOf("🔥") < s.indexOf(shrug))
    }

    @Test fun kaomojiOffWithEmojiSuggestions() {
        c.kaomoji = KaomojiIndex(listOf("🤷 Meh\t$shrug\tshrug"))
        c.emojiSuggestions = false
        c.onKey(KeyAction.ToLayer(Layer.ENGLISH))
        type("shrug")
        assertFalse(shrug in c.state.suggestions)
    }
}
