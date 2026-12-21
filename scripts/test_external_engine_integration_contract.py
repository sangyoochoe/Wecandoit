from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[1]
WORKFLOW = (ROOT / ".github/workflows/android.yml").read_text(encoding="utf-8")
APPIUM = (ROOT / "scripts/appium_android_smoke.mjs").read_text(encoding="utf-8")
INTEGRATION = (ROOT / "docs/UPSTREAM_SOURCE_INTEGRATION.md").read_text(encoding="utf-8")


class ExternalEngineIntegrationContractTests(unittest.TestCase):
    def test_integration_branch_runs_android_ci(self):
        self.assertIn("integration/craftanything-engine-adoption", WORKFLOW)

    def test_appium_is_installed_as_host_side_test_runner(self):
        self.assertIn("npm install --global appium@2", WORKFLOW)
        self.assertIn("appium driver install uiautomator2", WORKFLOW)
        self.assertIn("scripts/appium_android_smoke.mjs", WORKFLOW)
        self.assertIn("for attempt in $(seq 1 60); do curl -fsS", WORKFLOW)
        self.assertIn('AAPT="$(find "$ANDROID_HOME/build-tools" -type f -name aapt | sort -V | tail -n 1)"', WORKFLOW)
        self.assertIn('Android SDK build-tools aapt executable was not found.', WORKFLOW)
        self.assertIn('test -n "$AAPT" && test -f "$AAPT"', WORKFLOW)
        self.assertNotIn('test -x "$AAPT"', WORKFLOW)
        self.assertIn('"$AAPT" dump badging artifacts/debug/app-debug.apk', WORKFLOW)
        self.assertIn('"$AAPT" dump badging artifacts/generated-fixture/debug/app-debug.apk', WORKFLOW)
        self.assertIn('test "$APP_PACKAGE" = "ai.storyteller.craftanything"', WORKFLOW)
        self.assertIn('test "$FIXTURE_PACKAGE" = "com.wecandoit.fixture"', WORKFLOW)
        self.assertNotIn("cmd package resolve-activity", WORKFLOW)

    def test_appium_smoke_creates_session_and_collects_real_device_evidence(self):
        for marker in (
            '"appium:automationName": "UiAutomator2"',
            '"appium:appPackage": packageName',
            '${sessionId}/source',
            '${sessionId}/screenshot',
            "APPIUM_SMOKE_OK",
            "appium-\u0024{safeName}-smoke.png",
            "appium-\u0024{safeName}-hierarchy.xml",
        ):
            with self.subTest(marker=marker):
                self.assertIn(marker, APPIUM)

    def test_android_runtime_and_host_service_boundaries_are_explicit(self):
        self.assertIn("host-side", INTEGRATION)
        self.assertIn("not an Android terminal backend", INTEGRATION)
        self.assertIn("not a runtime dependency of the Android APK", INTEGRATION)


if __name__ == "__main__":
    unittest.main(verbosity=2)
