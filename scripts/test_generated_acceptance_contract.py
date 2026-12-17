from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[1]
BUILDER = (ROOT / "scripts/ProjectBuilder.kt").read_text(encoding="utf-8")
WORKFLOW = (ROOT / ".github/workflows/android.yml").read_text(encoding="utf-8")


class GeneratedAcceptanceContractTests(unittest.TestCase):
    def test_generated_projects_require_requirement_linked_instrumentation_tests(self):
        for marker in (
            'required("CRAFT_ACCEPTANCE_TESTS.json")',
            'optJSONArray("requirements")',
            "acceptanceRequirements.length() in 1..12",
            'startsWith("app/src/androidTest/")',
            'androidx\\.test:uiautomator',
            'Regex("@Test[',
            "testClass",
            "testMethod",
        ):
            with self.subTest(marker=marker):
                self.assertIn(marker, BUILDER)

    def test_generation_prompt_requires_real_core_flow_tests(self):
        for marker in (
            "각 핵심 MUST 기능/사용자 흐름마다 실제 AndroidJUnit4 계측 테스트",
            "AndroidX UIAutomator(UiDevice)",
            "단순 앱 실행 확인이나 assert(true)만 있는 테스트는 금지",
            "CRAFT_ACCEPTANCE_TESTS.json",
            "testMethod",
        ):
            with self.subTest(marker=marker):
                self.assertIn(marker, BUILDER)

    def test_generated_workflow_executes_and_uploads_instrumentation_evidence(self):
        self.assertIn(":app:connectedDebugAndroidTest", BUILDER)
        self.assertIn("outputs/androidTest-results/connected", BUILDER)
        self.assertIn("reports/androidTests/connected", BUILDER)
        self.assertIn("requirement-linked Android instrumentation acceptance tests", BUILDER)

    def test_repository_ci_runs_this_contract(self):
        self.assertIn("python3 -m unittest scripts/test_generated_acceptance_contract.py", WORKFLOW)


if __name__ == "__main__":
    unittest.main(verbosity=2)
