# WECANDOG Task Catalog

All presets use the existing shared Study → Build → Check → Refine workflow and remain editable by the user.

| ID | Task | Current integration |
|---|---|---|
| self_healing | 오류 수정 / Self-Healing | AI 소스 검토·수정 지시 템플릿 |
| screenshot_to_app | 스크린샷 → 앱 | UI 분석·구현 지시 템플릿; 비전 모델/이미지 입력 어댑터 필요 |
| autonomous_qa | 자율 QA | QA 시나리오 생성 템플릿; 계측 테스트/에뮬레이터 어댑터 필요 |
| clean_room_rebuild | 앱 새로 만들기 | 기존 프로젝트 생성 흐름 |
| performance | 성능 최적화 | 성능 병목 분석·수정 지시 템플릿; 프로파일러 어댑터 필요 |

These are task presets, not five separate autonomous agents. They do not claim automatic test execution, screenshot vision, profiler access, rollback, or autonomous code execution where those adapters are not implemented. The common engine remains the existing Android Study/Build/Check/Refine flow.
