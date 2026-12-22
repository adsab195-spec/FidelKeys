package app.fidelkeys.voice

import android.content.Context
import java.io.File

object LegacyVoiceCleanup {
    @Synchronized
    fun run(context: Context) {
        val roots = listOfNotNull(context.filesDir, context.noBackupFilesDir,
            context.cacheDir, context.getExternalFilesDir(null))
        val legacy = Regex("ggml-[a-zA-Z0-9_.-]+\\.bin(?:\\.part|\\.tmp)?", RegexOption.IGNORE_CASE)
        for (root in roots) {
            val base = root.canonicalFile
            root.walkTopDown().onEnter { dir ->
                runCatching { dir.canonicalFile == dir.absoluteFile && (dir == root || dir.canonicalPath.startsWith(base.path + File.separator)) }.getOrDefault(false)
            }.forEach { file ->
                if (file.isFile && legacy.matches(file.name)) runCatching {
                    if (file.canonicalPath.startsWith(base.path + File.separator) && file.canonicalFile == file.absoluteFile) file.delete()
                }
            }
        }
    }
}
