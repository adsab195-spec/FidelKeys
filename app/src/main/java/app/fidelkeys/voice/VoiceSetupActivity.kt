package app.fidelkeys.voice

import android.Manifest
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts

class VoiceSetupActivity : ComponentActivity() {
    private lateinit var status: TextView
    private var busy = false
    private val permission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { refresh() }
    private val picker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) install { contentResolver.openInputStream(uri) ?: error("Cannot open pack") }
    }
    private fun install(open: () -> java.io.InputStream) {
        if (busy) return
        busy = true; status.text = "Installing streaming model…"
        Thread {
            val result = runCatching { open().use { VoicePack.install(filesDir, it) } }
            runOnUiThread { busy = false; if (result.isSuccess) refresh() else status.text = "Installation failed: ${result.exceptionOrNull()?.message}" }
        }.start()
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Thread { runCatching { app.fidelkeys.voice.LegacyVoiceCleanup.run(applicationContext) } }.start()
        val layout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(32,32,32,32) }
        status = TextView(this)
        layout.addView(TextView(this).apply { text = "FidelKeys Voice AI — offline streaming Amharic\nImport an amharic-voice.zip model pack. Whisper .bin files are no longer used." })
        layout.addView(status)
        layout.addView(Button(this).apply { text = "Allow microphone"; setOnClickListener { permission.launch(Manifest.permission.RECORD_AUDIO) } })
        layout.addView(Button(this).apply { text = "Import model pack"; setOnClickListener { if (!busy) picker.launch(arrayOf("application/zip", "application/octet-stream")) } })
        val bundled = assets.list("")?.contains("amharic-voice.zip") == true
        if (!bundled && app.fidelkeys.BuildConfig.VOICE_PACK_URL.isNotBlank()) layout.addView(Button(this).apply { text = "Download streaming model"; setOnClickListener { install { java.net.URL(app.fidelkeys.BuildConfig.VOICE_PACK_URL).openConnection().apply { connectTimeout = 30000; readTimeout = 30000 }.getInputStream() } } })
        if (bundled) layout.addView(Button(this).apply { text = "Install bundled model"; setOnClickListener { install { assets.open("amharic-voice.zip") } } })
        setContentView(layout); refresh()
        if (bundled && VoicePack.current(filesDir) == null) install { assets.open("amharic-voice.zip") }
    }
    private fun refresh() { status.text = if (VoicePack.current(filesDir) != null) "Model installed. Return to keyboard and tap Voice." else "No streaming model installed." }
}
