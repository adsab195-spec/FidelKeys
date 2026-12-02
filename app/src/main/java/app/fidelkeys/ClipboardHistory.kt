package app.fidelkeys

import android.content.Context
import androidx.compose.runtime.mutableStateListOf
import org.json.JSONArray

/** Last 25 copied snippets, stored locally in app-private storage. */
class ClipboardHistory(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("fidelkeys_clips", Context.MODE_PRIVATE)
    val items = mutableStateListOf<String>()

    init {
        runCatching {
            val arr = JSONArray(prefs.getString("items", "[]"))
            for (i in 0 until arr.length()) items += arr.getString(i)
        }
    }

    fun add(text: String) {
        items.remove(text)
        items.add(0, text)
        while (items.size > 25) items.removeAt(items.lastIndex)
        save()
    }

    fun remove(text: String) { items.remove(text); save() }
    fun clear() { items.clear(); save() }

    private fun save() {
        prefs.edit().putString("items", JSONArray(items.toList()).toString()).apply()
    }
}
