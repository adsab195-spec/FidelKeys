package app.fidelkeys.core

/** CIRCLE = round typewriter keys (narrow keys become true circles, wide keys such as the space bar stay pills). */
enum class KeyShape { ROUNDED, PILL, FLAT, BUBBLE, CIRCLE }

/**
 * How a key face is painted.
 * FLAT = one color; GRADIENT = soft top-to-bottom shading; RAISED = shaded face on a darker lip (3D, like a physical key);
 * OUTLINE = flat face with a colored border (neon / glass looks); STITCHED = flat face with a dashed border (denim seam).
 */
enum class KeyStyle { FLAT, GRADIENT, RAISED, OUTLINE, STITCHED }
/**
 * Surface pattern drawn over a key face (dark themes only; light themes always stay flat).
 * SHEEN = two-tone gloss (flat keys only); BRUSHED = fine horizontal metal lines; CARBON = woven diagonal grid;
 * DOTS = halftone / stipple dots; NONE = no pattern.
 */
enum class KeyTexture { NONE, SHEEN, BRUSHED, CARBON, DOTS }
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
    val keyStyle: KeyStyle = KeyStyle.FLAT,
    /** Lighter top of a GRADIENT / RAISED key face (0 = derive from [key]). */
    val keyTop: Long = 0,
    /** Darker lip under a RAISED key (0 = derive from [key]). */
    val keyEdge: Long = 0,
    /** Border color for OUTLINE keys (0 = none). */
    val border: Long = 0,
    /** When not empty, letter keys cycle through these colors (rainbow / candy keyboards). */
    val palette: List<Long> = emptyList(),
    /** Optional overrides when the text on keys must differ from the text on the bar (0 = use [text] / [hint]). */
    val keyText: Long = 0,
    val keyHint: Long = 0,
    val functionText: Long = 0,
    /** Space-bar caption and the "other language" hint, when the default hint/accent do not read on the key face (0 = default). */
    val spaceText: Long = 0,
    val spaceAccent: Long = 0,
    /** Pattern over the key faces; SHEEN is the default look of flat dark themes. */
    val texture: KeyTexture = KeyTexture.SHEEN,
    /** Soft drop shadow under each key (not used by RAISED keys, which have their own lip). */
    val shadow: Boolean = false,
    /** Frosted "Apple glass" keys: translucent face, bright rim, soft top light. */
    val glass: Boolean = false,
    /** Corner radius in dp for ROUNDED / FLAT / BUBBLE shapes (0 = the shape's default). Used by Studio themes. */
    val radius: Float = 0f,
    /** Optional photo background (file name in the app's private storage, "" = none). Crop = zoom + pan. */
    val bgImage: String = "",
    val bgBlur: Float = 0f,      // 0..25
    val bgOpacity: Float = 1f,   // 0..1
    val bgZoom: Float = 1f,      // 1..3
    val bgPanX: Float = 0f,      // -1..1
    val bgPanY: Float = 0f,      // -1..1
    /** Pattern over the background: 0 none, 1 dots, 2 grid, 3 lines, 4 cross, 5 noise. */
    val bgTexture: Int = 0,
    val bgTextureAlpha: Float = 0.12f,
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

    private fun fancy(id: String, name: String, br: Brightness, bg: List<Long>, key: Long, fn: Long, pressed: Long,
                      text: Long, hint: Long, accent: Long, accentText: Long, style: KeyStyle,
                      shape: KeyShape = KeyShape.ROUNDED, keyTop: Long = 0, keyEdge: Long = 0, border: Long = 0,
                      palette: List<Long> = emptyList(), keyText: Long = 0, keyHint: Long = 0, functionText: Long = 0,
                      spaceText: Long = 0, spaceAccent: Long = 0,
                      category: ThemeCategory = ThemeCategory.COLOR,
                      texture: KeyTexture = KeyTexture.SHEEN, shadow: Boolean = false) =
        KeyboardThemeSpec(id, name, category, br, bg, false, key, fn, pressed, text, hint, accent, accentText, shape,
            style, keyTop, keyEdge, border, palette, keyText, keyHint, functionText, spaceText, spaceAccent,
            texture, shadow)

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

        // ---- Raised / gradient / colorful key themes ----
        fancy("graphite3d", "Graphite 3D", Brightness.DARK, listOf(0xFF3A3F45),
            key = 0xFF50565C, fn = 0xFF3E4349, pressed = 0xFF6F757C, text = 0xFFFFFFFF, hint = 0xFFB4BAC1,
            accent = 0xFF6EC1FF, accentText = 0xFF06233A, style = KeyStyle.RAISED, keyTop = 0xFF646A71, keyEdge = 0xFF272A2E,
            category = ThemeCategory.PLAIN),
        fancy("pitch_blue", "Pitch Blue", Brightness.AMOLED, listOf(0xFF000000),
            key = 0xFF2A2A2D, fn = 0xFF1A1A1C, pressed = 0xFF4A4A50, text = 0xFFEFEFF1, hint = 0xFF8E8E96,
            accent = 0xFF4FC3F7, accentText = 0xFF00212F, style = KeyStyle.GRADIENT, keyTop = 0xFF3A3A3E,
            category = ThemeCategory.PLAIN),
        fancy("rainbow", "Rainbow Keys", Brightness.DARK, listOf(0xFF15121F, 0xFF241C3A),
            key = 0xFF332D4D, fn = 0xFF3B3558, pressed = 0xFF5A5380, text = 0xFFFFFFFF, hint = 0xFFC9C3E6,
            accent = 0xFFFFE066, accentText = 0xFF2A2300, style = KeyStyle.RAISED, shape = KeyShape.BUBBLE,
            keyEdge = 0x66000000,
            palette = listOf(0xFFFF8FA3, 0xFFFFB86B, 0xFFFFE066, 0xFF7BE495, 0xFF74C0FC, 0xFFB197FC),
            keyText = 0xFF1B1530, keyHint = 0xAA1B1530, functionText = 0xFFFFFFFF),

        // ---- Bubble themes: white ----
        fancy("pastel_white", "Pastel Pop White", Brightness.LIGHT, listOf(0xFFFFFFFF, 0xFFF1F3FA),
            key = 0xFFFFFFFF, fn = 0xFFE6E8F2, pressed = 0xFFD0D3E6, text = 0xFF2A2540, hint = 0xFF7A7690,
            accent = 0xFF6C5CE7, accentText = 0xFFFFFFFF, style = KeyStyle.RAISED, shape = KeyShape.BUBBLE,
            keyTop = 0xFFFFFFFF, keyEdge = 0x55000000,
            palette = listOf(0xFFFFB3C1, 0xFFFFD6A5, 0xFFFDFFB6, 0xFFCAFFBF, 0xFF9BF6FF, 0xFFBDB2FF),
            keyText = 0xFF2A2540, keyHint = 0xAA2A2540),
        fancy("cotton_white", "Cotton Candy White", Brightness.LIGHT, listOf(0xFFFFFFFF, 0xFFFDF2F8),
            key = 0xFFFFFFFF, fn = 0xFFF3E4EF, pressed = 0xFFE6C4DA, text = 0xFF3B2A4A, hint = 0xFF8A7498,
            accent = 0xFFFF5C93, accentText = 0xFFFFFFFF, style = KeyStyle.RAISED, shape = KeyShape.BUBBLE,
            keyTop = 0xFFFFFFFF, keyEdge = 0x44B05A86,
            palette = listOf(0xFFFFC2D4, 0xFFC7E9FF, 0xFFD9F7E8, 0xFFFFE0F0, 0xFFD6EBFF, 0xFFE6D9FF),
            keyText = 0xFF3B2A4A, keyHint = 0xAA3B2A4A),
        fancy("clean_white", "Clean White Bubble", Brightness.LIGHT, listOf(0xFFF4F5F7),
            key = 0xFFFFFFFF, fn = 0xFFE3E5EA, pressed = 0xFFD5D8DF, text = 0xFF1C1D22, hint = 0xFF80838C,
            accent = 0xFF3D7BFF, accentText = 0xFFFFFFFF, style = KeyStyle.RAISED, shape = KeyShape.BUBBLE,
            keyTop = 0xFFFFFFFF, keyEdge = 0xFFC9CCD3, category = ThemeCategory.PLAIN),
        // ---- Bubble themes: dark ----
        fancy("neon_dark", "Neon Pop Dark", Brightness.DARK, listOf(0xFF0A0A0F, 0xFF14121F),
            key = 0xFF23212F, fn = 0xFF1B1A26, pressed = 0xFF4A4668, text = 0xFFF4F2FF, hint = 0xFFA9A5C8,
            accent = 0xFF00F5A0, accentText = 0xFF00251A, style = KeyStyle.RAISED, shape = KeyShape.BUBBLE,
            keyEdge = 0x88000000,
            palette = listOf(0xFFFF4D6D, 0xFFFF9E00, 0xFFFFE600, 0xFF00F5A0, 0xFF00B4FF, 0xFFB14DFF),
            keyText = 0xFF0A0A0F, keyHint = 0xAA0A0A0F, functionText = 0xFFF4F2FF),
        fancy("midnight_candy", "Midnight Candy", Brightness.DARK, listOf(0xFF0B1230, 0xFF1A1245),
            key = 0xFF272C5A, fn = 0xFF1E2350, pressed = 0xFF5A62B0, text = 0xFFFFFFFF, hint = 0xFFB4B9E8,
            accent = 0xFFFFD166, accentText = 0xFF2A1F00, style = KeyStyle.RAISED, shape = KeyShape.BUBBLE,
            keyEdge = 0x88000000,
            palette = listOf(0xFFEF476F, 0xFFFB8500, 0xFFE0A100, 0xFF06A77D, 0xFF2D9CDB, 0xFF9B5DE5),
            keyText = 0xFFFFFFFF, keyHint = 0xCCFFFFFF, functionText = 0xFFFFFFFF),
        fancy("ocean_dark", "Ocean Bubble Dark", Brightness.DARK, listOf(0xFF04111F, 0xFF082640),
            key = 0xFF0B3558, fn = 0xFF0A2A47, pressed = 0xFF1F6AA5, text = 0xFFE6F6FF, hint = 0xFF8FB8D6,
            accent = 0xFF4CC9F0, accentText = 0xFF03202E, style = KeyStyle.RAISED, shape = KeyShape.BUBBLE,
            keyEdge = 0x88000000,
            palette = listOf(0xFF0077B6, 0xFF0096C7, 0xFF1A759F, 0xFF168AAD, 0xFF2A6F97, 0xFF0A9396),
            keyText = 0xFFFFFFFF, keyHint = 0xCCFFFFFF, functionText = 0xFFE6F6FF),
        // ---- Metallic ----
        fancy("silver_chrome", "Silver Chrome", Brightness.LIGHT, listOf(0xFFB5BBC2, 0xFFE3E6EA),
            key = 0xFFC3C9CF, fn = 0xFFA6ADB4, pressed = 0xFF9AA1A8, text = 0xFF1B1F24, hint = 0xFF4D545B,
            accent = 0xFF2F6BFF, accentText = 0xFFFFFFFF, style = KeyStyle.RAISED, keyTop = 0xFFFAFBFC, keyEdge = 0xFF6B7178),
        fancy("titanium", "Titanium", Brightness.DARK, listOf(0xFF15171B, 0xFF23262C),
            key = 0xFF767D87, fn = 0xFF3A3E45, pressed = 0xFFA3AAB5, text = 0xFFEAEFF5, hint = 0xFF9AA3AF,
            accent = 0xFF7CC4FF, accentText = 0xFF031A33, style = KeyStyle.RAISED, keyTop = 0xFFC3CAD3, keyEdge = 0xFF08090B,
            keyText = 0xFF0F1114, keyHint = 0xFF2A2E34, functionText = 0xFFEAEFF5, spaceText = 0xFF2A2E34, spaceAccent = 0xFF0B5FD0),
        fancy("gold_bullion", "Gold Bullion", Brightness.DARK, listOf(0xFF2A1E05, 0xFF5A410C),
            key = 0xFFC9962F, fn = 0xFF7A5812, pressed = 0xFFE8B84A, text = 0xFFFFE9A8, hint = 0xFFD4B96A,
            accent = 0xFFFFE08A, accentText = 0xFF2A1C00, style = KeyStyle.RAISED, keyTop = 0xFFFFE9A6, keyEdge = 0xFF4A3205,
            keyText = 0xFF2A1C00, keyHint = 0xFF5C4310, functionText = 0xFFFFF1C4, spaceText = 0xFF4A3205, spaceAccent = 0xFF7A2E00),
        fancy("rose_gold", "Rose Gold", Brightness.DARK, listOf(0xFF2E1A1F, 0xFF5A3840),
            key = 0xFFD58E98, fn = 0xFF8A4D58, pressed = 0xFFEFB0B8, text = 0xFFFFE3E8, hint = 0xFFD9A5AE,
            accent = 0xFFFFD0D8, accentText = 0xFF4A1C26, style = KeyStyle.RAISED, keyTop = 0xFFFBD9DE, keyEdge = 0xFF4A2A30,
            keyText = 0xFF35151B, keyHint = 0xFF6A3640, functionText = 0xFFFFF0F2, spaceText = 0xFF4A2028, spaceAccent = 0xFF8A1F3A),
        fancy("copper", "Copper", Brightness.DARK, listOf(0xFF1C0F07, 0xFF3F2210),
            key = 0xFFC37A45, fn = 0xFF7A4322, pressed = 0xFFE49A66, text = 0xFFFFE6D1, hint = 0xFFD9A57F,
            accent = 0xFFFFB27A, accentText = 0xFF2B1202, style = KeyStyle.RAISED, keyTop = 0xFFF7BE90, keyEdge = 0xFF3D1C0A,
            keyText = 0xFF2B1202, keyHint = 0xFF5E3318, functionText = 0xFFFFEBDB, spaceText = 0xFF3D1C0A, spaceAccent = 0xFF8A3200),
        fancy("holo_metal", "Holo Metallic", Brightness.DARK, listOf(0xFF111217, 0xFF1B1D26),
            key = 0xFF2C2F3A, fn = 0xFF262933, pressed = 0xFF555A6B, text = 0xFFEDEFF5, hint = 0xFFA3A8B8,
            accent = 0xFFE9C46A, accentText = 0xFF2A2100, style = KeyStyle.RAISED, shape = KeyShape.BUBBLE, keyEdge = 0x88000000,
            palette = listOf(0xFFC9CFD8, 0xFFE9C46A, 0xFFE5A3AC, 0xFFD08556, 0xFF9AA5B5, 0xFFEFDFAE),
            keyText = 0xFF15130D, keyHint = 0xAA15130D, functionText = 0xFFEDEFF5),
        fancy("candy", "Candy Pop", Brightness.LIGHT, listOf(0xFFFF9A9E, 0xFFFECFEF, 0xFFA1C4FD),
            key = 0xFFFFFFFF, fn = 0xFFFFD6EA, pressed = 0xFFFFC2DE, text = 0xFF4A2040, hint = 0xFF8A5A7C,
            accent = 0xFFFF4D8D, accentText = 0xFFFFFFFF, style = KeyStyle.RAISED, shape = KeyShape.BUBBLE,
            keyTop = 0xFFFFFFFF, keyEdge = 0x66B0508A),
        fancy("mango", "Mango Sorbet", Brightness.LIGHT, listOf(0xFFFFE259, 0xFFFFA751),
            key = 0x73FFFFFF, fn = 0x4DFFFFFF, pressed = 0xCCFFFFFF, text = 0xFF3A2200, hint = 0xFF6B4410,
            accent = 0xFFD9480F, accentText = 0xFFFFFFFF, style = KeyStyle.OUTLINE, shape = KeyShape.BUBBLE,
            border = 0x99FFFFFF),
        fancy("mint", "Fresh Mint", Brightness.LIGHT, listOf(0xFFD4FC79, 0xFF96E6A1),
            key = 0xFFFFFFFF, fn = 0xFFE3F7D3, pressed = 0xFFC8EFC9, text = 0xFF12351F, hint = 0xFF4C7A5A,
            accent = 0xFF0BA360, accentText = 0xFFFFFFFF, style = KeyStyle.RAISED, keyTop = 0xFFFFFFFF, keyEdge = 0x6638A169),
        fancy("lavender", "Lavender Dream", Brightness.LIGHT, listOf(0xFFE0C3FC, 0xFF8EC5FC),
            key = 0xB3FFFFFF, fn = 0x80FFFFFF, pressed = 0xE6FFFFFF, text = 0xFF2B2358, hint = 0xFF5B518F,
            accent = 0xFF7F5AF0, accentText = 0xFFFFFFFF, style = KeyStyle.GRADIENT, shape = KeyShape.BUBBLE,
            keyTop = 0xE6FFFFFF),
        fancy("skyline", "Skyline", Brightness.LIGHT, listOf(0xFF89F7FE, 0xFF66A6FF),
            key = 0xFFFFFFFF, fn = 0xFFD9ECFF, pressed = 0xFFBFDDFF, text = 0xFF0D2B52, hint = 0xFF4A6A94,
            accent = 0xFF1565FF, accentText = 0xFFFFFFFF, style = KeyStyle.RAISED, keyTop = 0xFFFFFFFF, keyEdge = 0x66306BB8),
        fancy("cyber", "Cyber Pink", Brightness.DARK, listOf(0xFF0B0B1A, 0xFF1F0B35),
            key = 0xFF1C1633, fn = 0xFF140F26, pressed = 0xFF3A2A66, text = 0xFFFFF0FA, hint = 0xFF67E8F9,
            accent = 0xFFFF2E93, accentText = 0xFFFFFFFF, style = KeyStyle.OUTLINE, border = 0xCCFF2E93),
        fancy("royal", "Royal Gold", Brightness.DARK, listOf(0xFF0D0D14),
            key = 0xFF23212C, fn = 0xFF17161D, pressed = 0xFF3B3848, text = 0xFFF5D98B, hint = 0xFFB89B4A,
            accent = 0xFFE6B422, accentText = 0xFF221A00, style = KeyStyle.RAISED, keyTop = 0xFF2F2C3A, keyEdge = 0xFF000000),
        fancy("buna", "Buna (Coffee)", Brightness.DARK, listOf(0xFF3E2723, 0xFF5D4037),
            key = 0xFF8D6E63, fn = 0xFF6D4C41, pressed = 0xFFB08F82, text = 0xFFFFF3E0, hint = 0xFFE0D2CC,
            accent = 0xFFFFB74D, accentText = 0xFF2B1A00, style = KeyStyle.RAISED, keyTop = 0xFFA1887F, keyEdge = 0xFF2B1A15),
        fancy("berry", "Berry Blast", Brightness.DARK, listOf(0xFF3A1C71, 0xFFD76D77, 0xFFFFAF7B),
            key = 0x40FFFFFF, fn = 0x26FFFFFF, pressed = 0x80FFFFFF, text = 0xFFFFFFFF, hint = 0xFFFFE9F0,
            accent = 0xFFFFFFFF, accentText = 0xFF5A1850, style = KeyStyle.OUTLINE, shape = KeyShape.BUBBLE,
            border = 0x66FFFFFF),

        // ---- Style-pack themes: cocoa, denim, windows blue, retro typewriter ----
        fancy("cocoa", "Cocoa Rounded", Brightness.DARK, listOf(0xFF141012, 0xFF1D1517),
            key = 0xFF5A3A33, fn = 0xFF2B1F20, pressed = 0xFF8A5E52, text = 0xFFFFEDE6, hint = 0xFFD2AFA4,
            accent = 0xFFE59A84, accentText = 0xFF2B0F08, style = KeyStyle.GRADIENT, shape = KeyShape.ROUNDED,
            keyTop = 0xFF6E4840, functionText = 0xFFFFEDE6, spaceText = 0xFFEBC9BE, spaceAccent = 0xFFFFB9A3),
        fancy("denim", "Denim Stitch", Brightness.DARK, listOf(0xFF1B2D4D, 0xFF223A63),
            key = 0x1AFFFFFF, fn = 0x26FFFFFF, pressed = 0x59FFFFFF, text = 0xFFFFFFFF, hint = 0xFFB9C7E0,
            accent = 0xFFE5484D, accentText = 0xFFFFFFFF, style = KeyStyle.STITCHED, shape = KeyShape.ROUNDED,
            border = 0xCCFFFFFF, functionText = 0xFFFFFFFF, spaceText = 0xFFD7E0F2, spaceAccent = 0xFFFFD27A),
        fancy("fabric", "Fabric", Brightness.DARK, listOf(0xFF101114, 0xFF1C1D20),
            key = 0xFF16161E, fn = 0xFF2F291F, pressed = 0xFF4A4F5C, text = 0xFFB5B5F6, hint = 0xFF8F9DCB,
            accent = 0xFFBA9E76, accentText = 0xFFBA9E76, style = KeyStyle.STITCHED, shape = KeyShape.ROUNDED,
            border = 0xFF333546, texture = KeyTexture.DOTS, shadow = true),
        fancy("windows_blue", "Windows Blue", Brightness.DARK, listOf(0xFF05101F, 0xFF0A2140),
            key = 0x12FFFFFF, fn = 0x08FFFFFF, pressed = 0x4D3FA9FF, text = 0xFFEAF4FF, hint = 0xFF6FA8E0,
            accent = 0xFF2D9CFF, accentText = 0xFFFFFFFF, style = KeyStyle.FLAT, shape = KeyShape.FLAT,
            functionText = 0xFF4DB2FF, spaceText = 0xFF6FA8E0, spaceAccent = 0xFF4DB2FF),
        fancy("retro_pink", "Retro Pink Typewriter", Brightness.LIGHT, listOf(0xFFF3C9CF, 0xFFF0BEC7),
            key = 0xFFFFFFFF, fn = 0xFFF8DDE1, pressed = 0xFFE9B0BA, text = 0xFF5C3A41, hint = 0xFFA77983,
            accent = 0xFFE0607A, accentText = 0xFFFFFFFF, style = KeyStyle.RAISED, shape = KeyShape.CIRCLE,
            keyTop = 0xFFFFFFFF, keyEdge = 0xFFD99AA6, functionText = 0xFF5C3A41, spaceText = 0xFF8A4C59, spaceAccent = 0xFFC2334F),

        // ---- Dark textured themes with key shadows ----
        fancy("carbon_fiber", "Carbon Fiber", Brightness.DARK, listOf(0xFF0B0B0D, 0xFF141417),
            key = 0xFF26272B, fn = 0xFF18191C, pressed = 0xFF4A4B52, text = 0xFFF2F2F4, hint = 0xFF9A9CA3,
            accent = 0xFFFF4D4D, accentText = 0xFFFFFFFF, style = KeyStyle.FLAT, shape = KeyShape.FLAT,
            texture = KeyTexture.CARBON, shadow = true, functionText = 0xFFE0E0E4, spaceText = 0xFFB0B2B9, spaceAccent = 0xFFFF7A7A),
        fancy("brushed_steel", "Brushed Steel", Brightness.DARK, listOf(0xFF16181B, 0xFF22262B),
            key = 0xFF4A5058, fn = 0xFF31363C, pressed = 0xFF79828C, text = 0xFFF5F7FA, hint = 0xFFC2C9D1,
            accent = 0xFFB8C4D2, accentText = 0xFF10151A, style = KeyStyle.GRADIENT, shape = KeyShape.ROUNDED,
            keyTop = 0xFF5E656E, texture = KeyTexture.BRUSHED, shadow = true, functionText = 0xFFF5F7FA,
            spaceText = 0xFFD5DBE2, spaceAccent = 0xFFFFFFFF),
        fancy("halftone_midnight", "Halftone Midnight", Brightness.DARK, listOf(0xFF0A0F24, 0xFF121A3A),
            key = 0xFF232C55, fn = 0xFF161D3E, pressed = 0xFF3F4B8C, text = 0xFFEAF0FF, hint = 0xFF8D9BD6,
            accent = 0xFF6C8CFF, accentText = 0xFF050A1F, style = KeyStyle.FLAT, shape = KeyShape.ROUNDED,
            texture = KeyTexture.DOTS, shadow = true, functionText = 0xFFCBD6FF, spaceText = 0xFF9DAAE0, spaceAccent = 0xFF9FB4FF),
        fancy("obsidian_gloss", "Obsidian Gloss", Brightness.AMOLED, listOf(0xFF000000, 0xFF050507),
            key = 0xFF1A1A1F, fn = 0xFF0E0E11, pressed = 0xFF3A3A44, text = 0xFFF4F4F7, hint = 0xFF8B8B95,
            accent = 0xFFB07CFF, accentText = 0xFF14052B, style = KeyStyle.FLAT, shape = KeyShape.ROUNDED,
            texture = KeyTexture.SHEEN, shadow = true, functionText = 0xFFDADAE2, spaceText = 0xFFA5A5B0, spaceAccent = 0xFFCDA8FF),
        fancy("gunmetal_3d", "Gunmetal 3D", Brightness.DARK, listOf(0xFF111315, 0xFF1B1E21),
            key = 0xFF3A3F45, fn = 0xFF272B30, pressed = 0xFF6A727B, text = 0xFFE8ECF0, hint = 0xFFA3ABB4,
            accent = 0xFF7FD4FF, accentText = 0xFF06151F, style = KeyStyle.RAISED, shape = KeyShape.ROUNDED,
            keyTop = 0xFF4C525A, keyEdge = 0xFF14161A, texture = KeyTexture.BRUSHED, functionText = 0xFFE8ECF0,
            spaceText = 0xFFB6BDC6, spaceAccent = 0xFFA6E3FF),
        fancy("neon_carbon", "Neon Carbon", Brightness.DARK, listOf(0xFF050807, 0xFF0C120F),
            key = 0xFF15191A, fn = 0xFF0D1011, pressed = 0xFF2A3A36, text = 0xFFE6FFF3, hint = 0xFF5FBF94,
            accent = 0xFF2BFFA0, accentText = 0xFF03150C, style = KeyStyle.OUTLINE, shape = KeyShape.ROUNDED,
            border = 0xAA2BFFA0, texture = KeyTexture.CARBON, shadow = true, functionText = 0xFF2BFFA0,
            spaceText = 0xFF5FBF94, spaceAccent = 0xFF7DFFC0),
        fancy("espresso", "Espresso Stipple", Brightness.DARK, listOf(0xFF140D0A, 0xFF1E1410),
            key = 0xFF4A3329, fn = 0xFF2C1E18, pressed = 0xFF7A5646, text = 0xFFFFF1E6, hint = 0xFFC9A895,
            accent = 0xFFE6B566, accentText = 0xFF2A1604, style = KeyStyle.FLAT, shape = KeyShape.ROUNDED,
            texture = KeyTexture.DOTS, shadow = true, functionText = 0xFFFFE3CC, spaceText = 0xFFD9B8A3, spaceAccent = 0xFFFFD08A),
        fancy("forest_night", "Forest Night", Brightness.DARK, listOf(0xFF07110C, 0xFF0F1E16),
            key = 0xFF24402F, fn = 0xFF162A1E, pressed = 0xFF3F6F51, text = 0xFFE9FFF0, hint = 0xFF8FC4A2,
            accent = 0xFF7BE0A2, accentText = 0xFF04180C, style = KeyStyle.FLAT, shape = KeyShape.ROUNDED,
            texture = KeyTexture.SHEEN, shadow = true, functionText = 0xFFCFF5DC, spaceText = 0xFF9DCDAE, spaceAccent = 0xFFA6F2C3),
        fancy("crimson_noir", "Crimson Noir", Brightness.AMOLED, listOf(0xFF000000, 0xFF120508),
            key = 0xFF2A0F14, fn = 0xFF160709, pressed = 0xFF6A2330, text = 0xFFFFE9EC, hint = 0xFFC48790,
            accent = 0xFFFF3B55, accentText = 0xFFFFFFFF, style = KeyStyle.RAISED, shape = KeyShape.ROUNDED,
            keyTop = 0xFF3A171D, keyEdge = 0xFF0A0305, texture = KeyTexture.CARBON, functionText = 0xFFFFC9D0,
            spaceText = 0xFFD39AA3, spaceAccent = 0xFFFF7088),
        fancy("deep_ocean", "Deep Ocean", Brightness.DARK, listOf(0xFF020B16, 0xFF06223A, 0xFF0A3558),
            key = 0xFF14405E, fn = 0xFF0B2A42, pressed = 0xFF2A6E9C, text = 0xFFE6F6FF, hint = 0xFF7FB6D6,
            accent = 0xFF3FD0FF, accentText = 0xFF02131E, style = KeyStyle.FLAT, shape = KeyShape.BUBBLE,
            texture = KeyTexture.BRUSHED, shadow = true, functionText = 0xFFBFE8FF, spaceText = 0xFF8EC4E2, spaceAccent = 0xFF7DE0FF),
        fancy("violet_haze", "Violet Haze", Brightness.DARK, listOf(0xFF0F0818, 0xFF1D1033),
            key = 0xFF3B2763, fn = 0xFF241640, pressed = 0xFF6A4CB0, text = 0xFFF3EAFF, hint = 0xFFB59CE0,
            accent = 0xFFC08CFF, accentText = 0xFF1A0833, style = KeyStyle.GRADIENT, shape = KeyShape.ROUNDED,
            keyTop = 0xFF4C3380, texture = KeyTexture.DOTS, shadow = true, functionText = 0xFFE0CFFF,
            spaceText = 0xFFC3ADE8, spaceAccent = 0xFFDDB8FF),

        // ---- Dark 3D (raised keys) ----
        fancy("obsidian3d", "Obsidian 3D", Brightness.AMOLED, listOf(0xFF0A0A0C),
            key = 0xFF1F2024, fn = 0xFF141417, pressed = 0xFF45464E, text = 0xFFF2F2F5, hint = 0xFF8A8C96,
            accent = 0xFF8AB4FF, accentText = 0xFF0B1B3A, style = KeyStyle.RAISED, keyTop = 0xFF2D2E34, keyEdge = 0xFF000000,
            category = ThemeCategory.PLAIN),
        fancy("carbon3d", "Carbon Cyan 3D", Brightness.DARK, listOf(0xFF121417),
            key = 0xFF2A2E33, fn = 0xFF1B1E22, pressed = 0xFF565C66, text = 0xFFE8EEF3, hint = 0xFF8995A1,
            accent = 0xFF22D3EE, accentText = 0xFF012A31, style = KeyStyle.RAISED, keyTop = 0xFF3A3F46, keyEdge = 0xFF050607,
            category = ThemeCategory.PLAIN),
        fancy("midnight3d", "Midnight Blue 3D", Brightness.DARK, listOf(0xFF0B1426, 0xFF111F3A),
            key = 0xFF22345A, fn = 0xFF18264A, pressed = 0xFF4A62A0, text = 0xFFEAF0FF, hint = 0xFF9FB2DD,
            accent = 0xFF5AA9FF, accentText = 0xFF03162E, style = KeyStyle.RAISED, keyTop = 0xFF34497A, keyEdge = 0xFF050B18),
        fancy("emerald3d", "Emerald Night 3D", Brightness.DARK, listOf(0xFF04120D, 0xFF0A241A),
            key = 0xFF1B4D3A, fn = 0xFF123628, pressed = 0xFF3E8F6E, text = 0xFFE6FFF3, hint = 0xFF8FC9AF,
            accent = 0xFF34D399, accentText = 0xFF03241A, style = KeyStyle.RAISED, keyTop = 0xFF29684E, keyEdge = 0xFF020A07),
        fancy("crimson3d", "Crimson 3D", Brightness.DARK, listOf(0xFF140407, 0xFF2A0A12),
            key = 0xFF5A1626, fn = 0xFF3E0F1B, pressed = 0xFFA03A52, text = 0xFFFFE9ED, hint = 0xFFD99AA8,
            accent = 0xFFFF5470, accentText = 0xFF2B020A, style = KeyStyle.RAISED, keyTop = 0xFF7A2236, keyEdge = 0xFF0D0206),
        fancy("violet3d", "Violet Night 3D", Brightness.DARK, listOf(0xFF0E0719, 0xFF1D0F36),
            key = 0xFF3D2670, fn = 0xFF2A1A52, pressed = 0xFF7B58C4, text = 0xFFF1EAFF, hint = 0xFFB9A6E6,
            accent = 0xFFB388FF, accentText = 0xFF1A0B38, style = KeyStyle.RAISED, keyTop = 0xFF553591, keyEdge = 0xFF07030F),
        fancy("ember3d", "Ember 3D", Brightness.DARK, listOf(0xFF140A02, 0xFF2A1405),
            key = 0xFF5C3210, fn = 0xFF3E220B, pressed = 0xFFA3642A, text = 0xFFFFEFD9, hint = 0xFFDDB88A,
            accent = 0xFFFFA630, accentText = 0xFF2B1600, style = KeyStyle.RAISED, keyTop = 0xFF7A4518, keyEdge = 0xFF0C0501),
        fancy("matrix3d", "Matrix Green 3D", Brightness.DARK, listOf(0xFF050805),
            key = 0xFF182018, fn = 0xFF0F150F, pressed = 0xFF3C523C, text = 0xFFD7FFD7, hint = 0xFF6FAE6F,
            accent = 0xFF39FF14, accentText = 0xFF042000, style = KeyStyle.RAISED, keyTop = 0xFF243024, keyEdge = 0xFF000000),
    )

    /** Every theme ships in the default "My Themes" folder. */
    val defaultInstalled: Set<String> = all.map { it.id }.toSet()
    /** User-made Studio themes (set by the app's settings store). */
    @Volatile var custom: List<KeyboardThemeSpec> = emptyList()
    const val DEFAULT_ID = "fabric"
    fun byId(id: String): KeyboardThemeSpec =
        all.firstOrNull { it.id == id } ?: custom.firstOrNull { it.id == id } ?: all.first { it.id == DEFAULT_ID }
}
