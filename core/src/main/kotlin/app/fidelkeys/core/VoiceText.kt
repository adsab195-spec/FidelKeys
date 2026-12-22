package app.fidelkeys.core

/** Best-effort fallback for Whisper's romanized Amharic, not acoustic correction. */
object VoiceText {
    fun normalize(text: String, predictor: Predictor): String {
        var previous = ""
        return Regex("[A-Za-z]+(?:['’][A-Za-z]+)*|[\\u1200-\\u137F]+|[^A-Za-z\\u1200-\\u137F]+").replace(text.trim().trim('`')) { match ->
            val word = match.value
            if (word.first() in '\u1200'..'\u137F') { previous = word; word }
            else if (word.first() in 'a'..'z' || word.first() in 'A'..'Z') {
                val latin = word.replace('’', '\'')
                val result = Phonetic.candidates(predictor, latin, previous, 1).firstOrNull() ?: Phonetic.transliterate(latin)
                previous = result
                result
            } else word.replace("`", "")
        }.trim().takeIf { it.any { c -> c in '\u1200'..'\u135A' } } ?: ""
    }
}
