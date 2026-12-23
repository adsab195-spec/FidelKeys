package app.fidelkeys.ui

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
    val tabs = drawable
    val artIndex = tabs.size // the last tab is the emoji art tab
    val safeTab = tab.coerceIn(0, artIndex)
    val isArt = safeTab == artIndex
    val names = listOf("Recently used", "Smileys & emotion", "People & gestures", "Hearts & symbols", "Animals & nature", "Food & drink", "Activities", "Travel & places", "Objects", "Flags & Ethiopia", "Emoji art")
    Row(Modifier.fillMaxWidth().height(BAR_H).padding(horizontal = 6.dp, vertical = 3.dp)
        .background(theme.key.copy(alpha = 0.65f), RoundedCornerShape(14.dp)),
        verticalAlignment = Alignment.CenterVertically) {
        (tabs.map { it.first } + "🎨").forEachIndexed { i, icon ->
            Box(Modifier.weight(1f).fillMaxSize().padding(2.dp)
                .background(if (i == safeTab) theme.accent.copy(alpha = 0.22f) else androidx.compose.ui.graphics.Color.Transparent, RoundedCornerShape(10.dp))
                .then(if (i == safeTab) Modifier.border(1.dp, theme.accent.copy(alpha = 0.65f), RoundedCornerShape(10.dp)) else Modifier)
                .clickable { tab = i }, contentAlignment = Alignment.Center) {
                Label(icon, theme.text, 17.sp)
            }
        }
    }
    Column(Modifier.fillMaxWidth().height(keyH * 3 + BAR_H).padding(horizontal = 6.dp)) {
        Row(Modifier.fillMaxWidth().height(26.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { Label(names[safeTab], theme.text, 13.sp) }
            if (!isArt) Label("${tabs[safeTab].second.size}", theme.hint, 11.sp)
        }
    if (isArt) {
        EmojiArtList(theme, Modifier.fillMaxWidth().weight(1f), cb)
    } else if (tabs[safeTab].second.isEmpty()) {
        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) { Label("Your recent emojis appear here", theme.hint, 13.sp) }
    } else key(safeTab) { LazyVerticalGrid(
        columns = GridCells.Adaptive(43.dp),
        contentPadding = PaddingValues(4.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
        modifier = Modifier.fillMaxWidth().weight(1f).pointerInput(tabs.size, safeTab) {
            // Swipe left / right to change category.
            var dx = 0f
            detectHorizontalDragGestures(onDragStart = { dx = 0f }, onDragEnd = {
                if (dx < -90f) tab = (safeTab + 1).coerceAtMost(artIndex)
                else if (dx > 90f) tab = (safeTab - 1).coerceAtLeast(0)
            }) { _, d -> dx += d }
        },
    ) {
        items(tabs[safeTab].second) { e ->
            Box(Modifier.height(43.dp).background(theme.key.copy(alpha = 0.38f), RoundedCornerShape(12.dp)).clickable { cb.onEmoji(e) }, contentAlignment = Alignment.Center) {
                Label(e, theme.text, 25.sp)
            }
        }
    }
    } }
    PanelBottomBar(state, theme, keyH, cb, title = "") { cb.onKey(KeyAction.Backspace) }
}

@Composable
internal fun ClipboardPanel(
    state: KeyboardState, theme: ResolvedTheme, keyH: Dp, clips: List<String>, cb: KeyboardCallbacks,
) {
    Row(Modifier.fillMaxWidth().height(BAR_H), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f).padding(start = 10.dp)) { Label("Clipboard", theme.text, 15.sp) }
        Box(Modifier.clickable { cb.onClearClips() }.padding(horizontal = 12.dp, vertical = 6.dp)) {
            Label("Clear all", theme.hint, 14.sp)
        }
    }
    Box(Modifier.fillMaxWidth().height(keyH * 3 + BAR_H)) {
        if (clips.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Label("Copied text will appear here", theme.hint, 15.sp)
            }
        } else {
            LazyColumn(Modifier.fillMaxSize()) {
                items(clips, key = { it }) { c ->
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
                        Box(Modifier.clickable { cb.onDeleteClip(c) }.padding(12.dp)) { GlyphIcon(Glyph.CLOSE, theme.hint, size = 18.dp) }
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
    Box(
        modifier.fillMaxSize().padding(2.5.dp, 3.5.dp)
            .background(theme.keyFunction, RoundedCornerShape(14.dp))
            .clickable { onTap() },
        contentAlignment = Alignment.Center,
    ) { if (glyph != null) GlyphIcon(glyph, theme.text, size = 24.dp) else Label(label, theme.text, 15.sp) }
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
