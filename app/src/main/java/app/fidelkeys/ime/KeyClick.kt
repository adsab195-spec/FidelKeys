package app.fidelkeys.ime

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/** A short synthesized key click played through AudioTrack, so it works regardless of the system "touch sounds" switch. */
class KeyClick {
    private val track: AudioTrack? = runCatching {
        val rate = 44100
        val n = rate * 22 / 1000
        val pcm = ShortArray(n) { i ->
            val t = i / rate.toDouble()
            (sin(2 * PI * 1900 * t) * exp(-t * 260) * 0.8 * Short.MAX_VALUE).toInt().toShort()
        }
        AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
            .setAudioFormat(AudioFormat.Builder().setSampleRate(rate).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
            .setBufferSizeInBytes(pcm.size * 2).setTransferMode(AudioTrack.MODE_STATIC).build()
            .also { it.write(pcm, 0, pcm.size) }
    }.getOrNull()

    fun play() {
        val t = track ?: return
        runCatching { t.stop(); t.reloadStaticData(); t.play() }
    }
}
