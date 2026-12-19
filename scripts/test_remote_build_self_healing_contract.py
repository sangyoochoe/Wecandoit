from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[1]
REMOTE = (ROOT / "scripts/RemoteAndroidBuild.kt").read_text(encoding="utf-8")
BUILDER = (ROOT / "scripts/ProjectBuilder.kt").read_text(encoding="utf-8")


class RemoteBuildSelfHealingContractTests(unittest.TestCase):
    def test_generated_workflow_runs_real_instrumentation_tests(self):
        self.assertIn(":app:connectedDebugAndroidTest", BUILDER)
        self.assertIn("outputs/androidTest-results/connected", BUILDER)
        self.assertIn("reports/androidTests/connected", BUILDER)

    def test_remote_build_waits_for_completed_workflow_and_never_guesses_success(self):
        self.assertIn('if (status != "completed") return ResultInfo', REMOTE)
        self.assertIn('if (conclusion != "success")', REMOTE)
        self.assertIn('failureSummary = buildString', REMOTE)
        self.assertIn('failureSummary', REMOTE)
        self.assertIn('빌드·에뮬레이터 검증 ${if (conclusion == "success"', REMOTE)

    def test_failed_job_logs_are_collected_for_repair(self):
        self.assertIn('downloadJobLog("/repos/$owner/$repo/actions/jobs/$jobId/logs", token)', REMOTE)
        self.assertIn("append(logText.takeLast(24000))", REMOTE)

    def test_ai_repair_is_bounded_and_requires_an_actual_retry(self):
        self.assertIn('private const val MAX_REMOTE_AI_REPAIR_ATTEMPTS = 20', BUILDER)
        self.assertIn('attemptedSourceFingerprints.add(repairedFingerprint)', BUILDER)
        self.assertIn('동일한 소스를 다시 반환', BUILDER)
        self.assertIn('repairAttempts < MAX_REMOTE_AI_REPAIR_ATTEMPTS', BUILDER)
        self.assertIn('repairAttempts = repairNumber', BUILDER)
        self.assertNotIn('attempt < 3', BUILDER)
        self.assertIn('val failedDetails = buildResult.details.takeLast(24000)', BUILDER)
        self.assertIn('val repaired = suspendCoroutine<String>', BUILDER)
        self.assertIn('store.save(repaired)', BUILDER)
        self.assertIn('buildResult = RemoteAndroidBuild(activity).publishAndBuild', BUILDER)

    def test_repair_prompt_preserves_requirements_and_failure_evidence(self):
        self.assertIn('사용자 요구사항: $request', BUILDER)
        self.assertIn('실제 GitHub Actions 실패 로그:', BUILDER)
        self.assertIn('실행하지 않은 검사는 통과했다고 말하지 마라.', BUILDER)
        self.assertIn('실패하지 않은 기능과 사용자 요구는 보존', BUILDER)

    def test_runtime_validation_result_is_recorded_as_goal_evidence(self):
        self.assertIn('requirementId = "android_build_validation"', BUILDER)
        self.assertIn('CraftGoalEvaluator.Outcome.PASSED', BUILDER)
        self.assertIn('CraftGoalEvaluator.Outcome.FAILED', BUILDER)
        self.assertIn('executed = passed != null && info.status == "completed"', BUILDER)
        self.assertIn('info.acceptanceResults.values.all { it }', BUILDER)
        self.assertIn('requirementId = requirementId', BUILDER)
        self.assertIn('CRAFT_ACCEPTANCE_TESTS.json', REMOTE)
        self.assertIn('testMethod', REMOTE)
        self.assertIn('if: always()', BUILDER)


if __name__ == "__main__":
    unittest.main(verbosity=2)
