package ai.storyteller.craftanything

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Small, privacy-conscious on-device diagnostic log. Logs stay in app-private storage. */
internal object AppErrorLog {
    private const val FILE_NAME = "wecandoit-error-log.txt"
    private const val MAX_BYTES = 512 * 1024
    private const val MAX_RECORDS = 100
    @Volatile private var installed = false

    @Synchronized fun install(context: Context) {
        if (installed) return
        installed = true
        val appContext = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching { record(appContext, "FATAL", "Uncaught exception on ${thread.name}", error) }
            previous?.uncaughtException(thread, error)
        }
    }

    @Synchronized fun record(context: Context, level: String, message: String, error: Throwable? = null) {
        runCatching {
            val file = File(context.applicationContext.filesDir, FILE_NAME)
            val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSSZ", Locale.US).format(Date())
            val details = buildString {
                append("\n===== $timestamp [$level] =====\n")
                append(message.take(2000)).append('\n')
                error?.let { append(android.util.Log.getStackTraceString(it).take(24000)).append('\n') }
            }
            file.appendText(details)
            if (file.length() > MAX_BYTES) {
                val lines = file.readLines()
                file.writeText(lines.takeLast(1200).joinToString("\n").takeLast(MAX_BYTES / 2))
            }
            // Keep the most recent records if a burst creates an unusually large log.
            val content = file.readText()
            val starts = Regex("(?m)^===== ").findAll(content).toList()
            if (starts.size > MAX_RECORDS) file.writeText(content.substring(starts[starts.size - MAX_RECORDS].range.first))
        }
    }

    fun read(context: Context): String =
        runCatching { File(context.applicationContext.filesDir, FILE_NAME).takeIf { it.isFile }?.readText().orEmpty() }
            .getOrDefault("아직 기록된 오류가 없습니다.")

    fun clear(context: Context) {
        runCatching { File(context.applicationContext.filesDir, FILE_NAME).delete() }
    }
}

@Composable
internal fun AppErrorLogScreen() {
    val context = LocalContext.current
    val logText = remember { mutableStateOf(AppErrorLog.read(context)) }
    val createDocument = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) runCatching {
            context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(AppErrorLog.read(context)) }
        }.onFailure { AppErrorLog.record(context, "ERROR", "오류 로그 내보내기 실패", it) }
    }
    LaunchedEffect(Unit) { logText.value = AppErrorLog.read(context) }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("오류 기록", style = MaterialTheme.typography.headlineSmall)
        Text("앱 내부에 최근 오류와 치명적 예외를 저장합니다. 로그에는 기기 내부 경로 등 민감한 정보가 포함될 수 있으니 공유 전에 확인하세요.")
        Card(modifier = Modifier.fillMaxWidth()) {
            Text(
                logText.value,
                modifier = Modifier.padding(12.dp),
                style = MaterialTheme.typography.bodySmall
            )
        }
        Button(onClick = {
            logText.value = AppErrorLog.read(context)
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("Wecandoit error log", logText.value))
        }, modifier = Modifier.fillMaxWidth()) { Text("오류 로그 복사") }
        Button(onClick = { createDocument.launch("wecandoit-error-log.txt") }, modifier = Modifier.fillMaxWidth()) {
            Text("파일로 내보내기")
        }
        TextButton(onClick = {
            AppErrorLog.clear(context)
            logText.value = AppErrorLog.read(context)
        }, modifier = Modifier.fillMaxWidth()) { Text("기록 삭제") }
    }
}
