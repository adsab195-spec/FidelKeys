package app.fidelkeys

import android.graphics.Paint
import java.util.concurrent.ConcurrentHashMap

/**
 * Whether this phone's emoji font can draw an emoji. Older Android versions (10 and below) predate the newest emoji and would
 * show an empty box for them, so those are left out of the suggestions and the emoji panel.
 */
object EmojiSupport {
    private val paint by lazy { Paint() }
    private val cache = ConcurrentHashMap<String, Boolean>()

    /** If even a plain smiley reports "no glyph" the check itself is unreliable on this device: then nothing is filtered. */
    private val reliable by lazy { runCatching { paint.hasGlyph("\uD83D\uDE00") }.getOrDefault(false) }

    fun canDraw(emoji: String): Boolean {
        if (!reliable) return true
        return cache.getOrPut(emoji) { runCatching { paint.hasGlyph(emoji) }.getOrDefault(true) }
    }
}
