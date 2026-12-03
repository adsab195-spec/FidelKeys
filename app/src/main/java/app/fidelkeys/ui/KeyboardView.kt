package app.fidelkeys.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.text.TextStyle
import app.fidelkeys.core.Alt
import app.fidelkeys.core.Alternates
import app.fidelkeys.core.KeyAction
import app.fidelkeys.core.KeyDef
import app.fidelkeys.core.KeyKind
import app.fidelkeys.core.KeyboardSettings
import app.fidelkeys.core.KeyboardState
import app.fidelkeys.core.Layer
import app.fidelkeys.core.Layouts
import app.fidelkeys.core.OneHanded
import app.fidelkeys.core.ShiftState
import app.fidelkeys.core.SpaceMode
import app.fidelkeys.core.Fidel
import app.fidelkeys.core.labelFor
import kotlin.math.abs

/** Everything the UI can ask the host (IME service) to do. */
class KeyboardCallbacks(
    val onKey: (KeyAction) -> Unit,
    val onSuggestion: (String) -> Unit,
    val onVowel: (Char) -> Unit,
    val onToggleLabiovelars: () -> Unit,
    val onText: (String) -> Unit,
    val onEmoji: (String) -> Unit,
    val onMoveCursor: (Int) -> Unit,
    val onOpenApp: (String) -> Unit,
    val onKeyFeedback: () -> Unit,
    val onCycleOneHanded: () -> Unit,
    val onSetOneHanded: (OneHanded) -> Unit,
    val onDeleteClip: (String) -> Unit,
    val onClearClips: () -> Unit,
    val onPaste: () -> Unit,
    val onDismissPaste: () -> Unit,
)

/** A freshly copied item (text or screenshot) offered as a one-tap "Paste" chip. */
class PasteOffer(val id: Long, val text: String?, val thumb: ImageBitmap?, val isImage: Boolean)

internal val BAR_H = 46.dp
internal const val BASE_KEY_DP = 54f

@Composable
fun KeyboardRoot(
    state: KeyboardState,
    settings: KeyboardSettings,
    theme: ResolvedTheme,
    clips: List<String>,
    recents: List<String>,
    paste: PasteOffer?,
    cb: KeyboardCallbacks,
) {
    val keyH = (BASE_KEY_DP * settings.keyHeightScale).dp
    val body: @Composable (Modifier) -> Unit = { m ->
        KeyboardBody(m, state, settings, theme, keyH, clips, recents, paste, cb)
    }
    val popups = remember { PopupController() }
    popups.cellWpx = with(LocalDensity.current) { CELL_W.toPx() }
    CompositionLocalProvider(LocalKeyPopups provides popups) {
        Box(
            Modifier.fillMaxWidth().background(theme.background)
                .onSizeChanged { popups.rootWidthPx = it.width.toFloat() },
        ) {
            when (settings.oneHanded) {
                OneHanded.OFF -> body(Modifier.fillMaxWidth())
                OneHanded.LEFT -> Row {
                    body(Modifier.weight(0.84f))
                    OneHandRail(Modifier.weight(0.16f), theme, cb, flipTo = OneHanded.RIGHT)
                }
                OneHanded.RIGHT -> Row {
                    OneHandRail(Modifier.weight(0.16f), theme, cb, flipTo = OneHanded.LEFT)
                    body(Modifier.weight(0.84f))
                }
            }
            PopupOverlay(popups, theme)
        }
    }
}

@Composable
private fun OneHandRail(modifier: Modifier, theme: ResolvedTheme, cb: KeyboardCallbacks, flipTo: OneHanded) {
    Column(modifier.padding(4.dp), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
        RailButton("⤢", theme) { cb.onSetOneHanded(OneHanded.OFF) }
        RailButton(if (flipTo == OneHanded.RIGHT) "⇥" else "⇤", theme) { cb.onSetOneHanded(flipTo) }
    }
}

@Composable
private fun RailButton(glyph: String, theme: ResolvedTheme, onTap: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().height(56.dp).background(theme.key, androidx.compose.foundation.shape.RoundedCornerShape(16.dp))
            .clickable { onTap() },
        contentAlignment = Alignment.Center,
    ) { Label(glyph, theme.text, 22.sp) }
}

@Composable
private fun KeyboardBody(
    modifier: Modifier,
    state: KeyboardState,
    settings: KeyboardSettings,
    theme: ResolvedTheme,
    keyH: Dp,
    clips: List<String>,
    recents: List<String>,
    paste: PasteOffer?,
    cb: KeyboardCallbacks,
) {
    Column(modifier.padding(horizontal = 4.dp).padding(top = 4.dp, bottom = 8.dp)) {
        when (state.layer) {
            Layer.AMHARIC, Layer.ENGLISH -> {
                if (state.suggestions.isNotEmpty() && settings.suggestions) SuggestionBar(state.suggestions, theme, cb)
                else if (paste != null) PasteBar(paste, theme, cb)
                else Toolbar(theme, cb)
                if (state.layer == Layer.AMHARIC) AmharicContextStrip(state, theme, cb)
                val rows = if (state.layer == Layer.AMHARIC) Layouts.amharic else Layouts.english
                rows.forEach { KeyRow(it, state, theme, keyH, cb, settings.spaceMode) }
            }
            Layer.SYMBOLS -> {
                SymbolStrip(state, theme, recents, cb)
                // Taller rows instead of an empty strip: same overall height as the Amharic layer, no dead space.
                val symH = keyH + BAR_H / 4
                Layouts.symbols[state.symbolPage].forEach { KeyRow(it, state, theme, symH, cb, settings.spaceMode) }
            }
            Layer.EMOJI -> EmojiPanel(state, theme, keyH, recents, cb)
            Layer.CLIPBOARD -> ClipboardPanel(state, theme, keyH, clips, cb)
        }
    }
}

// ---------------------------------------------------------------- top bars

@Composable
private fun Toolbar(theme: ResolvedTheme, cb: KeyboardCallbacks) {
    Row(Modifier.fillMaxWidth().height(BAR_H), verticalAlignment = Alignment.CenterVertically) {
        ToolbarButton(Glyph.SETTINGS, theme) { cb.onOpenApp("SETTINGS") }
        ToolbarButton(Glyph.THEMES, theme) { cb.onOpenApp("THEMES") }
        ToolbarButton(Glyph.CLIPBOARD, theme) { cb.onKey(KeyAction.ToLayer(Layer.CLIPBOARD)) }
        ToolbarButton(Glyph.EMOJI, theme) { cb.onKey(KeyAction.ToLayer(Layer.EMOJI)) }
    }
}

private fun ResolvedTheme.chip() = key.copy(alpha = key.alpha * 0.55f)

@Composable
private fun RowScope.ToolbarButton(glyph: Glyph, theme: ResolvedTheme, onTap: () -> Unit) {
    Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
        Box(
            Modifier.size(38.dp).clip(CircleShape).background(theme.chip()).clickable { onTap() },
            contentAlignment = Alignment.Center,
        ) { GlyphIcon(glyph, theme.text, size = 21.dp) }
    }
}

/** "Paste" chip shown right after a copy / screenshot: thumbnail (or clipboard icon) + label, back arrow to dismiss. */
@Composable
private fun PasteBar(offer: PasteOffer, theme: ResolvedTheme, cb: KeyboardCallbacks) {
    val pill = RoundedCornerShape(50)
    Row(Modifier.fillMaxWidth().height(BAR_H), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(48.dp).fillMaxHeight().clickable { cb.onDismissPaste() }, contentAlignment = Alignment.Center) {
            GlyphIcon(Glyph.BACK, theme.text, size = 24.dp)
        }
        Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
            Row(
                Modifier.height(38.dp).clip(pill).background(theme.chip())
                    .border(1.dp, theme.accent.copy(alpha = 0.55f), pill)
                    .clickable { cb.onPaste() }
                    .padding(start = 5.dp, end = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (offer.thumb != null) {
                    Image(
                        offer.thumb, null,
                        Modifier.size(28.dp).clip(RoundedCornerShape(8.dp)),
                        contentScale = ContentScale.Crop,
                    )
                } else {
                    Box(Modifier.size(28.dp), contentAlignment = Alignment.Center) {
                        GlyphIcon(if (offer.isImage) Glyph.THEMES else Glyph.CLIPBOARD, theme.text, size = 20.dp)
                    }
                }
                Spacer(Modifier.width(10.dp))
                Label("Paste", theme.text, 16.sp, weight = FontWeight.Medium)
                offer.text?.let { t ->
                    Spacer(Modifier.width(10.dp))
                    Label(
                        t.replace('\n', ' ').trim().take(22), theme.hint, 14.sp,
                        Modifier.width(110.dp), overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        Spacer(Modifier.width(48.dp))
    }
}

@Composable
private fun SuggestionBar(items: List<String>, theme: ResolvedTheme, cb: KeyboardCallbacks) {
    Row(Modifier.fillMaxWidth().height(BAR_H), verticalAlignment = Alignment.CenterVertically) {
        items.forEachIndexed { i, w ->
            if (i > 0) Box(Modifier.width(1.dp).height(20.dp).background(theme.hint.copy(alpha = 0.35f)))
            Box(
                Modifier.weight(1f).fillMaxSize().clickable { cb.onSuggestion(w) },
                contentAlignment = Alignment.Center,
            ) {
                Label(
                    w, if (i == 0) theme.text else theme.text.copy(alpha = 0.8f), 18.sp, maxLines = 1,
                    weight = if (i == 0) FontWeight.Medium else FontWeight.Normal,
                )
            }
        }
    }
}

@Composable
private fun AmharicContextStrip(state: KeyboardState, theme: ResolvedTheme, cb: KeyboardCallbacks) {
    Row(Modifier.fillMaxWidth().height(BAR_H)) {
        val forms = state.vowelForms
        if (forms.isEmpty()) {
            Layouts.amharicPunctuation.forEach { k ->
                SmallKey(k.label, theme, cb) { cb.onKey(k.action) }
            }
        } else {
            forms.forEach { ch -> SmallKey(ch.toString(), theme, cb, fontSize = 20.sp) { cb.onVowel(ch) } }
            val base = state.pendingBase
            if (base != null && Fidel.hasLabiovelars(base)) {
                SmallKey("", theme, cb, active = state.showLabiovelars, glyph = Glyph.DOTS) { cb.onToggleLabiovelars() }
            }
        }
    }
}

@Composable
private fun SymbolStrip(state: KeyboardState, theme: ResolvedTheme, recents: List<String>, cb: KeyboardCallbacks) {
    Row(Modifier.fillMaxWidth().height(BAR_H)) {
        recents.take(7).forEach { e -> SmallKey(e, theme, cb, fontSize = 20.sp) { cb.onEmoji(e) } }
        SmallKey("፩", theme, cb, active = state.ethiopicDigits) { cb.onKey(KeyAction.ToggleDigits) }
        SmallKey("፻", theme, cb) { cb.onKey(KeyAction.ConvertNumeral) }
    }
}

// ---------------------------------------------------------------- keys

@Composable
private fun KeyRow(
    row: List<KeyDef>, state: KeyboardState, theme: ResolvedTheme, keyH: Dp,
    cb: KeyboardCallbacks, spaceMode: SpaceMode,
) {
    Row(Modifier.fillMaxWidth()) {
        row.forEach { KeyButton(it, state, theme, keyH, cb, spaceMode) }
    }
}

@Composable
private fun RowScope.KeyButton(
    def: KeyDef, state: KeyboardState, theme: ResolvedTheme, keyH: Dp,
    cb: KeyboardCallbacks, spaceMode: SpaceMode,
) {
    if (def.kind == KeyKind.SPACER) {
        Spacer(Modifier.weight(def.weight).height(keyH))
        return
    }
    val pressed = remember { mutableStateOf(false) }
    val curCb by rememberUpdatedState(cb)
    val curSpaceMode by rememberUpdatedState(spaceMode)
    val popups = LocalKeyPopups.current
    val bounds = remember { arrayOf(Rect.Zero) }
    val press by animateFloatAsState(if (pressed.value) 1f else 0f, tween(if (pressed.value) 40 else 160), label = "press")

    val shiftOn = def.action is KeyAction.Shift && state.shift != ShiftState.OFF
    val fill = when (def.kind) {
        KeyKind.FUNCTION, KeyKind.ACCENT -> theme.keyFunction
        else -> theme.key
    }
    val textColor = theme.text
    val glyph: Glyph? = when (def.action) {
        KeyAction.Backspace -> Glyph.BACKSPACE
        KeyAction.Enter -> Glyph.ENTER
        KeyAction.Shift -> if (state.shift == ShiftState.LOCKED) Glyph.SHIFT_LOCK else Glyph.SHIFT
        else -> null
    }

    // Language / back keys show the layer you will jump to.
    val label = when (def.id) {
        "abc" -> if (state.letterLayer == Layer.AMHARIC) "ሀለ" else "ABC"
        else -> def.labelFor(state)
    }

    // Bubble preview for ordinary character keys; hold popup for keys that have alternates.
    val showPreview = def.kind == KeyKind.LETTER && label.isNotEmpty() &&
        (def.action is KeyAction.Text || def.action is KeyAction.Syllable)
    val upper = state.layer == Layer.ENGLISH && state.shift != ShiftState.OFF
    val alts = remember(def, upper) { Alternates.forKey(def, upper) }
    val curPreview by rememberUpdatedState(if (showPreview) label else null)
    val curAlts by rememberUpdatedState(alts)

    val input = Modifier.pointerInput(def) {
        when (def.action) {
            KeyAction.Backspace -> backspaceGesture(pressed) { curCb }
            KeyAction.Space -> spaceGesture(pressed, { curCb }, { curSpaceMode })
            else -> keyGesture(
                pressed, { curCb }, popups, { bounds[0] }, { curPreview }, { curAlts },
                onTap = { curCb.onKey(def.action) },
                onAlt = { curCb.onKey(it) },
            )
        }
    }

    Box(
        Modifier.weight(def.weight).height(keyH).padding(horizontal = 2.5.dp, vertical = 3.5.dp)
            .drawBehind { with(theme) { drawKey(fill, press) } }
            .onGloballyPositioned { bounds[0] = it.boundsInRoot() }
            .then(input),
        contentAlignment = Alignment.Center,
    ) {
        val big = def.kind == KeyKind.LETTER && label.length <= 2
        if (glyph != null) {
            GlyphIcon(glyph, if (shiftOn) theme.accent else textColor, size = 24.dp)
        } else Label(
            label, if (def.kind == KeyKind.SPACE) theme.hint else textColor,
            if (big) 23.sp else if (def.kind == KeyKind.SPACE) 14.sp else 16.sp,
            weight = if (big) FontWeight.Medium else FontWeight.Normal,
        )
        def.hint?.let {
            Label(it, theme.hint, 10.sp, Modifier.align(Alignment.TopEnd).padding(top = 2.dp, end = 6.dp))
        }
    }
}

@Composable
private fun RowScope.SmallKey(
    label: String, theme: ResolvedTheme, cb: KeyboardCallbacks,
    active: Boolean = false, fontSize: TextUnit = 17.sp, glyph: Glyph? = null, onTap: () -> Unit,
) {
    val pressed = remember { mutableStateOf(false) }
    val curCb by rememberUpdatedState(cb)
    val curTap by rememberUpdatedState(onTap)
    val fill = if (active) theme.accent else theme.keyFunction
    val press by animateFloatAsState(if (pressed.value) 1f else 0f, tween(if (pressed.value) 40 else 160), label = "press")
    Box(
        Modifier.weight(1f).fillMaxSize().padding(horizontal = 2.5.dp, vertical = 4.dp)
            .drawBehind { with(theme) { drawKey(fill, press) } }
            .pointerInput(Unit) { tapGesture(pressed, { curCb }, onTap = { curTap() }, onLong = null) },
        contentAlignment = Alignment.Center,
    ) {
        val c = if (active) theme.accentText else theme.text
        if (glyph != null) GlyphIcon(glyph, c, size = 22.dp) else Label(label, c, fontSize, maxLines = 1)
    }
}

@Composable
internal fun BoxScope.PanelLabel(text: String, color: Color) = Label(text, color, 15.sp)

@Composable
internal fun Label(
    text: String, color: Color, size: TextUnit, modifier: Modifier = Modifier, maxLines: Int = 1,
    weight: FontWeight = FontWeight.Normal, overflow: TextOverflow = TextOverflow.Clip,
) {
    BasicText(
        text,
        modifier,
        style = TextStyle(color = color, fontSize = size, fontWeight = weight, textAlign = TextAlign.Center),
        maxLines = maxLines,
        overflow = overflow,
    )
}

// ---------------------------------------------------------------- gestures

private suspend fun PointerInputScope.tapGesture(
    pressed: MutableState<Boolean>,
    cb: () -> KeyboardCallbacks,
    onTap: () -> Unit,
    onLong: (() -> Unit)?,
) {
    detectTapGestures(
        onPress = {
            pressed.value = true
            cb().onKeyFeedback()
            tryAwaitRelease()
            pressed.value = false
        },
        onLongPress = onLong?.let { l -> { _ -> l() } },
        onTap = { onTap() },
    )
}

/**
 * Tap = type (with a bubble preview while pressed). Press-and-hold opens the alternates popup; slide to choose and
 * release to commit (releasing without sliding commits the first one).
 */
private suspend fun PointerInputScope.keyGesture(
    pressed: MutableState<Boolean>,
    cb: () -> KeyboardCallbacks,
    popups: PopupController?,
    bounds: () -> Rect,
    preview: () -> String?,
    alts: () -> List<Alt>,
    onTap: () -> Unit,
    onAlt: (KeyAction) -> Unit,
) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        pressed.value = true
        cb().onKeyFeedback()
        val label = preview()
        if (label != null) popups?.preview(bounds(), label)

        var cancelled = false
        val released = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
            cancelled = waitForUpOrCancellation() == null
            true
        }
        when {
            released == null -> { // long press
                val options = alts()
                if (options.isNotEmpty()) {
                    popups?.alternates(bounds(), label ?: "", options)
                    var sel = 0
                    var commit = false
                    while (true) {
                        val ev = awaitPointerEvent()
                        val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                        ch.consume()
                        if (!ch.pressed) { commit = true; break }
                        sel = popups?.indexAt(bounds().left + ch.position.x, bounds(), options.size) ?: 0
                        popups?.select(sel)
                    }
                    popups?.hide()
                    if (commit) onAlt(options[sel].action)
                } else {
                    val up = waitForUpOrCancellation()
                    if (up != null) onTap()
                    popups?.release()
                }
            }
            cancelled -> popups?.hide()
            else -> { onTap(); popups?.release() }
        }
        pressed.value = false
    }
}

/** Delete on touch, repeat while held, and glide left to delete continuously. */
private suspend fun PointerInputScope.backspaceGesture(pressed: MutableState<Boolean>, cb: () -> KeyboardCallbacks) {
    val stepPx = 14.dp.toPx()
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        pressed.value = true
        cb().onKeyFeedback()
        cb().onKey(KeyAction.Backspace)
        var acc = 0f
        var gliding = false
        var wait = 380L
        while (true) {
            val ev = withTimeoutOrNull(if (gliding) 60_000L else wait) { awaitPointerEvent() }
            if (ev == null) {
                if (!gliding) { cb().onKey(KeyAction.Backspace); wait = 45L }
                continue
            }
            val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
            if (!ch.pressed) break
            val dx = ch.position.x - ch.previousPosition.x
            if (dx != 0f) {
                acc += dx
                if (acc <= -stepPx) {
                    gliding = true
                    while (acc <= -stepPx) { cb().onKey(KeyAction.Backspace); acc += stepPx }
                }
                if (gliding) ch.consume()
            }
        }
        pressed.value = false
    }
}

/** Tap = space. Horizontal drag = cursor scrub, or language switch (setting). */
private suspend fun PointerInputScope.spaceGesture(
    pressed: MutableState<Boolean>,
    cb: () -> KeyboardCallbacks,
    mode: () -> SpaceMode,
) {
    val stepPx = 14.dp.toPx()
    val switchPx = 80.dp.toPx()
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        pressed.value = true
        cb().onKeyFeedback()
        var acc = 0f
        var total = 0f
        var dragged = false
        while (true) {
            val ev = awaitPointerEvent()
            val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
            if (!ch.pressed) break
            val dx = ch.position.x - ch.previousPosition.x
            total += dx
            if (!dragged && abs(total) > viewConfiguration.touchSlop) dragged = true
            if (dragged) {
                ch.consume()
                if (mode() == SpaceMode.CURSOR) {
                    acc += dx
                    while (abs(acc) >= stepPx) {
                        val dir = if (acc < 0) -1 else 1
                        cb().onMoveCursor(dir)
                        acc -= dir * stepPx
                    }
                }
            }
        }
        pressed.value = false
        if (!dragged) cb().onKey(KeyAction.Space)
        else if (mode() == SpaceMode.SWITCH_LANGUAGE && abs(total) > switchPx) cb().onKey(KeyAction.ToggleLanguage)
    }
}
