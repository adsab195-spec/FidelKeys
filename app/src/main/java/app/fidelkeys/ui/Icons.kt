package app.fidelkeys.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Minimal outline icon set, drawn in code on a 24x24 grid (no icon library / emoji dependency). */
internal enum class Glyph {
    SHIFT, SHIFT_LOCK, BACKSPACE, ENTER, SETTINGS, THEMES, CLIPBOARD, MIC, EMOJI, ONE_HAND, BACK, CLOSE, DOTS,
}

@Composable
internal fun GlyphIcon(glyph: Glyph, color: Color, modifier: Modifier = Modifier, size: Dp = 24.dp, filled: Boolean = false) {
    Canvas(modifier.size(size)) { drawGlyph(glyph, color, filled) }
}

private fun DrawScope.drawGlyph(g: Glyph, color: Color, filled: Boolean) {
    val u = size.minDimension / 24f
    val stroke = Stroke(width = 1.8f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
    fun p(x: Float, y: Float) = Offset(x * u, y * u)
    fun line(x1: Float, y1: Float, x2: Float, y2: Float) = drawLine(color, p(x1, y1), p(x2, y2), 1.8f * u, StrokeCap.Round)
    fun path(build: Path.() -> Unit, fill: Boolean = false) {
        val path = Path().apply(build)
        drawPath(path, color, style = if (fill) Fill else stroke)
        if (fill) drawPath(path, color, style = stroke)
    }
    fun Path.poly(vararg pts: Float) {
        moveTo(pts[0] * u, pts[1] * u)
        for (i in 2 until pts.size step 2) lineTo(pts[i] * u, pts[i + 1] * u)
        close()
    }

    when (g) {
        Glyph.SHIFT, Glyph.SHIFT_LOCK -> {
            val fill = filled || g == Glyph.SHIFT_LOCK
            path({ poly(12f, 3.5f, 20.5f, 12.5f, 15.5f, 12.5f, 15.5f, 18f, 8.5f, 18f, 8.5f, 12.5f, 3.5f, 12.5f) }, fill)
            if (g == Glyph.SHIFT_LOCK) line(8.5f, 21.2f, 15.5f, 21.2f)
        }
        Glyph.BACKSPACE -> {
            path({ poly(8.5f, 5.5f, 19.5f, 5.5f, 21.5f, 7.5f, 21.5f, 16.5f, 19.5f, 18.5f, 8.5f, 18.5f, 2.5f, 12f) })
            line(12f, 9.5f, 17f, 14.5f)
            line(17f, 9.5f, 12f, 14.5f)
        }
        Glyph.ENTER -> {
            path({ moveTo(19f * u, 5f * u); lineTo(19f * u, 12f * u); lineTo(5.5f * u, 12f * u) })
            path({ moveTo(10f * u, 7.2f * u); lineTo(5.5f * u, 12f * u); lineTo(10f * u, 16.8f * u) })
        }
        Glyph.SETTINGS -> {
            // three sliders
            line(4f, 7f, 12.6f, 7f); line(17.4f, 7f, 20f, 7f)
            drawCircle(color, 2.4f * u, p(15f, 7f), style = stroke)
            line(4f, 12f, 5.6f, 12f); line(10.4f, 12f, 20f, 12f)
            drawCircle(color, 2.4f * u, p(8f, 12f), style = stroke)
            line(4f, 17f, 11.6f, 17f); line(16.4f, 17f, 20f, 17f)
            drawCircle(color, 2.4f * u, p(14f, 17f), style = stroke)
        }
        Glyph.THEMES -> { // four-point sparkle
            path({
                moveTo(12f * u, 3f * u)
                quadraticBezierTo(12f * u, 12f * u, 21f * u, 12f * u)
                quadraticBezierTo(12f * u, 12f * u, 12f * u, 21f * u)
                quadraticBezierTo(12f * u, 12f * u, 3f * u, 12f * u)
                quadraticBezierTo(12f * u, 12f * u, 12f * u, 3f * u)
                close()
            })
        }
        Glyph.CLIPBOARD -> {
            drawRoundRect(color, p(5f, 5f), Size(14f * u, 16f * u), CornerRadius(2.8f * u), style = stroke)
            drawRoundRect(color, p(9f, 2.8f), Size(6f * u, 4.4f * u), CornerRadius(1.6f * u), style = stroke)
            line(8.5f, 12f, 15.5f, 12f)
            line(8.5f, 16f, 13.5f, 16f)
        }
        Glyph.MIC -> {
            drawRoundRect(color, p(9f, 3f), Size(6f * u, 12f * u), CornerRadius(3f * u), style = stroke)
            path({ moveTo(5f * u, 11f * u); quadraticBezierTo(5f * u, 19f * u, 12f * u, 19f * u); quadraticBezierTo(19f * u, 19f * u, 19f * u, 11f * u) })
            line(12f, 19f, 12f, 22f); line(9f, 22f, 15f, 22f)
        }
        Glyph.EMOJI -> {
            drawCircle(color, 9f * u, p(12f, 12f), style = stroke)
            drawCircle(color, 1.2f * u, p(9f, 10f))
            drawCircle(color, 1.2f * u, p(15f, 10f))
            path({ moveTo(8f * u, 14f * u); quadraticBezierTo(12f * u, 18.6f * u, 16f * u, 14f * u) })
        }
        Glyph.ONE_HAND -> {
            line(4f, 12f, 20f, 12f)
            path({ moveTo(8f * u, 8f * u); lineTo(4f * u, 12f * u); lineTo(8f * u, 16f * u) })
            path({ moveTo(16f * u, 8f * u); lineTo(20f * u, 12f * u); lineTo(16f * u, 16f * u) })
        }
        Glyph.BACK -> {
            drawRoundRect(color, p(3.5f, 3.5f), Size(17f * u, 17f * u), CornerRadius(4.5f * u), style = stroke)
            path({ moveTo(13.6f * u, 8f * u); lineTo(9.6f * u, 12f * u); lineTo(13.6f * u, 16f * u) })
        }
        Glyph.CLOSE -> {
            line(6.5f, 6.5f, 17.5f, 17.5f)
            line(17.5f, 6.5f, 6.5f, 17.5f)
        }
        Glyph.DOTS -> {
            drawCircle(color, 1.7f * u, p(5.5f, 12f))
            drawCircle(color, 1.7f * u, p(12f, 12f))
            drawCircle(color, 1.7f * u, p(18.5f, 12f))
        }
    }
}
