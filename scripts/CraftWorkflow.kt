package ai.storyteller.craftanything

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/** Durable run ledger. Progress is event-driven; it never invents a percentage. */
internal class CraftWorkflowStore(context: Context) {
    enum class Phase { IDLE, STUDY, BUILD, CHECK, REFINE, SOURCE_READY, READY, FAILED, PAUSED }
    data class CheckResult(val checkId: String, val passed: Boolean?, val score: Double?, val summary: String, val executed: Boolean)

    private val file = File(context.filesDir, "craft-workflow/state.json")
    private val goalFile = File(context.filesDir, "craft-workflow/goal.json")
    private val lock = Any()
    private var data = load()
    private var goalData = loadGoal()
    private fun fresh() = JSONObject().put("schemaVersion", 2).put("runId", UUID.randomUUID().toString())
        .put("phase", Phase.IDLE.name).put("status", "대기 중")
        .put("events", JSONArray()).put("evidence", JSONArray()).put("checks", JSONArray())
    private fun load(): JSONObject = runCatching { if (file.exists()) JSONObject(file.readText()) else fresh() }.getOrElse { fresh() }
    private fun loadGoal(): JSONObject = runCatching { if (goalFile.exists()) JSONObject(goalFile.readText()) else JSONObject() }.getOrElse { JSONObject() }
    private fun saveGoalFile() {
        goalFile.parentFile?.mkdirs()
        val tmp = File(goalFile.parentFile, "goal.tmp")
        tmp.writeText(goalData.toString(2))
        if (goalFile.exists()) check(goalFile.delete()) { "목표 파일 교체 실패" }
        check(tmp.renameTo(goalFile)) { "목표 파일 저장 실패" }
    }

    private fun save() = synchronized(lock) {
        file.parentFile?.mkdirs()
        data.put("updatedAt", System.currentTimeMillis())
        val tmp = File(file.parentFile, "state.tmp")
        val backup = File(file.parentFile, "state.bak")
        tmp.writeText(data.toString(2))
        if (backup.exists()) check(backup.delete()) { "상태 백업 정리 실패" }
        if (file.exists()) check(file.renameTo(backup)) { "상태 파일 백업 실패" }
        if (!tmp.renameTo(file)) {
            if (backup.exists()) backup.renameTo(file)
            error("워크플로 상태 저장 실패")
        }
        backup.delete()
    }

    fun begin(reference: String, evidence: String) = synchronized(lock) {
        data = fresh()
        data.put("phase", Phase.STUDY.name).put("status", "참고자료 분석")
        event("STUDY_STARTED", "참고자료 분석 시작")
        val native = JSONObject(NativeBridge.nativeWorkflowAddEvidence(
            data.toString(), "reference", reference, evidence, if (evidence.isBlank()) 0.0 else 0.65
        ))
        require(native.optBoolean("ok")) { native.optString("error", "Rust 참고자료 기록 실패") }
        data = native.getJSONObject("state")
        save()
    }
    fun addEvidence(kind: String, source: String, summary: String, confidence: Double) = synchronized(lock) {
        val native = JSONObject(NativeBridge.nativeWorkflowAddEvidence(data.toString(), kind, source, summary, confidence))
        require(native.optBoolean("ok")) { native.optString("error", "Rust 근거 기록 실패") }
        data = native.getJSONObject("state")
        save()
    }
    private fun addEvidenceInternal(kind: String, source: String, summary: String, confidence: Double) {
        val a = data.optJSONArray("evidence") ?: JSONArray().also { data.put("evidence", it) }
        a.put(JSONObject().put("id", UUID.randomUUID().toString()).put("kind", kind)
            .put("source", source.take(500)).put("summary", summary.take(12000))
            .put("confidence", confidence.coerceIn(0.0, 1.0)).put("at", System.currentTimeMillis()))
    }

    fun transition(next: Phase, status: String, detail: String = "") = synchronized(lock) {
        val current = phase()
        val allowed = when (current) {
            Phase.IDLE, Phase.SOURCE_READY, Phase.READY, Phase.FAILED, Phase.PAUSED -> setOf(Phase.STUDY)
            Phase.STUDY -> setOf(Phase.BUILD, Phase.FAILED, Phase.PAUSED)
            Phase.BUILD -> setOf(Phase.CHECK, Phase.FAILED, Phase.PAUSED)
            Phase.CHECK -> setOf(Phase.REFINE, Phase.SOURCE_READY, Phase.READY, Phase.FAILED, Phase.PAUSED)
            Phase.REFINE -> setOf(Phase.CHECK, Phase.FAILED, Phase.PAUSED)
        }
        require(next in allowed) { "잘못된 단계 전환: ${current.name} -> ${next.name}" }
        val native = JSONObject(NativeBridge.nativeWorkflowTransition(data.toString(), next.name, status, detail))
        require(native.optBoolean("ok")) { native.optString("error", "Rust 워크플로 단계 전환 실패") }
        data = native.getJSONObject("state")
        save()
    }

    fun startRefinement(status: String) = synchronized(lock) {
        val current = phase()
        require(current == Phase.SOURCE_READY || current == Phase.READY || current == Phase.CHECK) {
            "소스 검토가 끝난 프로젝트만 개선할 수 있습니다."
        }
        val native = JSONObject(NativeBridge.nativeWorkflowTransition(data.toString(), Phase.REFINE.name, status, "AI 소스 개선 단계 시작"))
        require(native.optBoolean("ok")) { native.optString("error", "Rust 개선 단계 전환 실패") }
        data = native.getJSONObject("state")
        save()
    }

    /** Records the exact check and whether it was actually executed. */
    fun recordCheck(result: CheckResult) = synchronized(lock) {
        val a = data.optJSONArray("checks") ?: JSONArray().also { data.put("checks", it) }
        val native = JSONObject(NativeBridge.nativeWorkflowRecordCheck(
            data.toString(), result.checkId,
            result.passed?.let { if (it) 1 else 0 } ?: -1,
            result.score ?: Double.NaN, result.summary, result.executed
        ))
        require(native.optBoolean("ok")) { native.optString("error", "Rust 검사 기록 실패") }
        data = native.getJSONObject("state")
        save()
    }
    fun fail(reason: String) = synchronized(lock) {
        val native = JSONObject(NativeBridge.nativeWorkflowTransition(data.toString(), Phase.FAILED.name, reason, reason))
        require(native.optBoolean("ok")) { native.optString("error", "Rust 실패 상태 기록 실패") }
        data = native.getJSONObject("state")
        save()
    }
    fun pause(reason: String) = synchronized(lock) {
        val native = JSONObject(NativeBridge.nativeWorkflowTransition(data.toString(), Phase.PAUSED.name, reason, reason))
        require(native.optBoolean("ok")) { native.optString("error", "Rust 일시중지 기록 실패") }
        data = native.getJSONObject("state")
        save()
    }

    /** Persists the explicit user goal separately from reference-analysis evidence. */
    fun saveGoal(requirements: List<CraftGoalEvaluator.Requirement>, targetScore: Int) = synchronized(lock) {
        CraftGoalEvaluator.validateRequirements(requirements)
        require(targetScore in 70..100) { "목표 점수는 70~100 범위여야 합니다." }
        val rows = JSONArray()
        requirements.forEach { r ->
            rows.put(JSONObject()
                .put("id", r.id).put("area", r.area.name).put("priority", r.priority.name)
                .put("weight", r.weight).put("acceptanceCriteria", r.acceptanceCriteria)
                .put("hardGate", r.hardGate))
        }
        goalData = JSONObject().put("targetScore", targetScore)
            .put("requirements", rows).put("evidence", JSONArray())
        event("GOAL_SAVED", "사용자 요구사항 ${requirements.size}개 및 목표 ${targetScore}% 저장")
        saveGoalFile()
        save()
    }

    /** Only executed, timestamped verification evidence is eligible for scoring. */
    fun recordGoalEvidence(evidence: CraftGoalEvaluator.Evidence) = synchronized(lock) {
        val requirements = readGoalRequirements()
        require(requirements.any { it.id == evidence.requirementId }) { "등록되지 않은 요구사항 증거입니다: ${evidence.requirementId}" }
        val rows = goalData.optJSONArray("evidence") ?: JSONArray().also { goalData.put("evidence", it) }
        rows.put(JSONObject()
            .put("requirementId", evidence.requirementId).put("checkId", evidence.checkId)
            .put("outcome", evidence.outcome.name).put("attainment", evidence.attainment.coerceIn(0.0, 100.0))
            .put("executed", evidence.executed).put("summary", evidence.summary.take(12000))
            .put("timestampMillis", evidence.timestampMillis))
        event("GOAL_EVIDENCE", "${evidence.checkId}: ${evidence.outcome.name}")
        saveGoalFile()
        save()
    }

    fun goalEvaluation(): CraftGoalEvaluator.Result? = synchronized(lock) {
        val requirements = readGoalRequirements()
        if (requirements.isEmpty()) return@synchronized null
        val rows = goalData.optJSONArray("evidence") ?: JSONArray()
        val evidence = (0 until rows.length()).mapNotNull { index ->
            runCatching {
                val row = rows.getJSONObject(index)
                CraftGoalEvaluator.Evidence(
                    requirementId = row.getString("requirementId"),
                    checkId = row.getString("checkId"),
                    outcome = CraftGoalEvaluator.Outcome.valueOf(row.getString("outcome")),
                    attainment = row.optDouble("attainment", 0.0),
                    executed = row.optBoolean("executed", false),
                    summary = row.optString("summary"),
                    timestampMillis = row.optLong("timestampMillis")
                )
            }.getOrNull()
        }
        CraftGoalEvaluator.evaluate(requirements, evidence)
    }

    fun goalTargetScore(): Int = synchronized(lock) { goalData.optInt("targetScore", 95) }

    private fun readGoalRequirements(): List<CraftGoalEvaluator.Requirement> {
        val rows = goalData.optJSONArray("requirements") ?: return emptyList()
        return (0 until rows.length()).mapNotNull { index ->
            runCatching {
                val row = rows.getJSONObject(index)
                CraftGoalEvaluator.Requirement(
                    id = row.getString("id"),
                    area = CraftGoalEvaluator.Area.valueOf(row.getString("area")),
                    priority = CraftGoalEvaluator.Priority.valueOf(row.getString("priority")),
                    weight = row.getDouble("weight"),
                    acceptanceCriteria = row.getString("acceptanceCriteria"),
                    hardGate = row.optBoolean("hardGate", true)
                )
            }.getOrNull()
        }
    }

    fun phase(): Phase = runCatching { Phase.valueOf(data.optString("phase", Phase.IDLE.name)) }.getOrDefault(Phase.IDLE)
    fun snapshot(): JSONObject = synchronized(lock) { JSONObject(data.toString()) }
    private fun event(type: String, message: String) {
        val a = data.optJSONArray("events") ?: JSONArray().also { data.put("events", it) }
        a.put(JSONObject().put("sequence", a.length() + 1).put("type", type)
            .put("message", message.take(2000)).put("at", System.currentTimeMillis()))
        while (a.length() > 300) a.remove(0)
    }
}
