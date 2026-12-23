package app.fidelkeys.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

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

    @Test fun emojiBarStaysOpenForRepeatedPicks() {
        c.emojis = EmojiIndex(listOf("\uD83D\uDD25\tfire\tflame"))
        c.onKey(KeyAction.ToLayer(Layer.ENGLISH))
        type("fire")
        val bar = c.state.suggestions
        val fire = "\uD83D\uDD25"
        repeat(3) {
            c.onSuggestionPicked(fire)
            c.onSelectionChanged()                          // host reports our own edit
            assertEquals(bar, c.state.suggestions)
        }
        assertEquals("$fire$fire$fire", sink.text.toString())
        c.onKey(KeyAction.Space)
        assertEquals(false, fire in c.state.suggestions)
    }

    @Test fun emojiBarClosesWhenTheCursorMoves() {
        c.emojis = EmojiIndex(listOf("\uD83D\uDD25\tfire\tflame"))
        c.onKey(KeyAction.ToLayer(Layer.ENGLISH))
        type("fire")
        c.onSuggestionPicked("\uD83D\uDD25")
        sink.text.setLength(0)                              // cursor now at another place
        c.onSelectionChanged()
        assertEquals(false, "\uD83D\uDD25" in c.state.suggestions)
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
}
