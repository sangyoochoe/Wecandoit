package ai.storyteller.craftanything

/** Reusable task presets for the shared Study → Build → Check → Refine workflow. */
internal object CraftTaskCatalog {
    data class Task(
        val id: String,
        val title: String,
        val summary: String,
        val request: String,
        val capabilityNote: String
    )

    val tasks = listOf(
        Task(
            "self_healing", "오류 수정 / Self-Healing",
            "오류 원인을 분석하고 수정안을 만든 뒤 검증 항목을 정리합니다.",
            "현재 Android 프로젝트의 오류와 미완성 기능을 찾아 우선순위를 정하고, 원인을 설명한 뒤 최소 범위로 수정해 줘. 변경 파일과 수정 이유를 요약하고, 실제 실행하지 않은 테스트는 통과했다고 말하지 마.",
            "현재 연결된 범위: AI 기반 소스 검토·수정 제안. 실제 Gradle 빌드/테스트 자동 재실행과 롤백은 별도 실행 어댑터가 필요합니다."
        ),
        Task(
            "screenshot_to_app", "스크린샷 → 앱",
            "화면 구조와 상호작용 요구사항을 명세로 바꿔 새 UI를 설계합니다.",
            "제공한 스크린샷을 참고해 화면의 레이아웃, 컴포넌트, 간격, 색상, 타이포그래피와 상호작용을 분석하고 독립적인 Android UI로 구현해 줘. 원본 이미지·브랜드 자산·코드를 무단 복제하지 말고, 추정한 부분은 표시해 줘.",
            "스크린샷 첨부와 비전 모델 연결이 필요합니다. 현재는 텍스트 기반 작업 지시 템플릿입니다."
        ),
        Task(
            "autonomous_qa", "자율 QA",
            "요구사항별 테스트 시나리오와 실패 조건을 작성합니다.",
            "이 프로젝트의 핵심 사용자 흐름을 기준으로 정상·오류·경계 조건 QA 시나리오를 만들고, 각 시나리오에 사전조건, 단계, 기대 결과, 심각도를 붙여 줘. 실제 실행된 테스트와 아직 실행되지 않은 테스트를 구분해 보고해 줘.",
            "테스트 계획·AI 검토 템플릿입니다. 자동 UI 테스트 실행에는 계측 테스트 및 에뮬레이터 어댑터가 필요합니다."
        ),
        Task(
            "clean_room_rebuild", "앱 새로 만들기",
            "참고 앱의 관찰 가능한 기능을 바탕으로 독립적인 앱을 생성합니다.",
            "참고자료에서 관찰한 사용자 가치와 기능 요구사항을 분리하고, 독립적인 Android 앱을 설계·생성해 줘. 원본 코드, 리소스, 상표, 캐릭터를 복사하지 말고 사용자가 요청한 변경사항을 우선해 줘.",
            "현재 Study → Build → Check → Refine 생성 흐름을 사용합니다."
        ),
        Task(
            "performance", "성능 최적화",
            "병목 후보와 측정 계획을 만들고 안전한 개선안을 제안합니다.",
            "이 프로젝트의 시작 시간, 스크롤, 메모리, 네트워크 및 렌더링 성능 병목 후보를 조사하고 영향도 순으로 정리해 줘. 측정 근거가 없는 수치는 만들지 말고, 개선 전후 측정 방법과 회귀 위험을 포함해 수정안을 제시해 줘.",
            "현재는 AI 기반 분석·수정 지시입니다. 실제 프로파일링에는 Android Profiler/벤치마크 실행 연결이 필요합니다."
        )
    )

    fun find(id: String): Task? = tasks.firstOrNull { it.id == id }
}
