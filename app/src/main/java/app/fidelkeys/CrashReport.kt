package app.fidelkeys

import android.app.ActivityManager
import android.app.AlertDialog
import android.app.ApplicationExitInfo
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import java.io.File

/** Keeps enough about the last crash to diagnose it on the phone, without a computer. */
object CrashReport {
    private var installed = false
    private fun stageFile(c: Context) = File(c.filesDir, "voice_stage.txt")
    private fun traceFile(c: Context) = File(c.filesDir, "last_crash.txt")

    /** Saves Java/Kotlin stack traces. Native crashes are read from Android's exit history instead. */
    @Synchronized
    fun install(context: Context) {
        if (installed) return
        installed = true
        val app = context.applicationContext
        val next = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching { traceFile(app).writeText("${System.currentTimeMillis()}\n${error.stackTraceToString().take(6000)}") }
            next?.uncaughtException(thread, error)
        }
    }

    /** Written straight to disk so the last step survives a native crash. */
    fun stage(context: Context, step: String) {
        runCatching { stageFile(context).writeText(step) }
    }

    private fun exit(c: Context): ApplicationExitInfo? {
        if (Build.VERSION.SDK_INT < 30) return null
        val am = c.getSystemService(ActivityManager::class.java)
        return am.getHistoricalProcessExitReasons(c.packageName, 0, 16).firstOrNull {
            it.reason == ApplicationExitInfo.REASON_CRASH || it.reason == ApplicationExitInfo.REASON_CRASH_NATIVE
        }
    }

    /** The native trace is a binary tombstone; keep only the readable lines that identify the fault. */
    private fun nativeLines(info: ApplicationExitInfo): String {
        if (Build.VERSION.SDK_INT < 31 || info.reason != ApplicationExitInfo.REASON_CRASH_NATIVE) return ""
        val bytes = info.traceInputStream?.use { it.readBytes() } ?: return ""
        val wanted = Regex("(?i)sherpa|onnx|abort|SIG[A-Z]{3}|check failed|exception|error|terminat|\\.so")
        return Regex("[ -~]{4,}").findAll(String(bytes, Charsets.ISO_8859_1))
            .map { it.value }.filter { wanted.containsMatchIn(it) }.distinct().take(80).joinToString("\n")
    }

    /** Shows a dialog once for each new crash. */
    fun showIfNew(context: Context) {
        runCatching {
            val info = exit(context)
            val trace = traceFile(context).takeIf { it.isFile }?.readText()
            val time = maxOf(info?.timestamp ?: 0L, trace?.substringBefore('\n')?.toLongOrNull() ?: 0L)
            val prefs = context.getSharedPreferences("crash", Context.MODE_PRIVATE)
            if (time == 0L || time <= prefs.getLong("shown", 0L)) return
            prefs.edit().putLong("shown", time).apply()

            val pkg = context.packageManager.getPackageInfo(context.packageName, 0)
            val report = buildString {
                appendLine("FidelKeys ${pkg.versionName}, Android ${Build.VERSION.RELEASE}, ${Build.MANUFACTURER} ${Build.MODEL}")
                appendLine("Last voice step: " + (stageFile(context).takeIf { it.isFile }?.readText() ?: "none"))
                if (info != null) {
                    appendLine("Exit reason: ${info.reason}, status ${info.status}: ${info.description}")
                    appendLine(runCatching { nativeLines(info) }.getOrDefault(""))
                }
                if (trace != null) appendLine(trace.substringAfter('\n'))
                else appendLine("No Java stack trace captured; crash cause unknown.")
            }
            AlertDialog.Builder(context)
                .setTitle("FidelKeys crash report")
                .setMessage(report)
                .setPositiveButton("Copy") { _, _ ->
                    context.getSystemService(ClipboardManager::class.java)
                        .setPrimaryClip(ClipData.newPlainText("FidelKeys crash", report))
                }
                .setNegativeButton("Close", null)
                .show()
        }
    }
}
