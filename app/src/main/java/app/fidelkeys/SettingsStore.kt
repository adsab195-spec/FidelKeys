package app.fidelkeys

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.fidelkeys.core.KeyboardSettings
import app.fidelkeys.core.OneHanded
import app.fidelkeys.core.SpaceMode
import app.fidelkeys.core.ThemeCatalog

/** Process-wide settings. The IME service and the app UI share one process, so one observable state. */
object SettingsStore {
    private lateinit var prefs: SharedPreferences

    var settings by mutableStateOf(KeyboardSettings())
        private set

    /** True while the focused field is a URL / browser address bar (held "." then offers .com .org ...). */
    var urlField by mutableStateOf(false)

    /** Most recently used custom colors (ARGB), newest first. Shared by every color picker in the Studio. */
    var recentColors by mutableStateOf(listOf<Long>())
        private set

    fun addRecentColor(color: Long) {
        val c = color and 0xFFFFFFFFL
        recentColors = (listOf(c) + recentColors.filter { it != c }).take(16)
        prefs.edit().putString("recentColors", recentColors.joinToString(",")).apply()
    }

    fun init(context: Context) {
        if (::prefs.isInitialized) return
        prefs = context.applicationContext.getSharedPreferences("fidelkeys", Context.MODE_PRIVATE)
        recentColors = prefs.getString("recentColors", null).orEmpty().split(',').mapNotNull { it.toLongOrNull() }
        settings = read()
    }

    fun update(block: KeyboardSettings.() -> KeyboardSettings) {
        settings = settings.block()
        write(settings)
    }

    private fun read(): KeyboardSettings {
        val customs = ThemeCodec.decodeAll(prefs.getString("customThemes", null) ?: "[]")
        ThemeCatalog.custom = customs
        return readWith(customs)
    }

    private fun readWith(customs: List<app.fidelkeys.core.KeyboardThemeSpec>) = KeyboardSettings(
        themeId = prefs.getString("theme", ThemeCatalog.DEFAULT_ID) ?: ThemeCatalog.DEFAULT_ID,
        installedThemes = readInstalled() + customs.map { it.id },
        customThemes = customs,
        keyHeightScale = prefs.getFloat("keyScale", 1f),
        haptic = prefs.getInt("haptic", 1),
        autocorrect = prefs.getBoolean("autocorrect", true),
        suggestions = prefs.getBoolean("suggestions", true),
        clipboard = prefs.getBoolean("clipboard", true),
        pasteSuggestion = prefs.getBoolean("pasteHint", true),
        ethiopicDigits = prefs.getBoolean("ethDigits", false),
        // New key name: everyone gets the new default (swipe the space bar to change language).
        spaceMode = runCatching { SpaceMode.valueOf(prefs.getString("spaceMode2", "") ?: "") }.getOrDefault(SpaceMode.SWITCH_LANGUAGE),
        numberRow = prefs.getBoolean("numberRow", true),
        oneHanded = runCatching { OneHanded.valueOf(prefs.getString("oneHanded", "") ?: "") }.getOrDefault(OneHanded.OFF),
        phonetic = prefs.getBoolean("phonetic", false),
        smartPunctuation = prefs.getBoolean("smartPunct", true),
        keyPopups = prefs.getBoolean("keyPopups", true),
        keySound = prefs.getBoolean("keySound", false),
        toolbar = prefs.getBoolean("toolbar", true),
        emojiSuggestions = prefs.getBoolean("emojiSuggest", true),
        englishStyle = prefs.getInt("englishStyle", 0),
    )

    /** Bumped when every theme was moved into the default folder; older installs get the full catalog once. */
    private const val CATALOG_VERSION = 2

    private fun readInstalled(): Set<String> {
        val saved = prefs.getStringSet("installed", null)?.toSet() ?: return ThemeCatalog.defaultInstalled
        if (prefs.getInt("catalogVersion", 1) >= CATALOG_VERSION) return saved
        val merged = saved + ThemeCatalog.defaultInstalled
        prefs.edit().putStringSet("installed", merged).putInt("catalogVersion", CATALOG_VERSION).apply()
        return merged
    }

    private fun write(s: KeyboardSettings) {
        ThemeCatalog.custom = s.customThemes
        prefs.edit()
            .putString("theme", s.themeId)
            .putString("customThemes", ThemeCodec.encodeAll(s.customThemes))
            .putStringSet("installed", s.installedThemes)
            .putInt("catalogVersion", CATALOG_VERSION)
            .putFloat("keyScale", s.keyHeightScale)
            .putInt("haptic", s.haptic)
            .putBoolean("autocorrect", s.autocorrect)
            .putBoolean("suggestions", s.suggestions)
            .putBoolean("clipboard", s.clipboard)
            .putBoolean("pasteHint", s.pasteSuggestion)
            .putBoolean("ethDigits", s.ethiopicDigits)
            .putString("spaceMode2", s.spaceMode.name)
            .putBoolean("numberRow", s.numberRow)
            .putString("oneHanded", s.oneHanded.name)
            .putBoolean("phonetic", s.phonetic)
            .putBoolean("smartPunct", s.smartPunctuation)
            .putBoolean("keyPopups", s.keyPopups)
            .putBoolean("keySound", s.keySound)
            .putBoolean("toolbar", s.toolbar)
            .putBoolean("emojiSuggest", s.emojiSuggestions)
            .putInt("englishStyle", s.englishStyle)
            .apply()
    }
}
