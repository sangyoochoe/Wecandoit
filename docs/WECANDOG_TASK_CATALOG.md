# WECANDOG Task Catalog

All presets use the existing shared Study → Build → Check → Refine workflow and remain editable by the user. They are task definitions routed through the existing project builder, not separate autonomous agents.

| ID | Task | Current integration |
|---|---|---|
| self_healing | 오류 수정 / Self-Healing | AI 소스 검토·수정 지시 템플릿; 자동 빌드 재실행/롤백 어댑터 미연결 |
| bug_hunter | 버그 헌터 | AI 정적 코드 검토·재현 절차 작성 템플릿 |
| screenshot_to_app | 스크린샷 → 앱 | UI 분석·구현 지시 템플릿; 이미지 입력/비전 모델 어댑터 필요 |
| ui_redesign | UI 리디자인 | 기존 기능 보존형 UI 개선 지시 템플릿; 시각 회귀 어댑터 필요 |
| autonomous_qa | 자율 QA | QA 시나리오 생성 템플릿; 계측 테스트/에뮬레이터 어댑터 필요 |
| clean_room_rebuild | 앱 새로 만들기 | 기존 Study → Build → Check → Refine 프로젝트 생성 흐름 |
| app_clone_builder | 기능 참고 앱 만들기 | 관찰 가능한 기능을 독립 구현하는 생성 템플릿; 자동 앱 탐색 어댑터 미연결 |
| performance | 성능 최적화 | 성능 병목 분석·수정 지시 템플릿; 프로파일러 어댑터 필요 |

## Execution boundary

The Android app currently selects a task preset, places its request into the editable project instruction, and uses the shared workflow. This catalog does not by itself provide autonomous tool execution, screenshot understanding, emulator-driven QA, profiling, automatic repair retries, or rollback. Those require explicit adapters and must be reported as unavailable until implemented and verified.

Task ideas were informed by reusable-agent patterns such as goal-driven journeys, screenshot-backed QA, and self-healing test workflows. WECANDOG keeps its own Android-native workflow and does not vendor external projects or claim their capabilities.
