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

    @Test fun everyThemeIsInTheDefaultFolder() {
        assertEquals(ThemeCatalog.all.size, ThemeCatalog.defaultInstalled.size)
        assertTrue(ThemeCatalog.all.all { it.id in ThemeCatalog.defaultInstalled })
        listOf("cocoa", "denim", "windows_blue", "retro_pink").forEach { assertTrue(it in ThemeCatalog.defaultInstalled) }
    }

    @Test fun texturedDarkThemesHaveShadowsAndAreDark() {
        val ids = listOf("carbon_fiber", "brushed_steel", "halftone_midnight", "obsidian_gloss", "gunmetal_3d",
            "neon_carbon", "espresso", "forest_night", "crimson_noir", "deep_ocean", "violet_haze")
        ids.forEach {
            val th = ThemeCatalog.byId(it)
            assertEquals(it, th.id)
            assertTrue(th.brightness != Brightness.LIGHT)
            assertTrue(th.texture != KeyTexture.NONE)
            assertTrue(it in ThemeCatalog.defaultInstalled)
        }
        assertTrue(ids.count { ThemeCatalog.byId(it).shadow } >= 8)
    }

    @Test fun stylepackThemesUseNewShapes() {
        assertEquals(KeyStyle.STITCHED, ThemeCatalog.byId("denim").keyStyle)
        assertEquals(KeyShape.CIRCLE, ThemeCatalog.byId("retro_pink").shape)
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

class AutocorrectSafetyTest {
    @Test fun neverProducesShorterWordOrChangesFirstLetter() {
        val p = Predictor()
        p.loadWords(Lang.EN, listOf("that 500", "the 900", "men 400", "email 300", "him 400", "year 400", "hello 300", "help 400"))
        assertEquals(null, p.autocorrect(Lang.EN, "thata"))  // would drop a letter
        assertEquals(null, p.autocorrect(Lang.EN, "amen"))   // first letter differs
        assertEquals(null, p.autocorrect(Lang.EN, "hmm"))    // 3 letters, not a swap
        assertEquals("the", p.autocorrect(Lang.EN, "teh"))   // swapped pair still fixed
        assertEquals("hello", p.autocorrect(Lang.EN, "hllo")) // missing letter still fixed
    }

    @Test fun namesAndBrandsAreLeftAlone() {
        assertTrue(!KeyboardController.mayAutocorrect("Abebe", "Hi "))
        assertTrue(!KeyboardController.mayAutocorrect("iPhone", ""))
        assertTrue(KeyboardController.mayAutocorrect("Teh", ""))
        assertTrue(KeyboardController.mayAutocorrect("Teh", "Hi. "))
        assertTrue(KeyboardController.mayAutocorrect("teh", "Hi "))
    }
}
