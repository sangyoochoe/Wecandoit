from pathlib import Path
import shutil

root = Path("craft-anything-android/app/src/main/java/ai/storyteller/craftanything")
main = root / "MainActivity.kt"
s = main.read_text(encoding="utf-8")

enum_old = 'ANALYZE("홈", "⌂"), CREATE("앱 만들기", "＋"), TOOLS("분석 도구", "⌘"), AI("AI", "✦"), SETTINGS("설정", "⚙")'
enum_new = 'ANALYZE("홈", "⌂"), CREATE("앱 만들기", "＋"), DEV_STUDIO("개발실", "⌘"), TOOLS("분석 도구", "⚒"), AI("AI", "✦"), SETTINGS("설정", "⚙")'
if "DEV_STUDIO" not in s:
    if enum_old not in s:
        raise SystemExit("Mobile dev studio tab enum anchor missing")
    s = s.replace(enum_old, enum_new, 1)

tabs_old = "listOf(MobileTab.ANALYZE, MobileTab.CREATE, MobileTab.AI, MobileTab.SETTINGS)"
tabs_new = "listOf(MobileTab.ANALYZE, MobileTab.CREATE, MobileTab.DEV_STUDIO, MobileTab.AI, MobileTab.SETTINGS)"
if "MobileTab.DEV_STUDIO" not in s:
    if tabs_old not in s:
        raise SystemExit("Mobile dev studio navigation anchor missing")
    s = s.replace(tabs_old, tabs_new, 1)

case_anchor = "MobileTab.TOOLS -> LazyColumn("
case_insert = 'MobileTab.DEV_STUDIO -> MobileDevStudioScreen(activity, Modifier.fillMaxSize().padding(padding), onOpenBuilder = { activeTab = MobileTab.CREATE })\n                ' + case_anchor
if "MobileDevStudioScreen(activity" not in s:
    if case_anchor not in s:
        raise SystemExit("Mobile dev studio screen routing anchor missing")
    s = s.replace(case_anchor, case_insert, 1)

main.write_text(s, encoding="utf-8")
shutil.copyfile("scripts/MobileDevStudio.kt", root / "MobileDevStudio.kt")
print("Integrated WECANDOG Mobile Dev Studio: project browser, editor, sandbox terminal and build handoff.")
