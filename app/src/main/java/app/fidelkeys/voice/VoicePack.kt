package app.fidelkeys.voice

import java.io.File
import java.io.InputStream
import java.util.UUID
import java.util.zip.ZipInputStream

object VoicePack {
    val names = setOf("encoder_cmvn.onnx", "decoder.onnx", "joiner.onnx", "tokens.txt")
    fun current(root: File): File? {
        val id = runCatching { File(root, "voice-active.txt").takeIf { it.isFile }?.readText()?.trim() }.getOrNull() ?: return null
        if (!id.matches(Regex("voice-[a-f0-9-]+"))) return null
        return File(root, id).takeIf { dir -> names.all { File(dir, it).length() > 0 } }
    }
    @Synchronized
    fun install(root: File, input: InputStream) {
        val dir = File(root, "voice-${UUID.randomUUID()}"); check(dir.mkdir())
        try {
            val seen = mutableSetOf<String>(); var total = 0L
            ZipInputStream(input).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    require(entry.name in names && !entry.isDirectory && seen.add(entry.name)) { "Invalid model pack entry" }
                    File(dir, entry.name).outputStream().use { out ->
                        val buf = ByteArray(65536)
                        while (true) { val n = zip.read(buf); if (n < 0) break; total += n; require(total <= 100_000_000); out.write(buf, 0, n) }
                    }
                }
            }
            require(seen == names && names.all { File(dir,it).length() > 0 }) { "Incomplete model pack" }
            val marker = android.util.AtomicFile(File(root,"voice-active.txt")); val out = marker.startWrite()
            try { out.write(dir.name.toByteArray()); marker.finishWrite(out) } catch (e: Throwable) { marker.failWrite(out); throw e }
            VoiceSession.releaseModel()
            root.listFiles()?.filter { it != dir && it.isDirectory && it.name.matches(Regex("voice-[a-f0-9-]+")) }?.forEach { it.deleteRecursively() }
        } catch (e: Throwable) { dir.deleteRecursively(); throw e }
    }
}
