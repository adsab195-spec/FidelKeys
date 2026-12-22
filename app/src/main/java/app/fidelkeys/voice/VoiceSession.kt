package app.fidelkeys.voice

import android.media.AudioRecord
import android.media.AudioFormat
import android.media.MediaRecorder
import android.os.Handler
import android.os.Looper
import com.k2fsa.sherpa.onnx.*
import java.io.File

class VoiceSession(private val model: File, private val step: (String) -> Unit, private val level: (List<Float>) -> Unit, private val update: (String, String?) -> Unit) {
    @Volatile private var recording = true
    @Volatile private var cancelled = false
    private val main = Handler(Looper.getMainLooper())
    @Volatile private var revision = 0L
    fun retarget() { revision++ }
    fun stop() { recording = false }
    fun cancel() { cancelled = true; recording = false }
    private fun emit(status: String, text: String? = null, epoch: Long = revision) { main.post { if (!cancelled && (epoch == revision || status == "Done" || status.startsWith("Voice failed"))) update(status, if (epoch == revision) text else null) } }
    companion object {
        private val executor = java.util.concurrent.Executors.newSingleThreadExecutor()
        private var recognizer: OnlineRecognizer? = null
        private var loaded: String? = null
        fun releaseModel() { executor.execute { recognizer?.release(); recognizer = null; loaded = null } }
        private fun load(dir: File): OnlineRecognizer {
            if (loaded == dir.absolutePath) recognizer?.let { return it }
            recognizer?.release(); recognizer = null; loaded = null
            fun path(name: String) = File(dir, name).absolutePath
            return OnlineRecognizer(assetManager = null, config = OnlineRecognizerConfig(
                featConfig = FeatureConfig(sampleRate = 16000, featureDim = 80),
                modelConfig = OnlineModelConfig(transducer = OnlineTransducerModelConfig(
                    encoder = path("encoder_cmvn.onnx"), decoder = path("decoder.onnx"), joiner = path("joiner.onnx")),
                    tokens = path("tokens.txt"), numThreads = 2, modelType = "zipformer2"),
                enableEndpoint = true
            )).also { recognizer = it; loaded = dir.absolutePath }
        }
    }
    fun start() { executor.execute {
        if (cancelled) return@execute
        var recorder: AudioRecord? = null
        try {
            emit("Loading voice model…")
            step("loading model")
            val rec = load(model)
            step("model loaded, creating stream")
            val stream = rec.createStream()
            try {
                if (!recording) { emit("Done", ""); return@execute }
                step("opening microphone")
                val size = AudioRecord.getMinBufferSize(16000, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
                check(size > 0)
                val r = AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, 16000, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(size * 2, 32000))
                recorder = r; check(r.state == AudioRecord.STATE_INITIALIZED)
                val chunk = ShortArray(800)
                var last = ""
                var epoch = revision
                var peak = 0f
                var samples = 0L
                var segments = 0
                r.startRecording(); check(r.recordingState == AudioRecord.RECORDSTATE_RECORDING) { "Microphone did not start" }; emit("Listening… tap to stop")
                step("listening, decoding audio")
                while (recording && !cancelled) {
                    val n = r.read(chunk, 0, chunk.size); check(n >= 0)
                    if (n == 0) continue
                    if (epoch != revision) { rec.reset(stream); last = ""; epoch = revision; continue }
                    val audio = FloatArray(n) { chunk[it] / 32768f }
                    val rms = kotlin.math.sqrt(audio.fold(0f) { sum, v -> sum + v*v } / n)
                    peak = maxOf(peak, rms); samples += n
                    val bars = List(24) { i ->
                        val from = i * n / 24; val to = (i + 1) * n / 24
                        var energy = 0f
                        for (j in from until to) energy += audio[j] * audio[j]
                        (kotlin.math.sqrt(energy / maxOf(1, to - from)) * 12f).coerceIn(0f, 1f)
                    }
                    main.post { if (!cancelled) level(bars) }
                    stream.acceptWaveform(audio, sampleRate = 16000)
                    while (!cancelled && rec.isReady(stream)) rec.decode(stream)
                    val text = rec.getResult(stream).text.replace('▁', ' ').trim()
                    if (text != last) { last = text; step("recognized text, sending to text field"); emit("Partial", text, epoch) }
                    if (rec.isEndpoint(stream) && text.isNotBlank()) {
                        segments++; emit("Segment", text, epoch); rec.reset(stream); last = ""
                    }
                }
                step("stopping")
                if (!cancelled) {
                    stream.acceptWaveform(FloatArray(8000), sampleRate = 16000)
                    stream.inputFinished()
                    while (rec.isReady(stream) && !cancelled) rec.decode(stream)
                    val finalText = rec.getResult(stream).text.replace('▁', ' ').trim().ifBlank { last }
                    android.util.Log.i("FidelVoice", "samples=$samples peakRms=$peak segments=$segments finalChars=${finalText.length}")
                    if (finalText.isBlank() && segments == 0) emit(if (peak < 0.001f) "Voice failed: no microphone audio" else "Voice failed: no speech recognized", "")
                    else emit("Done", finalText, epoch)
                }
            } finally { stream.release() }
            step("finished normally")
        } catch (e: Throwable) { emit("Voice failed: ${e.message ?: "model or microphone error"}", "") }
        finally { recorder?.let { runCatching { it.stop() }; it.release() } }
    } }
}
