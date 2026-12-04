package app.fidelkeys.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import java.io.File
import kotlin.math.max

/** Gradient / solid background, plus the optional photo (cropped by zoom + pan, blurred, with opacity). */
internal fun Modifier.themeBackground(theme: ResolvedTheme): Modifier = composed {
    val s = theme.spec
    val ctx = LocalContext.current
    val img = if (s.bgImage.isEmpty()) null else remember(s.bgImage, s.bgBlur) {
        runCatching {
            val bmp = BitmapFactory.decodeFile(File(ctx.filesDir, s.bgImage).path) ?: return@runCatching null
            // blur = shrink then let the GPU stretch it back with filtering (works on every Android version)
            val f = 1f + s.bgBlur * 0.9f
            val small = if (f > 1.05f) Bitmap.createScaledBitmap(bmp, max(8, (bmp.width / f).toInt()), max(8, (bmp.height / f).toInt()), true) else bmp
            small.asImageBitmap()
        }.getOrNull()
    }
    background(theme.background).then(
        if (img == null) Modifier else Modifier.drawBehind {
            val w = size.width; val h = size.height
            if (w <= 0f || h <= 0f) return@drawBehind
            // largest source window with the box's aspect ratio ("cover"), shrunk by zoom, moved by pan
            val iw = img.width.toFloat(); val ih = img.height.toFloat()
            val boxAspect = w / h
            var cw = iw; var ch = cw / boxAspect
            if (ch > ih) { ch = ih; cw = ch * boxAspect }
            cw /= s.bgZoom; ch /= s.bgZoom
            val x = (iw - cw) / 2f * (1f + s.bgPanX)
            val y = (ih - ch) / 2f * (1f + s.bgPanY)
            drawImage(
                img, IntOffset(x.toInt(), y.toInt()), IntSize(cw.toInt().coerceAtLeast(1), ch.toInt().coerceAtLeast(1)),
                dstSize = IntSize(w.toInt(), h.toInt()), alpha = s.bgOpacity, filterQuality = FilterQuality.Medium,
            )
        },
    )
}

/** Reads a picked photo, shrinks it to <=1280px and stores it privately. Returns the file name or null. */
internal fun importBackground(ctx: android.content.Context, uri: Uri): String? = runCatching {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    var sample = 1
    while (max(bounds.outWidth, bounds.outHeight) / sample > 2000) sample *= 2
    val bmp = ctx.contentResolver.openInputStream(uri)?.use {
        BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
    } ?: return@runCatching null
    val k = 1280f / max(bmp.width, bmp.height)
    val out = if (k < 1f) Bitmap.createScaledBitmap(bmp, (bmp.width * k).toInt(), (bmp.height * k).toInt(), true) else bmp
    val name = "themebg_${System.currentTimeMillis()}.jpg"
    File(ctx.filesDir, name).outputStream().use { out.compress(Bitmap.CompressFormat.JPEG, 88, it) }
    name
}.getOrNull()
