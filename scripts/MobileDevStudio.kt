package ai.storyteller.craftanything

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit

@Composable
internal fun MobileDevStudioScreen(
    activity: MainActivity,
    modifier: Modifier = Modifier,
    onOpenBuilder: () -> Unit
) {
    val root = remember(activity) { File(activity.filesDir, "generated-project") }
    val scope = rememberCoroutineScope()
    var entries by remember { mutableStateOf(emptyList<File>()) }
    var fileQuery by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf<File?>(null) }
    var editorText by remember { mutableStateOf("") }
    var command by remember { mutableStateOf("pwd && ls -la") }
    var terminalOutput by remember { mutableStateOf("WECANDOG 내장 터미널\n작업 폴더: ${root.absolutePath}\n앱 샌드박스 권한으로 명령을 실행합니다.") }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("프로젝트를 열거나 새로 생성하세요.") }

    fun refresh() {
        root.mkdirs()
        val rootPath = root.canonicalPath + File.separator
        entries = root.walkTopDown()
            .filter { file -> file.isFile && runCatching { file.canonicalPath.startsWith(rootPath) }.getOrDefault(false) }
            .take(250).toList()
        if (selected != null) {
            val current = entries.firstOrNull { it == selected }
            if (current == null) { selected = null; editorText = "" }
        }
    }
    LaunchedEffect(root) { refresh() }
    val visibleEntries = entries.filter {
        it.relativeTo(root).invariantSeparatorsPath.contains(fileQuery.trim(), ignoreCase = true)
    }

    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("모바일 개발실", style = MaterialTheme.typography.headlineSmall)
        Text("프로젝트 파일 편집기 + 앱 샌드박스 터미널", style = MaterialTheme.typography.bodyMedium)
        Card {
            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("프로젝트 파일", style = MaterialTheme.typography.titleMedium)
                Text(if (root.exists()) root.absolutePath else "아직 생성된 프로젝트가 없습니다.", style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = fileQuery,
                    onValueChange = { fileQuery = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("파일 이름 또는 경로 검색") }
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { refresh(); status = "파일 목록을 새로 고쳤습니다." }) { Text("새로고침") }
                    Button(onClick = onOpenBuilder) { Text("AI로 앱 만들기") }
                }
                if (entries.isEmpty()) Text("파일이 없습니다. 먼저 AI 앱 제작에서 프로젝트를 생성하세요.", style = MaterialTheme.typography.bodySmall)
                else if (visibleEntries.isEmpty()) Text("검색 결과가 없습니다.", style = MaterialTheme.typography.bodySmall)
                visibleEntries.forEach { file ->
                    val relative = file.relativeTo(root).invariantSeparatorsPath
                    TextButton(
                        onClick = {
                            val opened = runCatching {
                                require(file.canonicalPath.startsWith(root.canonicalPath + File.separator)) { "프로젝트 폴더 밖의 파일은 열 수 없습니다." }
                                require(file.length() <= 512 * 1024) { "512KiB 이하의 텍스트 파일만 편집할 수 있습니다." }
                                val content = file.readText()
                                require(!content.contains('\u0000')) { "바이너리 파일은 편집할 수 없습니다." }
                                content
                            }
                            opened.onSuccess { content ->
                                selected = file
                                editorText = content
                                status = "열림: $relative"
                            }.onFailure { error ->
                                status = "파일을 열 수 없습니다: ${error.message}"
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (selected == file) "● $relative" else relative, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }
        Card {
            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("코드 편집기", style = MaterialTheme.typography.titleMedium)
                Text(selected?.relativeTo(root)?.invariantSeparatorsPath ?: "파일을 선택하세요.", style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = editorText,
                    onValueChange = { editorText = it },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 8,
                    maxLines = 18,
                    enabled = selected != null,
                    label = { Text("파일 내용") }
                )
                Button(
                    enabled = selected != null && !busy,
                    onClick = {
                        val file = selected ?: return@Button
                        scope.launch {
                            busy = true
                            val result = withContext(Dispatchers.IO) {
                                runCatching {
                                    require(editorText.toByteArray(Charsets.UTF_8).size <= 512 * 1024) { "파일은 512KiB까지 저장할 수 있습니다." }
                                    require(file.canonicalPath.startsWith(root.canonicalPath + File.separator)) { "프로젝트 폴더 밖에는 저장할 수 없습니다." }
                                    file.writeText(editorText)
                                }
                            }
                            status = result.fold({ "저장 완료: ${file.name}" }, { "저장 실패: ${it.message}" })
                            busy = false
                            refresh()
                        }
                    }
                ) { Text("파일 저장") }
            }
        }
        Card {
            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Text("내장 터미널", style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = { terminalOutput = "터미널 출력이 초기화되었습니다.\\n" }, enabled = !busy) {
                        Text("출력 지우기")
                    }
                }
                Text("명령은 WECANDOG 앱의 개인 프로젝트 폴더를 기준으로 실행됩니다. 루트 권한이나 Termux 패키지 저장소를 제공하는 것은 아닙니다.", style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = command,
                    onValueChange = { command = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("명령어") },
                    singleLine = true
                )
                Button(
                    enabled = !busy && command.isNotBlank(),
                    onClick = {
                        val cmd = command.trim()
                        scope.launch {
                            busy = true
                            terminalOutput += "\n$ $cmd\n"
                            val result = withContext(Dispatchers.IO) {
                                runCatching {
                                    root.mkdirs()
                                    val process = ProcessBuilder("/system/bin/sh", "-c", cmd)
                                        .directory(root)
                                        .redirectErrorStream(true)
                                        .start()
                                    val captured = ByteArrayOutputStream(32 * 1024)
                                    var truncated = false
                                    val reader = Thread {
                                        process.inputStream.use { input ->
                                            val buffer = ByteArray(4096)
                                            while (true) {
                                                val count = input.read(buffer)
                                                if (count < 0) break
                                                val remaining = 32 * 1024 - captured.size()
                                                if (remaining > 0) captured.write(buffer, 0, minOf(count, remaining))
                                                if (count > remaining) truncated = true
                                            }
                                        }
                                    }.apply { isDaemon = true; start() }
                                    val finished = process.waitFor(10, TimeUnit.SECONDS)
                                    if (!finished) {
                                        process.destroyForcibly()
                                        process.waitFor(1, TimeUnit.SECONDS)
                                    }
                                    reader.join(1000)
                                    String(captured.toByteArray(), Charsets.UTF_8) +
                                        (if (truncated) "\n[출력 32KiB 제한]" else "") +
                                        (if (finished) "\n종료 코드: ${process.exitValue()}\n" else "\n명령 실행 시간 초과(10초).\n")
                                }
                            }
                            terminalOutput = (terminalOutput + result.getOrElse { "실행 오류: ${it.message}\n" }).takeLast(16000)
                            busy = false
                            refresh()
                        }
                    }
                ) { Text(if (busy) "실행 중…" else "실행") }
                Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.medium) {
                    Text(
                        terminalOutput,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 100.dp, max = 260.dp).padding(10.dp),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
        Card {
            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Android APK 빌드", style = MaterialTheme.typography.titleMedium)
                Text("현재 앱 내부에는 JDK·Android SDK·NDK가 설치되어 있지 않습니다. 따라서 이 터미널이 곧바로 기기 내 Gradle 빌드를 보장하지는 않습니다. APK 생성은 앱 제작 화면의 GitHub Actions 원격 빌드 경로를 사용합니다.", style = MaterialTheme.typography.bodySmall)
                Button(onClick = onOpenBuilder) { Text("프로젝트 빌드 화면 열기") }
            }
        }
        Text(status, style = MaterialTheme.typography.bodySmall)
    }
}
