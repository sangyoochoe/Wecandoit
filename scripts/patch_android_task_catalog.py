from pathlib import Path
import re

root = Path("craft-anything-android/app/src/main/java/ai/storyteller/craftanything")
root.mkdir(parents=True, exist_ok=True)
(root / "CraftTaskCatalog.kt").write_text(
    Path("scripts/CraftTaskCatalog.kt").read_text(encoding="utf-8"),
    encoding="utf-8"
)

builder = root / "ProjectBuilder.kt"
s = builder.read_text(encoding="utf-8")

state_anchor = '    var request by remember { mutableStateOf("참고 게임의 진행 방식은 참고하되 캐릭터와 배경은 새롭게 만들고 모바일 세로 화면에 맞춰 주세요.") }'
state_new = state_anchor + '\n    var selectedTaskId by remember { mutableStateOf("clean_room_rebuild") }'
if state_anchor in s and "selectedTaskId" not in s:
    s = s.replace(state_anchor, state_new, 1)
elif "selectedTaskId" not in s:
    raise SystemExit("Task selector state anchor missing")

ui_anchor = '        OutlinedTextField(request, { request = it }, Modifier.fillMaxWidth(), minLines = 3, label = { Text("예: 비슷한 앱 만들기, 다크 모드 추가, 로그인 개선, 디자인 현대화") })'
ui_new = '''        Text("추천 작업 Task", style = MaterialTheme.typography.titleMedium)
        Text("공통 AI 작업 흐름에서 실행할 작업 유형을 선택하세요.", style = MaterialTheme.typography.bodySmall)
        CraftTaskCatalog.tasks.forEach { task ->
            val selected = selectedTaskId == task.id
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (selected) CraftAccent.copy(alpha = 0.14f) else CraftSurface
                ),
                onClick = {
                    selectedTaskId = task.id
                    request = task.request
                }
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(task.title, style = MaterialTheme.typography.titleSmall)
                    Text(task.summary, style = MaterialTheme.typography.bodySmall)
                    if (selected) Text("선택됨 · " + task.capabilityNote, style = MaterialTheme.typography.labelSmall, color = CraftAccent)
                }
            }
        }
        OutlinedTextField(request, { request = it }, Modifier.fillMaxWidth(), minLines = 3, label = { Text("선택한 Task의 작업 지시 (직접 수정 가능)") })'''
if ui_anchor in s and "추천 작업 Task" not in s:
    s = s.replace(ui_anchor, ui_new, 1)
elif "추천 작업 Task" not in s:
    raise SystemExit("Task selector UI anchor missing")
# Persist selected task ID alongside the goal so run history can identify the chosen preset.
goal_anchor = 'val goal = JSONObject()'
if goal_anchor in s and '.put("taskPresetId", selectedTaskId)' not in s:
    s = s.replace(goal_anchor, goal_anchor + '\n                    .put("taskPresetId", selectedTaskId)', 1)
builder.write_text(s, encoding="utf-8")
print("Integrated task catalog and selectable presets into ProjectBuilder.")
