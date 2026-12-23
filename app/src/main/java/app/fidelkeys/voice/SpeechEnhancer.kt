package app.fidelkeys.voice

import kotlin.math.abs
import kotlin.math.sqrt

/** Stateful, lightweight 16 kHz speech conditioning; no model or network dependency. */
internal class SpeechEnhancer {
    private var previous = 0f
    private var filtered = 0f
    private var noise = 0.002f
    private var gain = 1f
    private var gate = 1f

    fun process(audio: FloatArray) {
        if (audio.isEmpty()) return
        var energy = 0f
        var peak = 0f
        for (i in audio.indices) {
            val x = audio[i]
            filtered = 0.969f * (filtered + x - previous)
            previous = x
            audio[i] = filtered
            energy += filtered * filtered
            peak = maxOf(peak, abs(filtered))
        }
        val rms = sqrt(energy / audio.size)
        val rate = if (rms < noise) 0.12f else if (rms < noise * 2.5f) 0.015f else 0.0003f
        noise = (noise + rate * (rms - noise)).coerceIn(0.0005f, 0.025f)
        val openness = ((rms / noise - 1.1f) / 2f).coerceIn(0f, 1f)
        val targetGate = 0.25f + 0.75f * openness
        val targetGain = if (openness > 0.4f) (0.075f / maxOf(rms, 0.004f)).coerceIn(0.65f, 12f) else minOf(gain, 2f)
        val nextGain = gain + (targetGain - gain) * if (targetGain < gain) 0.65f else 0.22f
        val nextGate = gate + (targetGate - gate) * if (targetGate > gate) 0.85f else 0.25f
        val ceiling = 0.92f / maxOf(peak, 0.0001f)
        for (i in audio.indices) {
            val t = (i + 1f) / audio.size
            val g = minOf(gain + (nextGain - gain) * t, ceiling)
            audio[i] = (audio[i] * g * (gate + (nextGate - gate) * t)).coerceIn(-0.92f, 0.92f)
        }
        gain = nextGain
        gate = nextGate
    }
}
