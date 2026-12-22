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
    private fun prefix(tokens: List<String>): Int? {
        var total = 0; var group = 0
        for (token in tokens) when (token) {
            "መቶ" -> group = maxOf(1, group) * 100
            "ሺ", "ሺህ" -> { total += maxOf(1, group) * 1000; group = 0 }
            else -> group += words[token] ?: return null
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
        for (i in matches.indices.reversed()) {
            val m = matches[i]; val n = ordinals[m.value] ?: continue
            var start = i
            while (start > 0 && i - start < 5) {
                val prev = matches[start - 1]
                if (text.substring(prev.range.last + 1, matches[start].range.first).any { !it.isWhitespace() }) break
                if (prev.value !in words && prev.value !in listOf("መቶ", "ሺ", "ሺህ")) break
                start--
            }
            val p = prefix(matches.subList(start, i).map { it.value }) ?: 0
            // Only combine plausible compound ordinals; avoid swallowing unrelated counts.
            val combine = start < i && ((n < 10 && p >= 10 && p % 10 == 0) || (n in 10..90 && p >= 100 && p % 100 == 0) || (n >= 100 && p in 1..9))
            val value = if (!combine) n else if (n >= 100) p * n else p + n
            out.replace(matches[if (combine) start else i].range.first, m.range.last + 1, ordinal(value.toLong()))
        }
        text = out.toString()
            .replace(Regex("(?<![0-9]),|,(?![0-9])"), "፣")
            .replace(';', '፤').replace('፧', '?').replace('？', '?')
            .replace(Regex("(?<![0-9.])\\.(?![0-9.])|(?<=[0-9])\\.(?![0-9.])"), "።")
            .replace(Regex("\\s+([፣፤።?!])"), "$1")
            .replace(Regex("([፣፤።?!])(?=[\\p{L}\\p{N}])"), "$1 ")
        if (final && text.isNotBlank() && text.last() !in "፣፤።?!….") {
            val last = text.substringAfterLast(' ')
            val question = last in setOf("ማን", "ምን", "የት", "መቼ", "ስንት", "ለምን", "እንዴት") || Regex("(?:^|\\s)(?:እንዴት|ለምን|ስንት|መቼ|የት|ማን)\\s+[^።?!]+$").containsMatchIn(text)
            text += if (question) "?" else "።"
        }
        return text
    }
}
