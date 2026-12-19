from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[1]
ORCHESTRATOR = (ROOT / "scripts/CraftAgentOrchestrator.kt").read_text(encoding="utf-8")
BUILDER = (ROOT / "scripts/ProjectBuilder.kt").read_text(encoding="utf-8")


class AiAutoReviewContractTest(unittest.TestCase):
    def test_structured_review_fields_are_parsed(self):
        for marker in ('strings("blockers")', 'strings("testsToRun")', 'optJSONObject("categoryScores")'):
            with self.subTest(marker=marker):
                self.assertIn(marker, ORCHESTRATOR)

    def test_critical_blocker_prevents_completion(self):
        self.assertIn('review.score >= target && review.issues.isEmpty() && review.blockers.isEmpty()', ORCHESTRATOR)
        self.assertIn('review.score >= target && review.issues.isEmpty() && review.blockers.isEmpty()', ORCHESTRATOR)

    def test_failed_review_is_sent_back_to_refine(self):
        self.assertIn('치명적 차단 항목(모두 해결해야 완료 가능)', ORCHESTRATOR)
        self.assertIn('review.blockers.forEach', ORCHESTRATOR)
        self.assertIn('review.testsToRun.joinToString', ORCHESTRATOR)

    def test_ai_review_is_not_real_build_evidence(self):
        self.assertIn('실제 Gradle/실행 테스트 점수 아님', ORCHESTRATOR)
        self.assertIn('실제 빌드 미검증', ORCHESTRATOR)
        self.assertIn('review.score >= target && review.issues.isEmpty() && review.blockers.isEmpty()', ORCHESTRATOR)

    def test_review_categories_and_blockers_are_visible_in_creator_ui(self):
        self.assertIn('reviewCategoryScores.forEach', BUILDER)
        self.assertIn('reviewBlockers.forEach', BUILDER)
        self.assertIn('AI 리뷰 영역별 점수', BUILDER)
        self.assertIn('완료 차단 결함', BUILDER)

    def test_review_prompt_requires_category_scores_and_evidence_honesty(self):
        for marker in ('functionality', 'design', 'codeQuality', 'security', 'performance',
                       'reliability', 'testReadiness', 'testsToRun', 'blockers'):
            with self.subTest(marker=marker):
                self.assertIn(marker, BUILDER)
        self.assertIn('실제 실행 증거가 없으면 testsToRun에 포함하라', BUILDER)

    def test_refine_loop_has_a_bounded_round_limit(self):
        self.assertIn('maxRounds in 1..20', ORCHESTRATOR)
        self.assertIn('maxRounds = 20', BUILDER)
        self.assertIn('maxRounds: Int = 20', ORCHESTRATOR)


if __name__ == "__main__":
    unittest.main()
