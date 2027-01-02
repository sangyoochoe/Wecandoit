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
    insertion = request_state.group(1) + '\n    var selectedTaskId by remember { mutableStateOf("clean_room_rebuild") }\n    var selectedTaskExpanded by remember { mutableStateOf(false) }'
    s = s[:request_state.start()] + insertion + s[request_state.end():]

# Keep the eight presets discoverable without pushing the request and build controls
# far below the fold. A single dropdown exposes the catalog; the selected task summary
# and capability boundary remain visible.
if "추천 작업 Task" not in s:
    request_field = re.search(r'(?m)^(\s*)OutlinedTextField\(request,', s)
    if not request_field:
        raise SystemExit("Task selector UI anchor missing: request text field not found")
    indent = request_field.group(1)
    ui = '''        Text("추천 작업 Task", style = MaterialTheme.typography.titleMedium)
        val selectedTask = CraftTaskCatalog.tasks.firstOrNull { it.id == selectedTaskId }
            ?: CraftTaskCatalog.tasks.first()
        Box {
            OutlinedButton(
                onClick = { selectedTaskExpanded = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(selectedTask.title, modifier = Modifier.weight(1f))
                Text("▾")
            }
            DropdownMenu(
                expanded = selectedTaskExpanded,
                onDismissRequest = { selectedTaskExpanded = false }
            ) {
                CraftTaskCatalog.tasks.forEach { task ->
                    DropdownMenuItem(
                        text = { Text(task.title) },
                        onClick = {
                            selectedTaskId = task.id
                            request = task.request
                            selectedTaskExpanded = false
                        }
                    )
                }
            }
        }
        Text(selectedTask.summary, style = MaterialTheme.typography.bodySmall)
        Text("기능 범위: " + selectedTask.capabilityNote,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
'''
    ui = "\n".join(indent + line if line else line for line in ui.rstrip("\n").split("\n")) + "\n"
    s = s[:request_field.start()] + ui + s[request_field.start():]

builder.write_text(s, encoding="utf-8")
print("Integrated task catalog and selectable presets into ProjectBuilder.")
