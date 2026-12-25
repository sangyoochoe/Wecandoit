#!/usr/bin/env python3
"""Wire the WECANDOG animated build indicator into the extracted Android app."""
from pathlib import Path

APP = Path("craft-anything-android/app/src/main")
SOURCE = APP / "java/ai/storyteller/craftanything/ProjectBuilder.kt"
if not SOURCE.is_file():
    raise SystemExit(f"ProjectBuilder.kt not found: {SOURCE}")

text = SOURCE.read_text(encoding="utf-8")
imports = [
    "import android.content.Context",
    "import android.graphics.Canvas",
    "import android.graphics.Movie",
    "import android.view.View",
    "import androidx.compose.ui.viewinterop.AndroidView",
]
for item in imports:
    if item not in text:
        text = text.replace("package ai.storyteller.craftanything\n",
                            "package ai.storyteller.craftanything\n" + item + "\n", 1)

anchor = '        Text("현재 상태: $stage", color = MaterialTheme.colorScheme.primary)'
if anchor not in text:
    raise SystemExit("Could not find the ProjectBuilder status display anchor.")
if "WecandogBuildAnimation(" not in text:
    text = text.replace(anchor,
        '        if (busy || remoteBuildBusy) WecandogBuildAnimation(activity)\n' + anchor, 1)

if "private class WecandogGifView" not in text:
    text += """

@Composable
private fun WecandogBuildAnimation(activity: MainActivity) {
    AndroidView(
        factory = { context -> WecandogGifView(context, activity) },
        modifier = Modifier.fillMaxWidth().height(184.dp)
    )
}

/** Plays the supplied GIF from app/src/main/assets/wecandog/wecandog_loading.gif. */
private class WecandogGifView(context: Context, activity: MainActivity) : View(context) {
    private val movie: Movie? = runCatching {
        activity.assets.open("wecandog/wecandog_loading.gif").use { Movie.decodeStream(it) }
    }.getOrNull()
    private val startedAt = android.os.SystemClock.uptimeMillis()

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val gif = movie ?: return
        val duration = gif.duration().takeIf { it > 0 } ?: 1000
        val elapsed = ((android.os.SystemClock.uptimeMillis() - startedAt) % duration).toInt()
        val scale = minOf(width.toFloat() / gif.width().coerceAtLeast(1),
                          height.toFloat() / gif.height().coerceAtLeast(1))
        val save = canvas.save()
        canvas.translate((width - gif.width() * scale) / 2f,
                         (height - gif.height() * scale) / 2f)
        canvas.scale(scale, scale)
        gif.setTime(elapsed)
        gif.draw(canvas, 0f, 0f)
        canvas.restoreToCount(save)
        postInvalidateDelayed(16)
    }
}
"""
SOURCE.write_text(text, encoding="utf-8")

# The workflow source zip is checked into the repo; the optimized GIF is a
# separately supplied binary. Copy it when present, otherwise leave a clear
# warning and keep the app buildable with the indicator hidden at runtime.
candidate = Path("assets/wecandog_loading.gif")
if candidate.is_file():
    target = APP / "assets/wecandog/wecandog_loading.gif"
    target.parent.mkdir(parents=True, exist_ok=True)
    target.write_bytes(candidate.read_bytes())
    print(f"Installed animation asset: {target}")
else:
    print("::warning::assets/wecandog_loading.gif not present; add the supplied GIF there to enable playback.")

print("WECANDOG build animation UI hook installed.")
