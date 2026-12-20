package ai.storyteller.craftanything
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine
import java.io.File
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

private const val MAX_REMOTE_AI_REPAIR_ATTEMPTS = 20

private class GeneratedProjectStore(private val activity: MainActivity) {
    private val root = File(activity.filesDir, "generated-project")
    fun save(raw: String): Int {
        var text = raw.trim()
        if (text.startsWith(96.toChar())) text = text.substringAfter('\n').substringBeforeLast(96.toChar()).trim()
        val json = JSONObject(text)
        val files = json.optJSONArray("files") ?: error("AI 응답에 files 목록이 없습니다.")
        require(files.length() in 1..30) { "파일은 1~30개까지 허용됩니다." }
        val staging = File(activity.filesDir, "generated-project-staging")
        staging.deleteRecursively()
        check(staging.mkdirs()) { "임시 프로젝트 폴더를 만들 수 없습니다." }
        var total = 0L
        val seen = mutableSetOf<String>()
        for (i in 0 until files.length()) {
            val item = files.getJSONObject(i)
            val path = item.getString("path").replace('\\', '/')
            require(path.isNotBlank() && !path.startsWith('/') && !Regex("^[A-Za-z]:").containsMatchIn(path) &&
                path.split('/').none { it == ".." || it == "." || it.isBlank() }) { "잘못된 경로: $path" }
            require(seen.add(path)) { "중복된 파일 경로: $path" }
            val out = File(staging, path)
            require(out.canonicalPath.startsWith(staging.canonicalPath + File.separator)) { "허용되지 않는 파일 경로: $path" }
            val body = item.getString("content")
            total += body.toByteArray(Charsets.UTF_8).size
            require(total <= 2L * 1024 * 1024) { "프로젝트는 2MiB까지 허용됩니다." }
            out.parentFile?.mkdirs()
            out.writeText(body)
        }
        validateAndroidProject(staging)
        writeBuildSupport(staging)
        val manifest = JSONObject()
            .put("name", json.optString("name", "MyApp"))
            .put("fileCount", seen.size)
            .put("sourceBytes", total)
            .put("createdAt", System.currentTimeMillis())
            .put("status", "SOURCE_READY")
        File(staging, "CRAFT_PROJECT.json").writeText(manifest.toString(2))
        File(staging, ".wecandoit-project").writeText("Wecandoit generated Android project\\n")
        val backup = File(activity.filesDir, "generated-project-backup")
        backup.deleteRecursively()
        if (root.exists()) check(root.renameTo(backup)) { "기존 프로젝트를 백업할 수 없습니다." }
        if (!staging.renameTo(root)) {
            if (backup.exists()) backup.renameTo(root)
            error("프로젝트 저장 실패")
        }
        backup.deleteRecursively()
        return seen.size
    }
    /** Structural preflight only; this does not claim a successful Gradle build. */
    private fun validateAndroidProject(dir: File) {
        fun required(path: String): String {
            val file = File(dir, path)
            require(file.isFile && file.length() > 0L) { "필수 파일이 없습니다: $path" }
            return file.readText()
        }
        val settings = required("settings.gradle.kts")
        val rootBuild = required("build.gradle.kts")
        val appBuild = required("app/build.gradle.kts")
        require(Regex("testInstrumentationRunner\\s*=\\s*\"androidx\\.test\\.runner\\.AndroidJUnitRunner\"").containsMatchIn(appBuild)) {
            "아이콘 시각 검사를 위한 AndroidJUnitRunner 설정이 없습니다."
        }
        require(Regex("androidx\\.test:runner").containsMatchIn(appBuild) &&
            Regex("androidx\\.test\\.ext:junit").containsMatchIn(appBuild)) {
            "아이콘 계측 테스트용 AndroidX Test 의존성이 없습니다."
        }
        val iconTest = File(dir, "app/src/androidTest")
        val iconTestFiles = iconTest.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()
        require(iconTestFiles.any { file ->
            val body = file.readText()
            body.contains("LauncherIconRenderingTest") && body.contains("getApplicationIcon") &&
                body.contains("Bitmap") && body.contains("icon-review")
        }) { "실제 앱 아이콘을 32/40/48dp로 렌더링하는 LauncherIconRenderingTest가 없습니다." }
        require(Regex("androidx\\.test:uiautomator").containsMatchIn(appBuild)) {
            "기능 인수 테스트를 위한 AndroidX UIAutomator 의존성이 없습니다."
        }
        val acceptanceFile = required("CRAFT_ACCEPTANCE_TESTS.json")
        val acceptanceRequirements = JSONObject(acceptanceFile).optJSONArray("requirements")
            ?: error("CRAFT_ACCEPTANCE_TESTS.json에 requirements 배열이 없습니다.")
        require(acceptanceRequirements.length() in 1..12) {
            "사용자 핵심 요구사항별 인수 테스트를 1~12개 선언해야 합니다."
        }
        val acceptanceIds = mutableSetOf<String>()
        for (index in 0 until acceptanceRequirements.length()) {
            val requirement = acceptanceRequirements.getJSONObject(index)
            val id = requirement.optString("id").trim()
            val description = requirement.optString("description").trim()
            val testPath = requirement.optString("testFile").replace('\\', '/')
            val testClass = requirement.optString("testClass").trim()
            val testMethod = requirement.optString("testMethod").trim()
            require(id.matches(Regex("[A-Za-z0-9_-]{1,64}")) && acceptanceIds.add(id)) {
                "인수 테스트 ID가 비어 있거나 중복되었습니다: $id"
            }
            require(description.isNotBlank()) { "인수 테스트 설명이 비어 있습니다: $id" }
            require(testPath.startsWith("app/src/androidTest/") && testPath.endsWith(".kt") &&
                testPath.split('/').none { it == ".." || it == "." || it.isBlank() }) {
                "인수 테스트 파일 경로가 허용되지 않습니다: $testPath"
            }
            require(testClass.matches(Regex("[A-Za-z_][A-Za-z0-9_]*")) &&
                testMethod.matches(Regex("[A-Za-z_][A-Za-z0-9_]*"))) {
                "인수 테스트 클래스/메서드 이름이 올바르지 않습니다: $id"
            }
            val testSourceFile = File(dir, testPath)
            require(testSourceFile.isFile && testSourceFile.canonicalPath.startsWith(dir.canonicalPath + File.separator)) {
                "인수 테스트 소스 파일이 없습니다: $testPath"
            }
            val testSource = testSourceFile.readText()
            require(Regex("\\bclass\\s+${Regex.escape(testClass)}\\b").containsMatchIn(testSource) &&
                Regex("@Test[\\s\\S]{0,300}\\bfun\\s+${Regex.escape(testMethod)}\\s*\\(").containsMatchIn(testSource)) {
                "요구사항 $id 에 연결된 @Test 메서드를 찾을 수 없습니다: $testClass.$testMethod"
            }
            require(Regex("\\b(assert|check|onView|onNode|findObject|waitForIdle)\\b").containsMatchIn(testSource)) {
                "인수 테스트에 실제 검증 또는 UI 상호작용이 없습니다: $id"
            }
        }
        val manifest = required("app/src/main/AndroidManifest.xml")
        val launcherIcon = Regex("android:icon\\s*=\\s*\"@mipmap/([A-Za-z0-9_]+)\"").find(manifest)?.groupValues?.get(1)
            ?: error("Manifest의 android:icon이 @mipmap 리소스를 가리키지 않습니다.")
        val iconXmlFile = File(dir, "app/src/main/res/mipmap-anydpi-v26/$launcherIcon.xml")
        require(iconXmlFile.isFile && iconXmlFile.length() > 0L) { "Android adaptive launcher icon XML이 없습니다." }
        val iconXml = iconXmlFile.readText()
        require(Regex("<adaptive-icon\\b").containsMatchIn(iconXml) && Regex("<foreground\\b").containsMatchIn(iconXml) && Regex("<background\\b").containsMatchIn(iconXml)) { "런처 아이콘은 foreground/background를 분리한 adaptive-icon이어야 합니다." }
        val foregroundRef = Regex("android:drawable\\s*=\\s*\"@drawable/([A-Za-z0-9_]+)\"").find(iconXml)?.groupValues?.get(1)
            ?: error("적응형 아이콘 foreground drawable이 없습니다.")
        val foreground = File(dir, "app/src/main/res/drawable/$foregroundRef.xml")
        require(foreground.isFile) { "런처 아이콘 foreground 파일이 없습니다." }
        val foregroundXml = foreground.readText()
        require(Regex("<vector\\b").containsMatchIn(foregroundXml) &&
            Regex("android:viewportWidth=\"108\"").containsMatchIn(foregroundXml) &&
            Regex("android:viewportHeight=\"108\"").containsMatchIn(foregroundXml) &&
            Regex("<path\\b").containsMatchIn(foregroundXml) &&
            Regex("android:pathData=\"[^\"]+\"").containsMatchIn(foregroundXml)) {
            "런처 아이콘 foreground는 108x108 viewport와 실제 path가 있는 VectorDrawable이어야 합니다."
        }
        val legacyIcon = File(dir, "app/src/main/res/mipmap-anydpi/ic_launcher.xml")
        require(legacyIcon.isFile && Regex("<vector\\b").containsMatchIn(legacyIcon.readText())) {
            "Android 7 이하용 mipmap-anydpi/ic_launcher.xml VectorDrawable fallback이 없습니다."
        }
        val backgroundRef = Regex("<background[^>]*android:drawable\\s*=\\s*\"@color/([A-Za-z0-9_]+)\"").find(iconXml)?.groupValues?.get(1)
            ?: error("적응형 아이콘 background color가 없습니다.")
        val valuesDir = File(dir, "app/src/main/res/values")
        require(valuesDir.listFiles()?.filter { it.extension == "xml" }?.any { Regex("<color\\s+name=\"$backgroundRef\"").containsMatchIn(it.readText()) } == true) { "런처 아이콘 배경색 리소스가 없습니다: $backgroundRef" }
        require(Regex("include\\s*\\(.*app").containsMatchIn(settings)) { "settings.gradle.kts에 app 모듈이 없습니다." }
        require(Regex("com\\.android\\.application").containsMatchIn(rootBuild + "\\n" + appBuild)) { "Android application Gradle 플러그인이 없습니다." }
        require(Regex("compileSdk\\s*(=\\s*)?\\d+").containsMatchIn(appBuild)) { "compileSdk 설정이 없습니다." }
        require(Regex("namespace\\s*=\\s*\"[A-Za-z_][A-Za-z0-9_.]*\"").containsMatchIn(appBuild)) { "유효한 namespace가 없습니다." }
        require(Regex("<manifest\\b").containsMatchIn(manifest) && Regex("<application\\b").containsMatchIn(manifest)) { "Manifest에 manifest/application 선언이 없습니다." }
        require(Regex("<activity[\\s\\S]*?android:name=\"[^\"]+\"").containsMatchIn(manifest)) { "Manifest에 Activity 진입점이 없습니다." }
        require(Regex("<action[^>]+android:name=\"android.intent.action.MAIN\"").containsMatchIn(manifest) && Regex("<category[^>]+android:name=\"android.intent.category.LAUNCHER\"").containsMatchIn(manifest)) { "Manifest에 MAIN/LAUNCHER 실행 인텐트가 없습니다." }
        val sourceRoot = File(dir, "app/src/main")
        val kotlinFiles = sourceRoot.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()
        require(kotlinFiles.isNotEmpty()) { "app/src/main 아래 Kotlin 소스가 없습니다." }
        require(kotlinFiles.any { it.relativeTo(sourceRoot).invariantSeparatorsPath.startsWith("java/") }) { "app/src/main/java 아래 Kotlin 진입 소스가 없습니다." }
        require(kotlinFiles.none { it.length() == 0L }) { "비어 있는 Kotlin 소스 파일이 있습니다." }
    }
    private fun writeBuildSupport(dir: File) {
        val script = """#!/usr/bin/env bash
set -euo pipefail
if [ ! -f settings.gradle.kts ] || [ ! -f app/build.gradle.kts ]; then
  echo "Android Gradle 프로젝트 파일이 없습니다." >&2
  exit 2
fi
if [ ! -x ./gradlew ]; then
  echo "Gradle wrapper가 없습니다. GitHub Actions 빌드를 사용하세요." >&2
  exit 3
fi
./gradlew --no-daemon assembleDebug
find app/build/outputs/apk/debug -maxdepth 1 -name '*.apk' -print
"""
        val workflow = """name: Build generated Android project
on:
  workflow_dispatch:
  push:
    branches: [ main, master ]
permissions:
  contents: read
jobs:
  build:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-java@v4
        with:
          distribution: temurin
          java-version: '17'
      - uses: android-actions/setup-android@v3
      - name: Install Android SDK
        run: sdkmanager "platform-tools" "platforms;android-35" "build-tools;35.0.0"
      - name: Prepare Gradle wrapper
        run: |
          if [ ! -f gradlew ]; then gradle wrapper --gradle-version 8.9; fi
          chmod +x gradlew
      - name: Build and unit-test Android project
        run: ./gradlew --no-daemon :app:assembleDebug :app:testDebugUnitTest
      - name: Install and launch on Android emulator
        uses: ReactiveCircus/android-emulator-runner@v2
        with:
          api-level: 35
          arch: x86_64
          profile: pixel_2
          script: |
            ./gradlew --no-daemon :app:connectedDebugAndroidTest
            APK="$(find app/build/outputs/apk/debug -maxdepth 1 -name '*.apk' | head -n 1)"
            test -n "$APK"
            APP_ID="$(grep -E 'applicationId[[:space:]]*=' app/build.gradle.kts | head -n 1 | sed -E 's/.*applicationId[[:space:]]*=[[:space:]]*"([^"]+)".*/\1/')"
            if [ -z "$APP_ID" ]; then
              APP_ID="$(grep -E 'namespace[[:space:]]*=' app/build.gradle.kts | head -n 1 | sed -E 's/.*namespace[[:space:]]*=[[:space:]]*"([^"]+)".*/\1/')"
            fi
            test -n "$APP_ID"
            "$ANDROID_HOME/build-tools/35.0.0/aapt" dump badging "$APK" | grep -E "^application:.*icon="
            adb install "$APK"
            adb shell monkey -p "$APP_ID" 1
            sleep 8
            adb shell screencap -p /sdcard/craft-anything-smoke.png
            adb pull /sdcard/craft-anything-smoke.png craft-anything-smoke.png
            mkdir -p icon-review
            adb pull "/sdcard/Android/data/$APP_ID/files/icon-review/." icon-review/
      - name: Upload generated Android validation evidence
        if: always()
        uses: actions/upload-artifact@v4
        with:
          name: generated-android-validation
          path: |
            app/build/outputs/apk/debug/*.apk
            app/build/outputs/androidTest-results/connected/**/*.xml
            app/build/reports/androidTests/connected/**/*.html
            craft-anything-smoke.png
            icon-review/*.png
            CRAFT_ACCEPTANCE_TESTS.json
          if-no-files-found: error
"""
        val readme = """# Generated Android project
This project was generated from the Craft Anything Android app.
## Build
Run bash build-apk.sh in an environment with JDK 17, Android SDK and Gradle.
Or push this project to GitHub and run the workflow in .github/workflows/android.yml.
The workflow runs unit tests, requirement-linked Android instrumentation acceptance tests, builds a debug APK, installs and launches it in an Android emulator, captures a smoke-test screenshot, and uploads the APK, screenshot, and test reports as generated-android-validation. CRAFT_ACCEPTANCE_TESTS.json maps each core user requirement to an actual @Test method; structural preflight rejects missing or unlinked acceptance tests. This smoke test verifies launch only; it does not prove feature correctness or visual similarity. The build also verifies the packaged launcher icon. The connected Android instrumentation test renders the packaged launcher icon at 32dp, 40dp and 48dp and stores PNG previews in icon-review/. These images are for human visual review, not an automatic aesthetic score. Review them on Galaxy Z Fold cover and unfolded launchers; the CI emulator cannot reproduce Samsung One UI launcher masks exactly.
The app performs a structural preflight only. Only a successful GitHub Actions build proves APK compilation.
"""
        File(dir, "build-apk.sh").writeText(script)
        File(dir, "build-apk.sh").setExecutable(true)
        File(dir, ".github/workflows").mkdirs()
        File(dir, ".github/workflows/android.yml").writeText(workflow)
        if (!File(dir, "README.md").exists()) File(dir, "README.md").writeText(readme)
    }

    fun context(): String = if (!root.exists()) "없음" else root.walkTopDown().filter { it.isFile }.take(30).joinToString("\n\n") {
        "FILE: ${it.relativeTo(root).invariantSeparatorsPath}\n${runCatching { it.readText().take(8000) }.getOrDefault("[binary]")}"
    }.take(40000)
    suspend fun export(uri: Uri) = withContext(Dispatchers.IO) {
        require(root.exists()) { "먼저 프로젝트를 생성하세요." }
        activity.contentResolver.openOutputStream(uri)?.use { stream ->
            ZipOutputStream(stream).use { zip ->
                root.walkTopDown().filter { it.isFile }.forEach { f ->
                    zip.putNextEntry(ZipEntry("generated-project/${f.relativeTo(root).invariantSeparatorsPath}"))
                    f.inputStream().use { it.copyTo(zip) }; zip.closeEntry()
                }
            }
        } ?: error("저장 위치를 열 수 없습니다.")
    }
    fun exists() = root.exists()
    fun rootDir(): File = root
}

@Composable
internal fun ProjectBuilderScreen(activity: MainActivity, settings: AiSettings, referenceName: String, referenceEvidence: String, onSettings: () -> Unit) {
    val store = remember(activity) { GeneratedProjectStore(activity) }
    val workflow = remember(activity) { CraftWorkflowStore(activity) }
    val orchestrator = remember(activity, workflow, store, settings) {
        CraftAgentOrchestrator(workflow, { p, callback ->
            activity.askAi(null, settings, p, "", false) { response ->
                callback(response)
            }
        }, store::save)
    }
    var request by remember { mutableStateOf("내가 설명한 목적에 맞는 완성도 높은 Android 앱을 만들어 줘. 핵심 화면, 실제 동작, 오류 처리와 사용 방법까지 구현해 줘.") }
    var referenceNotes by remember { mutableStateOf("") }
    var deepAnalysis by remember { mutableStateOf(true) }
    var cleanRoom by remember { mutableStateOf(true) }
    var projectName by remember { mutableStateOf("MyApp") }
    var stage by remember { mutableStateOf("대기 중") }
    var message by remember { mutableStateOf("") }
    var count by remember { mutableIntStateOf(0) }
    var reviewRoundsCompleted by remember { mutableIntStateOf(0) }
    var targetPercent by remember { mutableIntStateOf(95) }
    var finalAiScore by remember { mutableIntStateOf(0) }
    var targetReached by remember { mutableStateOf(false) }
    var remainingIssues by remember { mutableStateOf(emptyList<String>()) }
    var reviewBlockers by remember { mutableStateOf(emptyList<String>()) }
    var reviewCategoryScores by remember { mutableStateOf(emptyMap<String, Int>()) }
    var githubOwner by remember { mutableStateOf("") }
    var githubRepo by remember { mutableStateOf("") }
    var githubToken by remember { mutableStateOf("") }
    val mcpBridgeClient = remember(activity) { McpBridgeClient() }
    var mcpBridgeUrl by remember { mutableStateOf("") }
    var mcpApiToken by remember { mutableStateOf("") }
    var mcpApprovalToken by remember { mutableStateOf("") }
    var mcpTools by remember { mutableStateOf(emptyList<McpBridgeTool>()) }
    var mcpToolName by remember { mutableStateOf("") }
    var mcpArguments by remember { mutableStateOf("{}") }
    var mcpResult by remember { mutableStateOf("") }
    var mcpBusy by remember { mutableStateOf(false) }
    var remoteBuildBusy by remember { mutableStateOf(false) }
    var remoteBuildMessage by remember { mutableStateOf("") }
    var remoteApk by remember { mutableStateOf<File?>(null) }
    var goalEvaluation by remember { mutableStateOf(workflow.goalEvaluation()) }
    val apkExportPicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/vnd.android.package-archive")) { uri ->
        val apk = remoteApk
        if (uri != null && apk != null) {
            activity.lifecycleScope.launch {
                val copied = runCatching {
                    withContext(Dispatchers.IO) {
                        activity.contentResolver.openOutputStream(uri)?.use { out -> apk.inputStream().use { it.copyTo(out) } }
                            ?: error("APK 저장 위치를 열 수 없습니다.")
                    }
                }
                remoteBuildMessage = copied.fold({ "APK 저장 완료" }, { "APK 저장 실패: ${it.message}" })
            }
        }
    }

    var busy by remember { mutableStateOf(false) }
    val exportPicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) { busy = true; activity.lifecycleScope.launch {
            val r = runCatching { store.export(uri) }; busy = false
            stage = if (r.isSuccess) "소스 ZIP 저장 완료" else "저장 실패: ${r.exceptionOrNull()?.message}"
        } }
    }
    fun prompt(refine: Boolean, round: Int = 1): String {
        val existing = if (refine) store.context() else "없음"
        return """너는 Cloud Anything 모바일의 범용 Android 앱 제작 에이전트다. 게임에 한정하지 말고 사용자가 요청한 앱의 목적과 실제 사용 흐름에 맞춰 아래 단계를 엄격히 지켜라.
1) Study: 참고자료에서 화면 구조, 핵심 흐름, 입력, 상태, 화면 전환, 콘텐츠를 근거와 함께 정리한다. 확인하지 못한 것은 추측하지 말고 미확인으로 표시한다.
2) Build: 원본 코드나 상표/캐릭터/저작물을 복사하지 말고, 사용자의 별도 요구사항을 우선해 독립적인 프로젝트를 만든다.
3) Check: 파일 구성, Android manifest, Gradle 설정, Kotlin 소스의 누락·불일치·명백한 컴파일 위험을 점검한다. 실행하지 않은 빌드는 성공했다고 쓰지 않는다.
4) Refine: 점검에서 찾은 구체적인 문제를 수정하고 전체 파일을 다시 출력한다.
참고자료와 사용자 요구사항은 서로 다른 정보로 취급한다.
프로젝트 이름: $projectName
사용자 요구사항(새 기능·변경 지시): $request
참고 파일: ${referenceName.ifBlank { "없음" }}
참고 분석 정보(원본에서 관찰한 사실): ${referenceEvidence.take(if (deepAnalysis) 24000 else 10000)}
사용자가 추가한 참고 설명: $referenceNotes
분석 모드: ${if (deepAnalysis) "심층 분석" else "간편 분석"}
독립 제작 모드: ${if (cleanRoom) "클린룸(원본 코드·리소스 복사 금지)" else "기능 아이디어 참고(복제 금지 원칙 유지)"}
기존 프로젝트: ${existing.take(30000)}
개선 반복: $round / 목표 점수 도달 또는 안전 한도 20회
이번 점검 목표: 파일 간 패키지명·Manifest·Gradle 플러그인과 의존성·진입 Activity·Compose 사용·리소스 참조를 서로 대조하고, 발견한 문제를 실제 코드에서 고친다. 빌드 로그나 기기 실행 결과가 제공되지 않았다면 컴파일·실행 성공 여부는 미확인으로 남긴다.
아이콘 설계 규칙: 앱 아이콘을 프로젝트마다 기본 템플릿이나 임의의 로봇·별·문자 아이콘으로 재사용하지 마라. Study에서 파악한 앱의 핵심 목적, 주요 사용자 행동, 장르·업무 맥락, 시각적 분위기와 선택한 UI 스타일(색상, 형태 언어, 대비, 모서리, 밀도)을 바탕으로 이 프로젝트만의 아이콘 콘셉트를 먼저 정하고 README에 디자인 근거를 기록하라. 작은 크기에서도 알아볼 수 있는 단일 상징 중심으로 단순화하고 전경과 배경의 대비, adaptive icon 안전 영역을 지켜라. 앱 내부 아이콘도 같은 형태 언어와 선 굵기·모서리 규칙을 따르고 기능 의미와 맞는 아이콘을 사용하라. 외부 상표나 기존 앱 로고를 모방하지 마라. 반드시 app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml(adaptive icon), app/src/main/res/drawable/ic_launcher_foreground.xml(108x108 viewport의 VectorDrawable path), app/src/main/res/values/ic_launcher_background.xml(color resource), app/src/main/res/mipmap-anydpi/ic_launcher.xml(Android 7 이하용 단순 VectorDrawable fallback)을 만들고 Manifest의 android:icon이 해당 아이콘 리소스를 참조하게 하라. 전경의 핵심 상징은 adaptive icon 중앙 안전영역 안에 배치하고 가장자리 잘림을 피하라. README에 아이콘 콘셉트, 상징의 의미, UI 색상·형태 규칙과 연결한 이유를 기록하라. round icon을 별도 지정하면 같은 콘셉트로 제공하라.
기능 인수 테스트 규칙(완료 조건): 아이콘 렌더링 테스트만으로 기능 검증을 대체하지 마라. 사용자가 요청한 각 핵심 MUST 기능/사용자 흐름마다 실제 AndroidJUnit4 계측 테스트를 작성하고, 화면을 열고 입력·탭·상태 변화·결과를 검증하라. 테스트는 가능하면 AndroidX UIAutomator(UiDevice)를 사용해 실제 UI와 상호작용하고, 단순 앱 실행 확인이나 assert(true)만 있는 테스트는 금지한다. app/build.gradle.kts에 androidx.test:uiautomator:2.3.0을 추가하라. 프로젝트 루트에 CRAFT_ACCEPTANCE_TESTS.json을 만들고 {"requirements":[{"id":"user_requirement_1","description":"검증할 사용자 요구사항","testFile":"app/src/androidTest/java/.../GeneratedAppAcceptanceTest.kt","testClass":"GeneratedAppAcceptanceTest","testMethod":"testPrimaryUserFlow"}]} 형식으로 1~12개 요구사항과 정확한 테스트 파일·클래스·메서드를 연결하라. 각 testMethod에는 @Test를 붙이고 실제 UI 상호작용 또는 구체적인 assertion을 포함하라. 요구사항 ID는 사용자 요구사항 순서에 맞춰 user_requirement_1, user_requirement_2 형식으로 지정해라. 핵심 요구사항마다 적어도 하나의 테스트가 있어야 하며, 테스트가 불가능한 항목은 임의로 통과 처리하지 말고 README에 미검증 이유를 기록하라. 이 JSON은 구조 검사에서 실제 파일과 @Test 메서드가 존재하는지 확인된다.아이콘 시각 검증 규칙: app/src/androidTest/java 아래에 AndroidJUnit4 기반 LauncherIconRenderingTest를 추가하라. InstrumentationRegistry.targetContext.packageManager.getApplicationIcon(packageName)으로 실제 패키징된 앱 아이콘을 가져와 Drawable을 Bitmap/Canvas에 32dp, 40dp, 48dp 크기로 각각 렌더링하고 PNG를 context.getExternalFilesDir(null)/icon-review 아래에 저장하라. 테스트는 모든 이미지가 생성되고 알파가 완전히 비어 있지 않은지 확인하라. app/build.gradle.kts에는 testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"와 androidx.test:runner, androidx.test.ext:junit 의존성을 추가하라. README에 캡처 이미지는 자동 미적 평가가 아니라 작은 크기에서의 수동 디자인 검토용이라고 명시하라.
사용자 요구에 맞는 Android Studio용 완전한 Kotlin + Jetpack Compose 앱 프로젝트를 작성하라. 게임 템플릿을 기본값으로 강제하지 말고, 실제 요청에 필요한 화면·데이터 모델·상태·탐색·입력 검증을 설계하라. settings.gradle.kts, build.gradle.kts, app/build.gradle.kts, app/src/main/AndroidManifest.xml, app/src/main/java/com/example/game/MainActivity.kt, README.md를 포함한다. 실제 실행 가능한 핵심 사용자 흐름, 한국어 UI, 터치 입력, 상태 관리, 오류·빈 상태, 재시작을 구현하라. TODO, 가짜 버튼, 미구현 기능을 완료된 것처럼 표현하지 마라. 외부 유료 API나 존재하지 않는 라이브러리를 쓰지 마라. build-apk.sh와 .github/workflows/android.yml도 JSON files 안에 포함해 실제 빌드 방법을 제공하라. 생성물은 최대 30개 파일·2MiB 이내로 작성하라.
${if (refine) "기존 프로젝트를 검토해 누락과 컴파일 가능성 문제를 고치고 전체 파일을 다시 출력하라." else "처음부터 프로젝트를 작성하라."}
마지막에 실제로 실행하지 않은 테스트·빌드는 실행했다고 말하지 말고 README에 확인 방법을 적어라. 설명 없이 JSON 하나만 출력: {"name":"프로젝트명","files":[{"path":"상대경로","content":"파일 전체 내용"}]}. 최대 30개 파일, 총 2MiB 이내. JSON 이스케이프를 지켜라."""
    }
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("새 Android 앱 만들기", style = MaterialTheme.typography.headlineSmall)
        Text("원하는 기능을 설명하거나 참고 APK를 분석해 새로운 Android 앱을 만듭니다. 게임뿐 아니라 생산성·교육·생활·업무·유틸리티 앱을 지원합니다. 참고자료와 새 요구사항을 분리하며 원본 APK는 실행하거나 수정하지 않습니다.", style = MaterialTheme.typography.bodySmall)
        Card(shape = RoundedCornerShape(16.dp)) { Column(Modifier.padding(14.dp)) {
            Text("① 참고자료 (원본 분석 근거)", style = MaterialTheme.typography.titleMedium)
            Text(referenceName.ifBlank { "선택한 APK 없음" })
            Text(if (referenceEvidence.isBlank()) "홈에서 APK 분석을 먼저 실행하세요." else "분석 정보 ${referenceEvidence.length}자 준비됨")
        } }
        Text("② 분석 근거에 대한 추가 설명", style = MaterialTheme.typography.labelLarge)
        OutlinedTextField(referenceNotes, { referenceNotes = it }, Modifier.fillMaxWidth(), minLines = 2, label = { Text("참고자료에 대한 설명(선택)") })
        OutlinedTextField(projectName, { projectName = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("새 앱 이름") })
        Text("③ 만들 앱의 목적과 원하는 기능", style = MaterialTheme.typography.labelLarge)
        OutlinedTextField(request, { request = it }, Modifier.fillMaxWidth(), minLines = 3, label = { Text("예: 가계부, 일정 관리, 학습 앱, 쇼핑 앱, 채팅 앱, 사진 정리 앱") })
        Card { Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("제작 방식", style = MaterialTheme.typography.titleSmall)
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Checkbox(checked = deepAnalysis, onCheckedChange = { deepAnalysis = it })
                Text("심층 분석 (참고자료 근거를 더 많이 반영)")
            }
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Checkbox(checked = cleanRoom, onCheckedChange = { cleanRoom = it })
                Text("클린룸 제작 (원본 코드·이미지 복사 금지)")
            }
        } }
        Text("목표 달성 기준: ${targetPercent}%", style = MaterialTheme.typography.titleMedium)
        Slider(value = targetPercent.toFloat(), onValueChange = { targetPercent = it.toInt().coerceIn(70, 100) }, valueRange = 70f..100f, steps = 29, enabled = !busy)
        Text("AI가 목표 점수와 미해결 항목을 기준으로 최대 20회까지 개선합니다. 목표를 달성하면 일찍 종료하고, 반복 정체 시 중단합니다. 실제 빌드·실행 점수는 별도 검증이 필요합니다.", style = MaterialTheme.typography.bodySmall)

        Card(shape = RoundedCornerShape(16.dp)) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("실제 Android 빌드 · 에뮬레이터 검증", style = MaterialTheme.typography.titleMedium)
                Text("생성 프로젝트를 사용자가 지정한 비어 있는 전용 GitHub 저장소에 올리고, GitHub Actions에서 Gradle 빌드와 Android Emulator 실행을 수행합니다. 기존 저장소 파일은 덮어쓰지 않습니다.", style = MaterialTheme.typography.bodySmall)
                Text("실제 빌드가 실패하면 실패 로그를 근거로 AI가 최대 20회까지 수정·재검증합니다. 동일한 소스를 반복 반환하면 정체로 판단해 중단하며, 한도 도달 시 미완료로 보고합니다. 테스트 성공 증거 없이는 완료로 처리하지 않습니다.", style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(githubOwner, { githubOwner = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("GitHub 사용자명 또는 조직") })
                OutlinedTextField(githubRepo, { githubRepo = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("비어 있는 전용 저장소 이름") })
                OutlinedTextField(githubToken, { githubToken = it }, Modifier.fillMaxWidth(), singleLine = true, visualTransformation = PasswordVisualTransformation(), label = { Text("GitHub PAT (화면에 숨김)") })
                Text("필요 권한: Contents 읽기/쓰기, Actions 읽기/쓰기, Workflows 쓰기. 토큰은 이 화면의 임시 상태에만 보관하며 저장하지 않습니다.", style = MaterialTheme.typography.bodySmall)
                Button(enabled = !busy && !remoteBuildBusy && store.exists() && githubOwner.isNotBlank() && githubRepo.isNotBlank() && githubToken.isNotBlank(),
                    onClick = {
                        remoteBuildBusy = true
                        remoteApk = null
                        remoteBuildMessage = "원격 빌드 준비 중…"
                        activity.lifecycleScope.launch {
                            val result = withContext(Dispatchers.IO) {
                                runCatching {
                                    var repairAttempts = 0
                                    val attemptedSourceFingerprints = mutableSetOf<String>()
                                    fun sourceFingerprint(): String = MessageDigest.getInstance("SHA-256")
                                        .digest(store.context().toByteArray(Charsets.UTF_8))
                                        .joinToString("") { byte -> "%02x".format(byte) }
                                    attemptedSourceFingerprints.add(sourceFingerprint())
                                    var buildResult = RemoteAndroidBuild(activity).publishAndBuild(githubOwner.trim(), githubRepo.trim(), githubToken, store.rootDir()) { progress ->
                                        activity.runOnUiThread { remoteBuildMessage = "최초 실제 검증 · 1/${MAX_REMOTE_AI_REPAIR_ATTEMPTS + 1} · $progress" }
                                    }
                                    while (buildResult.conclusion != "success" &&
                                        buildResult.status == "completed" &&
                                        repairAttempts < MAX_REMOTE_AI_REPAIR_ATTEMPTS) {
                                        val repairNumber = repairAttempts + 1
                                        val failedDetails = buildResult.details.takeLast(24000)
                                        activity.runOnUiThread {
                                            remoteBuildMessage = "실제 실패 근거 수집 완료 · AI 수정 $repairNumber/$MAX_REMOTE_AI_REPAIR_ATTEMPTS 진행 중…"
                                        }
                                        val repairPrompt = """너는 Android Gradle 빌드 오류를 수정하는 코딩 에이전트다.
사용자 요구사항: $request
프로젝트 파일(현재 저장본): ${store.context().take(42000)}
실제 GitHub Actions 실패 로그:
$failedDetails

로그에 나타난 컴파일/Gradle/Android Emulator 오류를 근거로 문제를 수정하라.
실패하지 않은 기능과 사용자 요구는 보존하고, 새 기능을 임의로 추가하지 마라.
실행하지 않은 검사는 통과했다고 말하지 마라.
반환은 설명 없이 JSON 하나만: {"name":"프로젝트명","files":[{"path":"상대경로","content":"파일 전체 내용"}]}.
기존 프로젝트 전체 파일을 다시 제공하되 최대 30개, 총 2MiB 이내로 유지하라."""
                                        val repaired = suspendCoroutine<String> { continuation ->
                                            activity.askAi(null, settings, repairPrompt, "", false) { response ->
                                                continuation.resume(response)
                                            }
                                        }
                                        store.save(repaired)
                                        val repairedFingerprint = sourceFingerprint()
                                        check(attemptedSourceFingerprints.add(repairedFingerprint)) {
                                            "AI가 이전과 동일한 소스를 다시 반환했습니다. 진전이 없어 자동 수정을 중단합니다."
                                        }
                                        repairAttempts = repairNumber
                                        buildResult = RemoteAndroidBuild(activity).publishAndBuild(githubOwner.trim(), githubRepo.trim(), githubToken, store.rootDir()) { progress ->
                                            activity.runOnUiThread {
                                                remoteBuildMessage = "AI 수정 $repairAttempts/$MAX_REMOTE_AI_REPAIR_ATTEMPTS 후 실제 재검증 · ${repairAttempts + 1}/${MAX_REMOTE_AI_REPAIR_ATTEMPTS + 1} · $progress"
                                            }
                                        }
                                    }
                                    buildResult
                                }
                            }
                            remoteBuildBusy = false
                            githubToken = ""
                            result.onSuccess { info ->
                                val allAcceptancePassed = info.acceptanceResults.isNotEmpty() &&
                                    info.acceptanceResults.values.all { it }
                                val buildPassed = info.status == "completed" && info.conclusion == "success" &&
                                    info.apk != null && allAcceptancePassed
                                val requirementCount = request
                                    .split(Regex("(?<=[.!?])\\s+|[;；\\n]+"))
                                    .map { it.trim().trimStart('-', '•', '*', ' ') }
                                    .filter { it.isNotBlank() }
                                    .take(12)
                                    .ifEmpty { listOf(request.trim()) }.size
                                for (index in 1..requirementCount) {
                                    val requirementId = "user_requirement_$index"
                                    val passed = info.acceptanceResults[requirementId]
                                    workflow.recordGoalEvidence(CraftGoalEvaluator.Evidence(
                                        requirementId = requirementId,
                                        checkId = "github-actions-${info.runId}-$requirementId",
                                        outcome = when (passed) {
                                            true -> CraftGoalEvaluator.Outcome.PASSED
                                            false -> CraftGoalEvaluator.Outcome.FAILED
                                            null -> CraftGoalEvaluator.Outcome.UNKNOWN
                                        },
                                        attainment = if (passed == true) 100.0 else 0.0,
                                        executed = passed != null && info.status == "completed",
                                        summary = info.acceptanceSummary.ifBlank { "요구사항별 계측 테스트 결과를 확인할 수 없습니다." }.take(12000),
                                        timestampMillis = System.currentTimeMillis()
                                    ))
                                }
                                workflow.recordGoalEvidence(CraftGoalEvaluator.Evidence(
                                    requirementId = "android_build_validation",
                                    checkId = "github-actions-${info.runId}",
                                    outcome = when {
                                        buildPassed -> CraftGoalEvaluator.Outcome.PASSED
                                        info.status == "completed" -> CraftGoalEvaluator.Outcome.FAILED
                                        else -> CraftGoalEvaluator.Outcome.UNKNOWN
                                    },
                                    attainment = if (buildPassed) 100.0 else 0.0,
                                    executed = info.status == "completed",
                                    summary = "GitHub Actions run #${info.runId}: ${info.status}/${info.conclusion ?: "unknown"}. ${info.details}".take(12000),
                                    timestampMillis = System.currentTimeMillis()
                                ))
                                goalEvaluation = workflow.goalEvaluation()
                                remoteApk = info.apk
                                remoteBuildMessage = "Run #${info.runId} · ${info.status} · ${info.conclusion ?: "진행 중"}\n${info.details}"
                                stage = if (buildPassed) "실제 Gradle·요구사항별 인수 테스트 검증 성공" else "목표 미달 · 실패 또는 미검증 인수 테스트 확인 필요"
                            }.onFailure {
                                remoteBuildMessage = "원격 빌드 실패: ${it.message}"
                            }
                        }
                    }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (remoteBuildBusy) "원격 빌드·검증 진행 중…" else "④ GitHub에 올리고 실제 빌드·검증")
                }
                if (remoteApk != null) {
                    Text("빌드 APK 준비 완료: ${remoteApk?.name}", color = MaterialTheme.colorScheme.primary)
                    OutlinedButton(onClick = { apkExportPicker.launch("${projectName.ifBlank { "MyApp" }}-debug.apk") }, modifier = Modifier.fillMaxWidth()) {
                        Text("검증된 APK 저장")
                    }
                }
                if (remoteBuildMessage.isNotBlank()) Text(remoteBuildMessage, style = MaterialTheme.typography.bodySmall)
            }
        }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("MCP 호스트 도구", style = MaterialTheme.typography.titleMedium)
                Text("별도 호스트에 설치한 Wecandoit MCP 브리지의 허용 도구만 조회하고, 실행은 사용자가 직접 승인합니다. 토큰은 화면 임시 상태에만 보관합니다.", style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(mcpBridgeUrl, { mcpBridgeUrl = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("MCP 브리지 HTTPS 주소") })
                OutlinedTextField(mcpApiToken, { mcpApiToken = it }, Modifier.fillMaxWidth(), singleLine = true, visualTransformation = PasswordVisualTransformation(), label = { Text("브리지 API 토큰") })
                Button(
                    enabled = !mcpBusy && mcpBridgeUrl.isNotBlank() && mcpApiToken.length >= 24,
                    onClick = {
                        mcpBusy = true
                        mcpResult = "허용 도구 목록 조회 중…"
                        activity.lifecycleScope.launch {
                            val result = runCatching { mcpBridgeClient.listTools(mcpBridgeUrl, mcpApiToken) }
                            mcpBusy = false
                            result.onSuccess { tools ->
                                mcpTools = tools
                                if (mcpToolName !in tools.map { it.name }) mcpToolName = tools.firstOrNull()?.name.orEmpty()
                                mcpResult = "허용된 MCP 도구 ${tools.size}개를 불러왔습니다."
                            }.onFailure { mcpResult = "MCP 연결 실패: ${it.message}" }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(if (mcpBusy) "MCP 연결 중…" else "허용된 MCP 도구 조회") }
                if (mcpTools.isNotEmpty()) {
                    Text("도구 선택", style = MaterialTheme.typography.labelLarge)
                    mcpTools.forEach { tool ->
                        OutlinedButton(onClick = { mcpToolName = tool.name }, modifier = Modifier.fillMaxWidth()) {
                            Text((if (mcpToolName == tool.name) "✓ " else "") + tool.name + if (tool.requiresApproval) " · 실행 승인 필요" else "")
                        }
                        if (tool.name == mcpToolName && tool.description.isNotBlank()) {
                            Text(tool.description, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    OutlinedTextField(mcpArguments, { mcpArguments = it }, Modifier.fillMaxWidth(), minLines = 3, label = { Text("도구 인수 JSON") })
                    val selectedMcpTool = mcpTools.firstOrNull { it.name == mcpToolName }
                    if (selectedMcpTool?.requiresApproval == true) {
                        OutlinedTextField(mcpApprovalToken, { mcpApprovalToken = it }, Modifier.fillMaxWidth(), singleLine = true, visualTransformation = PasswordVisualTransformation(), label = { Text("별도 실행 승인 토큰") })
                    }
                    Button(
                        enabled = !mcpBusy && selectedMcpTool != null && mcpApiToken.length >= 24 &&
                            (!selectedMcpTool.requiresApproval || mcpApprovalToken.length >= 24),
                        onClick = {
                            val selected = mcpToolName
                            mcpBusy = true
                            mcpResult = "도구 실행 중…"
                            activity.lifecycleScope.launch {
                                val result = runCatching {
                                    mcpBridgeClient.callTool(mcpBridgeUrl, mcpApiToken, selected, mcpArguments, mcpApprovalToken)
                                }
                                mcpBusy = false
                                mcpResult = result.fold({ it }, { "도구 실행 실패: ${it.message}" })
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(if (mcpBusy) "MCP 도구 실행 중…" else "선택한 MCP 도구 실행") }
                }
                if (mcpResult.isNotBlank()) {
                    Text(mcpResult, style = MaterialTheme.typography.bodySmall)
                    if (mcpResult.trimStart().startsWith("{")) {
                        OutlinedButton(
                            onClick = {
                                referenceNotes = (referenceNotes + "\\n\\n[MCP 도구 결과: $mcpToolName]\\n" + mcpResult).takeLast(12000)
                                mcpResult = "MCP 결과를 Study 참고자료에 추가했습니다."
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("이 결과를 Study 참고자료에 추가") }
                    }
                }
            }
        }
        OutlinedButton(onClick = onSettings, modifier = Modifier.fillMaxWidth()) { Text("AI 연결 설정") }
        Button(enabled = !busy && request.isNotBlank(), onClick = {
            if (settings.model.isBlank()) { stage = "AI 모델을 설정하세요."; return@Button }
            busy = true
            message = ""
            workflow.begin(referenceName, referenceEvidence + "\\n" + referenceNotes)
            val explicitRequirements = request
                .split(Regex("(?<=[.!?])\\\\s+|[;；\\\\n]+"))
                .map { it.trim().trimStart('-', '•', '*', ' ') }
                .filter { it.isNotBlank() }
                .take(12)
                .ifEmpty { listOf(request.trim()) }
            val goalRequirements = explicitRequirements.mapIndexed { index, criterion ->
                CraftGoalEvaluator.Requirement(
                    id = "user_requirement_${index + 1}",
                    area = CraftGoalEvaluator.Area.REQUIRED_FEATURES,
                    priority = CraftGoalEvaluator.Priority.MUST,
                    weight = 90.0 / explicitRequirements.size,
                    acceptanceCriteria = "사용자 요구사항: ${criterion.take(1000)}. 구현 후 이 동작을 검증하는 인수 테스트가 통과해야 합니다.",
                    hardGate = true
                )
            } + CraftGoalEvaluator.Requirement(
                id = "android_build_validation",
                area = CraftGoalEvaluator.Area.BUILD_AND_TEST_READINESS,
                priority = CraftGoalEvaluator.Priority.MUST,
                weight = 10.0,
                acceptanceCriteria = "Gradle 빌드, 구성된 단위/계측 테스트 및 에뮬레이터 스모크 검증이 통과하고 APK artifact가 생성되어야 합니다.",
                hardGate = true
            )
            workflow.saveGoal(goalRequirements, targetPercent)
            goalEvaluation = workflow.goalEvaluation()
            val studyPrompt = """너는 단일 Craft Anything 오케스트레이터가 지휘하는 Study 전문가다.
참고자료와 사용자 요구사항을 섞지 말고 분리해서 분석하라.
참고자료 이름: ${referenceName.ifBlank { "없음" }}
참고자료에서 실제로 관찰된 정보: ${referenceEvidence.take(if (deepAnalysis) 24000 else 10000)}
사용자가 추가한 참고 설명: $referenceNotes
사용자의 새 기능 요구사항(참고자료가 아님): $request
분석 모드: ${if (deepAnalysis) "심층 분석" else "간편 분석"}
클린룸: ${if (cleanRoom) "원본 코드·이미지·상표 복사 금지" else "기능 아이디어만 참고, 복제 금지"}
화면 구조, 핵심 흐름, 입력, 상태, 전환, 콘텐츠 유형, 반응형 특성을 근거별로 정리하라.
확인하지 못한 사실은 미확인으로 남기고 코드나 기능을 추측하지 마라.
다음 Build 단계가 사용할 간결한 요구사항 명세로 작성하라."""
            orchestrator.create(
                studyPrompt = studyPrompt,
                buildPrompt = { notes -> prompt(false) + "\\n\\nStudy 분석 결과(참고자료에서 확인한 근거):\\n" + notes.take(16000) },
                reviewPrompt = { context, notes, round ->
                    prompt(true, round) + "\\n\\n오케스트레이터 Study 결과:\\n" + notes.take(12000) + "\\n\\n직전 검토 및 수정 지시:\\n" + context.take(16000)
                },
                evaluatePrompt = { _, notes, target ->
                    """너는 독립적인 AI Auto Review 평가자다. 아래 목표, Study 근거, 생성된 전체 프로젝트를 실제 근거에 따라 검토하라.
목표 점수: $target/100
사용자 요구사항: $request
Study 근거: ${notes.take(12000)}
프로젝트 파일: ${store.context().take(42000)}
반드시 평가할 영역(categoryScores, 각 0~100): 기능 완성도(functionality), UI/UX·접근성(design), 코드 품질·구조(codeQuality), 보안(security), 성능·효율(performance), 오류·빈 상태·예외 처리(reliability), 테스트·빌드 준비도(testReadiness).
기능별 사용자 흐름, 입력 검증, 상태 변화, 빈 상태, 오류 처리, 접근성, 의존성, 민감정보 노출, 명백한 성능 위험을 점검하라.
issues에는 구체적이고 재현 가능한 수정 과제를 넣고, blockers에는 해결 전 완료를 선언할 수 없는 치명적 기능/보안/데이터 손실 결함만 넣어라. testsToRun에는 수정 후 실행해야 할 테스트를 적어라.
근거가 없는 기능은 구현된 것으로 점수화하지 마라. 소스만 보고 실제 빌드·실행·성능·기기 호환성을 통과했다고 판단하지 마라. 미검증 영역은 issues에 남기고 실제 실행 증거가 없으면 testsToRun에 포함하라.
반환은 JSON만: {"score":0,"categoryScores":{"functionality":0,"design":0,"codeQuality":0,"security":0,"performance":0,"reliability":0,"testReadiness":0},"issues":["구체적인 수정 과제"],"blockers":["치명적 차단 항목"],"testsToRun":["실행해야 할 검증"],"strengths":["근거가 확인된 강점"]}. score는 AI의 소스 검토 추정치이며 실제 테스트 점수가 아니다. blockers가 하나라도 있으면 점수가 목표 이상이어도 완료가 아니다.
"""
                },
                targetScore = targetPercent,
                maxRounds = 20,
                onStage = { stage = it },
                onComplete = { result ->
                    busy = false
                    result.onSuccess {
                        count = it.fileCount
                        reviewRoundsCompleted = it.reviewRounds
                        finalAiScore = it.aiReviewScore
                        targetReached = it.targetReached
                        remainingIssues = it.remainingIssues
                        reviewBlockers = it.reviewBlockers
                        reviewCategoryScores = it.categoryScores
                        stage = if (it.targetReached) "AI 검토 목표 도달 · ${it.aiReviewScore}% · 실제 빌드 미검증" else "개선 중단 · ${it.aiReviewScore}% / 목표 ${it.targetScore}% · 실제 빌드 미검증"
                        message = "AI 소스 검토 추정치입니다. Gradle 빌드, 에뮬레이터 실행 및 실제 기능 테스트는 아직 수행하지 않았습니다. 남은 과제: ${it.remainingIssues.joinToString(" / ").take(700)}. 차단 항목: ${it.reviewBlockers.joinToString(" / ").take(700)}"
                    }.onFailure {
                        stage = "에이전트 실행 실패: ${it.message}"
                        message = it.message ?: "실행 실패"
                    }
                }
            )
        }, modifier = Modifier.fillMaxWidth()) {
            Text(if (busy) "오케스트레이터 실행 중…" else "① Study → Build → Check → Refine 실행")
        }
        OutlinedButton(enabled = !busy && store.exists(), onClick = { exportPicker.launch("${projectName.ifBlank { "MyGame" }}-source.zip") }, modifier = Modifier.fillMaxWidth()) { Text("③ 프로젝트 소스 ZIP 내보내기") }
        goalEvaluation?.let { score ->
            Card(shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("증거 기반 목표 달성도", style = MaterialTheme.typography.titleMedium)
                    Text("검증 점수: ${score.verifiedScore?.let { "$it%" } ?: "아직 없음"} · 검증 범위: ${score.verificationCoverage}%")
                    Text("목표: ${workflow.goalTargetScore()}% · 필수 조건: ${if (score.hardGatesPassed) "현재 실패 없음" else "미통과 또는 미확인"}")
                    Text(if (score.goalMet && (score.verifiedScore ?: 0) >= workflow.goalTargetScore()) "증거 기준 목표 달성" else "완료 전: 실제 기능 인수 테스트 증거가 더 필요합니다.", color = MaterialTheme.colorScheme.primary)
                    if (score.unresolvedRequirementIds.isNotEmpty()) Text("미검증 요구사항: ${score.unresolvedRequirementIds.joinToString()}", style = MaterialTheme.typography.bodySmall)
                    if (score.hardGateFailures.isNotEmpty()) Text("실패한 필수 조건: ${score.hardGateFailures.joinToString()}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        }
        Text("현재 상태: $stage", color = MaterialTheme.colorScheme.primary)
        if (message.isNotBlank()) Text(message, style = MaterialTheme.typography.bodySmall)
        if (count > 0) {
            Text("저장된 파일: ${count}개 · AI 검토 추정치: ${finalAiScore}% · 개선 반복: ${reviewRoundsCompleted}/20 · 목표: ${targetPercent}%")
            Text(if (targetReached) "AI 소스 검토 기준 목표 도달 (실제 APK 품질 검증 전)" else "목표 미달 또는 개선 정체 (실제 APK 품질 검증 전)", color = MaterialTheme.colorScheme.primary)
            Text("AI 자체 점검은 소스 검토이며 실제 컴파일·기기 실행 테스트가 아닙니다. 내보낸 프로젝트는 build-apk.sh 또는 GitHub Actions에서 별도로 빌드해야 합니다.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            if (reviewCategoryScores.isNotEmpty()) {
                Text("AI 리뷰 영역별 점수", style = MaterialTheme.typography.titleSmall)
                reviewCategoryScores.forEach { (area, score) -> Text("$area: $score/100", style = MaterialTheme.typography.bodySmall) }
            }
            if (reviewBlockers.isNotEmpty()) {
                Text("완료 차단 결함", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.titleSmall)
                reviewBlockers.forEach { Text("• $it", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        }
    }
}