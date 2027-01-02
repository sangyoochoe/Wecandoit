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

# Insert state immediately after the existing request state, regardless of its default text.
if "selectedTaskId" not in s:
    request_state = re.search(r'(?m)^(\s*var request by remember \{ mutableStateOf\([^\n]*\) \})\s*$', s)
    if not request_state:
        raise SystemExit("Task selector state anchor missing: request state not found")
    insertion = request_state.group(1) + '\n    var selectedTaskId by remember { mutableStateOf("clean_room_rebuild") }'
    s = s[:request_state.start()] + insertion + s[request_state.end():]

# Add task cards before the editable request field. Match the actual field by its state variable,
# not by Korean placeholder text that can change independently.
if "추천 작업 Task" not in s:
    request_field = re.search(r'(?m)^(\s*)OutlinedTextField\(request,', s)
    if not request_field:
        raise SystemExit("Task selector UI anchor missing: request text field not found")
    indent = request_field.group(1)
    ui = '''        Text("추천 작업 Task", style = MaterialTheme.typography.titleMedium)
        Text("공통 AI 작업 흐름에서 실행할 작업 유형을 선택하세요.", style = MaterialTheme.typography.bodySmall)
        CraftTaskCatalog.tasks.forEach { task ->
            val selected = selectedTaskId == task.id
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface
                ),
                onClick = {
                    selectedTaskId = task.id
                    request = task.request
                }
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(task.title, style = MaterialTheme.typography.titleSmall)
                    Text(task.summary, style = MaterialTheme.typography.bodySmall)
                    if (selected) Text("선택됨 · " + task.capabilityNote, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
'''
    ui = "\n".join(indent + line if line else line for line in ui.rstrip("\n").split("\n")) + "\n"
    s = s[:request_field.start()] + ui + s[request_field.start():]

builder.write_text(s, encoding="utf-8")
print("Integrated task catalog and selectable presets into ProjectBuilder.")
