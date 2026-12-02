package app.fidelkeys.ui

import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.fidelkeys.core.KeyShape
import app.fidelkeys.core.KeyboardThemeSpec

private val SAMPLE = listOf(
    "ሀ ለ ሐ መ ሠ ረ ሰ ሸ ቀ በ".split(" "),
    "ተ ቸ የ ነ ኘ አ ከ ኸ ወ ዘ".split(" "),
    "ደ ጀ ገ ጠ ጨ ጰ ጸ ፈ ፐ".split(" "),
)

/** Miniature live preview of a theme: same colors, shape and glyphs as the real keyboard. */
@Composable
fun MiniKeyboardPreview(spec: KeyboardThemeSpec, modifier: Modifier = Modifier, selected: Boolean = false) {
    val theme = remember(spec.id) { ResolvedTheme(spec) }
    val keyShape = when (spec.shape) {
        KeyShape.ROUNDED -> RoundedCornerShape(3.dp)
        KeyShape.PILL -> CircleShape
        KeyShape.FLAT -> RoundedCornerShape(1.dp)
    }
    Box(modifier.clip(RoundedCornerShape(10.dp)).background(theme.background).padding(5.dp)) {
        Column(verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(3.dp)) {
            SAMPLE.forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(2.dp)) {
                    row.forEach { g ->
                        Box(
                            Modifier.weight(1f).height(16.dp).clip(keyShape).background(theme.key),
                            contentAlignment = Alignment.Center,
                        ) { Label(g, theme.text, 8.sp) }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(2.dp)) {
                Box(Modifier.weight(1.2f).height(16.dp).clip(keyShape).background(theme.keyFunction))
                Box(Modifier.weight(5f).height(16.dp).clip(keyShape).background(theme.key))
                Box(Modifier.weight(1.2f).height(16.dp).clip(keyShape).background(theme.accent))
            }
        }
        if (selected) {
            Box(
                Modifier.align(Alignment.Center).clip(CircleShape).background(Color(0xFFFFB300)).padding(8.dp),
                contentAlignment = Alignment.Center,
            ) { Label("✓", Color.White, 18.sp) }
        }
    }
}
