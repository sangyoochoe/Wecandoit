#!/usr/bin/env python3
"""Apply WECANDOG visual identity where the extracted Compose source exposes safe anchors.

The upstream Android project is restored from a ZIP during CI. UI strings can vary
between upstream revisions, so absent optional labels must never abort the build.
"""
from pathlib import Path

source = Path("craft-anything-android/app/src/main/java/ai/storyteller/craftanything/MainActivity.kt")
if not source.is_file():
    raise SystemExit(f"MainActivity.kt not found: {source}")
text = source.read_text(encoding="utf-8")

# Enforce the agreed 60 MiB analysis cap in both the byte-level guard and user-facing errors.
old_limit = "private const val MAX_FILE_BYTES = 64 * 1024 * 1024"
new_limit = "private const val MAX_FILE_BYTES = 60 * 1024 * 1024"
if old_limit not in text:
    if new_limit not in text:
        raise SystemExit("Analysis size-limit constant not found; refusing to claim a 60 MiB cap.")
else:
    text = text.replace(old_limit, new_limit, 1)

text = text.replace("64 MiB 이하만 분석할 수 있습니다.", "60 MiB 이하만 분석할 수 있습니다.")

replacements = {
    "private val CraftBackground = Color(0xFF121316)": "private val CraftBackground = Color(0xFF080A07)",
    "private val CraftSurface = Color(0xFF1B1C1F)": "private val CraftSurface = Color(0xFF151914)",
    "private val CraftSurfaceVariant = Color(0xFF25262A)": "private val CraftSurfaceVariant = Color(0xFF20251D)",
    "private val CraftAccent = Color(0xFF74AAFF)": "private val CraftAccent = Color(0xFFB7FF00)",
    "private val CraftMint = Color(0xFF69D8BD)": "private val CraftMint = Color(0xFFA6AAA0)",
    "onPrimary = Color(0xFF101014)": "onPrimary = Color(0xFF080A07)",
    "onSecondary = Color(0xFF06251F)": "onSecondary = Color(0xFF080A07)",
    "onBackground = Color(0xFFE9EAF2)": "onBackground = Color(0xFFF5F5F2)",
    "onSurface = Color(0xFFE9EAF2)": "onSurface = Color(0xFFF5F5F2)",
    "onSurfaceVariant = Color(0xFFB5B9CA)": "onSurfaceVariant = Color(0xFFA6AAA0)",
    "outline = Color(0xFF41485B)": "outline = Color(0xFF3A4235)",
    "containerColor = Color(0xFF101014)": "containerColor = Color(0xFF080A07)",
    "error = Color(0xFFFF7D8B)": "error = Color(0xFFFF6B6B)",
    'Text("CRAFT", style = MaterialTheme.typography.labelMedium,': 'Text("WECANDOG", style = MaterialTheme.typography.labelMedium,',
    'Text("ANYTHING", style = MaterialTheme.typography.titleMedium)': 'Text("STUDIO", style = MaterialTheme.typography.titleMedium)',
    'Text("ANDROID", Modifier.padding(horizontal = 8.dp, vertical = 3.dp),': 'Text("BETA", Modifier.padding(horizontal = 8.dp, vertical = 3.dp),',
    '"모바일 바이너리 분석 워크스페이스"': '"YOU DREAM. AI BUILDS."',
    '"작업 공간 / 01"': '"WECANDOG / STUDIO"',
    '"분석 / 개요"': '"WORKSPACE / OVERVIEW"',
    '"상세 도구"': '"TOOLBOX / DETAIL"',
    '"AI 분석"': '"AI / ASSISTANT"',
}
applied = []
skipped = []
for old, new in replacements.items():
    if old in text:
        text = text.replace(old, new, 1)
        applied.append(old)
    else:
        skipped.append(old)

# Add the slogan beneath the existing home hero only when that exact UI block exists.
old = '''                                Text("WECANDOG / STUDIO", style = MaterialTheme.typography.labelSmall, color = CraftAccent)
                                Text("무엇을 분석할까요?", style = MaterialTheme.typography.headlineSmall)'''
new = '''                                Text("WECANDOG / STUDIO", style = MaterialTheme.typography.labelSmall, color = CraftAccent)
                                Text("YOU DREAM. AI BUILDS.", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("무엇을 분석할까요?", style = MaterialTheme.typography.headlineSmall)'''
if old in text:
    text = text.replace(old, new, 1)
else:
    print("Optional home hero insertion point absent; keeping original layout.")


# Simplify the primary workflow without removing any capabilities:
# keep the bottom navigation as the single navigation surface, and remove
# redundant mode toggles and duplicate home-screen shortcuts.
toolbar_modes = """                    actions = {
                        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                            TextButton(onClick = {
                                advancedMode = false
                                if (activeTab == MobileTab.TOOLS) activeTab = MobileTab.ANALYZE
                            }) {
                                Text("간편", color = if (!advancedMode) CraftAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.labelMedium)
                            }
                            TextButton(onClick = { advancedMode = true }) {
                                Text("전문가", color = if (advancedMode) CraftAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
"""
if toolbar_modes in text:
    text = text.replace(toolbar_modes, "", 1)
else:
    print("Optional toolbar mode controls not found; leaving them unchanged.")

# The Analyze tab remains focused on file selection and its result.
# Detailed tools and AI remain accessible through their own bottom-nav tabs.
for card_start, card_end in [
    ('                    item {\n                        OutlinedCard(onClick = { activeTab = MobileTab.TOOLS }',
     '\n                    item {\n                        OutlinedCard(onClick = { activeTab = MobileTab.AI }'),
    ('                    item {\n                        OutlinedCard(onClick = { activeTab = MobileTab.AI }',
     '\n                }\n\n                MobileTab.CREATE'),
]:
    start = text.find(card_start)
    end = text.find(card_end, start + len(card_start)) if start >= 0 else -1
    if start >= 0 and end >= 0:
        text = text[:start] + text[end:]
    else:
        print("Optional duplicate home shortcut card not found; leaving it unchanged.")

# Short, task-oriented labels and copy; no behavior or routes are changed.
copy = {
    '"WECANDOG / STUDIO"': '"ANALYZE"',
    '"무엇을 분석할까요?"': '"파일 분석"',
    '"APK · DEX · ZIP · ELF · PE"': '"APK · DEX · ZIP · ELF · PE 지원"',
    '"파일은 기기에서 읽어 Rust 파서로 분석합니다. 선택한 파일 자체를 실행하지 않습니다."': '"파일은 기기에서 분석하며 실행하지 않습니다."',
    '"분석 / 개요"': '"분석 결과"',
    '"작업 공간 / 01"': '"ANALYZE"',
}
for old, new in copy.items():
    text = text.replace(old, new, 1)

source.write_text(text, encoding="utf-8")
print(f"WECANDOG visual identity applied; {len(applied)} anchors changed, {len(skipped)} optional anchors skipped.")
if skipped:
    print("Skipped anchors: " + " | ".join(skipped))
