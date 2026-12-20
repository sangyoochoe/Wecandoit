from pathlib import Path
import shutil
import re

root = Path('craft-anything-android/app/src/main/java/ai/storyteller/craftanything')
main = root / 'MainActivity.kt'
s = main.read_text(encoding='utf-8')

# Connect the selected APK analysis evidence to the general Android app creator.
main_replacements = {
    'ANALYZE("홈", "⌂"), TOOLS("분석 도구", "⌘"), AI("AI", "✦"), SETTINGS("설정", "⚙")':
        'ANALYZE("홈", "⌂"), CREATE("앱 만들기", "＋"), TOOLS("분석 도구", "⌘"), AI("AI", "✦"), SETTINGS("설정", "⚙")',
    'listOf(MobileTab.ANALYZE, MobileTab.AI, MobileTab.SETTINGS)':
        'listOf(MobileTab.ANALYZE, MobileTab.CREATE, MobileTab.AI, MobileTab.SETTINGS)',
    'MobileTab.TOOLS -> LazyColumn(':
        'MobileTab.CREATE -> Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())) { ProjectBuilderScreen(activity, aiSettings, fileLabel, analysisContext, onSettings = { activeTab = MobileTab.SETTINGS }) }\n                MobileTab.TOOLS -> LazyColumn(',
    'AnalysisResultView(analysisResult)':
        'AnalysisResultView(analysisResult)\n                                    Spacer(Modifier.height(12.dp))\n                                    Button(onClick = { activeTab = MobileTab.CREATE }, modifier = Modifier.fillMaxWidth(), enabled = analysisContext.isNotBlank()) { Text("이 분석 결과로 앱 만들기") }'
}
for old, new in main_replacements.items():
    if old not in s:
        raise SystemExit("MainActivity analysis-to-creator anchor missing: " + old)
    s = s.replace(old, new.replace(chr(92) + "n", chr(10)), 1)

required_imports = [
    'import androidx.compose.foundation.rememberScrollState',
    'import androidx.compose.foundation.verticalScroll',
]
for required in required_imports:
    if required not in s:
        package_end = s.find('\n', s.find('package '))
        if package_end < 0:
            raise SystemExit("MainActivity package declaration missing")
        s = s[:package_end + 1] + required + '\n' + s[package_end + 1:]
main.write_text(s, encoding='utf-8')

shutil.copyfile('scripts/ProjectBuilder.kt', root / 'ProjectBuilder.kt')
shutil.copyfile('scripts/McpBridgeClient.kt', root / 'McpBridgeClient.kt')

# Escape shell variables in the two embedded raw-string scripts for Kotlin.
builder = root / 'ProjectBuilder.kt'
builder_source = builder.read_text(encoding='utf-8')
def escape_shell_dollars(match):
    return match.group(1) + match.group(2).replace('$', "${'$'}") + match.group(3)
builder_source, escaped_literals = re.subn(
    r'((?:val script|val workflow) = """)(.*?)(""")',
    escape_shell_dollars,
    builder_source,
    flags=re.DOTALL,
)
if escaped_literals != 2:
    raise SystemExit(f"Expected 2 embedded shell-script literals, found {escaped_literals}")

# Keep generated Android package paths consistent with the app namespace.
old_path = 'app/src/main/java/com/example/game/MainActivity.kt'
if old_path not in builder_source:
    raise SystemExit("ProjectBuilder Android entry-point path anchor missing")
builder_source = builder_source.replace(old_path, 'app/src/main/java/com/example/app/MainActivity.kt', 1)

# Guard against accidentally regressing to a game-only prompt or UI.
required_general_creator_markers = (
    '범용 Android 앱 제작 에이전트',
    '가계부',
    '새 Android 앱 만들기',
)
missing = [marker for marker in required_general_creator_markers if marker not in builder_source]
if missing:
    raise SystemExit("General Android creator markers missing: " + ", ".join(missing))

builder.write_text(builder_source, encoding='utf-8')
shutil.copyfile('scripts/CraftWorkflow.kt', root / 'CraftWorkflow.kt')
shutil.copyfile('scripts/CraftAgentOrchestrator.kt', root / 'CraftAgentOrchestrator.kt')
shutil.copyfile('scripts/RemoteAndroidBuild.kt', root / 'RemoteAndroidBuild.kt')
shutil.copyfile('scripts/CraftGoalEvaluator.kt', root / 'CraftGoalEvaluator.kt')
