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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import app.fidelkeys.R
import kotlin.math.sign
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
import androidx.compose.runtime.setValue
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
import app.fidelkeys.SettingsStore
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
    val searchEmoji: (String) -> List<String> = { emptyList() },
    val isPinned: (String) -> Boolean = { false },
    val onPin: (String) -> Unit = {},
    val shortcuts: () -> Map<String, String> = { emptyMap() },
    val onShortcut: (String, String) -> Unit = { _, _ -> },
    val onVoice: () -> Unit = {},
    val onVoiceCancel: () -> Unit = {},
    val voiceStatus: () -> String? = { null },
    val voiceLevels: () -> List<Float> = { emptyList() },
    val voiceMinimized: () -> Boolean = { false },
    val onVoiceMinimize: () -> Unit = {},
    val voiceAllowed: () -> Boolean = { false },
)

/** A freshly copied item (text or screenshot) offered as a one-tap "Paste" chip. */
class PasteOffer(val id: Long, val text: String?, val thumb: ImageBitmap?, val isImage: Boolean)

internal val LocalKeyFont = androidx.compose.runtime.compositionLocalOf<FontFamily?> { null }
internal val LocalEnglishStyle = androidx.compose.runtime.compositionLocalOf { 0 }
internal val BAR_H = 46.dp
internal const val BASE_KEY_DP = 49f

@Composable
fun KeyboardRoot(
    state: KeyboardState,
    settings: KeyboardSettings,
    theme: ResolvedTheme,
    clips: List<String>,
    recents: List<String>,
    paste: PasteOffer?,
    cb: KeyboardCallbacks,
    preview: Boolean = false,
) {
    val keyH = (BASE_KEY_DP * settings.keyHeightScale).dp
    val panelToken = PanelState.token
    var quickOpen by remember(panelToken) { mutableStateOf(false) }
    var fontsOpen by remember(panelToken) { mutableStateOf(false) }
    val body: @Composable (Modifier) -> Unit = { m ->
        if (quickOpen) QuickSettingsPanel(m, settings, theme, keyH, cb) { quickOpen = false }
        else if (fontsOpen) FontPanel(m, settings, theme, keyH, cb) { fontsOpen = false }
        else KeyboardBody(m, state, settings, theme, keyH, clips, recents, paste, cb, { if (!preview) quickOpen = true }) { if (!preview) fontsOpen = true }
    }
    val popups = remember { PopupController() }
    popups.previewEnabled = settings.keyPopups
    popups.cellWpx = with(LocalDensity.current) { CELL_W.toPx() }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    // Geez Futura is the Amharic font of the whole keyboard (falls back to the built-in font if the asset is missing)
    val keyFont = remember { runCatching { FontFamily(android.graphics.Typeface.createFromAsset(ctx.assets, app.fidelkeys.ime.ImageFonts.DEFAULT)) }.getOrNull() }
    CompositionLocalProvider(LocalKeyPopups provides popups, LocalKeyFont provides keyFont, LocalEnglishStyle provides settings.englishStyle) {
        Box(
            Modifier.fillMaxWidth().themeBackground(theme)
                .onSizeChanged { popups.rootWidthPx = it.width.toFloat() },
        ) {
            if (cb.voiceMinimized() && cb.voiceStatus() != null) body(Modifier.fillMaxWidth())
            else when (settings.oneHanded) {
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
    onQuickSettings: () -> Unit,
    onFonts: () -> Unit,
) {
    var toolbarExpanded by remember(state.layer, state.suggestions, settings.suggestions) { mutableStateOf(false) }
    Column(modifier.padding(horizontal = 4.dp).padding(top = 4.dp, bottom = 8.dp)) {
        if (cb.voiceAllowed() && cb.voiceStatus() != null) {
            val status = cb.voiceStatus().orEmpty()
            val failed = status.startsWith("Voice failed")
            val listening = status.startsWith("Listening")
            Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 3.dp, vertical = 3.dp)
                .clip(RoundedCornerShape(14.dp)).background(theme.text.copy(alpha = 0.065f))
                .border(1.dp, theme.text.copy(alpha = 0.12f), RoundedCornerShape(14.dp))
                .padding(horizontal = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                VoiceControl("Cancel dictation", "cancel", theme.text, cb.onVoiceCancel)
                Column(Modifier.weight(1f).padding(horizontal = 5.dp), horizontalAlignment = Alignment.Start) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (listening) Box(Modifier.size(6.dp).clip(CircleShape).background(Color(0xFFEF6464)))
                        if (listening) Spacer(Modifier.width(5.dp))
                        Label(if (listening) "Listening" else status, theme.text, 11.sp, maxLines = if (failed) 2 else 1, weight = FontWeight.Medium, overflow = TextOverflow.Ellipsis)
                    }
                    if (!failed) androidx.compose.foundation.Canvas(Modifier.fillMaxWidth().height(22.dp)) {
                        val levels = cb.voiceLevels()
                        val step = size.width / maxOf(1, levels.size)
                        levels.forEachIndexed { i, v ->
                            val h = (0.10f + 0.90f * v.coerceIn(0f, 1f)) * size.height
                            drawLine(theme.text.copy(alpha = if (listening) 0.9f else 0.35f), Offset((i + 0.5f)*step, (size.height-h)/2), Offset((i+0.5f)*step, (size.height+h)/2), strokeWidth = minOf(step*0.46f, 3.dp.toPx()), cap = androidx.compose.ui.graphics.StrokeCap.Round)
                        }
                    }
                }
                VoiceControl(if (cb.voiceMinimized()) "Restore keyboard" else "Minimize keyboard", if (cb.voiceMinimized()) "up" else "down", theme.text, cb.onVoiceMinimize)
                VoiceControl(if (failed) "Retry dictation" else "Stop dictation", if (failed) "retry" else "stop", Color(0xFFEF6464), cb.onVoice)
            }
        }
        if (cb.voiceMinimized() && cb.voiceStatus() != null) return@Column
        when (state.layer) {
            Layer.AMHARIC, Layer.ENGLISH -> {
                // The voice bar takes the place of the top bar, so the keyboard keeps the same height.
                if (!(cb.voiceAllowed() && cb.voiceStatus() != null)) {
                    val hasSuggestions = state.suggestions.isNotEmpty() && settings.suggestions
                    when {
                        hasSuggestions && !toolbarExpanded -> {
                            Row(Modifier.fillMaxWidth().height(BAR_H), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.width(38.dp).fillMaxHeight().clickable(
                                    onClickLabel = "Show toolbar"
                                ) { toolbarExpanded = true }, contentAlignment = Alignment.Center) {
                                    Label("›", theme.text, 28.sp)
                                }
                                Box(Modifier.weight(1f)) {
                                    SuggestionBar(state.suggestions, theme, cb)
                                }
                                // Balance the toggle so suggestions are centered on the keyboard.
                                Spacer(Modifier.width(38.dp))
                            }
                        }
                        hasSuggestions && toolbarExpanded -> Toolbar(theme, true, onQuickSettings, onFonts, cb)
                        paste != null -> PasteBar(paste, theme, cb)
                        else -> Toolbar(theme, settings.toolbar, onQuickSettings, onFonts, cb)
                    }
                }
                if (state.layer == Layer.AMHARIC) AmharicContextStrip(state, theme, cb)
                if (settings.numberRow && state.layer == Layer.ENGLISH) NumberRow(state, theme, keyH, cb, settings.spaceMode)
                val rows = if (state.layer == Layer.AMHARIC) Layouts.amharic else Layouts.english
                rows.forEachIndexed { r, row ->
                    KeyRow(row, state, theme, keyH, cb, settings.spaceMode, settings.numberRow, r)
                }
            }
            Layer.SYMBOLS -> {
                SymbolStrip(state, theme, recents, cb)
                // Same height as the letter layers, but with normal-sized keys: the spare row carries extra symbols
                // instead of stretching every key vertically.
                ExtraSymbolsRow(theme, cb)
                Layouts.symbols[state.symbolPage].forEachIndexed { r, row ->
                    KeyRow(row, state, theme, keyH, cb, settings.spaceMode, false, r)
                }
            }
            Layer.EMOJI -> EmojiPanel(state, theme, keyH, recents, cb)
            Layer.CLIPBOARD -> ClipboardPanel(state, theme, keyH, clips, cb)
        }
    }
}

// ---------------------------------------------------------------- top bars

@Composable
private fun Toolbar(theme: ResolvedTheme, full: Boolean, onQuickSettings: () -> Unit, onFonts: () -> Unit, cb: KeyboardCallbacks) {
    Row(Modifier.fillMaxWidth().height(BAR_H), verticalAlignment = Alignment.CenterVertically) {
        ToolbarButton(Glyph.SETTINGS, theme) { onQuickSettings() }
        if (full) ToolbarButton(Glyph.CLIPBOARD, theme) { cb.onKey(KeyAction.ToLayer(Layer.CLIPBOARD)) }
        if (cb.voiceAllowed()) ToolbarButton(Glyph.MIC, theme) { cb.onVoice() }
        if (!full) return@Row
        ToolbarButton(Glyph.EMOJI, theme) { cb.onKey(KeyAction.ToLayer(Layer.EMOJI)) }
        ToolbarTextButton("F", theme, onFonts) // fonts: English styles / Amharic as image
        ToolbarButton(Glyph.THEMES, theme) { cb.onOpenApp("THEMES") }
    }
}

private fun ResolvedTheme.chip() = key.copy(alpha = key.alpha * 0.55f)

@Composable
private fun VoiceControl(description: String, kind: String, color: Color, onTap: () -> Unit) {
    Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp))
        .clickable(onClickLabel = description, onClick = onTap), contentAlignment = Alignment.Center) {
        Box(Modifier.size(32.dp).clip(RoundedCornerShape(10.dp))
            .background(color.copy(alpha = if (kind == "stop") 0.16f else 0.05f)), contentAlignment = Alignment.Center) {
            if (kind == "retry") Label("↻", color, 19.sp)
            else androidx.compose.foundation.Canvas(Modifier.size(18.dp)) {
                val w = size.width; val h = size.height
                fun line(x1: Float, y1: Float, x2: Float, y2: Float) = drawLine(color, Offset(w*x1,h*y1), Offset(w*x2,h*y2), 1.8.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
                when (kind) {
                    "cancel" -> { line(.25f,.25f,.75f,.75f); line(.75f,.25f,.25f,.75f) }
                    "up" -> { line(.2f,.65f,.5f,.35f); line(.5f,.35f,.8f,.65f) }
                    "down" -> { line(.2f,.35f,.5f,.65f); line(.5f,.65f,.8f,.35f) }
                    "stop" -> drawRoundRect(color, topLeft = Offset(w*.22f,h*.22f), size = androidx.compose.ui.geometry.Size(w*.56f,h*.56f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(2.dp.toPx()))
                }
            }
        }
    }
}

@Composable
private fun RowScope.ToolbarTextButton(text: String, theme: ResolvedTheme, onTap: () -> Unit) {
    Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
        Box(
            Modifier.size(38.dp).clip(CircleShape).background(theme.chip()).clickable { onTap() },
            contentAlignment = Alignment.Center,
        ) { Label(text, theme.text, 19.sp, weight = FontWeight.Bold) }
    }
}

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

/**
 * Scrollable word list: every word keeps its full width (no clipping); swipe sideways for more. With only a few words
 * they share the bar evenly.
 */
@Composable
private fun SuggestionBar(items: List<String>, theme: ResolvedTheme, cb: KeyboardCallbacks) {
    val listState = rememberLazyListState()
    // A new word list starts from the left again.
    LaunchedEffect(items) { listState.scrollToItem(0) }
    val divider = theme.hint.copy(alpha = 0.35f)
    BoxWithConstraints(Modifier.fillMaxWidth().height(BAR_H)) {
        val minItemW = maxWidth / items.size.coerceIn(1, 4)
        LazyRow(state = listState, modifier = Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            itemsIndexed(items) { i, w ->
                Box(
                    Modifier.fillMaxHeight().widthIn(min = minItemW)
                        .drawBehind {
                            if (i > 0) drawLine(
                                divider, Offset(0f, size.height * 0.28f), Offset(0f, size.height * 0.72f), 1.dp.toPx(),
                            )
                        }
                        .clickable { cb.onSuggestion(w) }
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Label(
                        w, if (i == 0) theme.text else theme.text.copy(alpha = 0.85f), 18.sp, maxLines = 1,
                        weight = if (i == 0) FontWeight.Medium else FontWeight.Normal,
                    )
                }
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

/** Extra symbols (% ~ ^ | \ € £ ¥ •) as a full-width row of small keys. */
@Composable
private fun ExtraSymbolsRow(theme: ResolvedTheme, cb: KeyboardCallbacks) {
    Row(Modifier.fillMaxWidth().height(BAR_H)) {
        Layouts.extraSymbols.forEach { k -> SmallKey(k.label, theme, cb) { cb.onKey(k.action) } }
    }
}

/** Dedicated 1-0 row above the letters (turn it off in Settings). Slightly shorter than a letter row. */
@Composable
private fun NumberRow(state: KeyboardState, theme: ResolvedTheme, keyH: Dp, cb: KeyboardCallbacks, spaceMode: SpaceMode) {
    val h = keyH * 0.78f
    Row(Modifier.fillMaxWidth()) {
        Layouts.numberRow.forEachIndexed { i, k ->
            KeyButton(k, state, theme, h, cb, spaceMode, numberRow = true, tint = i, compact = true)
        }
    }
}

// ---------------------------------------------------------------- keys

@Composable
private fun KeyRow(
    row: List<KeyDef>, state: KeyboardState, theme: ResolvedTheme, keyH: Dp,
    cb: KeyboardCallbacks, spaceMode: SpaceMode, numberRow: Boolean, rowIdx: Int,
) {
    Row(Modifier.fillMaxWidth()) {
        row.forEachIndexed { i, k -> KeyButton(k, state, theme, keyH, cb, spaceMode, numberRow, i + rowIdx * 2) }
    }
}

@Composable
private fun RowScope.KeyButton(
    def: KeyDef, state: KeyboardState, theme: ResolvedTheme, keyH: Dp,
    cb: KeyboardCallbacks, spaceMode: SpaceMode,
    numberRow: Boolean = false, tint: Int = -1, compact: Boolean = false,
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
    val textColor = when (def.kind) {
        KeyKind.FUNCTION, KeyKind.ACCENT -> theme.functionText
        KeyKind.LETTER -> theme.keyText
        else -> theme.text
    }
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
    val urlField = SettingsStore.urlField
    val alts = remember(def, upper, urlField) { Alternates.forKey(def, upper, urlField) }
    val curPreview by rememberUpdatedState(if (showPreview) label else null)
    val curAlts by rememberUpdatedState(alts)
    val spaceDrag = remember { mutableFloatStateOf(0f) }
    val curSwitchable by rememberUpdatedState(def.kind == KeyKind.SPACE && label.isNotEmpty())

    val input = Modifier.pointerInput(def) {
        when (def.action) {
            KeyAction.Backspace -> backspaceGesture(pressed) { curCb }
            KeyAction.Space -> spaceGesture(pressed, { curCb }, { curSpaceMode }, { spaceDrag.floatValue = it }, { curSwitchable })
            else -> keyGesture(
                pressed, { curCb }, popups, { bounds[0] }, { curPreview }, { curAlts },
                onTap = { curCb.onKey(def.action) },
                onAlt = { curCb.onKey(it) },
            )
        }
    }

    Box(
        Modifier.weight(def.weight).height(keyH).padding(horizontal = 2.5.dp, vertical = if (compact) 3.dp else 3.5.dp)
            .drawBehind { with(theme) { drawKey(fill, press, if (def.kind == KeyKind.LETTER) tint else -1) } }
            .onGloballyPositioned { bounds[0] = it.boundsInRoot() }
            .then(input),
        contentAlignment = Alignment.Center,
    ) {
        val big = def.kind == KeyKind.LETTER && label.length <= 2
        val swipeSpace = def.kind == KeyKind.SPACE && label.isNotEmpty() && spaceMode == SpaceMode.SWITCH_LANGUAGE
        if (glyph != null) {
            GlyphIcon(glyph, if (shiftOn) theme.accent else textColor, size = 24.dp)
        } else if (swipeSpace) {
            SpaceLabel(label, theme, spaceDrag)
        } else Label(
            label, if (def.kind == KeyKind.SPACE) theme.spaceText else textColor,
            if (compact) 19.sp else if (big) 23.sp else if (def.kind == KeyKind.SPACE) 14.sp else 16.sp,
            weight = if (big) FontWeight.Medium else FontWeight.Normal,
        )
        // Corner hint = what a long press gives. The digit hints on q-p are redundant when there is a number row.
        val hintText = def.hint?.takeUnless { numberRow && it.all { c -> c.isDigit() } }
        hintText?.let {
            Label(it, theme.keyHint, 11.sp, Modifier.align(Alignment.TopEnd).padding(top = 2.dp, end = 6.dp))
        }
    }
}

/**
 * Space bar caption: "◂ English ▸". While the finger drags, the caption follows it and the other language slides in
 * from the opposite side, so the swipe visibly "turns the page" to the next language.
 */
@Composable
private fun SpaceLabel(label: String, theme: ResolvedTheme, drag: MutableFloatState) {
    val other = if (label == "English") "አማርኛ" else "English"
    BoxWithConstraints(Modifier.fillMaxSize().clipToBounds(), contentAlignment = Alignment.Center) {
        val w = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        Row(
            Modifier.graphicsLayer {
                translationX = drag.floatValue
                alpha = 1f - (kotlin.math.abs(drag.floatValue) / (w * 0.45f)).coerceIn(0f, 1f)
            },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Label("◂", theme.spaceText.copy(alpha = 0.6f), 11.sp)
            Spacer(Modifier.width(10.dp))
            Label(label, theme.spaceText, 15.sp)
            Spacer(Modifier.width(10.dp))
            Label("▸", theme.spaceText.copy(alpha = 0.6f), 11.sp)
        }
        Label(
            other, theme.spaceAccent, 15.sp,
            Modifier.graphicsLayer {
                val d = drag.floatValue
                translationX = d - sign(d) * w * 0.55f
                alpha = (kotlin.math.abs(d) / (w * 0.45f)).coerceIn(0f, 1f)
            },
        )
        // The language one swipe away, as a quiet hint in the corner (like the reference keyboard).
        Label(
            other, theme.spaceAccent.copy(alpha = 0.75f), 10.sp,
            Modifier.align(Alignment.TopEnd).padding(top = 1.dp, end = 8.dp).graphicsLayer {
                alpha = 1f - (kotlin.math.abs(drag.floatValue) / (w * 0.3f)).coerceIn(0f, 1f)
            },
        )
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

/** Noto Sans Ethiopic, bundled so fidel look the same on every phone instead of depending on the system fallback. */
private val EthiopicFont = FontFamily(
    Font(R.font.noto_sans_ethiopic_regular, FontWeight.Normal),
    Font(R.font.noto_sans_ethiopic_medium, FontWeight.Medium),
)

private fun hasEthiopic(s: String): Boolean {
    for (c in s) if (c.code in 0x1200..0x139F) return true
    return false
}

@Composable
internal fun Label(
    text: String, color: Color, size: TextUnit, modifier: Modifier = Modifier, maxLines: Int = 1,
    weight: FontWeight = FontWeight.Normal, overflow: TextOverflow = TextOverflow.Clip,
) {
    val over = LocalKeyFont.current // an Amharic font picked in the "F" panel replaces the key font
    val family = remember(text, over) { if (hasEthiopic(text)) (over ?: EthiopicFont) else null }
    // With an English style on (𝗕𝗼𝗹𝗱 ...) the letter keys show that style too
    val st = LocalEnglishStyle.current
    val shown = if (st != 0 && text.length == 1 && (text[0] in 'a'..'z' || text[0] in 'A'..'Z')) app.fidelkeys.core.TextStyles.apply(st, text) else text
    BasicText(
        shown,
        modifier,
        style = TextStyle(color = color, fontSize = size, fontWeight = weight, textAlign = TextAlign.Center, fontFamily = family),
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

/**
 * Tap = space.
 *  - SWITCH_LANGUAGE (default): swipe sideways to change language; the caption follows the finger via [onDrag]. Press and
 *    hold first, then drag, to move the cursor instead.
 *  - CURSOR: drag always scrubs the cursor.
 * Where the bar has no caption (symbols, emoji) [canSwitch] is false and a drag simply moves the cursor.
 */
private suspend fun PointerInputScope.spaceGesture(
    pressed: MutableState<Boolean>,
    cb: () -> KeyboardCallbacks,
    mode: () -> SpaceMode,
    onDrag: (Float) -> Unit,
    canSwitch: () -> Boolean,
) {
    val stepPx = 14.dp.toPx()
    val switchPx = 44.dp.toPx()
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        pressed.value = true
        cb().onKeyFeedback()
        val swipeSwitches = mode() == SpaceMode.SWITCH_LANGUAGE && canSwitch()
        var scrub = !swipeSwitches
        var acc = 0f
        var total = 0f
        var dragged = false
        while (true) {
            val ev = awaitPointerEvent()
            val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
            if (!ch.pressed) break
            val dx = ch.position.x - ch.previousPosition.x
            total += dx
            if (!dragged && abs(total) > viewConfiguration.touchSlop) {
                dragged = true
                // Held before moving: this is a cursor scrub, not a language swipe.
                if (swipeSwitches && ch.uptimeMillis - down.uptimeMillis >= viewConfiguration.longPressTimeoutMillis) scrub = true
            }
            if (dragged) {
                ch.consume()
                if (scrub) {
                    acc += dx
                    while (abs(acc) >= stepPx) {
                        val dir = if (acc < 0) -1 else 1
                        cb().onMoveCursor(dir)
                        acc -= dir * stepPx
                    }
                } else {
                    val limit = size.width / 2f
                    onDrag(total.coerceIn(-limit, limit))
                }
            }
        }
        onDrag(0f)
        pressed.value = false
        if (!dragged) cb().onKey(KeyAction.Space)
        else if (!scrub && abs(total) > switchPx) cb().onKey(KeyAction.ToggleLanguage)
    }
}
