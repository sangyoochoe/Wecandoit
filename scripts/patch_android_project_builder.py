from pathlib import Path
import shutil
import re

root = Path('craft-anything-android/app/src/main/java/ai/storyteller/craftanything')
main = root / 'MainActivity.kt'
s = main.read_text(encoding='utf-8')

# Connect the selected APK analysis evidence to the general app creator.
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
# Add scrolling imports after the package declaration. The upstream MainActivity
# does not necessarily import clickable, so anchoring to that import can silently
# leave the new creator screen uncompilable.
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

# ProjectBuilder.kt embeds shell scripts in Kotlin raw strings. Escape shell
# dollar signs only in those two literals so Kotlin does not treat $VAR or
# $(...) as Kotlin string templates while preserving the generated shell.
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

# Reframe the existing project creator as a general app creation/improvement
# flow while keeping reference evidence separate from the user's request.
replacements = {
    '참고 게임의 진행 방식은 참고하되 캐릭터와 배경은 새롭게 만들고 모바일 세로 화면에 맞춰 주세요.':
        '이 앱의 핵심 기능을 참고해 비슷한 새 앱을 만들어 줘. 화면 디자인은 더 현대적으로 개선해 줘.',
    'Text("새 게임 만들기", style = MaterialTheme.typography.headlineSmall)':
        'Text("분석 결과로 앱 만들기", style = MaterialTheme.typography.headlineSmall)',
    '참고자료 분석과 새 기능 요구사항을 분리해 독립적인 Android 프로젝트를 만듭니다. 원본 APK는 실행하지 않습니다.':
        '분석한 APK의 구조와 기능을 참고해 새 앱을 만들거나 개선합니다. 분석 근거와 새로 원하는 기능을 구분하며 원본 APK는 실행하거나 수정하지 않습니다.',
    'Text("새 게임 이름")': 'Text("새 앱 이름")',
    'Text("③ 새 프로젝트에 원하는 기능", style = MaterialTheme.typography.labelLarge)':
        'Text("③ 새 앱에 원하는 기능 또는 변경할 내용", style = MaterialTheme.typography.labelLarge)',
    'Text("새로 만들 기능·디자인 요구사항")':
        'Text("예: 비슷한 앱 만들기, 다크 모드 추가, 로그인 개선, 디자인 현대화")',
    'Text("① 참고자료 (원본 분석 근거)"':
        'Text("① 선택한 앱의 분석 결과"',
    'var request by remember { mutableStateOf("이 앱의 핵심 기능을 참고해 비슷한 새 앱을 만들어 줘. 화면 디자인은 더 현대적으로 개선해 줘.") }':
        'var request by remember { mutableStateOf("이 앱의 핵심 기능을 참고해 비슷한 새 앱을 만들어 줘. 화면 디자인은 더 현대적으로 개선해 줘.") }',
    'var projectName by remember { mutableStateOf("MyGame") }':
        'var projectName by remember { mutableStateOf("MyApp") }',
    '.put("name", json.optString("name", "MyGame"))':
        '.put("name", json.optString("name", "MyApp"))',
    'Text("새 게임 만들기", style = MaterialTheme.typography.headlineSmall)':
        'Text("앱 만들기", style = MaterialTheme.typography.headlineSmall)',
    'Text("새 게임 이름")': 'Text("새 앱 이름")',
    'Text("③ 새 프로젝트에 원하는 기능", style = MaterialTheme.typography.labelLarge)':
        'Text("③ 새 앱에 원하는 기능 또는 변경할 내용", style = MaterialTheme.typography.labelLarge)',
    'Text("새로 만들 기능·디자인 요구사항")':
        'Text("예: 비슷한 앱 만들기, 다크 모드 추가, 로그인 개선, 디자인 현대화")',
    'app/src/main/java/com/example/game/MainActivity.kt':
        'app/src/main/java/com/example/app/MainActivity.kt'
}
for old, new in replacements.items():
    if old not in builder_source:
        raise SystemExit("ProjectBuilder integration anchor missing: " + old)
    builder_source = builder_source.replace(old, new, 1)

# Accept the create-first home prompt and keep the settings callback optional.
old_signature = 'internal fun ProjectBuilderScreen(activity: MainActivity, settings: AiSettings, referenceName: String, referenceEvidence: String, onSettings: () -> Unit) {'
new_signature = 'internal fun ProjectBuilderScreen(activity: MainActivity, settings: AiSettings, referenceName: String, referenceEvidence: String, initialPrompt: String = "", onSettings: () -> Unit = {}) {'
if old_signature in builder_source:
    builder_source = builder_source.replace(old_signature, new_signature, 1)
elif new_signature not in builder_source:
    raise SystemExit("ProjectBuilderScreen signature anchor missing")
old_request = 'var request by remember { mutableStateOf("참고 게임의 진행 방식은 참고하되 캐릭터와 배경은 새롭게 만들고 모바일 세로 화면에 맞춰 주세요.") }'
new_request = 'var request by remember { mutableStateOf(initialPrompt.ifBlank { "참고 게임의 진행 방식은 참고하되 캐릭터와 배경은 새롭게 만들고 모바일 세로 화면에 맞춰 주세요." }) }'
if old_request in builder_source:
    builder_source = builder_source.replace(old_request, new_request, 1)
elif new_request not in builder_source:
    raise SystemExit("ProjectBuilder request-state anchor missing")

builder.write_text(builder_source, encoding='utf-8')
shutil.copyfile('scripts/CraftWorkflow.kt', root / 'CraftWorkflow.kt')
shutil.copyfile('scripts/CraftAgentOrchestrator.kt', root / 'CraftAgentOrchestrator.kt')
shutil.copyfile('scripts/RemoteAndroidBuild.kt', root / 'RemoteAndroidBuild.kt')
shutil.copyfile('scripts/CraftGoalEvaluator.kt', root / 'CraftGoalEvaluator.kt')
