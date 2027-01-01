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

function_anchor = "internal fun ProjectBuilderScreen("
if "selectedTaskId" not in s:
    signature = s.find(function_anchor)
    if signature < 0:
        raise SystemExit("Task selector state anchor missing: ProjectBuilderScreen not found")
    line_end = s.find("\\n", signature)
    if line_end < 0:
        raise SystemExit("ProjectBuilderScreen signature line is incomplete")
    s = s[:line_end + 1] + '    var selectedTaskId by remember { mutableStateOf("clean_room_rebuild") }\\n' + s[line_end + 1:]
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
if "추천 작업 Task" not in s:
    field = re.search(r'(?m)^\\s*OutlinedTextField\\(request,.*
# Persist selected task ID alongside the goal so run history can identify the chosen preset.
goal_anchor = 'val goal = JSONObject()'
if goal_anchor in s and '.put("taskPresetId", selectedTaskId)' not in s:
    s = s.replace(goal_anchor, goal_anchor + '\n                    .put("taskPresetId", selectedTaskId)', 1)
builder.write_text(s, encoding="utf-8")
print("Integrated task catalog and selectable presets into ProjectBuilder.")
, s)
    if not field:
        raise SystemExit("Task selector UI anchor missing: request field not found")
    s = s[:field.start()] + ui_new + s[field.end():]
# Persist selected task ID alongside the goal so run history can identify the chosen preset.
goal_anchor = 'val goal = JSONObject()'
if goal_anchor in s and '.put("taskPresetId", selectedTaskId)' not in s:
    s = s.replace(goal_anchor, goal_anchor + '\n                    .put("taskPresetId", selectedTaskId)', 1)
builder.write_text(s, encoding="utf-8")
print("Integrated task catalog and selectable presets into ProjectBuilder.")
