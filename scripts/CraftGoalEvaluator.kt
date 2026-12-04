package ai.storyteller.craftanything

import kotlin.math.roundToInt

/**
 * Deterministic, evidence-backed goal scoring.
 *
 * AI review findings are deliberately not accepted as GoalEvidence. Only executed
 * checks with an explicit outcome can contribute to verified attainment.
 */
internal object CraftGoalEvaluator {
    enum class Area(val defaultWeight: Int) {
        REQUIRED_FEATURES(30),
        CORE_FLOWS_AND_STATE(20),
        UI_UX_ACCESSIBILITY(15),
        ARCHITECTURE_MAINTAINABILITY(15),
        ERROR_HANDLING_AND_SECURITY(10),
        BUILD_AND_TEST_READINESS(10)
    }

    enum class Priority { MUST, SHOULD, COULD }
    enum class Outcome { PASSED, FAILED, UNKNOWN, NOT_APPLICABLE }

    data class Requirement(
        val id: String,
        val area: Area,
        val priority: Priority,
        val weight: Double,
        val acceptanceCriteria: String,
        val hardGate: Boolean = priority == Priority.MUST
    )

    data class Evidence(
        val requirementId: String,
        val checkId: String,
        val outcome: Outcome,
        /** 0..100 attainment; normally 100 for pass and 0 for fail. */
        val attainment: Double,
        val executed: Boolean,
        val summary: String,
        val timestampMillis: Long
    )

    data class Result(
        val verifiedScore: Int?,
        val verificationCoverage: Int,
        val hardGatesPassed: Boolean,
        val hardGateFailures: List<String>,
        val hardGateUnknowns: List<String>,
        val unresolvedRequirementIds: List<String>,
        val earnedWeight: Double,
        val totalWeight: Double
    ) {
        val goalMet: Boolean
            get() = verifiedScore != null && hardGatesPassed &&
                hardGateFailures.isEmpty() && hardGateUnknowns.isEmpty() &&
                unresolvedRequirementIds.isEmpty()
    }

    fun defaultWeights(): Map<Area, Int> = Area.values().associateWith { it.defaultWeight }

    fun validateRequirements(requirements: List<Requirement>) {
        require(requirements.isNotEmpty()) { "최소 한 개의 요구사항이 필요합니다." }
        require(requirements.map { it.id }.distinct().size == requirements.size) {
            "요구사항 ID는 중복될 수 없습니다."
        }
        require(requirements.all { it.id.isNotBlank() }) { "요구사항 ID가 비어 있습니다." }
        require(requirements.all { it.acceptanceCriteria.isNotBlank() }) {
            "모든 요구사항에는 관찰 가능한 인수 기준이 필요합니다."
        }
        require(requirements.all { it.weight.isFinite() && it.weight > 0.0 }) {
            "요구사항 가중치는 0보다 큰 유한한 값이어야 합니다."
        }
        require(requirements.any { it.hardGate }) { "최소 한 개의 필수 통과 조건이 필요합니다." }
    }

    fun evaluate(requirements: List<Requirement>, evidence: List<Evidence>): Result {
        validateRequirements(requirements)
        val byRequirement = evidence
            .filter { it.executed && it.requirementId in requirements.map(Requirement::id) }
            .groupBy(Evidence::requirementId)

        var earned = 0.0
        var covered = 0.0
        val failedGates = mutableListOf<String>()
        val unknownGates = mutableListOf<String>()
        val unresolved = mutableListOf<String>()

        requirements.forEach { requirement ->
            val records = byRequirement[requirement.id].orEmpty()
            if (records.isEmpty()) {
                unresolved += requirement.id
                if (requirement.hardGate) unknownGates += requirement.id
                return@forEach
            }

            // Latest executed result is authoritative for a requirement.
            val latest = records.maxByOrNull(Evidence::timestampMillis)!!
            when (latest.outcome) {
                Outcome.PASSED -> {
                    val attainment = latest.attainment.coerceIn(0.0, 100.0) / 100.0
                    earned += requirement.weight * attainment
                    covered += requirement.weight
                    if (requirement.hardGate && attainment < 1.0) failedGates += requirement.id
                }
                Outcome.FAILED -> {
                    covered += requirement.weight
                    if (requirement.hardGate) failedGates += requirement.id
                }
                Outcome.UNKNOWN -> {
                    if (requirement.hardGate) unknownGates += requirement.id
                    unresolved += requirement.id
                }
                Outcome.NOT_APPLICABLE -> {
                    // N/A is excluded from both score and coverage; the requirement
                    // must be explicitly waived by the product/user policy upstream.
                    unresolved += requirement.id
                    if (requirement.hardGate) unknownGates += requirement.id
                }
            }
        }

        val total = requirements.sumOf(Requirement::weight)
        // Score only the evaluated portion; coverage is shown separately so a
        // small, easy subset cannot masquerade as a fully verified project.
        val score = if (covered > 0.0) ((earned / covered) * 100.0).roundToInt().coerceIn(0, 100) else null
        val coverage = ((covered / total) * 100.0).roundToInt().coerceIn(0, 100)
        val gatesPassed = failedGates.isEmpty() && unknownGates.isEmpty()
        return Result(
            verifiedScore = score,
            verificationCoverage = coverage,
            hardGatesPassed = gatesPassed,
            hardGateFailures = failedGates,
            hardGateUnknowns = unknownGates,
            unresolvedRequirementIds = unresolved.distinct(),
            earnedWeight = earned,
            totalWeight = total
        )
    }

    /** Weighted quality score for the six default areas, validated to exactly 100%. */
    fun validateAreaWeights(weights: Map<Area, Int>) {
        require(weights.keys == Area.values().toSet()) { "모든 평가 영역의 가중치가 필요합니다." }
        require(weights.values.all { it in 0..100 }) { "영역별 가중치는 0~100 범위여야 합니다." }
        require(weights.values.sum() == 100) { "평가 영역 가중치 합계는 100이어야 합니다." }
    }
}
