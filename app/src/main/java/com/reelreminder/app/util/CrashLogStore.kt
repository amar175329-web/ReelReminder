package com.reelreminder.app.util

import android.content.Context
import android.os.Build
import com.reelreminder.app.BuildConfig
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.time.Instant

/**
 * Local-only last-crash logger (G7).
 * Writes the sanitized crash report (no URLs, no notes) to app-private internal storage.
 * Zero remote telemetry, zero network calls.
 */
object CrashLogStore {
    private const val FILE_NAME = "last_crash.log"
    private const val MAX_CHARS = 16_384

    private val urlRegex = Regex(
        """(?:https?|instagram|reelreminder)://[^\s,;)\]"'<>]+|www\.[A-Za-z0-9.-]+\.[A-Za-z]{2,}[^\s,;)\]"'<>]*""",
        RegexOption.IGNORE_CASE
    )
    private val noteFieldRegex = Regex(
        """\b(note|url|link|extra_text)\s*[:=]\s*[^\n,;)]*""",
        RegexOption.IGNORE_CASE
    )
    private val oauthTokenRegex = Regex("""ya29\.[A-Za-z0-9._-]+""")
    private val bearerTokenRegex = Regex("""Bearer\s+\S+""", RegexOption.IGNORE_CASE)

    @Volatile
    private var installed = false

    fun sanitizeText(raw: String?): String {
        if (raw.isNullOrEmpty()) return ""
        val withoutTokens = oauthTokenRegex.replace(raw, "<redacted-token>")
            .let { bearerTokenRegex.replace(it, "Bearer <redacted-token>") }
        val withoutUrls = urlRegex.replace(withoutTokens, "<redacted-url>")
        return noteFieldRegex.replace(withoutUrls) { m -> "${m.groupValues[1]}=<redacted>" }
    }

    fun formatCrashReport(
        throwable: Throwable,
        threadName: String,
        appVersion: String = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
        androidVersion: String = "${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})",
        deviceModel: String = "${Build.MANUFACTURER} ${Build.MODEL}".trim(),
        timestampIso: String = Instant.now().toString()
    ): String {
        val sw = StringWriter()
        throwable.printStackTrace(PrintWriter(sw))
        val sanitizedTrace = sanitizeText(sw.toString())
        val raw = buildString {
            appendLine("Time: $timestampIso")
            appendLine("App: $appVersion")
            appendLine("Android: $androidVersion")
            appendLine("Device: $deviceModel")
            appendLine("Thread: $threadName")
            appendLine()
            append(sanitizedTrace)
        }
        return if (raw.length > MAX_CHARS) {
            raw.take(MAX_CHARS - 24) + "\n... [truncated]"
        } else {
            raw
        }
    }

    fun saveToFile(file: File, report: String) {
        runCatching {
            file.parentFile?.mkdirs()
            val tmp = File(file.parentFile, "$FILE_NAME.tmp")
            tmp.writeText(report, Charsets.UTF_8)
            if (!tmp.renameTo(file)) {
                file.writeText(report, Charsets.UTF_8)
                tmp.delete()
            }
        }
    }

    fun loadFromFile(file: File): String? {
        return runCatching {
            if (!file.exists()) null else file.readText(Charsets.UTF_8).ifBlank { null }
        }.getOrNull()
    }

    fun clearFile(file: File) {
        runCatching { if (file.exists()) file.delete() }
    }

    fun logFile(context: Context): File = File(context.filesDir, FILE_NAME)

    fun load(context: Context): String? = loadFromFile(logFile(context))

    fun clear(context: Context) = clearFile(logFile(context))

    fun installGlobalHandler(context: Context) {
        if (installed) return
        synchronized(this) {
            if (installed) return
            val appContext = context.applicationContext
            val previous = Thread.getDefaultUncaughtExceptionHandler()
            Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
                runCatching {
                    val report = formatCrashReport(
                        throwable = throwable,
                        threadName = thread.name
                    )
                    saveToFile(logFile(appContext), report)
                }
                previous?.uncaughtException(thread, throwable)
            }
            installed = true
        }
    }
}
