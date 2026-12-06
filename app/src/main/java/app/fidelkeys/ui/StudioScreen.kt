package app.fidelkeys.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Button
import androidx.compose.foundation.horizontalScroll
import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.fidelkeys.SettingsStore
import app.fidelkeys.ThemeCodec
import app.fidelkeys.core.*

private fun readText(ctx: Context, uri: Uri) = ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
private fun writeText(ctx: Context, uri: Uri, text: String) { ctx.contentResolver.openOutputStream(uri, "wt")?.bufferedWriter()?.use { it.write(text) } }
private fun toast(ctx: Context, m: String) = Toast.makeText(ctx, m, Toast.LENGTH_SHORT).show()

private fun newTheme() = KeyboardThemeSpec(
    id = "custom_${System.currentTimeMillis()}", name = "My style", category = ThemeCategory.COLOR, brightness = Brightness.DARK,
    background = listOf(0xFF101114, 0xFF1C1F26), key = 0xFF2A2D35, keyFunction = 0xFF1B1D23, keyPressed = 0xFF4A4F5C,
    text = 0xFFF2F2F4, hint = 0xFF9A9CA3, accent = 0xFF3D7BFF, accentText = 0xFFFFFFFF,
    shape = KeyShape.ROUNDED, keyStyle = KeyStyle.FLAT, texture = KeyTexture.NONE, shadow = true,
)

/** Studio: build, edit, import and export your own keyboard styles. */
@Composable
fun StudioScreen() {
    val ctx = LocalContext.current
    val s = SettingsStore.settings
    var editing by remember { mutableStateOf<KeyboardThemeSpec?>(null) }
    var exportList by remember { mutableStateOf<List<KeyboardThemeSpec>>(emptyList()) }

    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val list = ThemeCodec.import(readText(ctx, uri))
            if (list.isEmpty()) toast(ctx, "Not a FidelKeys style file")
            else {
                SettingsStore.update { copy(customThemes = customThemes + list, installedThemes = installedThemes + list.map { it.id }) }
                toast(ctx, "Imported ${list.size} style(s)")
            }
        }
    }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) runCatching { writeText(ctx, uri, ThemeCodec.export(exportList)) }
            .onSuccess { toast(ctx, "Exported") }.onFailure { toast(ctx, "Export failed") }
    }
    fun export(l: List<KeyboardThemeSpec>) {
        exportList = l
        exporter.launch(if (l.size == 1) l[0].name.replace(Regex("[^A-Za-z0-9 _-]"), "") + ".fidelstyle.json" else "fidelkeys_styles.json")
    }

    val e = editing
    if (e != null) {
        StudioEditor(e, onCancel = { editing = null }, onSave = { t ->
            SettingsStore.update {
                val exists = customThemes.any { it.id == t.id }
                copy(
                    customThemes = if (exists) customThemes.map { if (it.id == t.id) t else it } else customThemes + t,
                    installedThemes = installedThemes + t.id, themeId = t.id,
                )
            }
            editing = null
        })
        return
    }

    Column(Modifier.padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Studio", style = MaterialTheme.typography.headlineSmall)
        Text("Design your own keyboard: shapes, colors, textures, shadows and Apple-style glass. Import and export styles to share them.", style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button({ editing = newTheme() }) { Text("New style") }
            OutlinedButton({ importer.launch(arrayOf("application/json", "text/plain", "application/octet-stream", "*/*")) }) { Text("Import") }
            if (s.customThemes.isNotEmpty()) OutlinedButton({ export(s.customThemes) }) { Text("Export all") }
        }
        if (s.customThemes.isEmpty()) Text("No styles yet. Tap New style to start.", style = MaterialTheme.typography.bodyMedium)
        s.customThemes.forEach { t ->
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                MiniKeyboardPreview(t, Modifier.fillMaxWidth(), selected = t.id == s.themeId)
                Text(t.name, style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Button({ SettingsStore.update { copy(themeId = t.id) } }) { Text("Use") }
                    OutlinedButton({ editing = t }) { Text("Edit") }
                    OutlinedButton({ export(listOf(t)) }) { Text("Export") }
                    OutlinedButton({
                        SettingsStore.update {
                            copy(customThemes = customThemes.filter { it.id != t.id }, installedThemes = installedThemes - t.id,
                                themeId = if (themeId == t.id) ThemeCatalog.DEFAULT_ID else themeId)
                        }
                    }) { Text("Delete") }
                }
            }
        }
    }
}

// ------------------------------------------------------------------ editor

@Composable
private fun StudioEditor(initial: KeyboardThemeSpec, onCancel: () -> Unit, onSave: (KeyboardThemeSpec) -> Unit) {
    var t by remember { mutableStateOf(initial) }
    var full by remember { mutableStateOf(false) }
    @Composable fun colorField(label: String, value: Long, optional: Boolean = false, edit: KeyboardThemeSpec.(Long) -> KeyboardThemeSpec) =
        ColorField(label, value, optional, preview = { c -> t.edit(c) }) { t = t.edit(it) }
    Column(Modifier.fillMaxSize()) {
        StudioPreview(t, full, Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp))
        TextButton({ full = !full }, Modifier.align(Alignment.CenterHorizontally)) { Text(if (full) "Show fewer keys" else "View full keyboard") }
        Column(Modifier.weight(1f).padding(horizontal = 16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(t.name, { t = t.copy(name = it.take(40)) }, Modifier.fillMaxWidth(), label = { Text("Name") }, singleLine = true)

            Section("Shape")
            Chips(KeyShape.entries, t.shape) { t = t.copy(shape = it) }
            Text("Corner radius  ${if (t.radius <= 0f) "auto" else "${t.radius.toInt()}dp"}")
            Slider(t.radius, { t = t.copy(radius = it) }, valueRange = 0f..30f)

            Section("Key style")
            Chips(KeyStyle.entries, t.keyStyle) { t = t.copy(keyStyle = it) }
            Section("Texture (dark brightness only)")
            Chips(KeyTexture.entries, t.texture) { t = t.copy(texture = it) }
            Section("Brightness")
            Chips(Brightness.entries, t.brightness) { b ->
                // Switching brightness also swaps the base colors so the preview matches (tweak them afterwards).
                t = when (b) {
                    Brightness.LIGHT -> t.copy(brightness = b, background = listOf(0xFFE9ECF2), key = 0xFFFFFFFF, keyFunction = 0xFFC9CFDA,
                        keyPressed = 0xFFB8C0CE, text = 0xFF1B1D23, hint = 0xFF6B7280, texture = KeyTexture.NONE)
                    Brightness.AMOLED -> t.copy(brightness = b, background = listOf(0xFF000000), key = 0xFF1A1A1C, keyFunction = 0xFF0E0E10,
                        keyPressed = 0xFF3A3A40, text = 0xFFF2F2F4, hint = 0xFF9A9CA3)
                    Brightness.DARK -> t.copy(brightness = b, background = listOf(0xFF101114, 0xFF1C1F26), key = 0xFF2A2D35, keyFunction = 0xFF1B1D23,
                        keyPressed = 0xFF4A4F5C, text = 0xFFF2F2F4, hint = 0xFF9A9CA3)
                }
            }

            Switch2("Shadow under keys", t.shadow) { t = t.copy(shadow = it) }
            Switch2("Apple glass (frosted, translucent keys)", t.glass) { t = t.copy(glass = it) }
            Switch2("Hard stripes background", t.stripes) { t = t.copy(stripes = it) }

            Section("Background (1 color = solid, more = gradient)")
            t.background.forEachIndexed { i, c ->
                colorField("Background ${i + 1}", c) { copy(background = background.toMutableList().also { l -> l[i] = it }) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (t.background.size < 4) OutlinedButton({ t = t.copy(background = t.background + t.background.last()) }) { Text("Add color") }
                if (t.background.size > 1) OutlinedButton({ t = t.copy(background = t.background.dropLast(1)) }) { Text("Remove") }
            }

            Section("Photo background")
            val ctx = androidx.compose.ui.platform.LocalContext.current
            val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
                if (uri != null) importBackground(ctx, uri)?.let { t = t.copy(bgImage = it, bgZoom = 1f, bgPanX = 0f, bgPanY = 0f, bgBlur = 0f, bgOpacity = 1f) }
                    ?: toast(ctx, "Could not open that image")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({ picker.launch("image/*") }) { Text(if (t.bgImage.isEmpty()) "Import image" else "Change image") }
                if (t.bgImage.isNotEmpty()) OutlinedButton({ t = t.copy(bgImage = "") }) { Text("Remove image") }
            }
            if (t.bgImage.isNotEmpty()) {
                Text("Crop: zoom  ${"%.1f".format(t.bgZoom)}x")
                Slider(t.bgZoom, { t = t.copy(bgZoom = it) }, valueRange = 1f..3f)
                Text("Crop: move left / right")
                Slider(t.bgPanX, { t = t.copy(bgPanX = it) }, valueRange = -1f..1f)
                Text("Crop: move up / down")
                Slider(t.bgPanY, { t = t.copy(bgPanY = it) }, valueRange = -1f..1f)
                Text("Blur  ${t.bgBlur.toInt()}")
                Slider(t.bgBlur, { t = t.copy(bgBlur = it) }, valueRange = 0f..25f)
                Text("Opacity  ${(t.bgOpacity * 100).toInt()}%")
                Slider(t.bgOpacity, { t = t.copy(bgOpacity = it) }, valueRange = 0f..1f)
                Text("Tip: turn on \"Apple glass\" so keys stay readable over the photo.", style = MaterialTheme.typography.bodySmall)
            }

            Section("Background texture")
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                BG_TEXTURES.forEachIndexed { i, name ->
                    if (t.bgTexture == i) Button({ t = t.copy(bgTexture = i) }) { Text(name) }
                    else OutlinedButton({ t = t.copy(bgTexture = i) }) { Text(name) }
                }
            }
            if (t.bgTexture != 0) {
                Text("Texture strength  ${(t.bgTextureAlpha * 100).toInt()}%")
                Slider(t.bgTextureAlpha, { t = t.copy(bgTextureAlpha = it) }, valueRange = 0.03f..0.4f)
            }

            Section("Colors")
            colorField("Key", t.key) { copy(key = it) }
            colorField("Function key", t.keyFunction) { copy(keyFunction = it) }
            colorField("Pressed", t.keyPressed) { copy(keyPressed = it) }
            colorField("Text", t.text) { copy(text = it) }
            colorField("Hint", t.hint) { copy(hint = it) }
            colorField("Accent (enter key)", t.accent) { copy(accent = it) }
            colorField("Accent text", t.accentText) { copy(accentText = it) }
            colorField("Key top (3D / gradient, optional)", t.keyTop, optional = true) { copy(keyTop = it) }
            colorField("Key edge (3D lip, optional)", t.keyEdge, optional = true) { copy(keyEdge = it) }
            colorField("Border (outline / stitched, optional)", t.border, optional = true) { copy(border = it) }
            Spacer(Modifier.height(8.dp))
        }
        Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onCancel, Modifier.weight(1f)) { Text("Cancel") }
            Button({ onSave(t.copy(name = t.name.ifBlank { "My style" })) }, Modifier.weight(1f)) { Text("Save & use") }
        }
    }
}

@Composable private fun Section(text: String) = Text(text, style = MaterialTheme.typography.titleSmall)

@Composable
private fun <E : Enum<E>> Chips(all: List<E>, sel: E, onPick: (E) -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(all) { e -> FilterChip(selected = e == sel, onClick = { onPick(e) }, label = { Text(e.name.lowercase().replaceFirstChar { it.uppercase() }) }) }
    }
}

@Composable
private fun Switch2(label: String, v: Boolean, on: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f)); Switch(v, on)
    }
}

private fun toHex(v: Long) = "%06X".format(v and 0xFFFFFFL)

@Composable
private fun ColorField(label: String, value: Long, optional: Boolean = false, preview: (Long) -> KeyboardThemeSpec, onChange: (Long) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val auto = value == 0L
    Row(
        Modifier.fillMaxWidth().clickable { open = true }.padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(if (auto) Color.Transparent else Color(value or 0xFF000000L))
            .border(1.5.dp, Color.Gray, RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) { if (auto) Text("A") }
        Text(label, Modifier.weight(1f))
        Text(if (auto) "Auto" else "Change", style = MaterialTheme.typography.labelMedium)
    }
    if (open) ColorPickerDialog(label, if (auto) 0xFF808080L else value, optional, preview, { open = false }) {
        if (it != 0L) SettingsStore.addRecentColor(it)
        onChange(it); open = false
    }
}

private val SWATCHES = listOf(
    0xFF000000, 0xFF1C1C1E, 0xFF3A3A3C, 0xFF8E8E93, 0xFFFFFFFF, 0xFFFF3B30, 0xFFFF9500, 0xFFFFCC00,
    0xFF34C759, 0xFF00C7BE, 0xFF0A84FF, 0xFF5E5CE6, 0xFFAF52DE, 0xFFFF2D55, 0xFFA2845E, 0xFF30D158,
)

@Composable
private fun ColorPickerDialog(title: String, start: Long, optional: Boolean, preview: (Long) -> KeyboardThemeSpec, onDismiss: () -> Unit, onPick: (Long) -> Unit) {
    val hsv = remember { FloatArray(3).also { android.graphics.Color.colorToHSV((start or 0xFF000000L).toInt(), it) } }
    var hue by remember { mutableStateOf(hsv[0]) }
    var sat by remember { mutableStateOf(hsv[1]) }
    var v by remember { mutableStateOf(hsv[2]) }
    val current = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, sat, v)))
    fun setFrom(c: Long) {
        val a = FloatArray(3); android.graphics.Color.colorToHSV(c.toInt(), a); hue = a[0]; sat = a[1]; v = a[2]
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // Live preview: the keyboard updates while you drag, using the color currently picked.
                StudioPreview(preview(current.toArgb().toLong() and 0xFFFFFFFFL), false, Modifier.fillMaxWidth())
                var box by remember { mutableStateOf(IntSize(1, 1)) }
                fun satVal(p: Offset) { sat = (p.x / box.width).coerceIn(0f, 1f); v = 1f - (p.y / box.height).coerceIn(0f, 1f) }
                Box(
                    Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(12.dp)).onSizeChanged { box = it }
                        .background(Brush.horizontalGradient(listOf(Color.White, Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, 1f, 1f))))))
                        .pointerInput(Unit) { detectTapGestures { satVal(it) } }
                        .pointerInput(Unit) { detectDragGestures(onDragStart = { satVal(it) }) { c, _ -> satVal(c.position) } },
                ) {
                    Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black))))
                    Canvas(Modifier.matchParentSize()) {
                        val c = Offset(sat * size.width, (1f - v) * size.height)
                        drawCircle(Color.White, 11.dp.toPx(), c, style = Stroke(3.dp.toPx()))
                        drawCircle(Color.Black, 12.dp.toPx(), c, style = Stroke(1.dp.toPx()))
                    }
                }
                var hb by remember { mutableStateOf(IntSize(1, 1)) }
                fun hueAt(x: Float) { hue = (x / hb.width).coerceIn(0f, 1f) * 359.9f }
                val rainbow = remember { (0..6).map { Color(android.graphics.Color.HSVToColor(floatArrayOf(it * 60f, 1f, 1f))) } }
                Box(
                    Modifier.fillMaxWidth().height(28.dp).clip(RoundedCornerShape(14.dp)).onSizeChanged { hb = it }
                        .background(Brush.horizontalGradient(rainbow))
                        .pointerInput(Unit) { detectTapGestures { hueAt(it.x) } }
                        .pointerInput(Unit) { detectDragGestures(onDragStart = { hueAt(it.x) }) { c, _ -> hueAt(c.position.x) } },
                ) {
                    Canvas(Modifier.matchParentSize()) {
                        val x = hue / 359.9f * size.width
                        drawCircle(Color.White, 12.dp.toPx(), Offset(x, size.height / 2), style = Stroke(3.dp.toPx()))
                    }
                }
                var gb by remember { mutableStateOf(IntSize(1, 1)) }
                fun grayAt(x: Float) { sat = 0f; v = (x / gb.width).coerceIn(0f, 1f) }
                Text("Black / gray / white", style = MaterialTheme.typography.labelMedium)
                Box(
                    Modifier.fillMaxWidth().height(28.dp).clip(RoundedCornerShape(14.dp)).onSizeChanged { gb = it }
                        .background(Brush.horizontalGradient(listOf(Color.Black, Color.White)))
                        .border(1.dp, Color.Gray, RoundedCornerShape(14.dp))
                        .pointerInput(Unit) { detectTapGestures { grayAt(it.x) } }
                        .pointerInput(Unit) { detectDragGestures(onDragStart = { grayAt(it.x) }) { c, _ -> grayAt(c.position.x) } },
                ) {
                    Canvas(Modifier.matchParentSize()) {
                        if (sat == 0f) drawCircle(Color(0xFFFF3B30), 12.dp.toPx(), Offset(v * size.width, size.height / 2), style = Stroke(3.dp.toPx()))
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SWATCHES.take(8).forEach { c -> Box(Modifier.weight(1f).aspectRatio(1f).clip(CircleShape).background(Color(c)).border(1.dp, Color.Gray, CircleShape).clickable { setFrom(c) }) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SWATCHES.drop(8).forEach { c -> Box(Modifier.weight(1f).aspectRatio(1f).clip(CircleShape).background(Color(c)).border(1.dp, Color.Gray, CircleShape).clickable { setFrom(c) }) }
                }
                val recent = SettingsStore.recentColors
                if (recent.isNotEmpty()) {
                    Text("Recent", style = MaterialTheme.typography.labelMedium)
                    recent.chunked(8).forEach { rowColors ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            rowColors.forEach { c -> Box(Modifier.weight(1f).aspectRatio(1f).clip(CircleShape).background(Color(c)).border(1.dp, Color.Gray, CircleShape).clickable { setFrom(c) }) }
                            repeat(8 - rowColors.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.size(36.dp).clip(RoundedCornerShape(8.dp)).background(current).border(1.dp, Color.Gray, RoundedCornerShape(8.dp)))
                    Text("#" + toHex(current.toArgb().toLong()), style = MaterialTheme.typography.labelLarge)
                }
            }
        },
        confirmButton = { TextButton({ onPick(current.toArgb().toLong() and 0xFFFFFFFFL) }) { Text("Done") } },
        dismissButton = {
            Row {
                if (optional) TextButton({ onPick(0L) }) { Text("Auto") }
                TextButton(onDismiss) { Text("Cancel") }
            }
        },
    )
}

/** Large, readable preview: a few keys at near-real size, or the whole keyboard on request. */
@Composable
private fun StudioPreview(spec: KeyboardThemeSpec, full: Boolean, modifier: Modifier = Modifier) {
    val theme = remember(spec) { ResolvedTheme(spec) }
    val rows = if (full) listOf("ሀ ለ ሐ መ ሠ ረ ሰ ሸ ቀ በ", "ተ ቸ የ ነ ኘ አ ከ ኸ ወ ዘ", "ደ ጀ ገ ጠ ጨ ጰ ጸ ፈ ፐ") else listOf("ሀ ለ ሐ መ ሠ ረ", "ሰ ሸ ቀ በ ተ ቸ")
    val keyH = if (full) 38.dp else 52.dp
    val sc = if (full) 0.8f else 1f
    fun Modifier.key(fill: Color, tint: Int = -1) = this.height(keyH).drawBehind { with(theme) { drawKey(fill, 0f, tint, sc) } }
    Box(modifier.clip(RoundedCornerShape(14.dp)).themeBackground(theme).padding(8.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            rows.forEachIndexed { r, row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    row.split(" ").forEachIndexed { i, g ->
                        Box(Modifier.weight(1f).key(theme.key, i + r * 2), contentAlignment = Alignment.Center) { Label(g, theme.keyText, if (full) 14.sp else 20.sp) }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(Modifier.weight(1.3f).key(theme.keyFunction), contentAlignment = Alignment.Center) { Label("⌫", theme.functionText, 16.sp) }
                Box(Modifier.weight(4f).key(theme.key), contentAlignment = Alignment.Center) { Label("አማ · EN", theme.spaceText, 13.sp) }
                Box(Modifier.weight(1.3f).key(theme.accent), contentAlignment = Alignment.Center) { Label("↵", theme.accentText, 18.sp) }
            }
        }
    }
}
