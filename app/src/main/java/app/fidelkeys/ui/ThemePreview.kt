package app.fidelkeys.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.*
import app.fidelkeys.SettingsStore
import app.fidelkeys.core.*

// Use the production keyboard itself, with inert callbacks and touch interception.
@Composable
internal fun ExactKeyboardPreview(spec: KeyboardThemeSpec, english: Boolean, modifier: Modifier = Modifier, scale: Float = 1f, englishStyle: Int = SettingsStore.settings.englishStyle) {
    val theme = remember(spec) { ResolvedTheme(spec) }
    val layer = if (english) Layer.ENGLISH else Layer.AMHARIC
    val state = remember(layer) { KeyboardState(layer = layer, letterLayer = layer, shift = if (english) ShiftState.ONCE else ShiftState.OFF) }
    val settings = SettingsStore.settings.copy(englishStyle = englishStyle, keyPopups = false)
    val callbacks = remember { KeyboardCallbacks(
        onKey = {}, onSuggestion = {}, onVowel = {}, onToggleLabiovelars = {}, onText = {}, onEmoji = {},
        onMoveCursor = {}, onOpenApp = {}, onKeyFeedback = {}, onCycleOneHanded = {}, onSetOneHanded = {},
        onDeleteClip = {}, onClearClips = {}, onPaste = {}, onDismissPaste = {}, voiceAllowed = { true }
    ) }
    val density = LocalDensity.current
    Box(modifier) {
        CompositionLocalProvider(LocalDensity provides Density(density.density * scale, density.fontScale)) {
            KeyboardRoot(state, settings, theme, emptyList(), emptyList(), null, callbacks, preview = true)
        }
    }
}

@Composable
fun MiniKeyboardPreview(spec: KeyboardThemeSpec, modifier: Modifier = Modifier, selected: Boolean = false) {
    Box(modifier) {
        ExactKeyboardPreview(spec, false, Modifier.fillMaxWidth(), 0.43f)
        if (selected) Box(Modifier.align(Alignment.Center).clip(CircleShape).background(Color(0xFF2F6BFF)).padding(8.dp)) { Label("✓", Color.White, 18.sp) }
    }
}

@Composable
internal fun LiveThemePreview(spec: KeyboardThemeSpec, englishStyle: Int) {
    var english by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Live preview", style = MaterialTheme.typography.labelSmall)
                Text(spec.name, style = MaterialTheme.typography.titleSmall, maxLines = 1)
            }
            TextButton(onClick = { english = !english }) { Text(if (english) "አማርኛ" else "English") }
        }
        ExactKeyboardPreview(spec, english, Modifier.fillMaxWidth(), 0.85f, englishStyle)
    }
}
