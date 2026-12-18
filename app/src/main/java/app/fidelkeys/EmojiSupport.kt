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

    private val textCache = ConcurrentHashMap<String, Boolean>()

    /**
     * Whether every visible character of a text face (kaomoji) can be drawn. Characters are checked one by one, because
     * [Paint.hasGlyph] on a whole string only answers "is this a single glyph". Plain ASCII, spaces, combining marks, variation
     * selectors and zero-width joiners are skipped. Never filters anything if the check itself is unreliable on this device.
     */
    fun canDrawText(text: String): Boolean {
        if (!reliable) return true
        return textCache.getOrPut(text) {
            runCatching {
                var i = 0
                var ok = true
                while (i < text.length && ok) {
                    val cp = text.codePointAt(i)
                    i += Character.charCount(cp)
                    if (cp < 0x80 || Character.isWhitespace(cp) || cp in 0xFE00..0xFE0F || cp in 0x200B..0x200D) continue
                    // Combining marks (the eyes of a lenny face) are drawn on top of the letter before them: skip, don't risk hiding it.
                    if (Character.getType(cp) == Character.NON_SPACING_MARK.toInt()) continue
                    ok = paint.hasGlyph(String(Character.toChars(cp)))
                }
                ok
            }.getOrDefault(true)
        }
    }
}
