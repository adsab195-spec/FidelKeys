package app.fidelkeys

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.fidelkeys.ui.AppRoot
import app.fidelkeys.ui.AppTab

class MainActivity : ComponentActivity() {
    private var requested by mutableStateOf(AppTab.SETUP)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        CrashReport.install(this)
        CrashReport.showIfNew(this)
        Thread { app.fidelkeys.voice.LegacyVoiceCleanup.run(applicationContext) }.start()
        SettingsStore.init(this)
        requested = tabFrom(intent)
        setContent {
            MaterialTheme(colorScheme = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
                Surface(Modifier.fillMaxSize()) { AppRoot(requested) }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        requested = tabFrom(intent)
    }

    private fun tabFrom(i: Intent?): AppTab =
        runCatching { AppTab.valueOf(i?.getStringExtra("tab") ?: "") }.getOrDefault(AppTab.SETUP)
}
