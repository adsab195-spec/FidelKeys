package app.fidelkeys.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal fun s(vararg cps: Int) = String(cps, 0, cps.size)

class FidelTest {
    @Test fun vowelOrdersAreConsecutive() {
        assertEquals(s(0x1208, 0x1209, 0x120A, 0x120B, 0x120C, 0x120D, 0x120E, 0x120F), Fidel.forms('\u1208').joinToString(""))
    }

    @Test fun eighthFormOfKaIsLabializedA() {
        assertEquals(s(0x12A8, 0x12A9, 0x12AA, 0x12AB, 0x12AC, 0x12AD, 0x12AE, 0x12B3), Fidel.forms('\u12A8').joinToString("")) // ከ ... ኮ ኳ
        assertEquals('\u1263', Fidel.forms('\u1260')[3])
        assertEquals('\u120F', Fidel.forms('\u1208')[7]) // ሏ unchanged for ordinary bases
    }

    @Test fun labiovelars() {
        assertEquals(5, Fidel.labiovelarForms('\u1240').size)
        assertTrue(Fidel.labiovelarForms('\u1208').isEmpty())
    }

    @Test fun homophonesFold() {
        assertEquals(Fidel.homophoneKey(s(0x1230, 0x120B)), Fidel.homophoneKey(s(0x1220, 0x120B))) // ሰ vs ሠ
        assertEquals(Fidel.homophoneKey(s(0x1200)), Fidel.homophoneKey(s(0x1210)))                  // ሀ vs ሐ
    }

    @Test fun labiovelarAndKhSeriesFold() {
        assertEquals(Fidel.homophoneKey(s(0x1218, 0x1308 + 6)), Fidel.homophoneKey(s(0x1218, 0x1310))) // መንጎል-style: ጎ ~ ጐ
        assertEquals(Fidel.homophoneKey(s(0x1213, 0x12EB)), Fidel.homophoneKey(s(0x12BB, 0x12EB)))     // ሓ ~ ኻ
        assertEquals(Fidel.homophoneKey(s(0x1206)), Fidel.homophoneKey(s(0x12BE)))                     // ሆ ~ ኾ
    }

    @Test fun keysReturnSameInstanceWhenNothingFolds() {
        val w = s(0x1208, 0x121D)
        assertTrue(Fidel.homophoneKey(w) === w)
    }

    @Test fun numerals() {
        assertEquals(s(0x137B, 0x1373, 0x136B), EthiopicNumerals.fromInt(123))        // ፻፳፫
        assertEquals(s(0x1373, 0x137B, 0x1373, 0x136C), EthiopicNumerals.fromInt(2024)) // ፳፻፳፬
        assertEquals(s(0x137C), EthiopicNumerals.fromInt(10000))                      // ፼
        assertEquals(s(0x1372), EthiopicNumerals.fromInt(10))                         // ፲
        assertEquals(s(0x1369), EthiopicNumerals.fromInt(1))                          // ፩
    }
}

class AlternatesTest {
    private fun key(id: String) = (Layouts.amharic + Layouts.english + Layouts.symbols.flatten()).flatten().first { it.id == id }

    @Test fun englishVowelsHaveAccentsAndUppercaseFollowsShift() {
        val lower = Alternates.forKey(key("ea")).map { it.label }
        assertTrue("á" in lower)
        val upper = Alternates.forKey(key("ea"), upper = true).map { it.label }
        assertTrue("Á" in upper)
    }

    @Test fun topRowHasNoDigitAlternates() {
        assertTrue(Alternates.forKey(key("eq")).none { it.label[0].isDigit() })
        assertEquals(null, key("eq").hint)
    }

    @Test fun amharicHomophonesAndLabiovelars() {
        val ha = Alternates.forKey(key("s${0x1200}")).map { it.label }
        assertEquals(s(0x1280), ha.first())   // ኀ first (existing long-press)
        assertTrue(s(0x1210) in ha)           // ሐ
        val ka = Alternates.forKey(key("s${0x12A8}")).map { it.label }
        assertTrue(s(0x12B3) in ka)           // ኳ
    }

    @Test fun neverMoreThanSeven() {
        assertTrue((Layouts.amharic + Layouts.english).flatten().all { Alternates.forKey(it).size <= 7 })
    }
}
