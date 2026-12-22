package app.fidelkeys.voice

import androidx.annotation.Keep

@Keep
object NativeVoice {
    init { System.loadLibrary("fidelvoice") }
    external fun decode(path: String, audio: FloatArray): ByteArray?
    external fun cancel()
    external fun reset()
}
