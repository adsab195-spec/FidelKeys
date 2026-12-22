package app.fidelkeys.voice

import android.media.AudioRecord
import android.media.AudioFormat
import android.media.MediaRecorder
import android.os.Handler
import android.os.Looper
import java.io.File

class VoiceSession(private val model: File, private val update: (String, String?) -> Unit) {
    @Volatile private var recording = true
    @Volatile private var cancelled = false
    private val main = Handler(Looper.getMainLooper())
    fun stop() { recording = false }
    fun cancel() { cancelled = true; recording = false; runCatching { NativeVoice.cancel() } }
    companion object { private val executor = java.util.concurrent.Executors.newSingleThreadExecutor() }
    fun start() { executor.execute {
        if (cancelled) return@execute
        var recorder: AudioRecord? = null
        try {
            NativeVoice.reset()
            val size = AudioRecord.getMinBufferSize(16000, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
            check(size > 0)
            val r = AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION,16000,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT,maxOf(size,4096))
            recorder = r
            check(r.state == AudioRecord.STATE_INITIALIZED)
            val samples = FloatArray(16000 * 30)
            val chunk = ShortArray(1024)
            var count = 0
            r.startRecording()
            while (recording && count < samples.size) {
                val n = r.read(chunk,0,minOf(chunk.size,samples.size-count))
                check(n >= 0)
                for (i in 0 until n) samples[count++] = chunk[i] / 32768f
            }
            r.stop(); r.release(); recorder = null
            if (!cancelled) {
                main.post { if (!cancelled) update("Processing…",null) }
                val text = if (count >= 4000) NativeVoice.decode(model.absolutePath,samples.copyOf(count))?.toString(Charsets.UTF_8)?.trim() else ""
                main.post { if (!cancelled) update(if (text.isNullOrBlank()) "No speech recognized" else "Done",text) }
            }
        } catch (e: Throwable) { main.post { if (!cancelled) update("Voice failed: ${e.message ?: "model or microphone error"}", "") } }
        finally { recorder?.let { runCatching { it.stop() }; it.release() } }
    } }
}
