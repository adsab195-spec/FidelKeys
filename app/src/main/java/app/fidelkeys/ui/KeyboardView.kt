package app.fidelkeys.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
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
)

internal val BAR_H = 44.dp
internal const val BASE_KEY_DP = 54f

@Composable
fun KeyboardRoot(
    state: KeyboardState,
    settings: KeyboardSettings,
    theme: ResolvedTheme,
    clips: List<String>,
    recents: List<String>,
    cb: KeyboardCallbacks,
) {
    val keyH = (BASE_KEY_DP * settings.keyHeightScale).dp
    val body: @Composable (Modifier) -> Unit = { m ->
        KeyboardBody(m, state, settings, theme, keyH, clips, recents, cb)
    }
    Box(Modifier.fillMaxWidth().background(theme.background)) {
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
    cb: KeyboardCallbacks,
) {
    Column(modifier.padding(horizontal = 4.dp).padding(top = 4.dp, bottom = 8.dp)) {
        when (state.layer) {
            Layer.AMHARIC, Layer.ENGLISH -> {
                if (state.suggestions.isNotEmpty() && settings.suggestions) SuggestionBar(state.suggestions, theme, cb)
                else Toolbar(theme, cb)
                if (state.layer == Layer.AMHARIC) AmharicContextStrip(state, theme, cb)
                val rows = if (state.layer == Layer.AMHARIC) Layouts.amharic else Layouts.english
                rows.forEach { KeyRow(it, state, theme, keyH, cb, settings.spaceMode) }
            }
            Layer.SYMBOLS -> {
                SymbolStrip(state, theme, recents, cb)
                Layouts.symbols[state.symbolPage].forEach { KeyRow(it, state, theme, keyH, cb, settings.spaceMode) }
                // keep height equal to the letter layers
                Spacer(Modifier.height(BAR_H))
            }
            Layer.EMOJI -> EmojiPanel(state, theme, keyH, recents, cb)
            Layer.CLIPBOARD -> ClipboardPanel(state, theme, keyH, clips, cb)
        }
    }
}

// ---------------------------------------------------------------- top bars

@Composable
private fun Toolbar(theme: ResolvedTheme, cb: KeyboardCallbacks) {
    Row(Modifier.fillMaxWidth().height(BAR_H).padding(horizontal = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        ToolbarButton("⚙", theme) { cb.onOpenApp("SETTINGS") }
        ToolbarButton("🎨", theme) { cb.onOpenApp("THEMES") }
        ToolbarButton("📋", theme) { cb.onKey(KeyAction.ToLayer(Layer.CLIPBOARD)) }
        ToolbarButton("😊", theme) { cb.onKey(KeyAction.ToLayer(Layer.EMOJI)) }
        ToolbarButton("↔", theme) { cb.onCycleOneHanded() }
    }
}

@Composable
private fun RowScope.ToolbarButton(glyph: String, theme: ResolvedTheme, onTap: () -> Unit) {
    Box(
        Modifier.weight(1f).fillMaxSize().padding(horizontal = 6.dp, vertical = 4.dp)
            .background(theme.keyFunction.copy(alpha = theme.keyFunction.alpha * 0.7f), androidx.compose.foundation.shape.RoundedCornerShape(50))
            .clickable { onTap() },
        contentAlignment = Alignment.Center,
    ) { Label(glyph, theme.text, 19.sp) }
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
                SmallKey("ʷ", theme, cb, active = state.showLabiovelars) { cb.onToggleLabiovelars() }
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

    val active = def.action is KeyAction.Shift && state.shift != ShiftState.OFF
    val isAccent = active || def.kind == KeyKind.ACCENT
    val fill = when {
        isAccent -> theme.accent
        def.kind == KeyKind.FUNCTION -> theme.keyFunction
        else -> theme.key
    }
    val textColor = if (isAccent) theme.accentText else theme.text

    // Language / back keys show the layer you will jump to.
    val label = when (def.id) {
        "abc" -> if (state.letterLayer == Layer.AMHARIC) "ሀለ" else "ABC"
        else -> def.labelFor(state)
    }

    val input = Modifier.pointerInput(def) {
        when (def.action) {
            KeyAction.Backspace -> backspaceGesture(pressed) { curCb }
            KeyAction.Space -> spaceGesture(pressed, { curCb }, { curSpaceMode })
            else -> tapGesture(
                pressed, { curCb },
                onTap = { curCb.onKey(def.action) },
                onLong = def.longPressAction?.let { la -> { curCb.onKey(la) } },
            )
        }
    }

    Box(
        Modifier.weight(def.weight).height(keyH).padding(horizontal = 2.5.dp, vertical = 3.5.dp)
            .drawBehind { with(theme) { drawKey(fill, pressed.value) } }
            .then(input),
        contentAlignment = Alignment.Center,
    ) {
        val big = def.kind == KeyKind.LETTER && label.length <= 2
        Label(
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
    active: Boolean = false, fontSize: TextUnit = 17.sp, onTap: () -> Unit,
) {
    val pressed = remember { mutableStateOf(false) }
    val curCb by rememberUpdatedState(cb)
    val curTap by rememberUpdatedState(onTap)
    val fill = if (active) theme.accent else theme.keyFunction
    Box(
        Modifier.weight(1f).fillMaxSize().padding(horizontal = 2.5.dp, vertical = 4.dp)
            .drawBehind { with(theme) { drawKey(fill, pressed.value) } }
            .pointerInput(Unit) { tapGesture(pressed, { curCb }, onTap = { curTap() }, onLong = null) },
        contentAlignment = Alignment.Center,
    ) { Label(label, if (active) theme.accentText else theme.text, fontSize, maxLines = 1) }
}

@Composable
internal fun BoxScope.PanelLabel(text: String, color: Color) = Label(text, color, 15.sp)

@Composable
internal fun Label(
    text: String, color: Color, size: TextUnit, modifier: Modifier = Modifier, maxLines: Int = 1,
    weight: FontWeight = FontWeight.Normal,
) {
    BasicText(
        text,
        modifier,
        style = TextStyle(color = color, fontSize = size, fontWeight = weight, textAlign = TextAlign.Center),
        maxLines = maxLines,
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
