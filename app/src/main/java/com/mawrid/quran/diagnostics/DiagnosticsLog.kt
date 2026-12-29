package com.mawrid.quran.diagnostics

import android.content.Context
import android.os.Build
import android.util.Log
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Bounded, private-by-default diagnostic journal. No account IDs, location, or Quran text. */
object DiagnosticsLog {
    private const val TAG = "MawridQuran"
    private const val FILE_NAME = "diagnostics.log"
    private const val MAX_BYTES = 256 * 1024
    private val lock = Any()
    @Volatile private var logFile: File? = null

    fun initialize(context: Context) {
        logFile = File(context.applicationContext.filesDir, FILE_NAME)
    }

    fun record(category: String, message: String, error: Throwable? = null) {
        val file = logFile ?: return
        val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US).format(Date())
        val entry = buildString {
            append(timestamp).append(" [").append(category.take(32)).append("] ")
            append(message.replace('\n', ' ').take(1200))
            if (error != null) append('\n').append(error.stackTraceToString().take(12000))
            append('\n')
        }
        when (category) {
            "crash", "startup", "error" -> Log.e(TAG, message, error)
            "performance" -> Log.i(TAG, message)
            else -> Log.d(TAG, message)
        }
        synchronized(lock) {
            runCatching {
                file.parentFile?.mkdirs()
                file.appendText(entry, Charsets.UTF_8)
                if (file.length() > MAX_BYTES) {
                    val retained = file.readBytes().takeLast(MAX_BYTES / 2).toByteArray().toString(Charsets.UTF_8)
                    file.writeText(retained, Charsets.UTF_8)
                }
            }.onFailure { Log.w(TAG, "Could not persist diagnostic event", it) }
        }
    }

    fun recentEntries(context: Context, limit: Int = 60): List<String> {
        val file = logFile ?: File(context.applicationContext.filesDir, FILE_NAME)
        return synchronized(lock) {
            runCatching {
                if (!file.exists()) emptyList() else file.readLines(Charsets.UTF_8)
                    .takeLast(limit.coerceIn(1, 200))
            }.getOrDefault(emptyList())
        }
    }

    fun clear(context: Context) {
        val file = logFile ?: File(context.applicationContext.filesDir, FILE_NAME)
        synchronized(lock) { runCatching { file.delete() } }
        record("diagnostics", "Diagnostic log cleared by user")
    }

    fun exportReport(context: Context): String {
        val app = context.applicationContext
        val packageInfo = runCatching { app.packageManager.getPackageInfo(app.packageName, 0) }.getOrNull()
        val runtime = Runtime.getRuntime()
        val log = recentEntries(app, 200).joinToString("\n")
        return buildString {
            appendLine("Mawrid Quran diagnostic report")
            appendLine("Generated: ${Date()}")
            appendLine("App: ${packageInfo?.versionName ?: "unknown"} (${packageInfo?.versionCode ?: 0})")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("Android: ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
            appendLine("ABIs: ${Build.SUPPORTED_ABIS.joinToString()}")
            appendLine("Heap: ${runtime.totalMemory() / 1024 / 1024} MB allocated; ${runtime.maxMemory() / 1024 / 1024} MB max")
            appendLine("Available processors: ${runtime.availableProcessors()}")
            appendLine()
            appendLine("Recent application events")
            appendLine(log.ifBlank { "No diagnostic events recorded." })
        }
    }
}
