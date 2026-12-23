package app.fidelkeys.core

/** Lightweight, conservative formatting of streaming Amharic ASR hypotheses. */
object VoiceFormatting {
    private val units = listOf("ዜሮ", "አንድ", "ሁለት", "ሶስት", "አራት", "አምስት", "ስድስት", "ሰባት", "ስምንት", "ዘጠኝ")
    private val tens = listOf("", "አስር", "ሃያ", "ሰላሳ", "አርባ", "ሃምሳ", "ስልሳ", "ሰባ", "ሰማንያ", "ዘጠና")
    private val ordinals = buildMap<String, Int> {
        put("አንደኛ", 1); put("አንድኛ", 1); put("ሁለተኛ", 2); put("ሦስተኛ", 3); put("ሶስተኛ", 3)
        put("አራተኛ", 4); put("አምስተኛ", 5); put("ስድስተኛ", 6); put("ሰባተኛ", 7); put("ስምንተኛ", 8); put("ዘጠነኛ", 9)
        for (i in 1..9) { put(tens[i] + "ኛ", i * 10); put(tens[i] + "ተኛ", i * 10) }
        put("አስረኛ", 10); put("መቶኛ", 100); put("ምቶኛ", 100); put("ሺኛ", 1000)
    }
    private val words = (units.withIndex().associate { it.value to it.index } + tens.withIndex().filter { it.index > 0 }.associate { it.value to it.index * 10 } + mapOf("ሦስት" to 3, "ሐያ" to 20, "ሀያ" to 20, "ሐምሳ" to 50, "አሥር" to 10))
    private val numberWords = words + mapOf("አስራ" to 10, "አሥራ" to 10, "አስረ" to 10, "ሀምሳ" to 50, "ሰማኒያ" to 80)
    private val scales = mapOf("መቶ" to 100L, "ምቶ" to 100L, "ሺ" to 1000L, "ሺህ" to 1000L, "ሚሊዮን" to 1000000L)
    /** Amharic writes the same sound with several letters (ሠ/ሰ, ዐ/አ, ሐ/ኀ/ሀ ...); compare numbers in one spelling. */
    private fun normalize(word: String) = String(CharArray(word.length) { i ->
        var c = word[i].code
        for ((from, to) in series) if (c in from..from + 6) { c = to + (c - from); break }
        when (c) { 0x1203 -> '\u1200'; 0x12A3 -> '\u12A0'; else -> c.toChar() }
    })
    private val series = listOf(0x1210 to 0x1200, 0x1280 to 0x1200, 0x1220 to 0x1230, 0x12D0 to 0x12A0, 0x1340 to 0x1338)

    private val spoken = (numberWords + mapOf("ስድሳ" to 60, "አምሳ" to 50, "ሠማኒያ" to 80)).mapKeys { normalize(it.key) }
    private val spokenScales = (scales + mapOf("ሚልዮን" to 1000000L)).mapKeys { normalize(it.key) }
    private val spokenOrdinals = (ordinals + mapOf("ስድሳኛ" to 60, "አምሳኛ" to 50)).mapKeys { normalize(it.key) }
    private val pieces = (spoken.keys + spokenScales.keys).sortedByDescending { it.length }

    /** "አስራአምስት" -> አስራ, አምስት. Null unless the whole word is made of number words. */
    private fun split(word: String): List<String>? {
        if (word.isEmpty()) return emptyList()
        for (p in pieces) if (word.startsWith(p)) split(word.substring(p.length))?.let { return listOf(p) + it }
        return null
    }

    private fun number(words: List<String>): Long? {
        val tokens = words.flatMap { w -> normalize(w).let { split(it) ?: return null } }
        var total = 0L; var group = 0L; var lastScale = Long.MAX_VALUE
        var previous = -1; var hundred = false
        for (word in tokens) {
            val scale = spokenScales[word]
            if (scale != null) {
                if (scale == 100L) {
                    if (hundred || group > 9) return null
                    group = maxOf(1L, group) * scale; hundred = true
                } else {
                    if (scale >= lastScale) return null
                    total += maxOf(1L, group) * scale; group = 0; hundred = false; lastScale = scale
                }
                previous = -1
            } else {
                val n = spoken[word] ?: return null
                if (previous >= 0 && !(previous >= 10 && n in 1..9)) return null
                group += n; previous = n
            }
        }
        return total + group
    }
    private fun ordinal(n: Long) = "$n" + when { n % 10 == 1L || n % 10 == 9L || n % 10 == 0L -> "ኛ"; else -> "ተኛ" }
    private val token = Regex("[\\p{L}\\p{N}]+")
    fun format(raw: String, final: Boolean = false): String {
        var text = raw.trim().replace('▁', ' ')
        text = Regex("(?<![\\p{L}\\p{N}])(\\d+)\\s*(?:ተኛ|ኛ)(?![\\p{L}\\p{N}])").replace(text) { m -> m.groupValues[1].toLongOrNull()?.let(::ordinal) ?: m.value }
        val matches = token.findAll(text).toList()
        val out = StringBuilder(text)
        val replacements = mutableListOf<Triple<Int, Int, String>>()
        var i = 0
        while (i < matches.size) {
            var bestEnd = i - 1; var best = ""
            for (j in i until minOf(matches.size, i + 16)) {
                if (j > i && text.substring(matches[j-1].range.last + 1, matches[j].range.first).any { !it.isWhitespace() && it != '፡' }) break
                val parts = matches.subList(i, j + 1).map { it.value }
                val ord = spokenOrdinals[normalize(parts.last())]
                val value = if (ord != null) {
                    if (parts.size == 1) ord.toLong() else {
                        val prefix = number(parts.dropLast(1)) ?: break
                        when {
                            ord < 10 && prefix >= 10 && prefix % 10 == 0L -> prefix + ord
                            ord in 10..90 && prefix >= 100 && prefix % 100 == 0L -> prefix + ord
                            ord >= 100 && prefix > 0 && prefix < ord -> prefix * ord
                            else -> break
                        }
                    }
                } else number(parts) ?: break
                bestEnd = j; best = if (ord != null) ordinal(value) else value.toString()
                if (ord != null) break
            }
            if (bestEnd >= i) {
                replacements.add(Triple(matches[i].range.first, matches[bestEnd].range.last + 1, best))
                i = bestEnd + 1
            } else i++
        }
        for ((start, end, value) in replacements.asReversed()) out.replace(start, end, value)
        text = out.toString()
            .replace(Regex("(?<![0-9]),|,(?![0-9])"), "፣")
            .replace(';', '፤').replace('፧', '?').replace('？', '?')
            .replace(Regex("(?<![0-9.])\\.(?![0-9.])|(?<=[0-9])\\.(?![0-9.])"), "።")
            .replace(Regex("\\s+([፣፤።?!])"), "$1")
            .replace(Regex("([፣፤።?!])(?=[\\p{L}\\p{N}])"), "$1 ")
        // Streaming endpoints are acoustic boundaries, not sentence boundaries.
        if (!final) text = text.trimEnd().trimEnd('።', '.').trimEnd()
        if (final && text.isNotBlank() && text.last() !in "፣፤።?!….") {
            val last = text.substringAfterLast(' ')
            val question = last in setOf("ማን", "ምን", "የት", "መቼ", "ስንት", "ለምን", "እንዴት") || Regex("(?:^|\\s)(?:እንዴት|ለምን|ስንት|መቼ|የት|ማን)\\s+[^።?!]+$").containsMatchIn(text)
            text += if (question) "?" else "።"
        }
        return text
    }
}
