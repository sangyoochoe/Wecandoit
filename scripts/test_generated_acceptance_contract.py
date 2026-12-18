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
            'uiautomator',
            'Regex("@Test[',
            "testClass",
            "testMethod",
        ):
            with self.subTest(marker=marker):
                self.assertIn(marker, BUILDER)

    def test_acceptance_ids_map_to_user_goal_requirements_and_artifacts_survive_failure(self):
        self.assertIn('"id":"user_requirement_1"', BUILDER)
        self.assertIn('user_requirement_1, user_requirement_2', BUILDER)
        self.assertIn('CRAFT_ACCEPTANCE_TESTS.json', BUILDER)
        self.assertIn('if: always()', BUILDER)
        self.assertIn('outputs/androidTest-results/connected', BUILDER)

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


    def test_checked_in_generated_fixture_has_real_requirement_mapping(self):
        import json
        fixture = ROOT / "tests/fixtures/generated-android-app"
        contract = json.loads((fixture / "CRAFT_ACCEPTANCE_TESTS.json").read_text(encoding="utf-8"))
        requirements = contract["requirements"]
        self.assertGreaterEqual(len(requirements), 1)
        for requirement in requirements:
            test_file = fixture / requirement["testFile"]
            self.assertTrue(test_file.is_file())
            source = test_file.read_text(encoding="utf-8")
            self.assertIn("class " + requirement["testClass"], source)
            self.assertIn("fun " + requirement["testMethod"], source)
            self.assertIn("@Test", source)
            self.assertTrue(any(token in source for token in ("findObject", "waitForIdle", "onView", "onNode")))

    def test_fixture_build_is_part_of_ci_and_manual_emulator_job(self):
        self.assertIn("generated-project-fixture:", WORKFLOW)
        self.assertIn(":app:assembleDebugAndroidTest", WORKFLOW)
        self.assertIn("generated-android-acceptance-fixture", WORKFLOW)
        self.assertIn("com.wecandoit.fixture.test/androidx.test.runner.AndroidJUnitRunner", WORKFLOW)

    def test_repository_ci_runs_this_contract(self):
        self.assertIn("python3 -m unittest scripts/test_generated_acceptance_contract.py", WORKFLOW)


if __name__ == "__main__":
    unittest.main(verbosity=2)
