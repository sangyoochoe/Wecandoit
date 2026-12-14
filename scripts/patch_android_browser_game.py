from pathlib import Path
import shutil

root = Path("craft-anything-android/app/src/main/java/ai/storyteller/craftanything")
main = root / "MainActivity.kt"
s = main.read_text(encoding="utf-8")

# Add a separate browser-game destination without changing the Android builder.
tab_old = 'ANALYZE("홈", "⌂"), CREATE("앱 만들기", "＋"), TOOLS("분석 도구", "⌘"), AI("AI", "✦"), SETTINGS("설정", "⚙")'
tab_new = 'ANALYZE("홈", "⌂"), CREATE("앱 만들기", "＋"), BROWSER_GAME("브라우저 게임", "▣"), ERROR_LOG("오류 기록", "⚠"), TOOLS("분석 도구", "⌘"), AI("AI", "✦"), SETTINGS("설정", "⚙")'
if tab_old not in s:
    raise SystemExit("MobileTab enum anchor not found")
s = s.replace(tab_old, tab_new, 1)

nav_old = 'listOf(MobileTab.ANALYZE, MobileTab.CREATE, MobileTab.AI, MobileTab.SETTINGS)'
nav_new = 'listOf(MobileTab.ANALYZE, MobileTab.CREATE, MobileTab.BROWSER_GAME, MobileTab.ERROR_LOG, MobileTab.AI, MobileTab.SETTINGS)'
if nav_old not in s:
    raise SystemExit("Bottom navigation anchor not found")
s = s.replace(nav_old, nav_new, 1)

route_old = 'MobileTab.TOOLS -> LazyColumn('
route_new = 'MobileTab.BROWSER_GAME -> BrowserGameBuilderScreen(activity, aiSettings, onSettings = { activeTab = MobileTab.SETTINGS })\n                MobileTab.ERROR_LOG -> AppErrorLogScreen()\n                MobileTab.TOOLS -> LazyColumn('
if route_old not in s:
    raise SystemExit("Main tab content anchor not found")
s = s.replace(route_old, route_new, 1)

# The generated composable uses verticalScroll and rememberScrollState.
for imp in (
    "import androidx.compose.foundation.rememberScrollState",
    "import androidx.compose.foundation.verticalScroll",
):
    if imp not in s:
        pos = s.find("\n", s.find("package "))
        if pos < 0:
            raise SystemExit("Package declaration missing")
        s = s[:pos + 1] + imp + "\n" + s[pos + 1:]
main.write_text(s, encoding="utf-8")

shutil.copyfile("scripts/BrowserGameBuilder.kt", root / "BrowserGameBuilder.kt")
# Record recoverable browser-game failures as well as process-fatal crashes.
builder_file = root / "BrowserGameBuilder.kt"
builder_source = builder_file.read_text(encoding="utf-8")
builder_source = builder_source.replace(
    ".onFailure {",
    '.onFailure { AppErrorLog.record(activity, "ERROR", it.message ?: "Browser game operation failed", it);'
)
builder_file.write_text(builder_source, encoding="utf-8")


# Copy the platform-independent geometry and its JVM tests into the generated app.
geometry_dir = root
shutil.copyfile("scripts/SpriteStackGeometry.kt", geometry_dir / "SpriteStackGeometry.kt")
test_root = Path("craft-anything-android/app/src/test/java/ai/storyteller/craftanything")
test_root.mkdir(parents=True, exist_ok=True)
shutil.copyfile("scripts/SpriteStackGeometryTest.kt", test_root / "SpriteStackGeometryTest.kt")
shutil.copyfile("scripts/AppErrorLogStorageTest.kt", test_root / "AppErrorLogStorageTest.kt")
android_test_root = Path("craft-anything-android/app/src/androidTest/java/ai/storyteller/craftanything")
android_test_root.mkdir(parents=True, exist_ok=True)
shutil.copyfile("scripts/AppErrorLogUiTest.kt", android_test_root / "AppErrorLogUiTest.kt")
shutil.copyfile("scripts/AppErrorLog.kt", root / "AppErrorLog.kt")

# Install a process-wide uncaught-exception handler and include the diagnostic screen.
activity_anchor = "override fun onCreate(savedInstanceState: Bundle?) {"
if activity_anchor not in s:
    raise SystemExit("MainActivity onCreate anchor not found")
s = s.replace(activity_anchor, activity_anchor + "\n        AppErrorLog.install(this)", 1)
main.write_text(s, encoding="utf-8")
shutil.copyfile("scripts/AppErrorLog.kt", root / "AppErrorLog.kt")
