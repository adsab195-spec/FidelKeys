package app.fidelkeys

import app.fidelkeys.core.*
import org.json.JSONArray
import org.json.JSONObject

/** JSON import / export for Studio themes. Format: {"fidelkeys_theme":1, ...fields}. Colors are "#AARRGGBB". */
object ThemeCodec {
    private fun hex(v: Long) = "#%08X".format(v and 0xFFFFFFFFL)
    private fun col(s: String?, def: Long): Long =
        runCatching { s!!.trim().removePrefix("#").let { h -> if (h.length == 6) 0xFF000000L or h.toLong(16) else h.toLong(16) } }.getOrDefault(def)

    private inline fun <reified E : Enum<E>> JSONObject.enum(k: String, def: E): E =
        runCatching { enumValueOf<E>(optString(k)) }.getOrDefault(def)

    fun toJson(t: KeyboardThemeSpec): JSONObject = JSONObject().apply {
        put("fidelkeys_theme", 1)
        put("id", t.id); put("name", t.name)
        put("brightness", t.brightness.name)
        put("background", JSONArray(t.background.map { hex(it) }))
        put("stripes", t.stripes)
        put("key", hex(t.key)); put("keyFunction", hex(t.keyFunction)); put("keyPressed", hex(t.keyPressed))
        put("text", hex(t.text)); put("hint", hex(t.hint)); put("accent", hex(t.accent)); put("accentText", hex(t.accentText))
        put("shape", t.shape.name); put("keyStyle", t.keyStyle.name); put("texture", t.texture.name)
        put("keyTop", hex(t.keyTop)); put("keyEdge", hex(t.keyEdge)); put("border", hex(t.border))
        put("shadow", t.shadow); put("glass", t.glass); put("radius", t.radius.toDouble())
        put("bgImage", t.bgImage); put("bgBlur", t.bgBlur.toDouble()); put("bgOpacity", t.bgOpacity.toDouble())
        put("bgZoom", t.bgZoom.toDouble()); put("bgPanX", t.bgPanX.toDouble()); put("bgPanY", t.bgPanY.toDouble())
        put("bgTexture", t.bgTexture); put("bgTextureAlpha", t.bgTextureAlpha.toDouble())
        put("keyText", hex(t.keyText))
        put("keyHint", hex(t.keyHint))
        put("functionText", hex(t.functionText))
        put("spaceText", hex(t.spaceText))
        put("spaceAccent", hex(t.spaceAccent))
        put("palette", JSONArray(t.palette.map { hex(it) }))
    }

    fun fromJson(o: JSONObject, id: String = o.optString("id")): KeyboardThemeSpec {
        val bg = o.optJSONArray("background")?.let { a -> (0 until a.length()).map { col(a.optString(it), 0xFF101114) } }
            ?.takeIf { it.isNotEmpty() } ?: listOf(0xFF101114)
        val pal = o.optJSONArray("palette")?.let { a -> (0 until a.length()).map { col(a.optString(it), 0xFFFFFFFF) } } ?: emptyList()
        val br = o.enum("brightness", Brightness.DARK)
        return KeyboardThemeSpec(
            id = id, name = o.optString("name", "Custom").ifBlank { "Custom" }.take(40),
            category = ThemeCategory.COLOR, brightness = br, background = bg, stripes = o.optBoolean("stripes"),
            key = col(o.optString("key"), 0xFF26272B), keyFunction = col(o.optString("keyFunction"), 0xFF18191C),
            keyPressed = col(o.optString("keyPressed"), 0xFF4A4B52), text = col(o.optString("text"), 0xFFFFFFFF),
            hint = col(o.optString("hint"), 0xFF9A9CA3), accent = col(o.optString("accent"), 0xFF3D7BFF),
            accentText = col(o.optString("accentText"), 0xFFFFFFFF),
            shape = o.enum("shape", KeyShape.ROUNDED), keyStyle = o.enum("keyStyle", KeyStyle.FLAT),
            keyTop = if (o.has("keyTop")) col(o.optString("keyTop"), 0) else 0,
            keyEdge = if (o.has("keyEdge")) col(o.optString("keyEdge"), 0) else 0,
            border = if (o.has("border")) col(o.optString("border"), 0) else 0,
            keyText = col(o.optString("keyText"), 0),
            keyHint = col(o.optString("keyHint"), 0),
            functionText = col(o.optString("functionText"), 0),
            spaceText = col(o.optString("spaceText"), 0),
            spaceAccent = col(o.optString("spaceAccent"), 0),
            palette = pal, texture = o.enum("texture", KeyTexture.NONE),
            shadow = o.optBoolean("shadow"), glass = o.optBoolean("glass"),
            radius = o.optDouble("radius", 0.0).toFloat().coerceIn(0f, 30f),
            bgImage = o.optString("bgImage", "").filter { it.isLetterOrDigit() || it in "._-" },
            bgBlur = o.optDouble("bgBlur", 0.0).toFloat().coerceIn(0f, 25f),
            bgOpacity = o.optDouble("bgOpacity", 1.0).toFloat().coerceIn(0f, 1f),
            bgZoom = o.optDouble("bgZoom", 1.0).toFloat().coerceIn(1f, 3f),
            bgPanX = o.optDouble("bgPanX", 0.0).toFloat().coerceIn(-1f, 1f),
            bgPanY = o.optDouble("bgPanY", 0.0).toFloat().coerceIn(-1f, 1f),
            bgTexture = o.optInt("bgTexture", 0).coerceIn(0, 5),
            bgTextureAlpha = o.optDouble("bgTextureAlpha", 0.12).toFloat().coerceIn(0.02f, 0.5f),
        )
    }

    fun encodeAll(l: List<KeyboardThemeSpec>): String = JSONArray(l.map { toJson(it) }).toString()
    fun decodeAll(s: String): List<KeyboardThemeSpec> = runCatching {
        val a = JSONArray(s); (0 until a.length()).map { fromJson(a.getJSONObject(it)) }
    }.getOrDefault(emptyList())

    fun export(l: List<KeyboardThemeSpec>): String =
        if (l.size == 1) toJson(l[0]).toString(2) else JSONArray(l.map { toJson(it) }).toString(2)

    /** Accepts one theme object or an array. Imported themes always get fresh ids so nothing is overwritten. */
    fun import(text: String): List<KeyboardThemeSpec> = runCatching {
        val t = text.trim()
        val objs = if (t.startsWith("[")) JSONArray(t).let { a -> (0 until a.length()).map { a.getJSONObject(it) } } else listOf(JSONObject(t))
        val now = System.currentTimeMillis()
        objs.filter { it.has("fidelkeys_theme") }.mapIndexed { i, o -> fromJson(o, "custom_${now}_$i") }
    }.getOrDefault(emptyList())
}
