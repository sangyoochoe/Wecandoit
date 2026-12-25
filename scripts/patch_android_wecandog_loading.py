#!/usr/bin/env python3
"""Install and wire the three WECANDOG state animations into the Android app."""
from pathlib import Path

APP = Path("craft-anything-android/app/src/main")
SOURCE = APP / "java/ai/storyteller/craftanything/ProjectBuilder.kt"
if not SOURCE.is_file():
    raise SystemExit(f"ProjectBuilder.kt not found: {SOURCE}")

ASSETS = {
    "WECANDOG_01_LOADING.gif": "wecandog/WECANDOG_01_LOADING.gif",
    "WECANDOG_02_SUCCESS.gif": "wecandog/WECANDOG_02_SUCCESS.gif",
    "WECANDOG_03_ERROR_MATCHED.gif": "wecandog/WECANDOG_03_ERROR_MATCHED.gif",
}
for filename, asset_path in ASSETS.items():
    source_asset = Path("assets") / filename
    if not source_asset.is_file() or source_asset.stat().st_size == 0:
        raise SystemExit(f"Required WECANDOG animation is missing or empty: {source_asset}")
    target = APP / "assets" / asset_path
    target.parent.mkdir(parents=True, exist_ok=True)
    target.write_bytes(source_asset.read_bytes())
    print(f"Installed animation asset: {target}")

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
        text = text.replace(
            "package ai.storyteller.craftanything\n",
            "package ai.storyteller.craftanything\n" + item + "\n",
            1,
        )

anchor = '        Text("현재 상태: $stage", color = MaterialTheme.colorScheme.primary)'
if anchor not in text:
    raise SystemExit("Could not find the ProjectBuilder status display anchor.")

hook = """        val wecandogAnimationAsset = when {
            busy || remoteBuildBusy -> "wecandog/WECANDOG_01_LOADING.gif"
            remoteApk != null -> "wecandog/WECANDOG_02_SUCCESS.gif"
            stage.contains("실패") || stage.contains("오류") || stage.contains("결과 확인 필요") ->
                "wecandog/WECANDOG_03_ERROR_MATCHED.gif"
            else -> null
        }
        if (wecandogAnimationAsset != null) {
            WecandogBuildAnimation(activity, wecandogAnimationAsset)
        }
"""
if "val wecandogAnimationAsset = when" not in text:
    text = text.replace(anchor, hook + anchor, 1)

# Make remote build exceptions visible to the state selector as well as the text.
text = text.replace(
    'remoteBuildMessage = "원격 빌드 실패: ${it.message}"',
    'remoteBuildMessage = "원격 빌드 실패: ${it.message}"\n                                stage = "원격 빌드 실패"',
    1,
)

helper = """

@Composable
private fun WecandogBuildAnimation(activity: MainActivity, assetPath: String) {
    AndroidView(
        factory = { context -> WecandogGifView(context, activity, assetPath) },
        update = { view -> view.setAssetPath(assetPath) },
        modifier = Modifier.fillMaxWidth().height(184.dp)
    )
}

/** Draws one of the state-specific WECANDOG GIFs from app/src/main/assets. */
private class WecandogGifView(
    context: Context,
    activity: MainActivity,
    assetPath: String
) : View(context) {
    private var currentAssetPath: String = ""
    private var movie: Movie? = null
    private var startedAt = android.os.SystemClock.uptimeMillis()

    init {
        setAssetPath(assetPath)
    }

    fun setAssetPath(path: String) {
        if (path == currentAssetPath) return
        currentAssetPath = path
        movie = runCatching {
            activity.assets.open(path).use { Movie.decodeStream(it) }
        }.getOrNull()
        startedAt = android.os.SystemClock.uptimeMillis()
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val gif = movie ?: return
        val duration = gif.duration().takeIf { it > 0 } ?: 1000
        val elapsed = ((android.os.SystemClock.uptimeMillis() - startedAt) % duration).toInt()
        val scale = minOf(
            width.toFloat() / gif.width().coerceAtLeast(1),
            height.toFloat() / gif.height().coerceAtLeast(1)
        )
        val save = canvas.save()
        canvas.translate(
            (width - gif.width() * scale) / 2f,
            (height - gif.height() * scale) / 2f
        )
        canvas.scale(scale, scale)
        gif.setTime(elapsed)
        gif.draw(canvas, 0f, 0f)
        canvas.restoreToCount(save)
        postInvalidateDelayed(16)
    }
}
"""
if "private class WecandogGifView" not in text:
    text += helper

SOURCE.write_text(text, encoding="utf-8")
print("WECANDOG loading/success/error animations wired.")
