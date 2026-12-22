package app.fidelkeys.voice

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class VoiceUpgradeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val pending = goAsync()
        Thread {
            try { runCatching { LegacyVoiceCleanup.run(context) } } finally { pending.finish() }
        }.start()
    }
}
