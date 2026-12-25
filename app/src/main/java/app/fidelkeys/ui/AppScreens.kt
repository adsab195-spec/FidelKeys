package app.fidelkeys.ui

import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.activity.ComponentActivity
import app.fidelkeys.Engine
import app.fidelkeys.SettingsStore
import app.fidelkeys.core.KeyboardThemeSpec
import app.fidelkeys.core.OneHanded
import app.fidelkeys.core.SpaceMode
import app.fidelkeys.core.ThemeCatalog
import app.fidelkeys.core.ThemeFilter

enum class AppTab { SETUP, THEMES, STUDIO, SETTINGS }

@Composable
fun AppRoot(initial: AppTab) {
    var tab by remember(initial) { mutableIntStateOf(initial.ordinal) }
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
        TabRow(selectedTabIndex = tab) {
            listOf("Setup", "Themes", "Studio", "Settings").forEachIndexed { i, t ->
                Tab(selected = tab == i, onClick = { tab = i }, text = { Text(t) })
            }
        }
        when (AppTab.entries[tab]) {
            AppTab.SETUP -> SetupScreen()
            AppTab.THEMES -> ThemesScreen()
            AppTab.STUDIO -> StudioScreen()
            AppTab.SETTINGS -> SettingsScreen()
        }
    }
}

// ------------------------------------------------------------------ setup

private fun isEnabled(ctx: Context): Boolean =
    ctx.getSystemService(InputMethodManager::class.java).enabledInputMethodList.any { it.packageName == ctx.packageName }

private fun isSelected(ctx: Context): Boolean =
    Settings.Secure.getString(ctx.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)?.startsWith(ctx.packageName) == true

@Composable
private fun SetupScreen() {
    val ctx = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    DisposableEffect(ctx) {
        val lc = (ctx as? ComponentActivity)?.lifecycle
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) tick++ }
        lc?.addObserver(obs)
        onDispose { lc?.removeObserver(obs) }
    }
    val enabled = remember(tick) { isEnabled(ctx) }
    val selected = remember(tick) { isSelected(ctx) }
    var test by remember { mutableStateOf("") }

    Column(Modifier.padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("FidelKeys · አማርኛ + English", style = MaterialTheme.typography.headlineSmall)
        Text("1. Enable the keyboard ${if (enabled) "✓" else ""}")
        Button(onClick = { ctx.startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)) }) { Text("Open keyboard settings") }
        Text("2. Switch to it ${if (selected) "✓" else ""}")
        Button(onClick = { ctx.getSystemService(InputMethodManager::class.java).showInputMethodPicker() }) { Text("Choose keyboard") }
        Text("3. Try it")
        OutlinedTextField(test, { test = it }, Modifier.fillMaxWidth(), label = { Text("Type here") })
        Text(
            "Tip: tap a fidel, then pick the vowel form from the strip above the keys. " +
                "Long-press any key with a small corner symbol (ሀ ቀ ከ አ ደ ገ ጸ …) for its other forms. Swipe the language name on the space bar to switch language; glide left on ⌫ to delete fast.",
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

// ------------------------------------------------------------------ themes

@Composable
private fun ThemesScreen() {
    val s = SettingsStore.settings
    var sub by remember { mutableIntStateOf(0) }
    var filter by remember { mutableStateOf(ThemeFilter.ALL) }
    val list = (ThemeCatalog.all + s.customThemes)
        .filter { (it.id in s.installedThemes) == (sub == 0) }
        .filter { filter.matches(it) }

    Column(Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = sub) {
            Tab(selected = sub == 0, onClick = { sub = 0 }, text = { Text("MY THEMES") })
            Tab(selected = sub == 1, onClick = { sub = 1 }, text = { Text("NEW THEMES") })
        }
        androidx.compose.foundation.lazy.LazyRow(
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(ThemeFilter.entries.toList()) { f ->
                FilterChip(selected = filter == f, onClick = { filter = f }, label = { Text(f.label) })
            }
        }
        LazyVerticalGrid(
            modifier = Modifier.weight(1f),
            columns = GridCells.Fixed(2),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            items(list, key = { it.id }) { t -> ThemeCard(t, selected = t.id == s.themeId, installed = sub == 0) }
        }
        val active = (ThemeCatalog.all + s.customThemes).firstOrNull { it.id == s.themeId } ?: ThemeCatalog.byId(s.themeId)
        LiveThemePreview(active, s.englishStyle)
    }
}

@Composable
private fun ThemeCard(t: KeyboardThemeSpec, selected: Boolean, installed: Boolean) {
    Column(
        Modifier.clickable {
            SettingsStore.update {
                copy(themeId = t.id, installedThemes = installedThemes + t.id)
            }
        },
        horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
    ) {
        MiniKeyboardPreview(t, Modifier.fillMaxWidth(), selected)
        Spacer(Modifier.height(6.dp))
        Text(t.name, style = MaterialTheme.typography.labelLarge)
        if (!installed) Text("Tap to get", style = MaterialTheme.typography.bodySmall)
    }
}

// ------------------------------------------------------------------ settings

@Composable
private fun SettingsScreen() {
    val ctx = LocalContext.current
    val s = SettingsStore.settings
    Column(Modifier.padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Key height  ${(s.keyHeightScale * 100).toInt()}%")
        Slider(s.keyHeightScale, { v -> SettingsStore.update { copy(keyHeightScale = v) } }, valueRange = 0.8f..1.4f)

        Text("Haptic feedback")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Off", "Light", "Strong").forEachIndexed { i, l ->
                FilterChip(selected = s.haptic == i, onClick = { SettingsStore.update { copy(haptic = i) } }, label = { Text(l) })
            }
        }

        ToggleRow("Phonetic Latin → Amharic (type \"dehina\" to get ደህና; English layer)", s.phonetic) { v -> SettingsStore.update { copy(phonetic = v) } }
        Text(
            "Rules: hA hu hi ha he h ho = ሀ ሁ ሂ ሃ ሄ ህ ሆ (ሀ/ሐ/ኀ picked by the dictionary; other letters use E for the first order, e.g. kE = ከ) · double the letter: tt pp kk zz cc ss = ጠ ጰ ኸ ዠ ጨ ጸ (t' / capital T also work) · kua mua sua rua xua chua Chua = ኳ ሟ ሷ ሯ ሿ ቿ ጯ. Tap the first suggestion to keep your Latin text, or press backspace right after a conversion to undo it.",
            style = MaterialTheme.typography.bodySmall,
        )
        ToggleRow("Autocorrect (English)", s.autocorrect) { v -> SettingsStore.update { copy(autocorrect = v) } }
        ToggleRow("Word prediction & next-word suggestions", s.suggestions) { v -> SettingsStore.update { copy(suggestions = v) } }
        ToggleRow("Emoji suggestions (type \"fire\" to get 🔥)", s.emojiSuggestions) { v -> SettingsStore.update { copy(emojiSuggestions = v) } }
        ToggleRow("Auto-space & smart punctuation", s.smartPunctuation) { v -> SettingsStore.update { copy(smartPunctuation = v) } }
        ToggleRow("Key popups (character preview)", s.keyPopups) { v -> SettingsStore.update { copy(keyPopups = v) } }
        ToggleRow("Key sound", s.keySound) { v -> SettingsStore.update { copy(keySound = v) } }
        ToggleRow("Toolbar (clipboard & emoji buttons)", s.toolbar) { v -> SettingsStore.update { copy(toolbar = v) } }
        ToggleRow("Paste suggestion (after copy / screenshot)", s.pasteSuggestion) { v -> SettingsStore.update { copy(pasteSuggestion = v) } }
        ToggleRow("Clipboard history", s.clipboard) { v -> SettingsStore.update { copy(clipboard = v) } }
        ToggleRow("Number row above the English letters (1 2 3 …)", s.numberRow) { v -> SettingsStore.update { copy(numberRow = v) } }
        ToggleRow("Ethiopic digits by default (፩ ፪ ፫)", s.ethiopicDigits) { v -> SettingsStore.update { copy(ethiopicDigits = v) } }

        Text("Space bar swipe")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(s.spaceMode == SpaceMode.SWITCH_LANGUAGE, { SettingsStore.update { copy(spaceMode = SpaceMode.SWITCH_LANGUAGE) } }, { Text("Switch language") })
            FilterChip(s.spaceMode == SpaceMode.CURSOR, { SettingsStore.update { copy(spaceMode = SpaceMode.CURSOR) } }, { Text("Move cursor") })
        }
        Text(
            if (s.spaceMode == SpaceMode.SWITCH_LANGUAGE) "Swipe the language name on the space bar left or right to switch. Press and hold, then drag, to move the cursor."
            else "Drag on the space bar to move the cursor.",
            style = MaterialTheme.typography.bodySmall,
        )

        Text("One-handed mode")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OneHanded.entries.forEach { m ->
                FilterChip(s.oneHanded == m, { SettingsStore.update { copy(oneHanded = m) } }, { Text(m.name.lowercase().replaceFirstChar { it.uppercase() }) })
            }
        }

        OutlinedButton(onClick = { Engine.predictor(ctx).clearUserData() }) { Text("Forget learned words") }
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(checked, onChange)
    }
}
