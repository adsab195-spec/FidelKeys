package app.fidelkeys.ui

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import app.fidelkeys.core.Brightness
import app.fidelkeys.core.KeyShape
import app.fidelkeys.core.KeyStyle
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

    /** Text / hint on letter keys and on function keys can differ from the text on the bar (e.g. pastel rainbow keys). */
    val keyText = if (spec.keyText != 0L) Color(spec.keyText) else text
    val keyHint = if (spec.keyHint != 0L) Color(spec.keyHint) else hint
    val functionText = if (spec.functionText != 0L) Color(spec.functionText) else text
    val spaceText = if (spec.spaceText != 0L) Color(spec.spaceText) else hint
    val spaceAccent = if (spec.spaceAccent != 0L) Color(spec.spaceAccent) else accent

    private val palette: List<Color> = spec.palette.map { Color(it) }
    private val keyTop = if (spec.keyTop != 0L) Color(spec.keyTop) else lerp(key, Color.White, 0.14f)
    private val keyEdge = if (spec.keyEdge != 0L) Color(spec.keyEdge) else lerp(key, Color.Black, 0.45f)
    private val border = if (spec.border != 0L) Color(spec.border) else null

    /**
     * Two-tone "sheen" on flat keys (lighter top half, darker bottom half), like the reference keyboard.
     * Every theme except the light/white ones gets it; RAISED and GRADIENT keys already have their own shading.
     */
    private val textured = spec.brightness != Brightness.LIGHT &&
        (spec.keyStyle == KeyStyle.FLAT || spec.keyStyle == KeyStyle.OUTLINE || spec.keyStyle == KeyStyle.STITCHED)

    private val sheen = Brush.verticalGradient(
        0f to Color.White.copy(alpha = 0.08f),
        0.46f to Color.White.copy(alpha = 0.04f),
        0.52f to Color.Black.copy(alpha = 0.07f),
        1f to Color.Black.copy(alpha = 0.16f),
    )

    private fun DrawScope.drawSheen(c: CornerRadius, face: Color) {
        if (!textured) return
        // Translucent keys (glass themes) get a weaker sheen so they stay see-through.
        val a = face.alpha.coerceIn(0.5f, 1f)
        drawRoundRect(sheen, cornerRadius = c, alpha = a)
    }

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

    /** [cornerScale] shrinks radius and lip so the tiny theme preview keeps the same proportions. */
    fun DrawScope.corner(cornerScale: Float = 1f): CornerRadius {
        val r = when (spec.shape) {
            KeyShape.ROUNDED -> 12.dp.toPx() * cornerScale
            KeyShape.PILL, KeyShape.CIRCLE -> size.minDimension / 2f
            KeyShape.FLAT -> 6.dp.toPx() * cornerScale
            KeyShape.BUBBLE -> 18.dp.toPx() * cornerScale
        }
        return CornerRadius(r, r)
    }

    /**
     * Key surface. [t] (0..1) is the animated press amount: the key sinks (RAISED), shrinks slightly and brightens.
     * [tint] >= 0 asks for the theme's per-key palette color (letter keys only); -1 uses [fill].
     */
    fun DrawScope.drawKey(fill: Color, t: Float, tint: Int = -1, cornerScale: Float = 1f) {
        if (spec.shape == KeyShape.CIRCLE && size.width < size.height * 1.6f) {
            // Narrow keys become true circles: draw into a centered square (the corner() radius is then min/2).
            val side = minOf(size.width, size.height)
            inset((size.width - side) / 2f, (size.height - side) / 2f) { drawKeyBody(fill, t, tint, cornerScale) }
        } else drawKeyBody(fill, t, tint, cornerScale)
    }

    private fun DrawScope.drawKeyBody(fill: Color, t: Float, tint: Int, cornerScale: Float) {
        val s = 1f - 0.05f * t
        scale(s, s, pivot = center) {
            val c = corner(cornerScale)
            val tinted = tint >= 0 && palette.isNotEmpty()
            val base = if (tinted) palette[tint % palette.size] else fill
            val face = if (tinted) lerp(base, Color.White, 0.35f * t) else lerp(base, keyPressed, t)
            val w = size.width
            val h = size.height
            when (spec.keyStyle) {
                KeyStyle.FLAT -> { drawRoundRect(face, cornerRadius = c); drawSheen(c, face) }
                KeyStyle.OUTLINE -> {
                    drawRoundRect(face, cornerRadius = c)
                    drawSheen(c, face)
                    border?.let {
                        val sw = 1.3.dp.toPx() * cornerScale.coerceAtLeast(0.5f)
                        drawRoundRect(
                            it, Offset(sw / 2, sw / 2), Size(w - sw, h - sw),
                            CornerRadius(c.x, c.y), style = Stroke(sw),
                        )
                    }
                }
                KeyStyle.STITCHED -> {
                    drawRoundRect(face, cornerRadius = c)
                    drawSheen(c, face)
                    border?.let {
                        // Dashed seam, inset a little from the edge like denim stitching.
                        val sw = 1.2.dp.toPx() * cornerScale.coerceAtLeast(0.5f)
                        val gap = 3.dp.toPx() * cornerScale.coerceAtLeast(0.5f)
                        val dash = PathEffect.dashPathEffect(floatArrayOf(gap * 1.4f, gap), 0f)
                        val pad = 3.dp.toPx() * cornerScale + sw / 2
                        drawRoundRect(
                            it, Offset(pad, pad), Size(w - pad * 2, h - pad * 2),
                            CornerRadius((c.x - pad).coerceAtLeast(2f), (c.y - pad).coerceAtLeast(2f)),
                            style = Stroke(sw, pathEffect = dash),
                        )
                    }
                }
                KeyStyle.GRADIENT -> {
                    val top = if (tinted) lerp(face, Color.White, 0.22f) else lerp(keyTop, keyPressed, t)
                    drawRoundRect(Brush.verticalGradient(listOf(top, face), 0f, h), cornerRadius = c)
                }
                KeyStyle.RAISED -> {
                    val lip = 2.6.dp.toPx() * cornerScale
                    val faceH = h - lip
                    val dy = lip * t * 0.8f
                    val top = if (tinted) lerp(face, Color.White, 0.22f) else lerp(keyTop, keyPressed, t)
                    val edge = if (tinted) lerp(base, Color.Black, 0.35f) else keyEdge
                    drawRoundRect(edge, Offset(0f, lip), Size(w, faceH), c)
                    drawRoundRect(
                        Brush.verticalGradient(listOf(top, face), dy, dy + faceH),
                        Offset(0f, dy), Size(w, faceH), c,
                    )
                }
            }
        }
    }
}
