from pathlib import Path
import shutil

root = Path("craft-anything-android/app/src/main/java/ai/storyteller/craftanything")
shutil.copyfile("scripts/ReaAndroidBridge.kt", root / "ReaAndroidBridge.kt")
builder = root / "ProjectBuilder.kt"
s = builder.read_text(encoding="utf-8")

old_state = '''    var reaEndpoint by remember { mutableStateOf("http://192.168.0.10:8765") }
    var reaToken by remember { mutableStateOf("") }
    var reaStatus by remember { mutableStateOf("REA 연결 안 됨") }
    var reaEvidence by remember { mutableStateOf("") }
    var selectedApk by remember { mutableStateOf<Uri?>(null) }
    val reaApkPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        selectedApk = uri
        if (uri != null) reaStatus = "APK 선택됨 · REA 정적 분석 대기"
    }'''
new_state = '''    var reaStatus by remember { mutableStateOf("기기 내 REA 대기 중") }
    var reaEvidence by remember { mutableStateOf("") }
    var selectedApk by remember { mutableStateOf<Uri?>(null) }
    val reaApkPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        selectedApk = uri
        if (uri != null) reaStatus = "APK 선택됨 · 기기 내 정적 분석 대기"
    }'''
if old_state in s:
    s = s.replace(old_state, new_state, 1)
elif "var reaEndpoint by remember" in s or "var reaToken by remember" in s:
    raise SystemExit("REA state differs from expected PC bridge block; refusing partial rewrite")

start = s.find('        Card(shape = RoundedCornerShape(16.dp)) { Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {\n            Text("REA Android 역분석 연결"')
end_marker = '        Text("② 분석 근거에 대한 추가 설명", style = MaterialTheme.typography.labelLarge)'
end = s.find(end_marker, start)
if start >= 0 and end > start:
    panel = '''        Card(shape = RoundedCornerShape(16.dp)) { Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("REA 온디바이스 역분석", style = MaterialTheme.typography.titleMedium)
            Text("선택한 APK를 이 Android 기기 안의 Rust 분석 엔진으로 처리합니다. PC 주소·PC 서버·외부 REA 브리지로 파일을 전송하지 않습니다. APK를 설치하거나 실행하지 않습니다.", style = MaterialTheme.typography.bodySmall)
            OutlinedButton(onClick = { reaApkPicker.launch("application/vnd.android.package-archive") }, modifier = Modifier.fillMaxWidth()) {
                Text(if (selectedApk == null) "분석할 APK 선택" else "APK 다시 선택")
            }
            Button(enabled = !busy && selectedApk != null, onClick = {
                val apk = selectedApk ?: return@Button
                busy = true
                reaStatus = "기기 내 Rust 엔진으로 APK 정적 분석 중…"
                activity.lifecycleScope.launch {
                    val result = withContext(Dispatchers.IO) {
                        runCatching { ReaAndroidBridge.analyze(activity, apk) }
                    }
                    busy = false
                    result.onSuccess {
                        reaEvidence = it
                        reaStatus = "온디바이스 정적 분석 완료 · 근거 ${it.length}자"
                    }.onFailure { reaStatus = "기기 내 REA 분석 실패: ${it.message}" }
                }
            }, modifier = Modifier.fillMaxWidth()) { Text("기기에서 REA 분석 실행") }
            Text(reaStatus, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
        } }
'''
    s = s[:start] + panel + s[end:]
elif "REA Android 역분석 연결" in s or "REA 호스트 주소" in s:
    raise SystemExit("Could not locate PC REA panel boundaries")

builder.write_text(s, encoding="utf-8")

# The REA path is now local JNI and does not need cleartext HTTP.
manifest = Path("craft-anything-android/app/src/main/AndroidManifest.xml")
m = manifest.read_text(encoding="utf-8")
m = m.replace(' android:usesCleartextTraffic="true"', '')
manifest.write_text(m, encoding="utf-8")
