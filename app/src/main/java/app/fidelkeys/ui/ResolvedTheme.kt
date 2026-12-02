package app.fidelkeys.ui

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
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

    /** Soft contact shadow under each key; light themes get a fainter one. Skipped for translucent keys. */
    private val shadow = Color.Black.copy(alpha = if (spec.brightness == Brightness.LIGHT) 0.16f else 0.34f)

    fun DrawScope.corner(): CornerRadius {
        val r = when (spec.shape) {
            KeyShape.ROUNDED -> 14.dp.toPx()
            KeyShape.PILL -> size.minDimension / 2f
            KeyShape.FLAT -> 6.dp.toPx()
        }
        return CornerRadius(r, r)
    }

    /** Modern key surface: rounded body, 1.5dp contact shadow, and a slight "sink" while pressed. */
    fun DrawScope.drawKey(fill: Color, pressed: Boolean) {
        val r = corner()
        val lift = 1.5.dp.toPx()
        val s = if (pressed) 0.95f else 1f
        scale(s, s, pivot = center) {
            val opaque = fill.alpha >= 0.99f
            if (opaque && !pressed) {
                drawRoundRect(shadow, topLeft = Offset(0f, lift), size = size, cornerRadius = r)
            }
            drawRoundRect(
                if (pressed) keyPressed else fill,
                size = if (opaque && !pressed) androidx.compose.ui.geometry.Size(size.width, size.height - lift) else size,
                cornerRadius = r,
            )
        }
    }
}
