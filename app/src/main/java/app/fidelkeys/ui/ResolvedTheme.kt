package app.fidelkeys.ui

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import app.fidelkeys.core.Brightness
import app.fidelkeys.core.KeyShape
import app.fidelkeys.core.KeyStyle
import app.fidelkeys.core.KeyTexture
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
    /** Text on an accent fill: the theme's accentText, unless it is too close to the accent to be read. */
    val accentText: Color = Color(spec.accentText).let { t ->
        val a = Color(spec.accent)
        fun ratio(x: Color, y: Color): Float { val l1 = maxOf(x.luminance(), y.luminance()); val l2 = minOf(x.luminance(), y.luminance()); return (l1 + 0.05f) / (l2 + 0.05f) }
        if (ratio(t, a) >= 3f) t else if (a.luminance() > 0.4f) Color(0xFF111111) else Color.White
    }

    /** Text / hint on letter keys and on function keys can differ from the text on the bar (e.g. pastel rainbow keys). */
    val keyText = if (spec.keyText != 0L) Color(spec.keyText) else text
    val keyHint = if (spec.keyHint != 0L) Color(spec.keyHint) else hint
    val functionText = if (spec.functionText != 0L) Color(spec.functionText) else text
    val spaceText = if (spec.spaceText != 0L) Color(spec.spaceText) else hint
    val spaceAccent = if (spec.spaceAccent != 0L) Color(spec.spaceAccent) else accent

    private val palette: List<Color> = spec.palette.map { Color(it) }
    private val keyTop = if (spec.keyTop != 0L) Color(spec.keyTop) else lerp(key, Color.White, 0.14f)
    private val keyEdge = if (spec.keyEdge != 0L) Color(spec.keyEdge) else lerp(key, Color.Black, 0.45f)
    // OUTLINE / STITCHED need a line color; when the theme has none, derive a visible one so the style never looks like plain FLAT.
    private val border: Color? = when {
        spec.border != 0L -> Color(spec.border)
        spec.keyStyle == KeyStyle.OUTLINE || spec.keyStyle == KeyStyle.STITCHED -> lerp(key, text, 0.6f).copy(alpha = 1f)
        else -> null
    }

    private val flatStyle = spec.keyStyle == KeyStyle.FLAT || spec.keyStyle == KeyStyle.OUTLINE || spec.keyStyle == KeyStyle.STITCHED

    /**
     * Surface texture on keys. Light themes never get one. SHEEN (two-tone gloss) only goes on flat-style keys because
     * RAISED / GRADIENT keys already have their own shading; the other patterns work on every key style.
     */
    private val texture: KeyTexture = when {
        spec.brightness == Brightness.LIGHT -> KeyTexture.NONE
        spec.texture == KeyTexture.SHEEN && !flatStyle -> KeyTexture.NONE
        else -> spec.texture
    }

    /** RAISED keys already carry their own lip, so the soft shadow is for every other style. */
    private val shadowed = spec.shadow && spec.keyStyle != KeyStyle.RAISED && spec.brightness != Brightness.LIGHT

    private val sheen = Brush.verticalGradient(
        0f to Color.White.copy(alpha = 0.08f),
        0.46f to Color.White.copy(alpha = 0.04f),
        0.52f to Color.Black.copy(alpha = 0.07f),
        1f to Color.Black.copy(alpha = 0.16f),
    )

    /** Draws the key texture clipped to the key shape, into the current DrawScope bounds. */
    private fun DrawScope.drawTexture(c: CornerRadius, face: Color, cs: Float) {
        if (texture == KeyTexture.NONE) return
        // Translucent keys (glass themes) get a weaker pattern so they stay see-through.
        val a = face.alpha.coerceIn(0.5f, 1f)
        val w = size.width
        val h = size.height
        if (texture == KeyTexture.SHEEN) { drawRoundRect(sheen, cornerRadius = c, alpha = a); return }
        val clip = Path().apply { addRoundRect(RoundRect(0f, 0f, w, h, c)) }
        val step = 4.dp.toPx() * cs.coerceAtLeast(0.5f)
        val hair = 0.8.dp.toPx() * cs.coerceAtLeast(0.5f)
        clipPath(clip) {
            when (texture) {
                KeyTexture.BRUSHED -> {
                    // Fine horizontal lines of alternating light/dark, plus a soft top-to-bottom shade.
                    var y = 0f
                    var i = 0
                    while (y < h) {
                        drawLine(
                            if (i % 2 == 0) Color.White.copy(alpha = 0.06f * a) else Color.Black.copy(alpha = 0.07f * a),
                            Offset(0f, y), Offset(w, y), hair,
                        )
                        y += step * 0.5f; i++
                    }
                    drawRoundRect(sheen, cornerRadius = c, alpha = 0.6f * a)
                }
                KeyTexture.CARBON -> {
                    // Woven look: crossing diagonal lines, dark one way and light the other.
                    val dark = Color.Black.copy(alpha = 0.22f * a)
                    val light = Color.White.copy(alpha = 0.05f * a)
                    var x = -h
                    while (x < w) {
                        drawLine(dark, Offset(x, 0f), Offset(x + h, h), hair)
                        drawLine(light, Offset(x + h, 0f), Offset(x, h), hair)
                        x += step
                    }
                }
                KeyTexture.DOTS -> {
                    // Halftone dots on an offset grid, fading toward the bottom of the key.
                    val dots = ArrayList<Offset>()
                    var y = step / 2
                    var row = 0
                    while (y < h) {
                        var x = if (row % 2 == 0) step / 2 else step
                        while (x < w) { dots.add(Offset(x, y)); x += step }
                        y += step * 0.9f; row++
                    }
                    drawPoints(dots, PointMode.Points, Color.White.copy(alpha = 0.09f * a), hair * 1.6f, StrokeCap.Round)
                    drawRoundRect(sheen, cornerRadius = c, alpha = 0.45f * a)
                }
                else -> Unit
            }
        }
    }

    /** Soft layered drop shadow peeking out under the key face; the face is then drawn [depth] shorter. */
    private fun DrawScope.drawKeyShadow(c: CornerRadius, depth: Float) {
        val w = size.width
        val h = size.height - depth
        val alphas = floatArrayOf(0.16f, 0.22f, 0.30f)
        for (i in alphas.indices) {
            val dy = depth * (i + 1) / alphas.size
            drawRoundRect(Color.Black.copy(alpha = alphas[i]), Offset(0f, dy), Size(w, h), c)
        }
    }

    /** Thin bright line along the top edge so shadowed keys read as slightly raised. */
    private fun DrawScope.drawTopLight(c: CornerRadius, cs: Float) {
        val sw = 1.dp.toPx() * cs.coerceAtLeast(0.5f)
        drawRoundRect(
            Brush.verticalGradient(0f to Color.White.copy(alpha = 0.22f), 0.35f to Color.Transparent, startY = 0f, endY = size.height),
            Offset(sw / 2, sw / 2), Size(size.width - sw, size.height - sw),
            CornerRadius((c.x - sw / 2).coerceAtLeast(0f), (c.y - sw / 2).coerceAtLeast(0f)), style = Stroke(sw),
        )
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
        val custom = spec.radius.dp.toPx() * cornerScale
        val r = when (spec.shape) {
            KeyShape.ROUNDED -> if (spec.radius > 0f) custom else 12.dp.toPx() * cornerScale
            KeyShape.PILL, KeyShape.CIRCLE -> size.minDimension / 2f
            KeyShape.FLAT -> if (spec.radius > 0f) custom else 6.dp.toPx() * cornerScale
            KeyShape.BUBBLE -> if (spec.radius > 0f) custom else 18.dp.toPx() * cornerScale
        }
        return CornerRadius(r, r)
    }

    /**
     * Key surface. [t] (0..1) is the animated press amount: the key sinks (RAISED), shrinks slightly and brightens.
     * [tint] >= 0 asks for the theme's per-key palette color (letter keys only); -1 uses [fill].
     */
    fun DrawScope.drawKey(fill: Color, t: Float, tint: Int = -1, cornerScale: Float = 1f) {
        // A key can be squeezed to almost nothing while the keyboard is resizing. The shadow and lip
        // insets below would then produce a negative size, which crashes, so draw nothing for that frame.
        val minSide = 7.dp.toPx() * cornerScale
        if (size.width < minSide || size.height < minSide) return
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
            // Shadow depth shrinks as the key is pressed, so it sinks into the board.
            val depth = if (shadowed) 3.2.dp.toPx() * cornerScale * (1f - 0.7f * t) else 0f
            if (depth > 0f) drawKeyShadow(c, depth)
            inset(0f, 0f, 0f, depth) {
                val w = size.width
                val h = size.height
                if (spec.glass) {
                    drawRoundRect(face.copy(alpha = (0.42f + 0.3f * t).coerceAtMost(1f)), cornerRadius = c)
                    drawRoundRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.30f), Color.White.copy(alpha = 0.04f)), 0f, h), cornerRadius = c)
                    val sw = 1.dp.toPx() * cornerScale.coerceAtLeast(0.5f)
                    drawRoundRect(
                        Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.75f), Color.White.copy(alpha = 0.12f)), 0f, h),
                        Offset(sw / 2, sw / 2), Size(w - sw, h - sw),
                        CornerRadius((c.x - sw / 2).coerceAtLeast(0f), (c.y - sw / 2).coerceAtLeast(0f)), style = Stroke(sw),
                    )
                } else when (spec.keyStyle) {
                    KeyStyle.FLAT -> {
                        drawRoundRect(face, cornerRadius = c)
                        drawTexture(c, face, cornerScale)
                        if (shadowed) drawTopLight(c, cornerScale)
                    }
                    KeyStyle.OUTLINE -> {
                        drawRoundRect(face, cornerRadius = c)
                        drawTexture(c, face, cornerScale)
                        if (shadowed) drawTopLight(c, cornerScale)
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
                        drawTexture(c, face, cornerScale)
                        if (shadowed) drawTopLight(c, cornerScale)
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
                        drawTexture(c, face, cornerScale)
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
                        // Texture only on the top face of the raised key, not on the lip.
                        inset(0f, dy, 0f, h - dy - faceH) { drawTexture(c, face, cornerScale) }
                    }
                }
            }
        }
    }
}
