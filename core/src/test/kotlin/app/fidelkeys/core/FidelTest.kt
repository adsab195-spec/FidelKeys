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

    @Test fun numerals() {
        assertEquals(s(0x137B, 0x1373, 0x136B), EthiopicNumerals.fromInt(123))        // ፻፳፫
        assertEquals(s(0x1373, 0x137B, 0x1373, 0x136C), EthiopicNumerals.fromInt(2024)) // ፳፻፳፬
        assertEquals(s(0x137C), EthiopicNumerals.fromInt(10000))                      // ፼
        assertEquals(s(0x1372), EthiopicNumerals.fromInt(10))                         // ፲
        assertEquals(s(0x1369), EthiopicNumerals.fromInt(1))                          // ፩
    }
}
