package com.zelwifi.doctor.data

import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import java.io.PrintWriter
import java.io.StringWriter

data class LogEntry(
    val timestamp: Long,
    val level: String,
    val tag: String,
    val method: String,
    val message: String,
    val exceptionType: String,
    val stackTrace: String
)

object ZelLogger {
    val entries = MutableStateFlow<List<LogEntry>>(emptyList())
    private const val MAX_ENTRIES = 400

    fun error(tag: String, method: String, message: String, throwable: Throwable? = null) {
        Log.e("Zel_$tag", "$method: $message", throwable)
        val stack = if (throwable != null) {
            val sw = StringWriter()
            throwable.printStackTrace(PrintWriter(sw))
            sw.toString().take(3000)
        } else {
            ""
        }
        val exType = throwable?.javaClass?.simpleName ?: ""
        _append(
            LogEntry(
                timestamp = System.currentTimeMillis(),
                level = "ERROR",
                tag = tag,
                method = method,
                message = message,
                exceptionType = exType,
                stackTrace = stack
            )
        )
    }

    fun warn(tag: String, method: String, message: String) {
        Log.w("Zel_$tag", "$method: $message")
        _append(
            LogEntry(
                timestamp = System.currentTimeMillis(),
                level = "WARN",
                tag = tag,
                method = method,
                message = message,
                exceptionType = "",
                stackTrace = ""
            )
        )
    }

    fun info(tag: String, method: String, message: String) {
        Log.i("Zel_$tag", "$method: $message")
        _append(
            LogEntry(
                timestamp = System.currentTimeMillis(),
                level = "INFO",
                tag = tag,
                method = method,
                message = message,
                exceptionType = "",
                stackTrace = ""
            )
        )
    }

    fun clear() {
        entries.value = emptyList()
    }

    @Synchronized
    private fun _append(entry: LogEntry) {
        val updated = listOf(entry) + entries.value
        entries.value = if (updated.size > MAX_ENTRIES) {
            updated.take(MAX_ENTRIES)
        } else {
            updated
        }
    }
}
