package app.fidelkeys.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.grid.GridItemSpan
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
import app.fidelkeys.Engine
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
    var tab by remember { mutableIntStateOf(0) }
    val drawable = remember(recents.toList()) {
        // Only what this phone's font can draw (never an empty list: if the check removes everything, show it all).
        val all = if (recents.isEmpty()) EMOJI_TABS else listOf("🕘" to recents.toList()) + EMOJI_TABS
        all.map { (icon, list) -> icon to list.filter { EmojiSupport.canDraw(it) }.ifEmpty { list } }
    }
    val tabs = drawable
    val kaoIndex = tabs.size     // text faces (kaomoji)
    val artIndex = tabs.size + 1 // the last tab is the emoji art tab
    val safeTab = tab.coerceIn(0, artIndex)
    val isKao = safeTab == kaoIndex
    val isArt = safeTab == artIndex
    Row(Modifier.fillMaxWidth().height(BAR_H)) {
        (tabs.map { it.first } + "ツ" + "🎨").forEachIndexed { i, icon ->
            Box(
                Modifier.weight(1f).fillMaxSize()
                    .background(if (i == safeTab) theme.keyFunction else androidx.compose.ui.graphics.Color.Transparent, RoundedCornerShape(50))
                    .clickable { tab = i },
                contentAlignment = Alignment.Center,
            ) { Label(icon, theme.text, 18.sp) }
        }
    }
    if (isArt) {
        EmojiArtList(theme, Modifier.fillMaxWidth().height(keyH * 3 + BAR_H), cb)
    } else if (isKao) {
        KaomojiList(theme, Modifier.fillMaxWidth().height(keyH * 3 + BAR_H), cb)
    } else LazyVerticalGrid(
        columns = GridCells.Adaptive(42.dp),
        modifier = Modifier.fillMaxWidth().height(keyH * 3 + BAR_H).pointerInput(tabs.size, safeTab) {
            // Swipe left / right to change category.
            var dx = 0f
            detectHorizontalDragGestures(onDragStart = { dx = 0f }, onDragEnd = {
                if (dx < -90f) tab = (safeTab + 1).coerceAtMost(artIndex)
                else if (dx > 90f) tab = (safeTab - 1).coerceAtLeast(0)
            }) { _, d -> dx += d }
        },
    ) {
        items(tabs[safeTab].second) { e ->
            Box(Modifier.height(46.dp).clickable { cb.onEmoji(e) }, contentAlignment = Alignment.Center) {
                Label(e, theme.text, 25.sp)
            }
        }
    }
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

/** Rough on-screen width of a text face: wide (CJK / full-width) characters count double. */
private fun faceWidth(s: String): Int {
    var w = 0
    for (c in s) w += if (c.code >= 0x2E80 || c.code in 0xFF00..0xFFEF) 2 else 1
    return w
}

/** The kaomoji tab: category chips on top, then a grid of text faces; a tap types the face. Long ones take a whole row. */
@Composable
private fun KaomojiList(theme: ResolvedTheme, modifier: Modifier, cb: KeyboardCallbacks) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val index = remember { Engine.kaomojiIndex(ctx) }
    if (index == null || index.categories.isEmpty()) {
        Box(modifier, contentAlignment = Alignment.Center) { Label("Kaomoji are not available", theme.hint, 15.sp) }
        return
    }
    var cat by remember { mutableIntStateOf(0) }
    val cats = index.categories
    val current = cats[cat.coerceIn(0, cats.lastIndex)]
    // Only faces this phone can draw (never an empty list: if the check removes everything, show it all).
    val faces = remember(current) { index.inCategory(current).let { all -> all.filter { EmojiSupport.canDrawText(it) }.ifEmpty { all } } }
    Column(modifier) {
        LazyRow(Modifier.fillMaxWidth().height(40.dp), verticalAlignment = Alignment.CenterVertically) {
            items(cats.size) { i ->
                Box(
                    Modifier.padding(horizontal = 3.dp, vertical = 4.dp)
                        .background(if (i == cat) theme.keyFunction else theme.key, RoundedCornerShape(50))
                        .clickable { cat = i }
                        .padding(horizontal = 12.dp, vertical = 5.dp),
                    contentAlignment = Alignment.Center,
                ) { Label(cats[i], theme.text, 14.sp) }
            }
        }
        LazyVerticalGrid(columns = GridCells.Fixed(2), modifier = Modifier.fillMaxWidth().weight(1f)) {
            items(faces, key = { it }, span = { k -> GridItemSpan(if (faceWidth(k) > 14) maxLineSpan else 1) }) { k ->
                Box(
                    Modifier.padding(horizontal = 3.dp, vertical = 3.dp).fillMaxWidth()
                        .background(theme.key, RoundedCornerShape(14.dp))
                        .clickable { cb.onText(k) }
                        .padding(horizontal = 6.dp, vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) { Label(k, theme.text, 17.sp) }
            }
        }
    }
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
                        .background(if (i == cat) theme.keyFunction else theme.key, RoundedCornerShape(50))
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
                        .background(theme.key, RoundedCornerShape(16.dp))
                        .clickable { cb.onText(art.text) }
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) { Label(art.text, theme.text, 17.sp, maxLines = 12) }
            }
        }
    }
}
