package ai.storyteller.craftanything

import android.content.ClipData
import android.content.Context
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
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** File-backed helpers are pure JVM so retention and formatting can be unit-tested. */
internal object AppErrorLogStorage {
    const val MAX_BYTES = 512 * 1024L
    const val MAX_RECORDS = 100

    fun append(file: File, timestamp: String, level: String, message: String, error: Throwable? = null) {
        file.parentFile?.mkdirs()
        val details = buildString {
            append("\n===== $timestamp [$level] =====\n")
            append(message.take(2000)).append('\n')
            error?.let {
                val writer = StringWriter()
                it.printStackTrace(PrintWriter(writer))
                append(writer.toString().take(24000)).append('\n')
            }
        }
        file.appendText(details)
        trim(file)
    }

    fun read(file: File): String = if (file.isFile) file.readText() else "아직 기록된 오류가 없습니다."

    fun trim(file: File) {
        if (!file.isFile) return
        if (file.length() > MAX_BYTES) {
            val content = file.readText()
            file.writeText(content.takeLast((MAX_BYTES / 2).toInt()))
        }
        val content = file.readText()
        val starts = Regex("(?m)^===== ").findAll(content).toList()
        if (starts.size > MAX_RECORDS) file.writeText(content.substring(starts[starts.size - MAX_RECORDS].range.first))
    }
}

/** On-device diagnostics. Records stay in app-private storage unless explicitly exported. */
internal object AppErrorLog {
    private const val FILE_NAME = "wecandoit-error-log.txt"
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

    fun record(context: Context, level: String, message: String, error: Throwable? = null) {
        runCatching {
            val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSSZ", Locale.US).format(Date())
            AppErrorLogStorage.append(File(context.applicationContext.filesDir, FILE_NAME), timestamp, level, message, error)
        }
    }

    fun read(context: Context): String =
        runCatching { AppErrorLogStorage.read(File(context.applicationContext.filesDir, FILE_NAME)) }
            .getOrDefault("오류 기록을 읽지 못했습니다.")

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
            Text(logText.value, modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall)
        }
        Button(onClick = { logText.value = AppErrorLog.read(context) }, modifier = Modifier.fillMaxWidth()) {
            Text("기록 새로고침")
        }
        Button(onClick = {
            AppErrorLog.record(context, "TEST", "사용자가 요청한 오류 기록 테스트", IllegalStateException("진단 화면 테스트 예외"))
            logText.value = AppErrorLog.read(context)
        }, modifier = Modifier.fillMaxWidth()) {
            Text("테스트 오류 기록 추가")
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
