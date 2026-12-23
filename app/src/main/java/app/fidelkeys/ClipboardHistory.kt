package app.fidelkeys

import android.content.Context
import androidx.compose.runtime.mutableStateListOf
import org.json.JSONArray

/** Last 25 copied snippets, stored locally in app-private storage. */
class ClipboardHistory(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("fidelkeys_clips", Context.MODE_PRIVATE)
    val items = mutableStateListOf<String>()

    val pinned = mutableStateListOf<String>()
    val shortcuts = androidx.compose.runtime.mutableStateMapOf<String, String>()

    init {
        runCatching {
            val a = JSONArray(prefs.getString("pins", "[]"))
            for (i in 0 until a.length()) pinned.add(a.getString(i))
            val o = org.json.JSONObject(prefs.getString("shortcuts", "{}") ?: "{}")
            for (k in o.keys()) shortcuts[k] = o.getString(k)
        }
        runCatching {
            val arr = JSONArray(prefs.getString("items", "[]"))
            for (i in 0 until arr.length()) items += arr.getString(i)
        }
    }

    fun add(text: String) {
        items.remove(text)
        items.add(0, text)
        while (items.count { it !in pinned } > 25) items.removeAt(items.indexOfLast { it !in pinned })
        save()
    }

    fun remove(text: String) { items.remove(text); pinned.remove(text); save() }
    fun clear() { items.removeAll { it !in pinned }; save() }
    fun togglePin(text: String) { if (!pinned.remove(text)) pinned.add(text); save() }
    fun setShortcut(key: String, value: String) {
        if (key.isNotBlank() && key.length <= 40 && key.none { it.isWhitespace() }) {
            if (value.isBlank()) shortcuts.remove(key) else shortcuts[key] = value.take(4000)
            save()
        }
    }

    private fun save() {
        prefs.edit().putString("items", JSONArray(items.toList()).toString())
            .putString("pins", JSONArray(pinned.toList()).toString())
            .putString("shortcuts", org.json.JSONObject(shortcuts.toMap()).toString()).apply()
    }
}
