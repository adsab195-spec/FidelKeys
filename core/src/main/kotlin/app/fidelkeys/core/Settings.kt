package app.fidelkeys.core

enum class SpaceMode { CURSOR, SWITCH_LANGUAGE }
enum class OneHanded { OFF, LEFT, RIGHT }

data class KeyboardSettings(
    val themeId: String = ThemeCatalog.DEFAULT_ID,
    val installedThemes: Set<String> = ThemeCatalog.defaultInstalled,
    /** Themes made in Studio (created or imported). */
    val customThemes: List<KeyboardThemeSpec> = emptyList(),
    /** 0.8 .. 1.4 (multiplies the 54dp base key height) */
    val keyHeightScale: Float = 1f,
    /** 0 off, 1 light (system tap), 2 strong */
    val haptic: Int = 1,
    val autocorrect: Boolean = true,
    val suggestions: Boolean = true,
    val clipboard: Boolean = true,
    /** Show a "Paste" chip above the keys right after something is copied / a screenshot is taken. */
    val pasteSuggestion: Boolean = true,
    val ethiopicDigits: Boolean = false,
    /** Swipe the space bar to change language (hold, then drag, to move the cursor). */
    val spaceMode: SpaceMode = SpaceMode.SWITCH_LANGUAGE,
    /** Dedicated 1-0 row above the letters. */
    val numberRow: Boolean = true,
    val oneHanded: OneHanded = OneHanded.OFF,
)
