package ai.storyteller.craftanything

import org.json.JSONArray
import org.json.JSONObject

/** Craft Anything-style target loop. AI scores are estimates, never build/test results. */
internal class CraftAgentOrchestrator(
    private val workflow: CraftWorkflowStore,
    private val ask: (String, (String) -> Unit) -> Unit,
    private val saveProject: (String) -> Int
) {
    data class Outcome(
        val fileCount: Int, val reviewRounds: Int, val studyNotes: String,
        val aiReviewScore: Int, val targetScore: Int, val targetReached: Boolean,
        val remainingIssues: List<String>,
        val reviewBlockers: List<String> = emptyList(),
        val categoryScores: Map<String, Int> = emptyMap()
    )
    private data class Review(
        val score: Int,
        val issues: List<String>,
        val strengths: List<String>,
        val blockers: List<String>,
        val categoryScores: Map<String, Int>,
        val testsToRun: List<String>
    ) {
        companion object {
            fun parse(raw: String): Review {
                val clean = raw.trim().removePrefix("```json").removePrefix("```")
                    .removeSuffix("```").trim()
                val start = clean.indexOf('{')
                val end = clean.lastIndexOf('}')
                require(start >= 0 && end >= start) { "JSON 평가 객체가 없습니다." }
                val json = JSONObject(clean.substring(start, end + 1))
                val score = json.getInt("score").coerceIn(0, 100)
                fun strings(key: String): List<String> {
                    val a = json.optJSONArray(key) ?: JSONArray()
                    return (0 until a.length()).map { a.optString(it).trim() }.filter { it.isNotBlank() }.take(20)
                }
                val categories = json.optJSONObject("categoryScores")?.let { scores ->
                    val result = linkedMapOf<String, Int>()
                    val keys = scores.keys()
                    while (keys.hasNext()) {
                        val key = keys.next()
                        result[key] = scores.optInt(key, 0).coerceIn(0, 100)
                    }
                    result
                }.orEmpty()
                return Review(
                    score = score,
                    issues = strings("issues"),
                    strengths = strings("strengths"),
                    blockers = strings("blockers"),
                    categoryScores = categories,
                    testsToRun = strings("testsToRun")
                )
            }
        }
    }

    fun create(
        studyPrompt: String, buildPrompt: (String) -> String,
        reviewPrompt: (String, String, Int) -> String,
        evaluatePrompt: (String, String, Int) -> String,
        targetScore: Int = 95, maxRounds: Int = 10,
        onStage: (String) -> Unit, onComplete: (Result<Outcome>) -> Unit
    ) {
        require(targetScore in 50..100) { "목표 달성률은 50~100% 범위로 설정하세요." }
        require(maxRounds in 1..20) { "안전한 최대 개선 횟수는 1~20회입니다." }
        onStage("Study · 참고자료와 요구사항 분석")
        ask(studyPrompt) study@ { study ->
            if (study.startsWith("AI 프로젝트 생성 실패:")) {
                fail(study, onComplete); return@study
            }
            runCatching {
                workflow.addEvidence("study_notes", "study-agent", study, 0.7)
                workflow.transition(CraftWorkflowStore.Phase.BUILD, "Build · 독립 프로젝트 생성")
            }.onFailure { fail(it.message ?: "Study 단계 저장 실패", onComplete); return@study }
            onStage("Build · 새 Android 프로젝트 생성")
            ask(buildPrompt(study)) build@ { generated ->
                val initial = runCatching { saveProject(generated) }
                if (initial.isFailure) {
                    fail(initial.exceptionOrNull()?.message ?: "프로젝트 저장 실패", onComplete)
                    return@build
                }
                recordStructuralCheck("initial_source", "초기 소스 구조 검사 통과. Gradle/에뮬레이터 검증 미실행.")
                evaluate(0, maxRounds, targetScore, study, initial.getOrThrow(),
                    buildPrompt(study), reviewPrompt, evaluatePrompt, onStage, onComplete)
            }
        }
    }

    private fun evaluate(
        round: Int, maxRounds: Int, target: Int, study: String, fileCount: Int,
        projectContext: String, reviewPrompt: (String, String, Int) -> String,
        evaluatePrompt: (String, String, Int) -> String,
        onStage: (String) -> Unit, onComplete: (Result<Outcome>) -> Unit
    ) {
        onStage("Check · 목표 대비 품질 평가 $round/$maxRounds")
        ask(evaluatePrompt(projectContext, study, target)) assessment@ { raw ->
            val parsed = runCatching { Review.parse(raw) }
            if (parsed.isFailure) {
                fail("품질 평가 JSON을 읽을 수 없습니다: ${parsed.exceptionOrNull()?.message}", onComplete)
                return@assessment
            }
            val review = parsed.getOrThrow()
            runCatching {
                workflow.recordCheck(CraftWorkflowStore.CheckResult(
                    "ai_review_round_$round", review.score >= target && review.issues.isEmpty() && review.blockers.isEmpty(), review.score.toDouble(),
                    "AI 평가 추정치 ${review.score}%, 목표 ${target}%. 실제 Gradle/실행 테스트 점수 아님. " +
                        review.issues.joinToString(" | ").take(3000), false
                ))
                workflow.addEvidence("ai_quality_review", "round-$round",
                    "AI 평가 추정치 ${review.score}%; 영역별 점수: ${review.categoryScores}; " +
                        "치명적 차단 항목: ${review.blockers.joinToString("; ")}; " +
                        "강점: ${review.strengths.joinToString("; ")}; 미달: ${review.issues.joinToString("; ")}; " +
                        "권장 재검증: ${review.testsToRun.joinToString("; ")}",
                    0.45)
            }.onFailure { fail(it.message ?: "품질 평가 저장 실패", onComplete); return@assessment }

            // AI review is advisory: blockers always prevent a target-reached state.
            // Actual build/test evidence is recorded separately by the validation workflow.
            if (review.score >= target && review.issues.isEmpty() && review.blockers.isEmpty()) {
                finish(fileCount, round, study, review, target, true, onComplete)
                return@assessment
            }
            if (round >= maxRounds) {
                finish(fileCount, round, study, review, target, false, onComplete)
                return@assessment
            }

            val next = round + 1
            runCatching {
                workflow.transition(CraftWorkflowStore.Phase.REFINE, "Refine · 목표 달성 개선 $next/$maxRounds")
            }.onFailure { fail(it.message ?: "개선 단계 전환 실패", onComplete); return@assessment }
            val feedback = buildString {
                append("현재 AI 평가 추정치: ${review.score}% / 목표: ${target}%\n")
                append("미달 항목:\n")
                review.issues.forEachIndexed { i, issue -> append("${i + 1}. $issue\n") }
                append("유지할 강점:\n")
                append("치명적 차단 항목(모두 해결해야 완료 가능):\n")
                review.blockers.forEach { append("- $it\n") }
                append("영역별 점수: ${review.categoryScores}\n")
                append("수정 후 수행할 검증: ${review.testsToRun.joinToString("; ")}\n")
                review.strengths.forEach { append("- $it\n") }
            }
            onStage("Refine · 미달 항목 수정 $next/$maxRounds")
            ask(reviewPrompt(projectContext + "\n\n직전 평가 피드백:\n" + feedback, study, next)) refine@ { revised ->
                val saved = runCatching { saveProject(revised) }
                if (saved.isFailure) {
                    fail(saved.exceptionOrNull()?.message ?: "개선 결과 저장 실패", onComplete)
                    return@refine
                }
                recordStructuralCheck("refine_source_$next", "개선 소스 구조 검사 통과. Gradle/에뮬레이터 검증 미실행.")
                evaluate(next, maxRounds, target, study, saved.getOrThrow(), projectContext,
                    reviewPrompt, evaluatePrompt, onStage, onComplete)
            }
        }
    }

    private fun recordStructuralCheck(id: String, summary: String) {
        workflow.transition(CraftWorkflowStore.Phase.CHECK, "Check · 프로젝트 구조 검사")
        workflow.recordCheck(CraftWorkflowStore.CheckResult(id, true, null, summary, false))
    }

    private fun finish(
        fileCount: Int, rounds: Int, study: String, review: Review, target: Int,
        reached: Boolean, onComplete: (Result<Outcome>) -> Unit
    ) {
        runCatching {
            workflow.transition(CraftWorkflowStore.Phase.SOURCE_READY,
                if (reached) "AI 평가 목표 도달 · 실제 빌드 미검증" else "개선 중단 · 목표 미달 · 실제 빌드 미검증",
                "AI 평가 ${review.score}% / 목표 ${target}%. Gradle·에뮬레이터 검증 미실행.")
        }.onSuccess {
            onComplete(Result.success(Outcome(
                fileCount, rounds, study, review.score, target,
                reached && review.blockers.isEmpty(), review.issues,
                review.blockers, review.categoryScores
            )))
        }.onFailure { fail(it.message ?: "완료 상태 저장 실패", onComplete) }
    }

    private fun fail(reason: String, onComplete: (Result<Outcome>) -> Unit) {
        runCatching { workflow.fail(reason) }
        onComplete(Result.failure(IllegalStateException(reason)))
    }
}
