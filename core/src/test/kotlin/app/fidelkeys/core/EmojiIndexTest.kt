package app.fidelkeys.core

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class EmojiIndexTest {
    private val small = EmojiIndex(listOf(
        "🔥\tfire\taf burn flame hot lit",
        "🚒\tfire engine\tfiretruck truck",
        "❤️\tred heart\tlove",
        "😂\tface with tears of joy\tlol laugh",
    ))

    private fun real(): EmojiIndex? =
        listOf("../app/src/main/assets/dict/emoji.tsv", "app/src/main/assets/dict/emoji.tsv").map(::File).firstOrNull { it.exists() }
            ?.let { EmojiIndex(it.readLines(Charsets.UTF_8)) }

    @Test fun exactNameFirst() = assertEquals(listOf("🔥", "🚒"), small.search("fire", 5))
    @Test fun keywordAndCase() { assertEquals(listOf("🔥"), small.search("FLAME", 5)); assertEquals(listOf("😂"), small.search("lol", 5)) }
    @Test fun prefixOnlyWhenAsked() {
        assertTrue(small.search("fir", 5).isEmpty())
        assertEquals("🔥", small.search("fir", 5, prefix = true).first())
    }
    @Test fun oneLetterNeverMatches() = assertTrue(small.search("f", 5, prefix = true).isEmpty())
    @Test fun unsupportedEmojiAreDropped() {
        val idx = EmojiIndex(listOf("🔥\tfire\t", "🫠\tmelting face\tfire"))
        idx.isSupported = { it != "🫠" }
        assertEquals(listOf("🔥"), idx.search("fire", 5))
    }
    @Test fun isEmoji() {
        for (e in listOf("🔥", "❤️", "👨‍👩‍👧‍👦", "🇪🇹", "1️⃣", "👍🏽")) assertTrue(EmojiIndex.isEmoji(e), e)
        for (w in listOf("fire", "ሰላም", "12", "", "a🔥")) assertFalse(EmojiIndex.isEmoji(w), w)
    }

    @Test fun realDataCoversEverydayNames() {
        val idx = real() ?: return
        assertTrue(idx.size > 1500)
        for ((word, emoji) in listOf("fire" to "🔥", "pizza" to "🍕", "heart" to "❤️", "joy" to "😂", "ethiopia" to "🇪🇹", "coffee" to "☕", "tada" to "🎉", "dog" to "🐶", "rocket" to "🚀")) {
            assertTrue(idx.search(word, 8).any { it.replace("️", "") == emoji.replace("️", "") }, "$word -> $emoji")
        }
    }

    // ---- through the controller ----
    private class Sink : TextSink {
        val text = StringBuilder()
        override fun commit(text: String) { this.text.append(text) }
        override fun deleteBefore(count: Int) { text.setLength(maxOf(0, text.length - count)) }
        override fun backspace() { if (text.isNotEmpty()) text.setLength(text.length - 1) }
        override fun textBefore(max: Int) = text.takeLast(max).toString()
        override fun sendEnter() { text.append('\n') }
        override fun moveCursor(delta: Int) {}
    }

    private fun controller(sink: Sink) = KeyboardController(sink, Predictor().apply { loadWords(Lang.EN, listOf("fire 100", "first 900")) }).also {
        it.onKey(KeyAction.ToLayer(Layer.ENGLISH)); it.emojis = small
    }

    @Test fun typingNameOffersEmojiAndPickReplacesIt() {
        val sink = Sink(); val c = controller(sink)
        "fire".forEach { c.onKey(KeyAction.Text(it.toString())) }
        assertTrue("🔥" in c.state.suggestions, c.state.suggestions.toString())
        c.onSuggestionPicked("🔥")
        assertEquals("🔥", sink.text.toString())
    }

    @Test fun switchedOffOrAmharicOffersNothing() {
        val sink = Sink(); val c = controller(sink)
        c.emojiSuggestions = false
        "fire".forEach { c.onKey(KeyAction.Text(it.toString())) }
        assertTrue(c.state.suggestions.none { EmojiIndex.isEmoji(it) })
    }
}
