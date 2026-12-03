package app.fidelkeys.ui

import android.os.Handler
import android.os.Looper
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.fidelkeys.core.Alt
import app.fidelkeys.core.Brightness
import kotlin.math.roundToInt

internal val LocalKeyPopups = staticCompositionLocalOf<PopupController?> { null }

internal data class PopupState(val id: Long, val bounds: Rect, val label: String, val alts: List<Alt>, val selected: Int)

/** Drives the key-preview bubble (while pressed) and the press-and-hold alternates popup. All coordinates are root-relative px. */
@Stable
internal class PopupController {
    private val handler = Handler(Looper.getMainLooper())
    var state by mutableStateOf<PopupState?>(null)
        private set
    var rootWidthPx = 0f
    var cellWpx = 0f
    private var seq = 0L

    /** Turned off by the "Key popups" setting; hold-for-alternates still works. */
    var previewEnabled = true

    fun preview(bounds: Rect, label: String) { if (previewEnabled) state = PopupState(++seq, bounds, label, emptyList(), 0) }
    fun alternates(bounds: Rect, label: String, alts: List<Alt>) { state = PopupState(++seq, bounds, label, alts, 0) }
    fun select(index: Int) { state?.let { if (it.selected != index) state = it.copy(selected = index) } }
    fun hide() { state = null }

    /** Keep the bubble for a beat after release so a quick tap is still visible. */
    fun release() {
        val id = state?.id ?: return
        handler.postDelayed({ if (state?.id == id) state = null }, 70)
    }

    fun left(bounds: Rect, n: Int): Float {
        val w = n * cellWpx
        return (bounds.center.x - w / 2f).coerceIn(0f, maxOf(0f, rootWidthPx - w))
    }

    fun indexAt(rootX: Float, bounds: Rect, n: Int): Int =
        ((rootX - left(bounds, n)) / cellWpx).toInt().coerceIn(0, n - 1)
}

internal val CELL_W = 46.dp
private val POP_H = 54.dp

@Composable
internal fun PopupOverlay(ctl: PopupController, theme: ResolvedTheme) {
    val s = ctl.state ?: return
    val d = LocalDensity.current
    val hPx = with(d) { POP_H.toPx() }
    val gap = with(d) { 6.dp.toPx() }
    val y = (s.bounds.top - hPx - gap).coerceAtLeast(0f)
    val shape = RoundedCornerShape(14.dp)
    // Translucent themes would let keys show through the bubble, so fall back to a solid surface.
    val fill = when {
        theme.keyPressed.alpha >= 0.99f -> theme.keyPressed
        theme.spec.brightness == Brightness.LIGHT -> Color.White
        else -> Color(0xFF2B2B2F)
    }
    val pop = remember(s.id) { Animatable(0.82f) }
    LaunchedEffect(s.id) { pop.animateTo(1f, tween(110)) }

    if (s.alts.isEmpty()) {
        val wPx = maxOf(s.bounds.width + with(d) { 14.dp.toPx() }, with(d) { 52.dp.toPx() })
        val x = (s.bounds.center.x - wPx / 2f).coerceIn(0f, maxOf(0f, ctl.rootWidthPx - wPx))
        Box(
            Modifier
                .offset { IntOffset(x.roundToInt(), y.roundToInt()) }
                .size(with(d) { wPx.toDp() }, POP_H)
                .graphicsLayer { scaleX = pop.value; scaleY = pop.value; transformOrigin = TransformOrigin(0.5f, 1f) }
                .shadow(8.dp, shape)
                .background(fill, shape),
            contentAlignment = Alignment.Center,
        ) { Label(s.label, theme.text, 30.sp, weight = FontWeight.Medium) }
    } else {
        val left = ctl.left(s.bounds, s.alts.size)
        Row(
            Modifier
                .offset { IntOffset(left.roundToInt(), y.roundToInt()) }
                .graphicsLayer { scaleX = pop.value; scaleY = pop.value; transformOrigin = TransformOrigin(0.5f, 1f) }
                .shadow(8.dp, shape)
                .background(fill, shape),
        ) {
            s.alts.forEachIndexed { i, a ->
                val sel = i == s.selected
                Box(
                    Modifier.size(CELL_W, POP_H).padding(3.dp)
                        .background(if (sel) theme.accent else Color.Transparent, RoundedCornerShape(11.dp)),
                    contentAlignment = Alignment.Center,
                ) { Label(a.label, if (sel) theme.accentText else theme.text, 24.sp) }
            }
        }
    }
}
