package app.fidelkeys.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import app.fidelkeys.core.TextStyles

/** "F" panel: English text styles (typed as Unicode lookalike letters, so they work in any app). Resets to Normal after 60 s. */
@Composable
internal fun FontPanel(modifier: Modifier, settings: KeyboardSettings, theme: ResolvedTheme, keyH: Dp, cb: KeyboardCallbacks, onClose: () -> Unit) {
    val total = BAR_H + keyH * 4 + 8.dp
    Column(modifier.padding(horizontal = 4.dp).padding(top = 4.dp, bottom = 8.dp).height(total)) {
        Row(Modifier.fillMaxWidth().height(BAR_H), verticalAlignment = Alignment.CenterVertically) {
            RoundBtn(Glyph.BACK, theme, onClose)
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { Label("English fonts", theme.text, 16.sp, weight = FontWeight.Medium) }
            Box(Modifier.size(38.dp))
        }
        Column(Modifier.weight(1f).padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            TextStyles.names.indices.chunked(5).forEach { row ->
                Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { i ->
                        Chip(settings.englishStyle == i, theme, { SettingsStore.update { copy(englishStyle = i) }; cb.onKeyFeedback() }) {
                            Label(TextStyles.apply(i, "Ab"), theme.text, 20.sp)
                            Label(TextStyles.names[i], theme.text.copy(alpha = 0.7f), 10.sp, Modifier.padding(top = 2.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RowScope.Chip(selected: Boolean, theme: ResolvedTheme, onTap: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        Modifier.weight(1f).fillMaxHeight().clip(shape).background(theme.key)
            .border(if (selected) 2.dp else 1.dp, if (selected) theme.accent else theme.text.copy(alpha = 0.12f), shape)
            .clickable { onTap() }.padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center, content = content,
    )
}
