package com.example.settings

import android.content.Context
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Lightweight chaining uncaught-exception recorder. Logs diagnostic metadata locally
 * (no network calls, zero telemetry) and always delegates to the previous handler
 * so Android can perform standard process teardown cleanly without infinite hangs.
 */
object CrashSafetyGuard {

    private const val MAX_LOG_BYTES = 32 * 1024
    private const val CRASH_LOG_FILENAME = "last_crash.txt"

    @Volatile
    private var installed = false

    fun install(context: Context) {
        if (installed) return
        synchronized(this) {
            if (installed) return
            val appCtx = context.applicationContext
            val previous = Thread.getDefaultUncaughtExceptionHandler()
            Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
                recordCrashSafely(appCtx, thread, throwable)
                try {
                    previous?.uncaughtException(thread, throwable)
                } catch (_: Throwable) {
                    // Never throw inside the uncaught handler.
                }
            }
            installed = true
        }
    }

    internal fun recordCrashSafely(context: Context, thread: Thread, throwable: Throwable) {
        runCatching {
            val summary = formatCrashSummary(thread.name, throwable)
            StorageAndDiagnosticsManager.logEvent(
                level = DebugLogLevel.ERRORS,
                tag = "CrashGuard",
                message = "${throwable.javaClass.simpleName} on ${thread.name}: ${throwable.localizedMessage.orEmpty().take(120)}"
            )
            val logDir = File(context.filesDir, "logs").apply { mkdirs() }
            val file = File(logDir, CRASH_LOG_FILENAME)
            val payload = summary.toByteArray(Charsets.UTF_8)
            val bounded = if (payload.size > MAX_LOG_BYTES) {
                payload.copyOfRange(0, MAX_LOG_BYTES)
            } else {
                payload
            }
            file.writeBytes(bounded)
        }
    }

    fun formatCrashSummary(threadName: String, throwable: Throwable): String {
        val ts = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
        return buildString {
            appendLine("Time: $ts")
            appendLine("Thread: $threadName")
            appendLine("Exception: ${throwable.javaClass.name}: ${throwable.message.orEmpty()}")
            throwable.stackTrace.take(16).forEach { frame ->
                appendLine("  at $frame")
            }
        }
    }

    fun readLastCrashSummary(context: Context): String? {
        return runCatching {
            val file = File(File(context.filesDir, "logs"), CRASH_LOG_FILENAME)
            if (!file.isFile || file.length() == 0L) null
            else file.readText(Charsets.UTF_8).take(8192)
        }.getOrNull()
    }

    fun clearLastCrashSummary(context: Context) {
        runCatching {
            File(File(context.filesDir, "logs"), CRASH_LOG_FILENAME).delete()
        }
    }
}
