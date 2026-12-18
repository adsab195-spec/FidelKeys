package app.fidelkeys.core

/** Everything the controller needs from the host editor. The Android IME implements this. */
interface TextSink {
    fun commit(text: String)
    /** Delete `count` UTF-16 chars before the cursor (programmatic edits). */
    fun deleteBefore(count: Int)
    /** User-level backspace: deletes the selection, or one character. */
    fun backspace()
    fun textBefore(max: Int): String
    fun sendEnter()
    fun moveCursor(delta: Int)
}

/**
 * The typing brain: layers, shift, fidel->vowel morphing, double-space period,
 * autocorrect (+undo on backspace), suggestions and learning.
 * Platform independent and fully unit-tested.
 */
class KeyboardController(
    private val sink: TextSink,
    private val predictor: Predictor,
    private val clock: () -> Long = { System.currentTimeMillis() },
) {
    var autocorrect = true
    var suggestionsEnabled = true
    var learningEnabled = true
    /** Latin -> Amharic on the English layer. Raw text stays available as the first suggestion and via backspace. */
    var phoneticEnabled = false
    /** Auto-space after suggestions, double-space period, tidy space before punctuation. */
    var smartPunctuation = true
    /** TextStyles index applied to letters typed on the English layer (0 = off). */
    var englishStyle = 0
    /** Latin typing -> the Amharic word the person picked for it last time (learned from suggestion taps). */
    val phoneticMemory = mutableMapOf<String, String>()
    var onPhoneticLearned: (() -> Unit)? = null
    /** Emoji by name: typing "fire" offers 🔥 in the suggestion bar. Set once the (small) emoji list is loaded; null = off. */
    @Volatile var emojis: EmojiIndex? = null
    var emojiSuggestions = true
    /** Kaomoji by keyword: typing "shrug" also offers ¯\_(ツ)_/¯. Shares the emoji-suggestion switch. Null = off. */
    @Volatile var kaomoji: KaomojiIndex? = null

    var state = KeyboardState()
        private set
    var onStateChanged: (KeyboardState) -> Unit = {}

    private var lastSpaceAt = 0L
    private var lastShiftAt = 0L
    /**
     * Sticky emoji run: after an emoji is picked from the suggestion bar the same emoji list stays in the bar, and every
     * further tap appends another emoji. It ends on space or any other key (backspace keeps it while an emoji is still
     * in front of the cursor, so a wrong pick can be fixed).
     */
    private var emojiRun: List<String>? = null
    private var undo: Undo? = null
    private class Undo(val original: String, val corrected: String, val separator: String)

    private fun set(s: KeyboardState) {
        if (s != state) { state = s; onStateChanged(s) }
    }

    // ---- public entry points ------------------------------------------------

    fun onKey(a: KeyAction) {
        if (a != KeyAction.Backspace && a != KeyAction.Shift && a != KeyAction.None) emojiRun = null
        when (a) {
            is KeyAction.Syllable -> typeSyllable(a.base)
            is KeyAction.Text -> typeText(a.text)
            KeyAction.Backspace -> backspace()
            KeyAction.Space -> space()
            KeyAction.Enter -> { undo = null; finishWord("\n"); sink.sendEnter(); afterEdit() }
            KeyAction.Shift -> toggleShift()
            is KeyAction.ToLayer -> setLayer(a.layer)
            KeyAction.BackToLetters -> setLayer(state.letterLayer)
            KeyAction.ToggleLanguage -> setLayer(if (state.letterLayer == Layer.AMHARIC) Layer.ENGLISH else Layer.AMHARIC)
            KeyAction.ToggleSymbolPage -> set(state.copy(symbolPage = 1 - state.symbolPage))
            KeyAction.ToggleDigits -> set(state.copy(ethiopicDigits = !state.ethiopicDigits))
            KeyAction.ConvertNumeral -> convertNumeral()
            KeyAction.None -> Unit
        }
    }

    /** Paste / emoji / clipboard snippet. */
    fun commitText(text: String) {
        undo = null; lastSpaceAt = 0; emojiRun = null
        sink.commit(text)
        afterEdit()
    }

    fun moveCursor(delta: Int) = sink.moveCursor(delta)

    fun setEthiopicDigits(on: Boolean) = set(state.copy(ethiopicDigits = on))

    fun onStartInput() {
        undo = null; lastSpaceAt = 0; emojiRun = null
        set(autoShift(state.copy(pendingBase = null, showLabiovelars = false, stripSticky = false)))
        refreshSuggestions()
    }

    /** Call when the host reports a selection change (cursor moved, field switched...). */
    fun onSelectionChanged() {
        val p = state.pendingBase
        if (p != null) {
            val last = sink.textBefore(1)
            val stillOurs = last.length == 1 && (last[0] == p || last[0] in Fidel.forms(p) || last[0] in Fidel.labiovelarForms(p))
            if (!stillOurs) set(state.copy(pendingBase = null, showLabiovelars = false, stripSticky = false))
        }
        refreshSuggestions()
    }

    /**
     * The strip stays open after a pick so repeated syllables are one tap each (ሙ ሙ ሙ...).
     * The first pick replaces the provisional 1st-order letter that was committed with the consonant;
     * every later pick appends. Typing any other key, or moving the cursor, closes the strip.
     */
    fun onVowelPicked(ch: Char) {
        val base = state.pendingBase ?: return
        if (!state.stripSticky) {
            if (ch != base) {
                if (sink.textBefore(1) != base.toString()) { set(state.copy(pendingBase = null)); return }
                sink.deleteBefore(1)
                sink.commit(ch.toString())
            }
            set(state.copy(stripSticky = true))
        } else {
            undo = null; lastSpaceAt = 0
            sink.commit(ch.toString())
        }
        refreshSuggestions()
    }

    fun toggleLabiovelars() {
        if (state.pendingBase != null) set(state.copy(showLabiovelars = !state.showLabiovelars))
    }

    fun onSuggestionPicked(word: String) {
        val (typed, prev) = splitContext(sink.textBefore(60))
        if (EmojiIndex.isEmoji(word)) {
            val inRun = emojiRun != null && endsWithEmoji()
            if (!inRun && typed.isNotEmpty()) {
                // First pick: remember the whole emoji list for this word so it can stay in the bar.
                val idx = emojis
                val more = if (idx != null) idx.search(typed, EMOJI_RUN_MAX, prefix = true) else emptyList()
                emojiRun = (state.suggestions.filter { EmojiIndex.isEmoji(it) } + more).distinct().take(EMOJI_RUN_MAX)
                sink.deleteBefore(typed.length)
            }
            // The typed name is replaced by the emoji; no space, so several emoji can follow each other.
            sink.commit(word)
            undo = null; lastSpaceAt = 0
            afterEdit() // the run keeps the emoji list in the bar
            return
        }
        if (typed.isNotEmpty()) sink.deleteBefore(typed.length)
        if (kaomoji?.isKaomoji(word) == true) {
            // A text face replaces the typed word; it is not a word, so nothing is learned from it.
            sink.commit(if (smartPunctuation) "$word " else word)
            undo = null; lastSpaceAt = 0
            afterEdit()
            return
        }
        sink.commit(if (smartPunctuation) "$word " else word)
        if (learningEnabled) predictor.learn(langOf(word), word, prev)
        if (learningEnabled && phoneticEnabled && Phonetic.isLatinWord(typed) && langOf(word) == Lang.AM) {
            if (phoneticMemory.size > 2000) phoneticMemory.clear()
            phoneticMemory[typed.lowercase()] = word
            onPhoneticLearned?.invoke()
        }
        undo = null; lastSpaceAt = 0
        afterEdit()
    }

    fun refreshSuggestions() {
        if (!suggestionsEnabled) { emojiRun = null; set(state.copy(suggestions = emptyList())); return }
        emojiRun?.let { run ->
            if (endsWithEmoji()) { set(state.copy(suggestions = run)); return }
            emojiRun = null // the emoji are gone (backspace) or the cursor moved away
        }
        val (word, prev) = splitContext(sink.textBefore(60))
        val lang = state.language
        if (phonetic(word)) {
            val am = Phonetic.candidates(predictor, word, prev, SUGGESTION_COUNT, phoneticMemory)
            val head = (listOf(word) + am).distinct().take(SUGGESTION_COUNT + 1)
            set(state.copy(suggestions = withEmoji(word, head.take(1), head.drop(1))))
            return
        }
        val list = if (word.isEmpty()) predictor.nextWords(lang, prev, SUGGESTION_COUNT)
        else {
            val words = predictor.suggest(lang, word, prev, SUGGESTION_COUNT).filter { it != word }
            if (lang == Lang.EN) withEmoji(word, listOf(word), words.take(SUGGESTION_COUNT))
            else (listOf(word) + words).take(SUGGESTION_COUNT + 1)
        }
        set(state.copy(suggestions = list))
    }

    /**
     * [first] (the typed word), then the emoji whose name or keyword is exactly what was typed, then the word suggestions,
     * then emoji that only start with it. English letters only; Amharic text has no emoji names.
     */
    private fun withEmoji(typed: String, first: List<String>, words: List<String>): List<String> {
        val idx = emojis
        if (!emojiSuggestions || !Phonetic.isLatinWord(typed)) return first + words
        val base = if (idx == null) first + words else {
            val exact = idx.search(typed, EMOJI_EXACT)
            val more = idx.search(typed, EMOJI_EXACT + EMOJI_PREFIX, prefix = true).filter { it !in exact }.take(EMOJI_PREFIX)
            (first + exact + words + more).distinct().take(SUGGESTION_COUNT + 1 + EMOJI_EXACT + EMOJI_PREFIX)
        }
        // Text faces go last, so they never push a real word or an emoji out of the first spots.
        val faces = kaomoji?.search(typed, KAOMOJI_MAX).orEmpty().filter { it !in base }
        return base + faces
    }

    // ---- internals ----------------------------------------------------------

    /** True when the character right before the cursor is an emoji (variation selectors / skin tones skipped). */
    private fun endsWithEmoji(): Boolean {
        val t = sink.textBefore(16)
        var i = t.length
        while (i > 0) {
            val cp = t.codePointBefore(i)
            if (cp == 0xFE0F || cp == 0x200D || cp in 0x1F3FB..0x1F3FF) i -= Character.charCount(cp) else break
        }
        if (i == 0) return false
        return EmojiIndex.isEmoji(String(Character.toChars(t.codePointBefore(i))))
    }

    private fun typeSyllable(base: Char) {
        undo = null; lastSpaceAt = 0
        sink.commit(base.toString())
        set(state.copy(pendingBase = base, showLabiovelars = false, stripSticky = false))
        refreshSuggestions()
    }

    private fun typeText(raw: String) {
        undo = null
        var t = raw
        if (state.ethiopicDigits && raw.length == 1 && raw[0] in '1'..'9') t = EthiopicNumerals.digit(raw[0] - '0').toString()
        if (state.layer == Layer.ENGLISH && state.shift != ShiftState.OFF && t.length == 1 && t[0].isLetter()) t = t.uppercase()
        if (state.layer == Layer.ENGLISH && englishStyle != 0) t = TextStyles.apply(englishStyle, t)
        if (smartPunctuation && t.length == 1 && t[0] in ",.;:!?።፣፤፧" && sink.textBefore(2).let { it.length == 2 && it[1] == ' ' && it[0].isLetterOrDigit() })
            sink.deleteBefore(1)
        if (isSeparator(t)) finishWord(t)
        sink.commit(t)
        lastSpaceAt = 0
        var s = state
        if (s.layer == Layer.ENGLISH && s.shift == ShiftState.ONCE) s = s.copy(shift = ShiftState.OFF)
        set(s)
        afterEdit()
    }

    private fun space() {
        val now = clock()
        if (smartPunctuation && lastSpaceAt != 0L && now - lastSpaceAt < 500) {
            val before = sink.textBefore(2)
            if (before.length == 2 && before[1] == ' ' && before[0].isLetterOrDigit()) {
                sink.deleteBefore(1)
                sink.commit(if (state.language == Lang.AM) "። " else ". ")
                lastSpaceAt = 0; undo = null
                afterEdit(); return
            }
        }
        undo = null
        finishWord(" ")
        sink.commit(" ")
        lastSpaceAt = now
        afterEdit()
    }

    private fun backspace() {
        val u = undo; undo = null; lastSpaceAt = 0
        if (u != null) {
            val tail = u.corrected + u.separator
            if (sink.textBefore(tail.length) == tail) {
                sink.deleteBefore(tail.length)
                sink.commit(u.original)
                // The user rejected the correction: remember the word so it is never "fixed" again.
                if (learningEnabled) predictor.learn(state.language, u.original)
                afterEdit(); return
            }
        }
        sink.backspace()
        afterEdit()
    }

    /** Called right before a separator is committed: autocorrect or learn the word just finished. */
    private fun finishWord(sep: String) {
        val before = sink.textBefore(60)
        val (word, prev) = splitContext(before)
        if (word.isEmpty()) return
        val lang = state.language
        if (phonetic(word)) {
            val fix = Phonetic.candidates(predictor, word, prev, 1, phoneticMemory).firstOrNull()
            // A real English word with no matching Amharic word stays English (Ethiopia, Telegram ...).
            val keepEnglish = fix != null && !predictor.isKnown(Lang.AM, fix) && predictor.isKnown(Lang.EN, word.lowercase())
            if (fix != null && !keepEnglish) {
                sink.deleteBefore(word.length)
                sink.commit(fix)
                undo = Undo(word, fix, sep) // backspace right after brings the Latin text back
                if (learningEnabled) predictor.learn(Lang.AM, fix, prev)
                return
            }
        }
        if (autocorrect && lang == Lang.EN && mayAutocorrect(word, before.dropLast(word.length))) {
            val fix = predictor.autocorrect(Lang.EN, word)
            if (fix != null) {
                sink.deleteBefore(word.length)
                sink.commit(fix)
                undo = Undo(word, fix, sep)
                return
            }
        }
        if (learningEnabled) predictor.learn(lang, word, prev)
    }

    private fun phonetic(word: String) =
        phoneticEnabled && state.layer == Layer.ENGLISH && state.letterLayer == Layer.ENGLISH && Phonetic.isLatinWord(word)

    private fun langOf(word: String) =
        if (word.any { it.code in 0x1200..0x137F }) Lang.AM else state.language

    private fun toggleShift() {
        val now = clock()
        val next = when (state.shift) {
            ShiftState.OFF -> ShiftState.ONCE
            ShiftState.ONCE -> if (now - lastShiftAt < 400) ShiftState.LOCKED else ShiftState.OFF
            ShiftState.LOCKED -> ShiftState.OFF
        }
        lastShiftAt = now
        set(state.copy(shift = next))
    }

    private fun setLayer(layer: Layer) {
        var s = state.copy(layer = layer, pendingBase = null, showLabiovelars = false, stripSticky = false)
        if (layer == Layer.AMHARIC || layer == Layer.ENGLISH) s = s.copy(letterLayer = layer)
        set(autoShift(s))
        refreshSuggestions()
    }

    private fun convertNumeral() {
        val digits = sink.textBefore(12).takeLastWhile { it in '0'..'9' }
        if (digits.isEmpty() || digits.length > 6) return
        sink.deleteBefore(digits.length)
        sink.commit(EthiopicNumerals.fromInt(digits.toInt()))
        afterEdit()
    }

    private fun afterEdit() {
        set(autoShift(state.copy(pendingBase = null, showLabiovelars = false, stripSticky = false)))
        refreshSuggestions()
    }

    /** English: capitalise at the start of a field and after . ! ? */
    private fun autoShift(s: KeyboardState): KeyboardState {
        if (s.layer != Layer.ENGLISH || s.shift == ShiftState.LOCKED) return s
        val before = sink.textBefore(3)
        val sentenceEnd = before.isBlank() ||
            (before.endsWith(" ") || before.endsWith("\n")) && (before.trimEnd().lastOrNull() ?: ' ') in ".!?"
        return if (sentenceEnd && s.shift == ShiftState.OFF) s.copy(shift = ShiftState.ONCE) else s
    }

    companion object {
        /** The bar scrolls sideways, so we can offer far more than fit on screen. */
        const val SUGGESTION_COUNT = 12
        private const val EMOJI_EXACT = 5
        private const val EMOJI_PREFIX = 3
        private const val EMOJI_RUN_MAX = 24
        private const val KAOMOJI_MAX = 3
        /** Names (mid-sentence capitals), acronyms and camelCase brands (iPhone, NASA) are left alone. */
        internal fun mayAutocorrect(word: String, head: String): Boolean {
            if (word.drop(1).any { it.isUpperCase() }) return false
            if (!word[0].isUpperCase()) return true
            val last = head.trimEnd(' ').lastOrNull()
            return head.isBlank() || last == '.' || last == '!' || last == '?' || last == '\n'
        }

        internal fun isSeparator(t: String) = t.length == 1 && !(t[0].isLetterOrDigit() || t[0] == '\'')
        private fun isWordChar(c: Char) = c.isLetter() || c == '\''

        /** Splits text before the cursor into (current word, previous word within the same sentence). */
        fun splitContext(before: String): Pair<String, String> {
            var i = before.length
            while (i > 0 && isWordChar(before[i - 1])) i--
            val word = before.substring(i).trimStart('\'')
            var j = i
            while (j > 0 && before[j - 1] == ' ') j--
            if (j == i) return word to ""
            var k = j
            while (k > 0 && isWordChar(before[k - 1])) k--
            return word to before.substring(k, j).trimStart('\'')
        }
    }
}
