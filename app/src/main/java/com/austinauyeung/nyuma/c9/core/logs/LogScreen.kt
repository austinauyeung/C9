package com.austinauyeung.nyuma.c9.core.logs

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.austinauyeung.nyuma.c9.C9
import com.austinauyeung.nyuma.c9.core.util.SystemInfoUtil
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Basic console for real-time logs.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LogScreen(
    onNavigateBack: () -> Unit,
) {
    val logs by LogManager.logs.collectAsState()
    val listState = rememberLazyListState()
    val context = LocalContext.current

    val scope = rememberCoroutineScope()
    var confirmCopy by remember { mutableStateOf(false) }

    fun copy(redact: Boolean) {
        confirmCopy = false
        scope.launch {
            try {
                copyLogsToClipboard(context, logs, redact)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Toast.makeText(context, "Could not copy diagnostics", Toast.LENGTH_SHORT).show()
            }
        }
    }
    if (confirmCopy) {
        AlertDialog(
            onDismissRequest = { confirmCopy = false },
            title = { Text("Copy diagnostics?") },
            text = { Text("Full logs may contain key presses, paths and app names. A redacted copy omits settings and message text.") },
            confirmButton = { TextButton(onClick = { copy(true) }) { Text("Copy redacted") } },
            dismissButton = { TextButton(onClick = { copy(false) }) { Text("Copy full logs") } },
        )
    }

    LaunchedEffect(logs.lastOrNull()?.id) {
        if (logs.isNotEmpty()) {
            listState.animateScrollToItem(logs.size - 1)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Application Logs") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                        )
                    }
                },
            )
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(Color(0xFF202020))
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                userScrollEnabled = false
            ) {
                items(logs, key = { it.id }) { logEntry ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = formatLogEntry(logEntry),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            color = Color.White
                        )
                    }
                }
            }

            Button(
                onClick = { confirmCopy = true },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF505050),
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text("Copy")
                }
            }
        }
    }
}

private fun formatLogEntry(logEntry: LogManager.LogEntry): AnnotatedString {
    return buildAnnotatedString {
        pushStyle(SpanStyle(color = Color.Gray))
        append("[${logEntry.formattedTimestamp()}]")
        append(" ")
        pop()

        val (levelChar, levelColor) = when (logEntry.level) {
            Logger.Level.VERBOSE -> "V" to Color.Gray
            Logger.Level.DEBUG -> "D" to Color.Cyan
            Logger.Level.INFO -> "I" to Color.Green
            Logger.Level.WARNING -> "W" to Color.Yellow
            Logger.Level.ERROR -> "E" to Color.Red
        }
        pushStyle(SpanStyle(color = levelColor, fontWeight = FontWeight.Bold))
        append("[$levelChar]")
        pop()

        append(" ")
        pushStyle(SpanStyle(color = Color.White))
        append(logEntry.message)
        pop()
    }
}

private suspend fun copyLogsToClipboard(context: Context, logs: List<LogManager.LogEntry>, redact: Boolean) {
    val formattedLogs = withContext(Dispatchers.IO) {
        buildString {
            appendLine("--- SYSTEM INFORMATION ---")
            appendLine(SystemInfoUtil.getDeviceInfo(context))
            if (!redact) {
                appendLine("\n--- USER SETTINGS ---")
                appendLine(C9.getInstance().settingsRepository.exportSettings())
            }
            appendLine("\n--- LOG ENTRIES ---")
            logs.forEach { log ->
                val message = if (redact) "[redacted]" else log.message
                appendLine("[${log.formattedTimestamp()}] [${log.level.name.first()}] $message")
            }
        }
    }

    val clipboard = checkNotNull(ContextCompat.getSystemService(context, ClipboardManager::class.java))
    clipboard.setPrimaryClip(ClipData.newPlainText("Logs with system info", formattedLogs))
    Toast.makeText(context, "Logs copied", Toast.LENGTH_SHORT).show()
}
