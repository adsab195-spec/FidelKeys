package app.fidelkeys.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.key
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.fidelkeys.EmojiSupport
import app.fidelkeys.core.KeyAction
import app.fidelkeys.core.KeyboardState
import app.fidelkeys.core.Layer

private fun e(s: String): List<String> = s.trim().split(Regex("\\s+")).distinct()

private val EMOJI_TABS: List<Pair<String, List<String>>> = listOf(
    "😀" to e("""😀 😃 😄 😁 😆 😅 😂 🤣 🥲 ☺️ 😊 😇 🙂 🙃 😉 😌 😍 🥰 😘 😗 😙 😚 😋 😛 😝 😜 🤪 🤨 🧐 🤓 😎 🥸 🤩 🥳
        😏 😒 😞 😔 😟 😕 🙁 ☹️ 😣 😖 😫 😩 🥺 😢 😭 😤 😠 😡 🤬 🤯 😳 🥵 🥶 😱 😨 😰 😥 😓 🤗 🤔 🤭 🤫 🤥 😶 😐 😑
        😬 🙄 😯 😦 😧 😮 😲 🥱 😴 🤤 😪 😵 🤐 🥴 🤢 🤮 🤧 😷 🤒 🤕 🤑 🤠 😈 👿 👹 👺 🤡 💩 👻 💀 ☠️ 👽 🤖 🎃 😺 😸 😹 😻 😼 😽 🙀 😿 😾"""),
    "👍" to e("""👍 👎 👊 ✊ 🤛 🤜 👏 🙌 👐 🤲 🤝 🙏 ✍️ 💅 🤳 💪 🦾 👋 🤚 🖐️ ✋ 🖖 👌 🤌 🤏 ✌️ 🤞 🤟 🤘 🤙 👈 👉 👆 🖕 👇 ☝️ 🫶
        👀 👁️ 👅 👄 🧠 🦷 🦴 👂 👃 👣 👶 👦 👧 🧑 👨 👩 🧓 👴 👵 🙋 🙆 🙅 🙎 🙍 🤦 🤷 💁 🙇 🧎 🏃 💃 🕺 👯 🧘 🛌 👨‍👩‍👧‍👦 👫 👬 👭 💏 💑"""),
    "❤️" to e("""❤️ 🧡 💛 💚 💙 💜 🖤 🤍 🤎 💔 ❣️ 💕 💞 💓 💗 💖 💘 💝 💟 ♥️ 💯 ✨ ⭐ 🌟 💫 ⚡ 🔥 💥 💢 💦 💤 🎉 🎊 ✅ ❌ ❓ ❗ ‼️ ⁉️
        ⭕ 🚫 ♻️ ⚠️ ➕ ➖ ✔️ ☑️ 🔴 🟠 🟡 🟢 🔵 🟣 ⚫ ⚪ 🔶 🔷 🔔 🔕 💬 💭 🗯️ 🆗 🆕 🆒 🔝 ➡️ ⬅️ ⬆️ ⬇️ ↔️ 🔄 🔁 ▶️ ⏸️ ⏹️ ⏩ ⏪"""),
    "🐶" to e("""🐶 🐱 🐭 🐹 🐰 🦊 🐻 🐼 🐨 🐯 🦁 🐮 🐷 🐸 🐵 🙈 🙉 🙊 🐔 🐧 🐦 🐤 🦆 🦅 🦉 🦇 🐺 🐗 🐴 🦄 🐝 🐛 🦋 🐌 🐞 🐜 🐢 🐍 🦎
        🐙 🦑 🦀 🐠 🐟 🐬 🐳 🐋 🦈 🐊 🐅 🐆 🦓 🦍 🐘 🦏 🐪 🐫 🦒 🐃 🐂 🐄 🐎 🐑 🐐 🦌 🐕 🐩 🐈 🐓 🦃 🕊️ 🐇 🐁 🦔 🦘
        🌵 🎄 🌲 🌳 🌴 🌱 🌿 ☘️ 🍀 🍁 🍂 🍃 🌺 🌻 🌹 🥀 🌷 🌼 🌸 💐 🍄 🌾 🌍 🌙 🌞 ⭐ ☁️ ⛅ 🌧️ ⛈️ ❄️ 🌈 ☔ 🌊 🔥"""),
    "🍔" to e("""🍏 🍎 🍐 🍊 🍋 🍌 🍉 🍇 🍓 🍈 🍒 🍑 🥭 🍍 🥥 🥝 🍅 🍆 🥑 🥦 🥬 🥒 🌶️ 🌽 🥕 🧄 🧅 🥔 🍠 🥐 🍞 🥖 🥨 🧀 🥚 🍳
        🥞 🥓 🥩 🍗 🍖 🌭 🍔 🍟 🍕 🥪 🌮 🌯 🥗 🍝 🍜 🍲 🍛 🍣 🍱 🥟 🍤 🍙 🍚 🍘 🍥 🍢 🍡 🍧 🍨 🍦 🥧 🍰 🎂 🧁 🍮 🍭
        🍬 🍫 🍿 🍩 🍪 🥜 🍯 🥛 🍼 ☕ 🍵 🧃 🥤 🍶 🍺 🍻 🥂 🍷 🥃 🍸 🍹 🍾 🧊 🥄 🍴 🍽️"""),
    "⚽" to e("""⚽ 🏀 🏈 ⚾ 🥎 🎾 🏐 🏉 🎱 🏓 🏸 🥅 🏒 🏏 ⛳ 🏹 🎣 🥊 🥋 🎽 ⛸️ 🛹 🛷 ⛷️ 🏂 🏋️ 🤸 🤺 🏇 🧘 🏄 🏊 🚴 🏆 🥇 🥈 🥉
        🏅 🎖️ 🎗️ 🎫 🎟️ 🎪 🎭 🎨 🎬 🎤 🎧 🎼 🎹 🥁 🎷 🎺 🎸 🎻 🎲 ♟️ 🎯 🎳 🎮 🎰 🧩"""),
    "🚗" to e("""🚗 🚕 🚙 🚌 🚎 🏎️ 🚓 🚑 🚒 🚐 🚚 🚛 🚜 🛵 🏍️ 🚲 🛴 🚨 🚔 🚍 🚘 🚖 🚡 🚠 🚟 🚃 🚋 🚞 🚝 🚄 🚅 🚈 🚂 🚆 🚇 🚊 🚉
        ✈️ 🛫 🛬 🛩️ 🚀 🛸 🚁 🛶 ⛵ 🚤 🛥️ 🛳️ ⛴️ 🚢 ⚓ ⛽ 🚧 🚦 🚥 🗺️ 🗿 🗽 🗼 🏰 🏯 🏟️ 🎡 🎢 🎠 ⛲ ⛱️ 🏖️ 🏝️ 🏜️ 🌋
        ⛰️ 🏔️ 🗻 🏕️ ⛺ 🏠 🏡 🏢 🏣 🏥 🏦 🏨 🏪 🏫 🏬 🏭 ⛪ 🕌 🕍 🌍 🌎 🌏"""),
    "💡" to e("""⌚ 📱 📲 💻 ⌨️ 🖥️ 🖨️ 🖱️ 💽 💾 💿 📷 📸 📹 🎥 📞 ☎️ 📺 📻 🎙️ ⏰ ⏳ ⌛ 📡 🔋 🔌 💡 🔦 🕯️ 🧯 💸 💵 💴 💶 💷 💰 💳
        🧾 💎 ⚖️ 🧰 🔧 🔨 ⚒️ 🛠️ ⛏️ 🔩 ⚙️ 🧲 💣 🔪 🛡️ 🔮 🧿 💈 🔭 🔬 🩺 💊 💉 🧬 🦠 🧪 🧹 🧺 🧻 🚽 🚿 🛁 🔑 🗝️ 🚪 🛋️ 🛏️
        🧸 🖼️ 🛍️ 🛒 🎁 🎈 🎀 ✉️ 📩 📦 📫 📮 📝 📁 📂 📅 📆 📈 📉 📊 📋 📌 📍 📎 📏 📐 ✂️ 🗑️ 🔒 🔓 📖 📚 📓 📒 📕 📗 📘 📙
        🔖 🎓 👓 🕶️ 👔 👕 👖 🧣 🧤 🧥 👗 👘 👙 👠 👡 👢 👞 👟 🎩 🧢 👑 💍 💄 🌂 👜 👛 👝 🎒"""),
    "🇪🇹" to e("""🇪🇹 ☕ 🍞 🥘 🍲 🥙 🌶️ 🍻 🎂 🙏 🎊 ⛪ 🏞️ 🦁 🐪 🐎 🏃 🥇 🇺🇸 🇬🇧 🇨🇦 🇩🇪 🇫🇷 🇮🇹 🇪🇸 🇧🇷 🇵🇹 🇳🇱 🇸🇪 🇳🇴 🇨🇭 🇹🇷
        🇸🇦 🇦🇪 🇪🇬 🇰🇪 🇺🇬 🇹🇿 🇸🇴 🇩🇯 🇪🇷 🇸🇩 🇸🇸 🇳🇬 🇬🇭 🇿🇦 🇲🇦 🇮🇳 🇨🇳 🇯🇵 🇰🇷 🇷🇺 🇦🇺 🇲🇽 🇦🇷 🇮🇱 🇵🇸 🇶🇦 🇰🇼 🇯🇴 🇱🇧"""),
)

@Composable
internal fun EmojiPanel(
    state: KeyboardState, theme: ResolvedTheme, keyH: Dp, recents: List<String>, cb: KeyboardCallbacks,
) {
    var tab by remember { mutableIntStateOf(if (recents.isEmpty()) 1 else 0) }
    val drawable = remember(recents.toList()) {
        // Only what this phone's font can draw (never an empty list: if the check removes everything, show it all).
        val all = listOf("🕘" to recents.toList()) + EMOJI_TABS
        all.map { (icon, list) -> icon to list.filter { EmojiSupport.canDraw(it) }.ifEmpty { list } }
    }
    var query by remember { mutableStateOf("") }
    val tabs = drawable
    val aliases = mapOf("ፍቅር" to "heart", "ልብ" to "heart", "እሳት" to "fire", "ደስታ" to "happy", "ሳቅ" to "laugh", "ቡና" to "coffee", "ውሻ" to "dog", "ድመት" to "cat", "መኪና" to "car", "ኢትዮጵያ" to "ethiopia")
    val results = remember(query, drawable) { if (query.isBlank()) emptyList() else cb.searchEmoji(aliases[query.trim()] ?: query.trim()) }
    val artIndex = tabs.size // the last tab is the emoji art tab
    val safeTab = tab.coerceIn(0, artIndex)
    val isArt = safeTab == artIndex && query.isBlank()
    val visible = if (query.isNotBlank()) results else tabs.getOrNull(safeTab)?.second.orEmpty()
    val names = listOf("Recently used", "Smileys & emotion", "People & gestures", "Hearts & symbols", "Animals & nature", "Food & drink", "Activities", "Travel & places", "Objects", "Flags & Ethiopia", "Emoji art")
    var searching by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().height(keyH * 4 + BAR_H * 2).padding(horizontal = 8.dp)) {
        Row(Modifier.fillMaxWidth().height(40.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f).padding(start = 4.dp)) {
                Label(if (query.isNotBlank()) "Search results" else names[safeTab], theme.text, 16.sp)
            }
            Box(Modifier.background(theme.key.copy(alpha = .7f), RoundedCornerShape(20.dp))
                .clickable { searching = !searching; if (!searching) query = "" }
                .padding(horizontal = 14.dp, vertical = 7.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    EmojiCategoryIcon(if (searching) 12 else 11, theme.text)
                    Label(if (searching) "Close" else "Search", theme.text, 12.sp)
                }
            }
            PanelButton("", theme, Modifier.weight(.30f), Glyph.BACKSPACE) { cb.onKey(KeyAction.Backspace) }
        }
        if (searching) PanelSearch(query, { query = it }, "Find an emoji", theme)
        if (isArt) {
            EmojiArtList(theme, Modifier.fillMaxWidth().weight(1f), cb)
        } else if (visible.isEmpty()) {
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                Label(if (query.isNotBlank()) "No matching emojis" else "Your recent emojis appear here", theme.hint, 13.sp)
            }
        } else key(safeTab) {
            LazyVerticalGrid(columns = GridCells.Adaptive(42.dp), contentPadding = PaddingValues(vertical = 4.dp),
                modifier = Modifier.fillMaxWidth().weight(1f).pointerInput(safeTab, query) {
                    var dx = 0f
                    detectHorizontalDragGestures(onDragStart = { dx = 0f }, onDragEnd = {
                        if (query.isBlank()) {
                            if (dx < -90f) tab = (safeTab + 1).coerceAtMost(artIndex)
                            else if (dx > 90f) tab = (safeTab - 1).coerceAtLeast(0)
                        }
                    }) { _, d -> dx += d }
                }) {
                items(visible) { emoji ->
                    Box(Modifier.height(43.dp).padding(2.dp).clip(RoundedCornerShape(12.dp))
                        .clickable { cb.onEmoji(emoji) }, contentAlignment = Alignment.Center) {
                        Label(emoji, theme.text, 27.sp)
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().height(1.dp).background(theme.hint.copy(alpha = .16f))) {}
        Row(Modifier.fillMaxWidth().height(40.dp), verticalAlignment = Alignment.CenterVertically) {
            PanelButton(if (state.letterLayer == Layer.AMHARIC) "ሀለ" else "ABC", theme, Modifier.weight(1.65f)) {
                cb.onKey(KeyAction.BackToLetters)
            }
            names.forEachIndexed { i, name ->
                val active = i == safeTab && query.isBlank()
                val highlight by animateFloatAsState(if (active) .20f else 0f, tween(150), label = "category")
                Box(Modifier.weight(1f).fillMaxSize().padding(horizontal = 1.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(10.dp)).background(theme.accent.copy(alpha = highlight))
                    .semantics { contentDescription = name; this.selected = active }
                    .clickable { tab = i; query = ""; searching = false }, contentAlignment = Alignment.Center) {
                    EmojiCategoryIcon(i, if (active) theme.accent else theme.hint)
                }
            }
        }
    }
}

@Composable
internal fun ClipboardPanel(
    state: KeyboardState, theme: ResolvedTheme, keyH: Dp, clips: List<String>, cb: KeyboardCallbacks,
) {
    var query by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf(false) }
    var trigger by remember { mutableStateOf("") }
    var expansion by remember { mutableStateOf("") }
    val visible = clips.filter { it.contains(query, ignoreCase = true) }.sortedByDescending { cb.isPinned(it) }
    Row(Modifier.fillMaxWidth().height(BAR_H), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f).padding(start = 10.dp)) { Label("Clipboard", theme.text, 15.sp) }
        Box(Modifier.clickable { editing = !editing }.padding(8.dp)) { Label("Shortcuts", theme.accent, 13.sp) }
        Box(Modifier.clickable { cb.onClearClips() }.padding(horizontal = 12.dp, vertical = 6.dp)) {
            Label("Clear all", theme.hint, 14.sp)
        }
    }
    Box(Modifier.fillMaxWidth().height(keyH * 3 + BAR_H)) {
        if (editing) {
            LazyColumn(Modifier.fillMaxSize()) {
                item { PanelSearch(trigger, { trigger = it }, "Shortcut (e.g. addr)", theme) }
                item { PanelSearch(expansion, { expansion = it }, "Expanded text", theme) }
                item { Box(Modifier.clickable { cb.onShortcut(trigger.trim(), expansion); trigger = ""; expansion = "" }.padding(10.dp)) { Label("Save shortcut", theme.accent, 14.sp) } }
                items(cb.shortcuts().entries.toList()) { entry ->
                    Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f).clickable { trigger = entry.key; expansion = entry.value }) { Label(entry.key + " → " + entry.value.take(40), theme.text, 13.sp) }
                        Box(Modifier.clickable { cb.onShortcut(entry.key, "") }.padding(8.dp)) { Label("Delete", theme.hint, 12.sp) }
                    }
                }
            }
        } else Column {
        PanelSearch(query, { query = it }, "Search clipboard", theme)
        if (visible.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Label("Copied text will appear here", theme.hint, 15.sp)
            }
        } else {
            LazyColumn(Modifier.fillMaxSize()) {
                items(visible, key = { it }) { c ->
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 2.dp, horizontal = 2.dp)
                            .background(theme.key, RoundedCornerShape(16.dp))
                            .clickable { cb.onText(c) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.weight(1f).padding(horizontal = 12.dp, vertical = 10.dp)) {
                            androidx.compose.foundation.text.BasicText(
                                c.take(160),
                                style = androidx.compose.ui.text.TextStyle(color = theme.text, fontSize = 15.sp),
                                maxLines = 2,
                            )
                        }
                        Box(Modifier.clickable { cb.onPin(c) }.padding(8.dp)) { Label(if (cb.isPinned(c)) "★" else "☆", theme.accent, 20.sp) }
                        Box(Modifier.clickable { cb.onDeleteClip(c) }.padding(12.dp)) { GlyphIcon(Glyph.CLOSE, theme.hint, size = 18.dp) }
                    }
                }
            }
        }
    }
    }
    PanelBottomBar(state, theme, keyH, cb, title = "") {}
}

@Composable
private fun PanelBottomBar(
    state: KeyboardState, theme: ResolvedTheme, keyH: Dp, cb: KeyboardCallbacks, title: String,
    onBackspace: (() -> Unit)?,
) {
    Row(Modifier.fillMaxWidth().height(keyH)) {
        PanelButton(if (state.letterLayer == Layer.AMHARIC) "ሀለ" else "ABC", theme, Modifier.weight(1.5f)) {
            cb.onKey(KeyAction.BackToLetters)
        }
        PanelButton("?12", theme, Modifier.weight(1.5f)) { cb.onKey(KeyAction.ToLayer(Layer.SYMBOLS)) }
        Box(Modifier.weight(4f))
        if (onBackspace != null) PanelButton("", theme, Modifier.weight(1.5f), Glyph.BACKSPACE) { onBackspace() }
    }
}

@Composable
private fun PanelButton(label: String, theme: ResolvedTheme, modifier: Modifier, glyph: Glyph? = null, onTap: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val press by animateFloatAsState(if (pressed) 1f else 0f, tween(if (pressed) 40 else 160), label = "panelKeyPress")
    Box(
        modifier.fillMaxSize().padding(2.5.dp, 3.5.dp)
            .drawBehind { with(theme) { drawKey(theme.keyFunction, press) } }
            .clickable(interactionSource = interaction, indication = null, onClick = onTap),
        contentAlignment = Alignment.Center,
    ) { if (glyph != null) GlyphIcon(glyph, theme.text, size = 24.dp) else Label(label, theme.text, 16.sp) }
}

/** The "art" tab: category chips on top, then big tappable cards; a tap types the whole art (line breaks included). */
@Composable
private fun EmojiArtList(theme: ResolvedTheme, modifier: Modifier, cb: KeyboardCallbacks) {
    var cat by remember { mutableIntStateOf(0) }
    val current = EMOJI_ARTS[cat.coerceIn(0, EMOJI_ARTS.lastIndex)]
    Column(modifier) {
        LazyRow(Modifier.fillMaxWidth().height(40.dp), verticalAlignment = Alignment.CenterVertically) {
            items(EMOJI_ARTS.size) { i ->
                val c = EMOJI_ARTS[i]
                Box(
                    Modifier.padding(horizontal = 3.dp, vertical = 4.dp)
                        .background(if (i == cat) theme.accent.copy(alpha = 0.25f) else theme.key, RoundedCornerShape(50))
                        .clickable { cat = i }
                        .padding(horizontal = 12.dp, vertical = 5.dp),
                    contentAlignment = Alignment.Center,
                ) { Label(c.icon + " " + c.name, theme.text, 14.sp) }
            }
        }
        LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
            items(current.arts, key = { current.name + it.text }) { art ->
                Box(
                    Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 3.dp)
                        .background(theme.key.copy(alpha = 0.65f), RoundedCornerShape(18.dp))
                        .border(1.dp, theme.hint.copy(alpha = 0.16f), RoundedCornerShape(18.dp))
                        .clickable { cb.onText(art.text) }
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) { Label(art.text, theme.text, 17.sp, maxLines = 12) }
            }
        }
    }
}

@Composable
private fun PanelSearch(value: String, change: (String) -> Unit, hint: String, theme: ResolvedTheme) {
    var open by remember { mutableStateOf(false) }
    var am by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(3.dp).background(theme.key, RoundedCornerShape(10.dp)), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f).clickable { open = !open }.padding(8.dp)) { Label(value.ifEmpty { hint }, theme.text, 13.sp) }
            Box(Modifier.clickable { change("") }.padding(8.dp)) { Label("×", theme.hint, 16.sp) }
        }
        if (open) {
            LazyRow { items((if (am) "ሀሁሂሃሄህሆለሉሊላሌልሎሐሰሸቀበተቸነኘአኡኢኣኤእኦከኸወዘዠየደጀገጠጨጸፈፐፍቅርሳቃቡናድመትኪዎያጵ" else "abcdefghijklmnopqrstuvwxyz0123456789@._-!").map { it.toString() }.distinct()) { c ->
                Box(Modifier.clickable { change(value + c) }.padding(8.dp)) { Label(c, theme.text, 17.sp) }
            } }
            Row { listOf("EN/አማ", "Space", "⌫", "Done").forEach { action -> Box(Modifier.weight(1f).clickable { when(action) { "EN/አማ" -> am = !am; "Space" -> change(value + " "); "⌫" -> change(value.dropLast(1)); else -> open = false } }.padding(5.dp)) { Label(action, theme.accent, 12.sp) } } }
        }
    }
}
