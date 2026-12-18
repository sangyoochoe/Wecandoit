package ai.storyteller.craftanything

import android.content.Context
import android.net.Uri
import android.util.Base64
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import java.util.zip.ZipInputStream

/** Publishes a generated app to a dedicated empty repository and runs its CI workflow. */
internal class RemoteAndroidBuild(private val context: Context) {
    data class ResultInfo(
        val runId: Long, val status: String, val conclusion: String?, val apk: File?, val details: String,
        val acceptanceResults: Map<String, Boolean> = emptyMap(), val acceptanceSummary: String = ""
    )

    private fun request(method: String, path: String, token: String, body: JSONObject? = null): Pair<Int, String> {
        val conn = URL("https://api.github.com$path").openConnection() as HttpURLConnection
        conn.requestMethod = method
        conn.connectTimeout = 20000
        conn.readTimeout = 60000
        conn.setRequestProperty("Authorization", "Bearer $token")
        conn.setRequestProperty("Accept", "application/vnd.github+json")
        conn.setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
        conn.setRequestProperty("User-Agent", "Wecandoit-Android")
        if (body != null) {
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
        }
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
        conn.disconnect()
        return code to text
    }

    private fun check(code: Int, text: String, expected: IntRange, action: String): JSONObject {
        if (code !in expected) {
            val message = runCatching { JSONObject(text).optString("message") }.getOrDefault(text)
            error("$action 실패 (HTTP $code): $message")
        }
        return if (text.isBlank()) JSONObject() else JSONObject(text)
    }

    fun publishAndBuild(owner: String, repo: String, token: String, projectDir: File, onProgress: (String) -> Unit): ResultInfo {
        require(owner.matches(Regex("[A-Za-z0-9-]{1,39}")) && repo.matches(Regex("[A-Za-z0-9_.-]{1,100}"))) { "GitHub 사용자/저장소 이름을 확인하세요." }
        require(token.startsWith("github_pat_") || token.startsWith("ghp_")) { "GitHub PAT를 입력하세요." }
        require(projectDir.isDirectory) { "생성된 프로젝트 폴더가 없습니다." }
        val (repoCode, repoText) = request("GET", "/repos/$owner/$repo", token)
        val repository = check(repoCode, repoText, 200..200, "저장소 확인")
        val defaultBranch = repository.optString("default_branch", "main").ifBlank { "main" }
        val (contentsCode, contentsText) = request("GET", "/repos/$owner/$repo/contents?ref=$defaultBranch", token)
        var isWecandoitRepo = false
        if (contentsCode == 200) {
            val (markerCode, markerText) = request("GET", "/repos/$owner/$repo/contents/.wecandoit-project?ref=$defaultBranch", token)
            if (markerCode == 200) {
                val marker = check(markerCode, markerText, 200..200, "프로젝트 저장소 확인")
                val markerBody = runCatching {
                    String(Base64.decode(marker.optString("content").replace("\\n", ""), Base64.DEFAULT), Charsets.UTF_8)
                }.getOrDefault("")
                isWecandoitRepo = markerBody.startsWith("Wecandoit generated Android project")
            }
            require(isWecandoitRepo) {
                "안전상 비어 있는 전용 저장소 또는 Wecandoit이 이전에 생성한 저장소만 사용할 수 있습니다. 다른 저장소 파일은 덮어쓰지 않습니다."
            }
        } else if (contentsCode != 404) {
            check(contentsCode, contentsText, 200..200, "저장소 파일 목록 확인")
        }
        val files = projectDir.walkTopDown().filter { it.isFile }.toList()
        require(files.size in 1..40) { "업로드 파일은 1~40개까지 허용됩니다." }
        require(files.sumOf { it.length() } <= 3L * 1024 * 1024) { "원격 업로드는 3MiB까지 허용됩니다." }
        require(files.any { it.relativeTo(projectDir).invariantSeparatorsPath == ".github/workflows/android.yml" }) { "프로젝트에 Android 빌드 워크플로가 없습니다." }
        val ordered = files.sortedWith(compareBy<File> {
            when (it.relativeTo(projectDir).invariantSeparatorsPath) {
                "README.md" -> 0
                ".github/workflows/android.yml" -> 2
                else -> 1
            }
        }.thenBy { it.relativeTo(projectDir).invariantSeparatorsPath })
        ordered.forEachIndexed { index, file ->
            val relative = file.relativeTo(projectDir).invariantSeparatorsPath
            require(!relative.startsWith("/") && relative.split('/').none { it == ".." || it.isBlank() }) { "허용되지 않는 파일 경로: $relative" }
            onProgress("GitHub 업로드 ${index + 1}/${ordered.size}: $relative")
            val payload = JSONObject()
                .put("message", "Wecandoit: add generated Android project ($relative)")
                .put("content", Base64.encodeToString(file.readBytes(), Base64.NO_WRAP))
                .put("branch", defaultBranch)
            val encodedPath = relative.split('/').joinToString("/") { Uri.encode(it) }
            val (existingCode, existingText) = request("GET", "/repos/$owner/$repo/contents/$encodedPath?ref=$defaultBranch", token)
            if (existingCode == 200) {
                val existing = check(existingCode, existingText, 200..200, "기존 파일 확인: $relative")
                payload.put("sha", existing.getString("sha"))
            } else if (existingCode != 404) {
                check(existingCode, existingText, 200..200, "기존 파일 확인: $relative")
            }
            val (code, text) = request("PUT", "/repos/$owner/$repo/contents/$encodedPath", token, payload)
            check(code, text, 200..201, "파일 업로드: $relative")
        }
        onProgress("Android 빌드 워크플로 실행 요청")
        val dispatchStartedAt = System.currentTimeMillis()
        val (dispatchCode, dispatchText) = request("POST", "/repos/$owner/$repo/actions/workflows/android.yml/dispatches", token, JSONObject().put("ref", defaultBranch))
        check(dispatchCode, dispatchText, 204..204, "GitHub Actions 실행 요청")
        var run: JSONObject? = null
        for (attempt in 0 until 60) {
            Thread.sleep(5000)
            val (code, text) = request("GET", "/repos/$owner/$repo/actions/workflows/android.yml/runs?branch=$defaultBranch&event=workflow_dispatch&per_page=5", token)
            val runs = check(code, text, 200..200, "빌드 실행 조회").optJSONArray("workflow_runs")
            if (runs != null) {
                for (i in 0 until runs.length()) {
                    val candidate = runs.getJSONObject(i)
                    val created = runCatching { Instant.parse(candidate.optString("created_at")).toEpochMilli() }.getOrDefault(0L)
                    if (created >= dispatchStartedAt - 5000L) { run = candidate; break }
                }
            }
            if (run != null) break
        }
        val started = run ?: error("빌드 실행 ID를 확인하지 못했습니다. GitHub Actions 화면을 확인하세요.")
        val runId = started.getLong("id")
        var finalRun = started
        for (attempt in 0 until 360) {
            Thread.sleep(5000)
            val (code, text) = request("GET", "/repos/$owner/$repo/actions/runs/$runId", token)
            finalRun = check(code, text, 200..200, "빌드 상태 조회")
            val state = finalRun.optString("status")
            onProgress("GitHub Actions #$runId · $state ${finalRun.optString("conclusion")}")
            if (state == "completed") break
        }
        val status = finalRun.optString("status")
        val conclusion = finalRun.optString("conclusion").takeIf { it.isNotBlank() }
        if (status != "completed") return ResultInfo(runId, status, conclusion, null, "빌드가 아직 실행 중입니다.")
        var failureSummary = ""
        if (conclusion != "success") {
            val (code, text) = request("GET", "/repos/$owner/$repo/actions/runs/$runId/jobs", token)
            val jobs = check(code, text, 200..200, "빌드 로그 조회").optJSONArray("jobs")
            failureSummary = buildString {
                if (jobs != null) for (i in 0 until jobs.length()) {
                    val job = jobs.getJSONObject(i)
                    append(job.optString("name")).append(": ").append(job.optString("conclusion")).append("\n")
                    val steps = job.optJSONArray("steps")
                    if (steps != null) for (j in 0 until steps.length()) {
                        val step = steps.getJSONObject(j)
                        if (step.optString("conclusion") == "failure") append("실패 단계: ").append(step.optString("name")).append("\n")
                    }
                    if (job.optString("conclusion") == "failure") {
                        val jobId = job.optLong("id")
                        val logText = runCatching { downloadJobLog("/repos/$owner/$repo/actions/jobs/$jobId/logs", token) }.getOrDefault("")
                        if (logText.isNotBlank()) append("\n--- 실패 job 로그 발췌 ---\n").append(logText.takeLast(24000)).append("\n")
                    }
                }
            }.ifBlank { "GitHub Actions 빌드 실패" }
        }
        onProgress("빌드 artifact 및 테스트 결과 다운로드")

        val (artifactCode, artifactText) = request("GET", "/repos/$owner/$repo/actions/runs/$runId/artifacts", token)
        val artifacts = check(artifactCode, artifactText, 200..200, "artifact 조회").optJSONArray("artifacts") ?: error("빌드 artifact가 없습니다.")
        val artifact = (0 until artifacts.length()).map { artifacts.getJSONObject(it) }
            .firstOrNull { !it.optBoolean("expired") && it.optString("name") == "generated-android-validation" }
            ?: return ResultInfo(runId, status, conclusion, null,
                listOf(failureSummary, "generated-android-validation artifact를 찾을 수 없습니다.").filter { it.isNotBlank() }.joinToString("\n"))
        val zipFile = File(context.filesDir, "remote-build-$runId.zip")
        downloadArtifact("/repos/$owner/$repo/actions/artifacts/${artifact.getLong("id")}/zip", token, zipFile)
        val output = File(context.filesDir, "remote-build-$runId").apply { deleteRecursively(); mkdirs() }
        ZipInputStream(zipFile.inputStream().buffered()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                val name = entry.name.replace('\\', '/')
                require(!name.startsWith("/") && name.split('/').none { it == ".." }) { "artifact 경로가 안전하지 않습니다." }
                val dest = File(output, name)
                require(dest.canonicalPath.startsWith(output.canonicalPath + File.separator)) { "artifact 경로가 저장소 밖을 가리킵니다." }
                if (!entry.isDirectory) { dest.parentFile?.mkdirs(); dest.outputStream().use { zip.copyTo(it) } }
                zip.closeEntry()
            }
        }
        zipFile.delete()
        val apk = output.walkTopDown().firstOrNull { it.isFile && it.extension.equals("apk", true) }
        val manifest = File(output, "CRAFT_ACCEPTANCE_TESTS.json")
        val acceptanceResults = linkedMapOf<String, Boolean>()
        val acceptanceNotes = mutableListOf<String>()
        if (manifest.isFile) {
            val requirements = JSONObject(manifest.readText()).optJSONArray("requirements")
                ?: error("인수 테스트 manifest에 requirements 배열이 없습니다.")
            val xmlFiles = output.walkTopDown().filter { it.isFile && it.extension.equals("xml", true) &&
                it.path.contains("androidTest-results") }.toList()
            fun attr(attrs: String, key: String): String? =
                Regex("""\b${Regex.escape(key)}="([^"]*)"""").find(attrs)?.groupValues?.get(1)
            val cases = mutableListOf<Triple<String, String, Boolean>>()
            val casePattern = Regex("""<testcase\b([^>]*?)(?:/>|>([\s\S]*?)</testcase>)""")
            for (file in xmlFiles) {
                val xml = file.readText()
                for (match in casePattern.findAll(xml)) {
                    val attrs = match.groupValues[1]
                    val body = match.groups[2]?.value.orEmpty()
                    val className = attr(attrs, "classname").orEmpty()
                    val method = attr(attrs, "name").orEmpty()
                    if (className.isNotBlank() && method.isNotBlank()) {
                        cases += Triple(className, method, !Regex("<(failure|error|skipped)\\b").containsMatchIn(body))
                    }
                }
            }
            for (index in 0 until requirements.length()) {
                val item = requirements.getJSONObject(index)
                val id = item.getString("id")
                val testClass = item.getString("testClass")
                val testMethod = item.getString("testMethod")
                val matching = cases.filter { (className, method, _) ->
                    (className == testClass || className.endsWith(".$testClass")) &&
                        (method == testMethod || method.startsWith("$testMethod["))
                }
                val passed = matching.isNotEmpty() && matching.all { it.third }
                acceptanceResults[id] = passed
                acceptanceNotes += "$id ($testClass.$testMethod): ${if (passed) "PASS" else if (matching.isEmpty()) "NO RESULT" else "FAIL"}"
            }
            require(acceptanceResults.isNotEmpty()) { "실제 인수 테스트 결과를 찾을 수 없습니다. XML 보고서가 artifact에 포함됐는지 확인하세요." }
        } else {
            acceptanceNotes += "CRAFT_ACCEPTANCE_TESTS.json artifact가 없어 요구사항별 검증 결과를 확인할 수 없습니다."
        }
        val acceptanceSummary = acceptanceNotes.joinToString("\\n")
        val detail = listOf(
            failureSummary,
            "빌드·에뮬레이터 검증 ${if (conclusion == "success" && acceptanceResults.isNotEmpty() && acceptanceResults.values.all { it }) "성공" else "미완료"}. APK: ${apk?.name ?: "없음"}",
            acceptanceSummary
        ).filter { it.isNotBlank() }.joinToString("\n")
        return ResultInfo(runId, status, conclusion, apk, detail, acceptanceResults, acceptanceSummary)
    }

    private fun downloadJobLog(path: String, token: String): String {
        val first = URL("https://api.github.com$path").openConnection() as HttpURLConnection
        first.instanceFollowRedirects = false
        first.setRequestProperty("Authorization", "Bearer $token")
        first.setRequestProperty("Accept", "application/vnd.github+json")
        val code = first.responseCode
        val location = first.getHeaderField("Location")
        first.disconnect()
        if (code !in 300..399 || location.isNullOrBlank()) return ""
        val second = URL(location).openConnection() as HttpURLConnection
        second.connectTimeout = 20000
        second.readTimeout = 60000
        if (second.responseCode != 200) { second.disconnect(); return "" }
        val bytes = second.inputStream.use { input ->
            val output = java.io.ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            var total = 0
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                total += count
                require(total <= 15 * 1024 * 1024) { "실패 로그 압축 파일이 15MiB 제한을 초과했습니다." }
                output.write(buffer, 0, count)
            }
            output.toByteArray()
        }
        second.disconnect()
        val output = StringBuilder()
        ZipInputStream(bytes.inputStream()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                if (!entry.isDirectory) {
                    val buffer = ByteArray(8192)
                    while (output.length < 50000) {
                        val count = zip.read(buffer)
                        if (count < 0) break
                        output.append(String(buffer, 0, count, Charsets.UTF_8))
                    }
                }
                zip.closeEntry()
            }
        }
        return output.toString().takeLast(30000)
    }

    private fun downloadArtifact(path: String, token: String, target: File) {
        val first = URL("https://api.github.com$path").openConnection() as HttpURLConnection
        first.instanceFollowRedirects = false
        first.setRequestProperty("Authorization", "Bearer $token")
        first.setRequestProperty("Accept", "application/vnd.github+json")
        val code = first.responseCode
        val location = first.getHeaderField("Location")
        first.disconnect()
        require(code in 300..399 && !location.isNullOrBlank()) { "artifact 다운로드 URL을 받지 못했습니다 (HTTP $code)." }
        val second = URL(location).openConnection() as HttpURLConnection
        second.connectTimeout = 20000
        second.readTimeout = 120000
        require(second.responseCode == 200) { "artifact 다운로드 실패 (HTTP ${second.responseCode})." }
        second.inputStream.use { input -> target.outputStream().buffered().use { input.copyTo(it) } }
        second.disconnect()
    }
}
