#!/usr/bin/env python3
"""Regression contract tests for Cloud Anything's general Android app creator.

These are source-contract tests, not proof that an AI-generated sample app builds
or that its user flows work. Those require generated-project acceptance runs.
"""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[1]
PROJECT_BUILDER = (ROOT / "scripts/ProjectBuilder.kt").read_text(encoding="utf-8")
GAME_PATCH = (ROOT / "scripts/patch_android_browser_game.py").read_text(encoding="utf-8")
GAME_BUILDER = (ROOT / "scripts/BrowserGameBuilder.kt").read_text(encoding="utf-8")


class GeneralAndroidCreatorContractTests(unittest.TestCase):
    def test_general_app_is_the_default(self):
        self.assertIn('mutableStateOf("MyApp")', PROJECT_BUILDER)
        self.assertIn("범용 Android 앱 제작 에이전트", PROJECT_BUILDER)
        self.assertIn("게임에 한정하지 말고", PROJECT_BUILDER)
        self.assertIn("게임 템플릿을 기본값으로 강제하지 말고", PROJECT_BUILDER)

    def test_mobile_ui_shows_non_game_app_examples(self):
        for example in ("가계부", "일정 관리", "학습 앱", "쇼핑 앱", "채팅 앱", "사진 정리 앱"):
            with self.subTest(example=example):
                self.assertIn(example, PROJECT_BUILDER)
        self.assertIn("새 Android 앱 만들기", PROJECT_BUILDER)
        self.assertIn("만들 앱의 목적과 원하는 기능", PROJECT_BUILDER)

    def test_prompt_requires_real_app_flows_and_honest_validation(self):
        for requirement in (
            "화면·데이터 모델·상태·탐색·입력 검증",
            "오류·빈 상태",
            "TODO, 가짜 버튼, 미구현 기능을 완료된 것처럼 표현하지 마라",
            "실행하지 않은 테스트·빌드는 실행했다고 말하지 말고",
        ):
            with self.subTest(requirement=requirement):
                self.assertIn(requirement, PROJECT_BUILDER)

    def test_android_project_output_is_bounded_and_path_safe(self):
        for guard in (
            "files.length() in 1..30",
            'path.split(\'/\').none { it == ".." || it == "." || it.isBlank() }',
            "seen.add(path)",
            "total <= 2L * 1024 * 1024",
            "out.canonicalPath.startsWith(staging.canonicalPath + File.separator)",
            "validateAndroidProject(staging)",
        ):
            with self.subTest(guard=guard):
                self.assertIn(guard, PROJECT_BUILDER)

    def test_browser_game_remains_a_separate_destination_and_store(self):
        self.assertIn("BROWSER_GAME", GAME_PATCH)
        self.assertIn("BrowserGameBuilderScreen", GAME_PATCH)
        self.assertIn('File(activity.filesDir, "browser-game-project")', GAME_BUILDER)
        self.assertIn('"browser-3d-game"', GAME_BUILDER)
        self.assertIn("index.html", GAME_BUILDER)


if __name__ == "__main__":
    unittest.main(verbosity=2)
