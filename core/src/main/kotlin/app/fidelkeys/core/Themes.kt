package app.fidelkeys.core

enum class KeyShape { ROUNDED, PILL, FLAT }
enum class ThemeCategory { COLOR, PLAIN }
enum class Brightness { LIGHT, DARK, AMOLED }

/** Pure data (ARGB longs) so the theme engine ports to any UI toolkit. */
data class KeyboardThemeSpec(
    val id: String,
    val name: String,
    val category: ThemeCategory,
    val brightness: Brightness,
    /** One color = solid. Several = gradient (or hard stripes when [stripes]). */
    val background: List<Long>,
    val stripes: Boolean = false,
    val key: Long,
    val keyFunction: Long,
    val keyPressed: Long,
    val text: Long,
    val hint: Long,
    val accent: Long,
    val accentText: Long,
    val shape: KeyShape = KeyShape.ROUNDED,
)

enum class ThemeFilter(val label: String) {
    ALL("All"), COLOR("Color / Gradient"), PLAIN("Plain / Solid"),
    LIGHT("Light"), DARK("Dark"), AMOLED("AMOLED");

    fun matches(t: KeyboardThemeSpec) = when (this) {
        ALL -> true
        COLOR -> t.category == ThemeCategory.COLOR
        PLAIN -> t.category == ThemeCategory.PLAIN
        LIGHT -> t.brightness == Brightness.LIGHT
        DARK -> t.brightness == Brightness.DARK
        AMOLED -> t.brightness == Brightness.AMOLED
    }
}

object ThemeCatalog {
    private fun solid(id: String, name: String, br: Brightness, bg: Long, key: Long, fn: Long, pressed: Long,
                      text: Long, hint: Long, accent: Long, accentText: Long, shape: KeyShape = KeyShape.ROUNDED) =
        KeyboardThemeSpec(id, name, ThemeCategory.PLAIN, br, listOf(bg), false, key, fn, pressed, text, hint, accent, accentText, shape)

    private fun grad(id: String, name: String, br: Brightness, bg: List<Long>, key: Long, fn: Long, pressed: Long,
                     text: Long, hint: Long, accent: Long, accentText: Long, stripes: Boolean = false,
                     shape: KeyShape = KeyShape.ROUNDED) =
        KeyboardThemeSpec(id, name, ThemeCategory.COLOR, br, bg, stripes, key, fn, pressed, text, hint, accent, accentText, shape)

    val all: List<KeyboardThemeSpec> = listOf(
        solid("round_light", "Round Light", Brightness.LIGHT, 0xFFD9D9DC, 0xFFFFFFFF, 0xFFC4C4C9, 0xFFB0B0B6,
            0xFF202124, 0xFF70757A, 0xFF2F6BFF, 0xFFFFFFFF, KeyShape.ROUNDED),
        solid("round_dark", "Round Dark", Brightness.DARK, 0xFF0F0F11, 0xFF37383D, 0xFF1D1E22, 0xFF55565D,
            0xFFF1F1F3, 0xFF9AA0A6, 0xFF8AB4FF, 0xFF0B1B3A, KeyShape.ROUNDED),
        solid("cool", "Cool", Brightness.LIGHT, 0xFF9FB1C4, 0xFFDCE4EC, 0xFFB7C5D3, 0xFF8FA3B8,
            0xFF2A3947, 0xFF5F7285, 0xFF4F7CAC, 0xFFFFFFFF),
        grad("smooth", "Smooth", Brightness.DARK, listOf(0xFF0E0E10, 0xFF1C1C20), 0xFF2A2A2E, 0xFF1C1C1F, 0xFF4A4A50,
            0xFFEAEAEA, 0xFF8E8E93, 0xFF8AB4FF, 0xFF0B1B3A),
        solid("sublime", "Sublime", Brightness.LIGHT, 0xFFF2F2F2, 0xFFFFFFFF, 0xFFE4E4E6, 0xFFCFCFD3,
            0xFF1B1B1D, 0xFF8A8A8F, 0xFF0A84FF, 0xFFFFFFFF, KeyShape.FLAT),
        solid("sublime_red", "Sublime Red", Brightness.DARK, 0xFFA52A2A, 0xFFB94A4A, 0xFF8F2323, 0xFFD06A6A,
            0xFFFFFFFF, 0xFFF0C0C0, 0xFFFFFFFF, 0xFF5A1414, KeyShape.FLAT),
        solid("sublime_teal", "Sublime Teal", Brightness.DARK, 0xFF0C8F8A, 0xFF2AA9A3, 0xFF0A7773, 0xFF58C4BF,
            0xFFFFFFFF, 0xFFCFF3F1, 0xFFFFFFFF, 0xFF06302E, KeyShape.FLAT),
        solid("sublime_dark", "Sublime Dark", Brightness.DARK, 0xFF2B2E33, 0xFF3B4047, 0xFF24272B, 0xFF565C65,
            0xFFDDE3EA, 0xFF8C96A3, 0xFF5AA9FF, 0xFF08121F, KeyShape.FLAT),
        solid("amoled", "AMOLED Black", Brightness.AMOLED, 0xFF000000, 0xFF141414, 0xFF0A0A0A, 0xFF2E2E2E,
            0xFFFFFFFF, 0xFF7A7A7A, 0xFF00E5A0, 0xFF00251A),
        // ---- "New themes" (installable from the New Themes tab) ----
        grad("selam", "Selam Stripes", Brightness.LIGHT, listOf(0xFF078930, 0xFFFCDD09, 0xFFDA121D),
            0xCCFFFFFF, 0x99FFFFFF, 0xFFFFFFFF, 0xFF111111, 0xFF444444, 0xFF0F47AF, 0xFFFFFFFF, stripes = true),
        grad("aurora", "Aurora", Brightness.DARK, listOf(0xFF0F2027, 0xFF203A43, 0xFF2C5364),
            0x33FFFFFF, 0x22FFFFFF, 0x66FFFFFF, 0xFFFFFFFF, 0xB3FFFFFF, 0xFF00E5FF, 0xFF00252B, shape = KeyShape.PILL),
        grad("sunset", "Sunset", Brightness.DARK, listOf(0xFFFF512F, 0xFFDD2476),
            0x33FFFFFF, 0x22FFFFFF, 0x66FFFFFF, 0xFFFFFFFF, 0xCCFFFFFF, 0xFFFFFFFF, 0xFF8A1F3D),
        grad("ocean", "Ocean", Brightness.LIGHT, listOf(0xFF2193B0, 0xFF6DD5ED),
            0x66FFFFFF, 0x40FFFFFF, 0xAAFFFFFF, 0xFF08293D, 0xFF2D5568, 0xFF08293D, 0xFFFFFFFF),
        grad("forest", "Forest", Brightness.DARK, listOf(0xFF134E5E, 0xFF71B280),
            0x33FFFFFF, 0x22FFFFFF, 0x66FFFFFF, 0xFFFFFFFF, 0xCCFFFFFF, 0xFFFFFFFF, 0xFF134E5E),
        grad("rose", "Rose Dusk", Brightness.LIGHT, listOf(0xFFE8CBC0, 0xFF636FA4),
            0x77FFFFFF, 0x44FFFFFF, 0xBBFFFFFF, 0xFF2B2B3A, 0xFF4F4F66, 0xFF2B2B3A, 0xFFFFFFFF),
        grad("neon", "Neon Night", Brightness.DARK, listOf(0xFF0F0C29, 0xFF302B63, 0xFF24243E),
            0x3300E5FF, 0x2200E5FF, 0x6600E5FF, 0xFFE0F7FF, 0xFF8FB8C8, 0xFFFF2E93, 0xFFFFFFFF, shape = KeyShape.PILL),
        solid("paper", "Paper", Brightness.LIGHT, 0xFFF7F3EA, 0xFFFFFFFF, 0xFFEAE3D3, 0xFFD8CFBA,
            0xFF3B342A, 0xFF8D8372, 0xFF8D6E63, 0xFFFFFFFF, KeyShape.FLAT),
    )

    val defaultInstalled: Set<String> = all.take(9).map { it.id }.toSet()
    fun byId(id: String): KeyboardThemeSpec = all.firstOrNull { it.id == id } ?: all[1]
}
