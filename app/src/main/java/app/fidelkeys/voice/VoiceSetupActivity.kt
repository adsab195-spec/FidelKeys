package app.fidelkeys.voice

import android.Manifest
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import java.io.File

class VoiceSetupActivity : ComponentActivity() {
    private lateinit var status: TextView
    private lateinit var download: Button
    private var busy = false
    private fun install(bundled: Boolean) {
        if (busy) return
        busy = true; download.isEnabled = false
        status.text = if (bundled) "Installing bundled model…" else "Downloading model…"
        Thread {
            val temp = File.createTempFile("voice-pack-", ".tmp", filesDir)
            val result = runCatching {
                val connection = if (bundled) null else (java.net.URL(MODEL_URL).openConnection() as java.net.HttpURLConnection).apply {
                    connectTimeout = 30000; readTimeout = 30000
                }
                try {
                    val total = connection?.contentLengthLong ?: -1L
                    val input = if (bundled) assets.open("ggml-small-q5_1.bin") else connection!!.inputStream
                    input.use { src -> temp.outputStream().use { out ->
                        val buffer = ByteArray(65536); var done = 0L; var last = -1L
                        while (true) {
                            val n = src.read(buffer); if (n < 0) break
                            out.write(buffer, 0, n); done += n
                            val mb = done / 1048576
                            if (mb != last) { last = mb; runOnUiThread { status.text = "Installing: $mb MB" } }
                        }
                        require(total < 0 || done == total)
                    } }
                    require(temp.length() > 100_000_000)
                    check(temp.renameTo(File(filesDir, "voice-model.bin")))
                } finally { connection?.disconnect() }
            }
            temp.delete()
            runOnUiThread { busy = false; download.isEnabled = true; if (result.isSuccess) refresh() else status.text = "Installation failed: ${result.exceptionOrNull()?.message}" }
        }.start()
    }
    companion object {
        const val MODEL_URL = "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-small-q5_1.bin"
    }
    private val permission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { refresh() }
    private val picker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && !busy) {
            busy = true; download.isEnabled = false
            status.text = "Importing model…"
            Thread {
                val temp = File(filesDir, "voice-model.tmp")
                val ok = runCatching {
                    contentResolver.openInputStream(uri)!!.use { input -> temp.outputStream().use { input.copyTo(it) } }
                    require(temp.length() > 1024 * 1024)
                    check(temp.renameTo(File(filesDir, "voice-model.bin")))
                }.isSuccess
                temp.delete()
                runOnUiThread { busy = false; download.isEnabled = true; if (ok) refresh() else status.text = "Import failed. Check available storage and model file." }
            }.start()
        }
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val layout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(32,32,32,32) }
        status = TextView(this)
        layout.addView(TextView(this).apply { text = "FidelKeys offline Amharic voice\nImport a multilingual whisper.cpp GGML model (.bin). English-only models are not supported." })
        layout.addView(status)
        layout.addView(Button(this).apply { text = "Allow microphone"; setOnClickListener { permission.launch(Manifest.permission.RECORD_AUDIO) } })
        layout.addView(Button(this).apply { text = "Import offline model"; setOnClickListener { if (!busy) picker.launch(arrayOf("*/*")) } })
        val bundled = assets.list("")?.contains("ggml-small-q5_1.bin") == true
        download = Button(this).apply { text = if (bundled) "Install bundled model" else "Download voice model (~190 MB)"; setOnClickListener { install(bundled) } }
        layout.addView(download)
        setContentView(layout); refresh()
        if (bundled && !File(filesDir, "voice-model.bin").exists()) install(true)
    }
    private fun refresh() { status.text = if (File(filesDir,"voice-model.bin").exists()) "Model installed. Return to keyboard and tap Voice." else "No model installed." }
}
