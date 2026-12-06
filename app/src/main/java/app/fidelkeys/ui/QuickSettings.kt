package app.fidelkeys.ui

import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.width
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.fidelkeys.SettingsStore
import app.fidelkeys.core.KeyboardSettings

/** Bumped by the service whenever the keyboard opens, so a panel left open (settings, fonts) never hides the keys. */
internal object PanelState { var token by androidx.compose.runtime.mutableStateOf(0) }

private class Toggle(val icon: String, val label: String, val on: (KeyboardSettings) -> Boolean, val flip: KeyboardSettings.() -> KeyboardSettings)

private val TOGGLES = listOf(
    Toggle("አ", "Phonetic", { it.phonetic }, { copy(phonetic = !phonetic) }),
    Toggle("✦", "Predict", { it.suggestions }, { copy(suggestions = !suggestions) }),
    Toggle("␣.", "Smart punct.", { it.smartPunctuation }, { copy(smartPunctuation = !smartPunctuation) }),
    Toggle("Aa", "Key popups", { it.keyPopups }, { copy(keyPopups = !keyPopups) }),
    Toggle("≋", "Haptics", { it.haptic > 0 }, { copy(haptic = if (haptic > 0) 0 else 1) }),
    Toggle("♪", "Key sound", { it.keySound }, { copy(keySound = !keySound) }),
    Toggle("123", "Number row", { it.numberRow }, { copy(numberRow = !numberRow) }),
    Toggle("▭", "Toolbar", { it.toolbar }, { copy(toolbar = !toolbar) }),
)

/** Compact in-keyboard panel. Replaces the keys while open; the gear opens the full App Settings. */
@Composable
internal fun QuickSettingsPanel(
    modifier: Modifier,
    settings: KeyboardSettings,
    theme: ResolvedTheme,
    keyH: Dp,
    cb: KeyboardCallbacks,
    onClose: () -> Unit,
) {
    val total = BAR_H + keyH * 4 + 8.dp
    Column(modifier.padding(horizontal = 4.dp).padding(top = 4.dp, bottom = 8.dp).height(total)) {
        Row(Modifier.fillMaxWidth().height(BAR_H), verticalAlignment = Alignment.CenterVertically) {
            RoundBtn(Glyph.BACK, theme, onClose)
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Label("Quick settings", theme.text, 16.sp, weight = FontWeight.Medium)
            }
            RoundBtn(Glyph.SETTINGS, theme) { onClose(); cb.onOpenApp("SETTINGS") } // full App Settings
        }
        Column(Modifier.weight(1f).padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            TOGGLES.chunked(4).forEach { rowItems ->
                Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    rowItems.forEach { t -> Tile(t, t.on(settings), theme) { SettingsStore.update(t.flip); cb.onKeyFeedback() } }
                }
            }
        }
    }
}

@Composable
private fun RowScope.Tile(t: Toggle, on: Boolean, theme: ResolvedTheme, onTap: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    // Text and icons always use the theme's normal text color (readable on every theme); only the
    // accent outline, icon badge and mini switch show the state.
    Column(
        Modifier.weight(1f).fillMaxHeight().clip(shape)
            .background(theme.key)
            .border(if (on) 2.dp else 1.dp, if (on) theme.accent else theme.text.copy(alpha = 0.12f), shape)
            .clickable { onTap() }
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceEvenly,
    ) {
        Box(
            Modifier.size(34.dp).clip(CircleShape)
                .background(if (on) theme.accent.copy(alpha = 0.30f) else theme.text.copy(alpha = 0.08f)),
            contentAlignment = Alignment.Center,
        ) { Label(t.icon, theme.text, 17.sp, weight = FontWeight.Medium) }
        Label(t.label, theme.text, 12.sp, maxLines = 1)
        // mini switch
        Box(
            Modifier.width(34.dp).height(18.dp).clip(CircleShape)
                .background(if (on) theme.accent else theme.text.copy(alpha = 0.25f)).padding(2.dp),
            contentAlignment = if (on) Alignment.CenterEnd else Alignment.CenterStart,
        ) { Box(Modifier.size(14.dp).clip(CircleShape).background(if (on) theme.accentText.copy(alpha = 1f).takeIf { it != theme.accent } ?: Color.White else Color.White)) }
    }
}

@Composable
internal fun RoundBtn(glyph: Glyph, theme: ResolvedTheme, onTap: () -> Unit) {
    Box(
        Modifier.size(38.dp).clip(CircleShape).background(theme.key).clickable { onTap() },
        contentAlignment = Alignment.Center,
    ) { GlyphIcon(glyph, theme.text, size = 21.dp) }
}
