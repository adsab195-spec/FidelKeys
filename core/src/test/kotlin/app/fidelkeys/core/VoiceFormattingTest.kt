package app.fidelkeys.core

import kotlin.test.Test
import kotlin.test.assertEquals

class VoiceFormattingTest {
    @Test fun numbersAboveNineInCommonSpellings() {
        val cases = mapOf(
            "አስር" to "10", "አስራ አምስት" to "15", "አስራአምስት" to "15", "ሃያሶስት" to "23", "ሠላሳ" to "30",
            "ዓርባ" to "40", "አምሳ" to "50", "ስድሳ" to "60", "ሠባ" to "70", "ሁለትመቶ" to "200",
            "አንድ መቶ ሃያ አምስት" to "125", "ሁለት ሺ ሃያ ስድስት" to "2026",
        )
        for ((said, digits) in cases) assertEquals(digits, VoiceFormatting.format(said), said)
        assertEquals("አስራት", VoiceFormatting.format("አስራት"))   // an ordinary word, not a number
    }
}
