package app.fidelkeys.ui

import android.graphics.Typeface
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
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.fidelkeys.SettingsStore
import app.fidelkeys.core.KeyboardSettings
import app.fidelkeys.core.TextStyles
import app.fidelkeys.ime.ImageFonts

/** "F" panel. English tab: styled Unicode letters typed directly. Amharic tab: pick a font, send the field's text as an image. */
@Composable
internal fun FontPanel(modifier: Modifier, settings: KeyboardSettings, theme: ResolvedTheme, keyH: Dp, cb: KeyboardCallbacks, onClose: () -> Unit) {
    var tab by remember { mutableStateOf(0) }
    val total = BAR_H + keyH * 4 + 8.dp
    Column(modifier.padding(horizontal = 4.dp).padding(top = 4.dp, bottom = 8.dp).height(total)) {
        Row(Modifier.fillMaxWidth().height(BAR_H), verticalAlignment = Alignment.CenterVertically) {
            RoundBtn(Glyph.BACK, theme, onClose)
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { Label("Fonts", theme.text, 16.sp, weight = FontWeight.Medium) }
            Box(Modifier.size(38.dp))
        }
        Row(Modifier.fillMaxWidth().height(38.dp).padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip(tab == 0, theme, { tab = 0 }) { Label("English", theme.text, 14.sp) }
            Chip(tab == 1, theme, { tab = 1 }) { Label("አማርኛ", theme.text, 14.sp) }
        }
        Column(Modifier.weight(1f).padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (tab == 0) {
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
            } else {
                val ctx = LocalContext.current
                val families = remember { ImageFonts.all.map { f -> runCatching { FontFamily(Typeface.createFromAsset(ctx.assets, f.asset)) }.getOrNull() } }
                // -1 = Normal (the keyboard's own font). Tap the selected font again to go back to Normal.
                (listOf(-1) + ImageFonts.all.indices).chunked(4).forEach { row ->
                    Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { i ->
                            val pick = if (settings.imageFont == i && i >= 0) -1 else i
                            Chip(settings.imageFont == i, theme, { SettingsStore.update { copy(imageFont = pick) }; cb.onKeyFeedback() }) {
                                BasicText("አማርኛ", style = TextStyle(color = theme.text, fontSize = 18.sp, fontFamily = families.getOrNull(i), textAlign = TextAlign.Center))
                                Label(if (i < 0) "Normal" else ImageFonts.all[i].name, theme.text.copy(alpha = 0.7f), 10.sp, Modifier.padding(top = 2.dp))
                            }
                        }
                        repeat(4 - row.size) { androidx.compose.foundation.layout.Spacer(Modifier.weight(1f)) }
                    }
                }
                Box(
                    Modifier.fillMaxWidth().height(44.dp).clip(RoundedCornerShape(14.dp)).background(theme.accent).clickable { cb.onSendImage() },
                    contentAlignment = Alignment.Center,
                ) { Label("Send text as image", theme.accentText, 15.sp, weight = FontWeight.Medium) }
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
