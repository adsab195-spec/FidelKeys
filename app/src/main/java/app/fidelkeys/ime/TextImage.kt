package app.fidelkeys.ime

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import java.io.File

/** Fonts bundled in assets/fonts, used to draw Amharic text as an image (keyboards cannot change another app's font). */
internal object ImageFonts {
    class F(val name: String, val asset: String)
    val all = listOf(
        F("Selam", "fonts/Selam_Regular.otf"), F("Noto Serif", "fonts/NotoSerifEthiopic-Regular.ttf"),
        F("Geez Futura", "fonts/GeezFutura-Book.ttf"), F("Semayawi", "fonts/Semayawi-Regular.otf"),
        F("Kigelia", "fonts/Kigelia-Regular.ttf"), F("Nokia Pure", "fonts/NokiaPureHeadline-Regular.ttf"),
    )
}

internal object TextImage {
    fun render(ctx: Context, text: String, asset: String, bg: Int, fg: Int): Bitmap {
        val tf = runCatching { Typeface.createFromAsset(ctx.assets, asset) }.getOrDefault(Typeface.DEFAULT)
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = tf; color = fg; textSize = 72f }
        val pad = 56; val width = 960
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width - 2 * pad)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL).setLineSpacing(0f, 1.15f).build()
        val bmp = Bitmap.createBitmap(width, layout.height + 2 * pad, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawRoundRect(0f, 0f, bmp.width.toFloat(), bmp.height.toFloat(), 48f, 48f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bg })
        c.translate(pad.toFloat(), pad.toFloat())
        layout.draw(c)
        return bmp
    }

    fun save(ctx: Context, bmp: Bitmap): File {
        val dir = File(ctx.cacheDir, "images").apply { mkdirs() }
        dir.listFiles()?.sortedBy { it.lastModified() }?.dropLast(4)?.forEach { it.delete() }
        val f = File(dir, "text_${System.currentTimeMillis()}.png")
        f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return f
    }
}
