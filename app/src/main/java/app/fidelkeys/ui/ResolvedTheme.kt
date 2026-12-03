package app.fidelkeys.ui

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import app.fidelkeys.core.Brightness
import app.fidelkeys.core.KeyShape
import app.fidelkeys.core.KeyboardThemeSpec

/** Compose-side cache of a [KeyboardThemeSpec]: colors/brush are built once, not per key press. */
@Immutable
class ResolvedTheme(val spec: KeyboardThemeSpec) {
    val key = Color(spec.key)
    val keyFunction = Color(spec.keyFunction)
    val keyPressed = Color(spec.keyPressed)
    val text = Color(spec.text)
    val hint = Color(spec.hint)
    val accent = Color(spec.accent)
    val accentText = Color(spec.accentText)

    val background: Brush = run {
        val colors = spec.background.map { Color(it) }
        when {
            colors.size == 1 -> SolidColor(colors[0])
            spec.stripes -> {
                val n = colors.size
                Brush.horizontalGradient(
                    colorStops = Array(n * 2) { i -> (i / 2 + (i % 2)).toFloat() / n to colors[i / 2] }
                )
            }
            else -> Brush.linearGradient(colors)
        }
    }

    fun DrawScope.corner(): CornerRadius {
        val r = when (spec.shape) {
            KeyShape.ROUNDED -> 12.dp.toPx()
            KeyShape.PILL -> size.minDimension / 2f
            KeyShape.FLAT -> 6.dp.toPx()
        }
        return CornerRadius(r, r)
    }

    /** Flat, crisp key surface; [t] (0..1) is the animated press amount: shrinks slightly and brightens. */
    fun DrawScope.drawKey(fill: Color, t: Float) {
        val s = 1f - 0.07f * t
        scale(s, s, pivot = center) {
            drawRoundRect(lerp(fill, keyPressed, t), cornerRadius = corner())
        }
    }
}
