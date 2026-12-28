package com.austinauyeung.nyuma.c9.core.logs

import com.austinauyeung.nyuma.c9.C9
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

object LogManager {
    private const val LOG_MAX_SIZE = 500
    private val sequence = AtomicLong()

    private val _logs = MutableStateFlow<List<LogEntry>>(emptyList())
    val logs: StateFlow<List<LogEntry>> = _logs.asStateFlow()

    data class LogEntry(
        val timestamp: Long = System.currentTimeMillis(),
        val level: Logger.Level,
        val message: String,
        val tag: String? = null,
        val id: Long = sequence.incrementAndGet(),
    ) {
        fun formattedTimestamp(): String = SimpleDateFormat("HH:mm:ss.SSS", Locale.US).format(Date(timestamp))
    }

    fun addLog(level: Logger.Level, message: String, tag: String? = null) {
        addLog(level, tag) { message }
    }

    internal inline fun addLog(level: Logger.Level, tag: String? = null, message: () -> String) {
        val settings = C9.getInstance().getSettingsFlow().value

        if (settings.collectLogs) {
            val entry = LogEntry(level = level, message = message(), tag = tag)

            append(entry)
        }
    }

    internal fun append(entry: LogEntry) {
        _logs.update { entries ->
            if (entries.size < LOG_MAX_SIZE) entries + entry
            else entries.drop(1) + entry
        }
    }

    fun clear() {
        _logs.value = emptyList()
    }
}
