#!/usr/bin/env python3
"""Replace the file-analysis landing page with the approved WECANDOG create-first home."""
from pathlib import Path
import re

p = Path("craft-anything-android/app/src/main/java/ai/storyteller/craftanything/MainActivity.kt")
s = p.read_text(encoding="utf-8")

# The prompt state is shared with the existing project builder.
if "var homePrompt by remember" not in s:
    anchor = "    var activeTab by remember { mutableStateOf(MobileTab.ANALYZE) }"
    if anchor not in s:
        raise SystemExit("Could not locate activeTab state")
    s = s.replace(anchor, anchor + '\n    var homePrompt by remember { mutableStateOf("") }', 1)

# Use a packaged first-frame mascot extracted from the approved loading animation.
imports = [
    "import androidx.compose.foundation.Image",
    "import androidx.compose.ui.res.painterResource",
    "import androidx.compose.ui.layout.ContentScale",
]
for imp in imports:
    if imp not in s:
        s = s.replace("package ai.storyteller.craftanything\n",
                      "package ai.storyteller.craftanything\n" + imp + "\n", 1)

home = """MobileTab.ANALYZE -> LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(padding),
                    contentPadding = PaddingValues(start = 22.dp, end = 22.dp, top = 12.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    item {
                        Column(Modifier.fillMaxWidth(), horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Image(painter = painterResource(R.drawable.wecandog_mascot_home),
                                contentDescription = "WECANDOG bulldog mascot",
                                modifier = Modifier.fillMaxWidth(0.82f).height(224.dp),
                                contentScale = ContentScale.Fit)
                            Text("YOU DREAM. AI BUILDS.", style = MaterialTheme.typography.labelLarge, color = CraftAccent)
                        }
                    }
                    item {
                        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("무엇을 만들고 싶나요?", style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onBackground)
                            OutlinedTextField(value = homePrompt, onValueChange = { homePrompt = it },
                                modifier = Modifier.fillMaxWidth(), minLines = 2, maxLines = 4,
                                placeholder = { Text("아이디어를 입력하세요…") },
                                shape = RoundedCornerShape(18.dp),
                                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = CraftAccent, cursorColor = CraftAccent))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("유튜브 앱", "쇼핑몰 앱", "투두 앱").forEach { idea ->
                                    Surface(shape = RoundedCornerShape(50), color = CraftSurfaceVariant,
                                        modifier = Modifier.clickable { homePrompt = "${idea}을 만들어 줘." }) {
                                        Text(idea, modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
                                            style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                            Button(onClick = { activeTab = MobileTab.CREATE },
                                enabled = homePrompt.isNotBlank(), modifier = Modifier.fillMaxWidth().height(54.dp),
                                shape = RoundedCornerShape(50.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = CraftAccent, contentColor = Color(0xFF080A07))) {
                                Text("✦  만들기", style = MaterialTheme.typography.titleMedium)
                            }
                        }
                    }
                }

                """
pattern = r"MobileTab\.ANALYZE\s*->\s*LazyColumn\([\s\S]*?(?=\n\s*MobileTab\.CREATE\s*->)"
m = re.search(pattern, s)
if not m:
    raise SystemExit("Could not find ANALYZE screen block before CREATE")
s = s[:m.start()] + home.rstrip() + s[m.end():]

# Ensure the create-first home prompt reaches the existing builder. Preserve its
# settings callback when present, and fail rather than silently dropping the prompt.
pattern = r"ProjectBuilderScreen\\(activity,\\s*aiSettings,\\s*fileLabel,\\s*analysisContext(?P<tail>,\\s*onSettings\\s*=\\s*\\{[^}]*\\})?\\)"
s, prompt_calls = re.subn(
    pattern,
    lambda match: "ProjectBuilderScreen(activity, aiSettings, fileLabel, analysisContext, initialPrompt = homePrompt" + (match.group("tail") or "") + ")",
    s,
    count=1,
)
if prompt_calls != 1:
    raise SystemExit("Could not wire home prompt into ProjectBuilderScreen")

# Re-label primary navigation exactly as the reference.
s = re.sub(r'ANALYZE\("홈",\s*"[^"]*"\),\s*CREATE\("내 프로젝트",\s*"[^"]*"\),\s*TOOLS\("분석 도구",\s*"[^"]*"\),\s*AI\("에이전트",\s*"[^"]*"\),\s*SETTINGS\("프로필",\s*"[^"]*"\)',
           'ANALYZE("홈", "⌂"), CREATE("내 프로젝트", "▱"), TOOLS("도구", "⌘"), AI("에이전트", "♙"), SETTINGS("프로필", "○")',
           s, count=1)

p.write_text(s, encoding="utf-8")
print("WECANDOG reference home applied.")


# Build launcher artwork from the supplied WECANDOG bulldog animation (not a text-only placeholder).
from PIL import Image, ImageDraw, ImageOps
import os

gif = Path("WECANDOG_01_LOADING.gif")
if not gif.is_file():
    raise SystemExit("WECANDOG mascot animation missing; cannot generate launcher icon")
with Image.open(gif) as source:
    source.seek(0)
    mascot = source.convert("RGBA")
alpha = mascot.getchannel("A")
rgb = mascot.convert("RGB")
# Tight crop around the original mascot/laptop artwork, preserving its supplied pixels.
mask = rgb.convert("L").point(lambda value: 255 if value > 24 else 0)
bbox = mask.getbbox()
if not bbox:
    raise SystemExit("Could not locate mascot artwork in launcher source")
mascot = mascot.crop(bbox)
canvas_size = 1024
canvas = Image.new("RGBA", (canvas_size, canvas_size), (8, 10, 7, 255))
draw = ImageDraw.Draw(canvas)
draw.rounded_rectangle((28, 28, 996, 996), radius=220, outline=(183, 255, 0, 255), width=22)
mascot.thumbnail((830, 830), Image.Resampling.LANCZOS)
canvas.alpha_composite(mascot, ((canvas_size - mascot.width) // 2, (canvas_size - mascot.height) // 2))
res = Path("craft-anything-android/app/src/main/res")
(res / "drawable-nodpi").mkdir(parents=True, exist_ok=True)
canvas.save(res / "drawable-nodpi/wecandog_launcher_art.png", optimize=True)
(res / "drawable").mkdir(parents=True, exist_ok=True)
(res / "drawable/ic_wecandog_launcher_foreground.xml").write_text(
    '<bitmap xmlns:android="http://schemas.android.com/apk/res/android" android:src="@drawable/wecandog_launcher_art" android:gravity="center" />',
    encoding="utf-8")
# Supply legacy launcher bitmaps as well as the Android 8+ adaptive icon.
for density, size in (("mdpi",48),("hdpi",72),("xhdpi",96),("xxhdpi",144),("xxxhdpi",192)):
    folder = res / ("mipmap-" + density)
    folder.mkdir(parents=True, exist_ok=True)
    canvas.resize((size,size), Image.Resampling.LANCZOS).convert("RGB").save(folder / "ic_launcher.png", optimize=True)
    canvas.resize((size,size), Image.Resampling.LANCZOS).convert("RGB").save(folder / "ic_launcher_round.png", optimize=True)
