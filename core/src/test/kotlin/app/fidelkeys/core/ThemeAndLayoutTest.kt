package app.fidelkeys.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ThemeAndLayoutTest {
    @Test fun themeIdsAreUnique() {
        val ids = ThemeCatalog.all.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
    }

    @Test fun newKeyStylesExistAndPaletteThemeHasColors() {
        assertTrue(ThemeCatalog.all.any { it.keyStyle == KeyStyle.RAISED })
        assertTrue(ThemeCatalog.all.any { it.keyStyle == KeyStyle.GRADIENT })
        assertTrue(ThemeCatalog.all.any { it.keyStyle == KeyStyle.OUTLINE })
        assertTrue(ThemeCatalog.byId("rainbow").palette.size >= 4)
        assertTrue(ThemeCatalog.byId("graphite3d").keyEdge != 0L)
    }

    @Test fun existingInstalledThemesUnchanged() {
        assertEquals(9, ThemeCatalog.defaultInstalled.size)
        assertTrue("graphite3d" !in ThemeCatalog.defaultInstalled)
    }

    @Test fun numberRowHasTenDigits() {
        assertEquals("1234567890", Layouts.numberRow.joinToString("") { it.label })
    }

    @Test fun fidelKeysWithHiddenFormsShowACornerHint() {
        val keys = Layouts.amharic.flatten()
        fun hint(cp: Int) = keys.first { it.id == "s$cp" }.hint
        assertEquals("\u1280", hint(0x1200)) // ሀ -> ኀ
        assertEquals("\u1248", hint(0x1240)) // ቀ -> ቈ
        assertEquals("\u12B0", hint(0x12A8)) // ከ -> ኰ
    }

    @Test fun newDefaults() {
        assertEquals(SpaceMode.SWITCH_LANGUAGE, KeyboardSettings().spaceMode)
        assertTrue(KeyboardSettings().numberRow)
    }
}
