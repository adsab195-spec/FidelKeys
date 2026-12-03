package app.fidelkeys.ui

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
    Column(Modifier.fillMaxSize()) {
        MiniKeyboardPreview(t, Modifier.fillMaxWidth().padding(12.dp))
        Column(Modifier.weight(1f).padding(horizontal = 16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(t.name, { t = t.copy(name = it.take(40)) }, Modifier.fillMaxWidth(), label = { Text("Name") }, singleLine = true)

            Section("Shape")
            Chips(KeyShape.entries, t.shape) { t = t.copy(shape = it) }
            Text("Corner radius  ${if (t.radius <= 0f) "auto" else "${t.radius.toInt()}dp"}")
            Slider(t.radius, { t = t.copy(radius = it) }, valueRange = 0f..30f)

            Section("Key style")
            Chips(KeyStyle.entries, t.keyStyle) { t = t.copy(keyStyle = it) }
            Section("Texture (dark styles)")
            Chips(KeyTexture.entries, t.texture) { t = t.copy(texture = it) }
            Section("Brightness")
            Chips(Brightness.entries, t.brightness) { t = t.copy(brightness = it) }

            Switch2("Shadow under keys", t.shadow) { t = t.copy(shadow = it) }
            Switch2("Apple glass (frosted, translucent keys)", t.glass) { t = t.copy(glass = it) }
            Switch2("Hard stripes background", t.stripes) { t = t.copy(stripes = it) }

            Section("Background (1 color = solid, more = gradient)")
            t.background.forEachIndexed { i, c ->
                ColorField("Background ${i + 1}", c) { v -> t = t.copy(background = t.background.toMutableList().also { it[i] = v }) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (t.background.size < 4) OutlinedButton({ t = t.copy(background = t.background + t.background.last()) }) { Text("Add color") }
                if (t.background.size > 1) OutlinedButton({ t = t.copy(background = t.background.dropLast(1)) }) { Text("Remove") }
            }

            Section("Colors")
            ColorField("Key", t.key) { t = t.copy(key = it) }
            ColorField("Function key", t.keyFunction) { t = t.copy(keyFunction = it) }
            ColorField("Pressed", t.keyPressed) { t = t.copy(keyPressed = it) }
            ColorField("Text", t.text) { t = t.copy(text = it) }
            ColorField("Hint", t.hint) { t = t.copy(hint = it) }
            ColorField("Accent (enter key)", t.accent) { t = t.copy(accent = it) }
            ColorField("Accent text", t.accentText) { t = t.copy(accentText = it) }
            ColorField("Key top (3D / gradient, optional)", t.keyTop, optional = true) { t = t.copy(keyTop = it) }
            ColorField("Key edge (3D lip, optional)", t.keyEdge, optional = true) { t = t.copy(keyEdge = it) }
            ColorField("Border (outline / stitched, optional)", t.border, optional = true) { t = t.copy(border = it) }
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

private fun toHex(v: Long) = if (v == 0L) "" else "%06X".format(v and 0xFFFFFFL)

@Composable
private fun ColorField(label: String, value: Long, optional: Boolean = false, onChange: (Long) -> Unit) {
    var open by remember { mutableStateOf(false) }
    var text by remember(value) { mutableStateOf(toHex(value)) }
    val shown = if (value == 0L) Color.Transparent else Color(value or 0xFF000000L)
    Column {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.size(36.dp).background(shown, RoundedCornerShape(8.dp)).border(1.dp, Color.Gray, RoundedCornerShape(8.dp)))
            Text(label, Modifier.weight(1f))
            OutlinedTextField(
                text, { v ->
                    text = v.filter { it.isLetterOrDigit() }.take(6).uppercase()
                    if (text.length == 6) text.toLongOrNull(16)?.let { onChange(0xFF000000L or it) }
                    else if (text.isEmpty() && optional) onChange(0L)
                },
                Modifier.width(120.dp), singleLine = true, prefix = { Text("#") },
            )
            TextButton({ open = !open }) { Text(if (open) "−" else "+") }
        }
        if (open) {
            val c = if (value == 0L) 0xFF808080L else value
            val r = ((c shr 16) and 0xFF).toInt(); val g = ((c shr 8) and 0xFF).toInt(); val b = (c and 0xFF).toInt()
            fun set(r: Int, g: Int, b: Int) = onChange(0xFF000000L or (r.toLong() shl 16) or (g.toLong() shl 8) or b.toLong())
            Slider(r / 255f, { set((it * 255).toInt(), g, b) })
            Slider(g / 255f, { set(r, (it * 255).toInt(), b) })
            Slider(b / 255f, { set(r, g, (it * 255).toInt()) })
        }
    }
}
