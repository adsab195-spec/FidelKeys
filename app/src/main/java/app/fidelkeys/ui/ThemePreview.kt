package app.fidelkeys.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.fidelkeys.core.KeyboardThemeSpec

private val SAMPLE = listOf(
    "ሀ ለ ሐ መ ሠ ረ ሰ ሸ ቀ በ".split(" "),
    "ተ ቸ የ ነ ኘ አ ከ ኸ ወ ዘ".split(" "),
    "ደ ጀ ገ ጠ ጨ ጰ ጸ ፈ ፐ".split(" "),
)

private const val PREVIEW_SCALE = 0.4f

/** Miniature live preview of a theme: same colors, key style (raised / gradient / palette) and glyphs as the real keyboard. */
@Composable
fun MiniKeyboardPreview(spec: KeyboardThemeSpec, modifier: Modifier = Modifier, selected: Boolean = false) {
    val theme = remember(spec) { ResolvedTheme(spec) }
    fun Modifier.miniKey(fill: Color, tint: Int = -1) =
        this.height(17.dp).drawBehind { with(theme) { drawKey(fill, 0f, tint, PREVIEW_SCALE) } }

    Box(modifier.clip(RoundedCornerShape(10.dp)).background(theme.background).padding(5.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            SAMPLE.forEachIndexed { r, row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    row.forEachIndexed { i, g ->
                        Box(Modifier.weight(1f).miniKey(theme.key, i + r * 2), contentAlignment = Alignment.Center) {
                            Label(g, theme.keyText, 8.sp)
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                Box(Modifier.weight(1.2f).miniKey(theme.keyFunction))
                Box(Modifier.weight(5f).miniKey(theme.key))
                Box(Modifier.weight(1.2f).miniKey(theme.accent))
            }
        }
        if (selected) {
            Box(
                Modifier.align(Alignment.Center).clip(CircleShape).background(Color(0xFF2F6BFF)).padding(8.dp),
                contentAlignment = Alignment.Center,
            ) { Label("✓", Color.White, 18.sp) }
        }
    }
}

/** Pinned preview uses the same key painter and background as the IME. */
@Composable
internal fun LiveThemePreview(spec: KeyboardThemeSpec, englishStyle: Int) {
    var english by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    val theme = remember(spec) { ResolvedTheme(spec) }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val font = remember(ctx) { runCatching { androidx.compose.ui.text.font.FontFamily(android.graphics.Typeface.createFromAsset(ctx.assets, app.fidelkeys.ime.ImageFonts.DEFAULT)) }.getOrNull() }
    val rows = if (english) listOf("Q W E R T Y U I O P", "A S D F G H J K L", "Z X C V B N M") else SAMPLE.map { it.joinToString(" ") }
    fun Modifier.previewKey(fill: Color, tint: Int = -1) = height(32.dp).drawBehind { with(theme) { drawKey(fill, 0f, tint, 0.75f) } }
    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Column(Modifier.weight(1f)) {
                androidx.compose.material3.Text("Live preview", style = androidx.compose.material3.MaterialTheme.typography.labelSmall)
                androidx.compose.material3.Text(spec.name, style = androidx.compose.material3.MaterialTheme.typography.titleSmall, maxLines = 1)
            }
            androidx.compose.material3.TextButton(onClick = { english = !english }) { androidx.compose.material3.Text(if (english) "አማርኛ" else "English") }
        }
        androidx.compose.runtime.CompositionLocalProvider(LocalKeyFont provides font, LocalEnglishStyle provides englishStyle) {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).themeBackground(theme).padding(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                rows.forEachIndexed { r, row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        row.split(" ").forEachIndexed { i, g ->
                            Box(Modifier.weight(1f).previewKey(theme.key, i + r * 2), contentAlignment = Alignment.Center) { Label(g, theme.keyText, 16.sp) }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(Modifier.weight(1.3f).previewKey(theme.keyFunction), contentAlignment = Alignment.Center) { Label("?12", theme.functionText, 13.sp) }
                    Box(Modifier.weight(1.3f).previewKey(theme.keyFunction), contentAlignment = Alignment.Center) { Label("⌫", theme.functionText, 16.sp) }
                    Box(Modifier.weight(4f).previewKey(theme.key), contentAlignment = Alignment.Center) { Label(if (english) "English" else "አማርኛ", theme.spaceText, 14.sp) }
                    Box(Modifier.weight(1.5f).previewKey(theme.accent), contentAlignment = Alignment.Center) { Label("↵", theme.accentText, 18.sp) }
                }
            }
        }
    }
}
