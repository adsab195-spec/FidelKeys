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
    val theme = remember(spec.id) { ResolvedTheme(spec) }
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
