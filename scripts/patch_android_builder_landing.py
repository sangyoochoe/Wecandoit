#!/usr/bin/env python3
"""Make the WECANDOG AI app builder the default landing screen."""
from pathlib import Path
p = Path("craft-anything-android/app/src/main/java/ai/storyteller/craftanything/MainActivity.kt")
s = p.read_text(encoding="utf-8")
old = 'var activeTab by remember { mutableStateOf(MobileTab.ANALYZE) }'
new = 'var activeTab by remember { mutableStateOf(MobileTab.CREATE) }'
if old not in s:
    if new not in s:
        raise SystemExit("Could not locate the app's initial tab state.")
else:
    s = s.replace(old, new, 1)
p.write_text(s, encoding="utf-8")

# The builder already loads the WECANDOG state GIFs from app/src/main/assets/wecandog.
assets = Path("craft-anything-android/app/src/main/assets/wecandog")
required = [
    "WECANDOG_01_LOADING.gif",
    "WECANDOG_02_SUCCESS.gif",
    "WECANDOG_03_ERROR_MATCHED.gif",
]
missing = [name for name in required if not (assets / name).is_file()]
if missing:
    raise SystemExit("Missing original WECANDOG animation assets: " + ", ".join(missing))
print("WECANDOG AI builder is now the first screen; original state GIFs verified.")
