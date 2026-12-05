package app.fidelkeys.core

import kotlin.test.Test
import kotlin.test.assertEquals

class TextStylesTest {
    @Test fun stylesMapLettersOnly() {
        assertEquals("Ab 1", TextStyles.apply(0, "Ab 1"))
        assertEquals("\uD835\uDDD4\uD835\uDDEF 1", TextStyles.apply(1, "Ab 1")) // sans bold A b
        assertEquals("ሰላም", TextStyles.apply(5, "ሰላም"))
    }
}
