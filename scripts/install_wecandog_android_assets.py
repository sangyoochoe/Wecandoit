#!/usr/bin/env python3
"""Install WECANDOG identity assets into the extracted Android project.

This is intentionally additive: it does not replace screens, navigation, playback,
or any existing feature. It installs vector resources and web-ready SVG assets,
then points the launcher manifest at the new icon.
"""
from pathlib import Path
import xml.etree.ElementTree as ET

APP = Path("craft-anything-android/app/src/main")
RES = APP / "res"
DRAWABLE = RES / "drawable"
ASSETS = APP / "assets" / "wecandog"
ANDROID = "{http://schemas.android.com/apk/res/android}"

if not (APP / "AndroidManifest.xml").exists():
    raise SystemExit("AndroidManifest.xml not found; refusing to patch an unknown project.")

DRAWABLE.mkdir(parents=True, exist_ok=True)
ASSETS.mkdir(parents=True, exist_ok=True)

# Native Android vector drawables: individual files, tintable through fillColor.
vectors = {
 "ic_wecandog_home": '<path android:fillColor="#00000000" android:strokeColor="#F5F5F2" android:strokeWidth="1.8" android:strokeLineCap="round" android:strokeLineJoin="round" android:pathData="M3,10.5 L12,3 L21,10.5 M5.5,9.5 V21 H18.5 V9.5 M9.5,21 V14 H14.5 V21"/>',
 "ic_wecandog_search": '<path android:fillColor="#00000000" android:strokeColor="#F5F5F2" android:strokeWidth="1.8" android:pathData="M10.8,4a6.8,6.8 0,1 0,0.01 0 M16,16 L21,21"/>',
 "ic_wecandog_library": '<path android:fillColor="#00000000" android:strokeColor="#F5F5F2" android:strokeWidth="1.8" android:pathData="M4,5 H20 M4,10 H20 M4,15 H20 M4,20 H20"/>',
 "ic_wecandog_create": '<path android:fillColor="#00000000" android:strokeColor="#B7FF00" android:strokeWidth="2" android:pathData="M12,3 V21 M3,12 H21"/>',
 "ic_wecandog_profile": '<path android:fillColor="#00000000" android:strokeColor="#F5F5F2" android:strokeWidth="1.8" android:pathData="M12,4a4,4 0,1 0,0.01 0 M4,21 C4.8,17 7.5,15 12,15 C16.5,15 19.2,17 20,21"/>',
 "ic_wecandog_play": '<path android:fillColor="#B7FF00" android:pathData="M8,5 L19,12 L8,19 Z"/>',
 "ic_wecandog_pause": '<path android:fillColor="#F5F5F2" android:pathData="M7,5 H10 V19 H7 Z M14,5 H17 V19 H14 Z"/>',
 "ic_wecandog_download": '<path android:fillColor="#00000000" android:strokeColor="#F5F5F2" android:strokeWidth="1.8" android:pathData="M12,3 V15 M7,10 L12,15 L17,10 M4,20 H20"/>',
 "ic_wecandog_settings": '<path android:fillColor="#00000000" android:strokeColor="#F5F5F2" android:strokeWidth="1.7" android:pathData="M12,3a9,9 0,1 0,0.01 0 M12,9a3,3 0,1 0,0.01 0"/>',
 "ic_wecandog_check": '<path android:fillColor="#00000000" android:strokeColor="#B7FF00" android:strokeWidth="2.4" android:strokeLineCap="round" android:strokeLineJoin="round" android:pathData="M4,12 L9,17 L20,6"/>',
 "ic_wecandog_robot": '<path android:fillColor="#00000000" android:strokeColor="#B7FF00" android:strokeWidth="1.8" android:pathData="M12,3 V7 M4,8 H20 V20 H4 Z M8,12h0.1 M16,12h0.1 M9,16 H15"/>',
}
for name, path in vectors.items():
    xml = f'''<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="24dp" android:height="24dp" android:viewportWidth="24" android:viewportHeight="24">{path}</vector>'''
    (DRAWABLE / f"{name}.xml").write_text(xml, encoding="utf-8")

# A branded launcher mark using the approved wordmark text; no substitute mascot art.
# Vector fallback works at every density and remains crisp.
launcher = '''<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp" android:height="108dp"
    android:viewportWidth="108" android:viewportHeight="108">
    <path android:fillColor="#151914" android:pathData="M0,0h108v108h-108z"/>
    <path android:fillColor="#00000000" android:strokeColor="#B7FF00" android:strokeWidth="2.2"
        android:pathData="M14,4h80a10,10 0,0 1,10 10v80a10,10 0,0 1,-10 10h-80a10,10 0,0 1,-10 -10v-80a10,10 0,0 1,10 -10z"/>
    <path android:fillColor="#B7FF00" android:pathData="M27,33 L34,19 L41,33 L48,17 L55,33 L48,38 L34,38 Z"/>
    <path android:fillColor="#F5F5F2" android:pathData="M13,45 L23,45 L28,59 L33,45 L41,45 L46,59 L51,45 L59,45 L49,72 L42,72 L37,59 L32,72 L24,72 Z M62,45 H91 V52 H70 V55 H88 V62 H70 V65 H91 V72 H62 Z"/>
    <path android:fillColor="#B7FF00" android:pathData="M24,79 H84 L78,85 H30 Z"/>
</vector>'''
(RES / "drawable" / "ic_wecandog_launcher.xml").write_text(launcher, encoding="utf-8")

# Android 8+ adaptive icon, with vector foreground/background.
(RES / "drawable" / "ic_wecandog_launcher_background.xml").write_text(
'''<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="108dp" android:height="108dp" android:viewportWidth="108" android:viewportHeight="108"><path android:fillColor="#151914" android:pathData="M0,0h108v108h-108z"/></vector>''', encoding="utf-8")
(RES / "drawable" / "ic_wecandog_launcher_foreground.xml").write_text(launcher, encoding="utf-8")
adaptive_dir = RES / "mipmap-anydpi-v26"
adaptive_dir.mkdir(parents=True, exist_ok=True)
(adaptive_dir / "ic_launcher.xml").write_text(
'''<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android"><background android:drawable="@drawable/ic_wecandog_launcher_background"/><foreground android:drawable="@drawable/ic_wecandog_launcher_foreground"/></adaptive-icon>''', encoding="utf-8")

# Store reusable logo lockup as SVG asset for splash/web surfaces.
logo_svg = '''<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 900 300"><rect width="900" height="300" fill="none"/><text x="450" y="145" text-anchor="middle" font-family="sans-serif" font-weight="900" font-style="italic" font-size="116" fill="#F5F5F2" stroke="#080A07" stroke-width="13" paint-order="stroke">WECANDOG</text><path d="M100 170 Q450 220 800 170" fill="none" stroke="#B7FF00" stroke-width="15" stroke-linecap="round"/><text x="450" y="255" text-anchor="middle" font-family="sans-serif" font-weight="800" font-style="italic" font-size="43" fill="#F5F5F2">YOU DREAM. AI BUILDS.</text></svg>'''
(ASSETS / "wecandog_logo.svg").write_text(logo_svg, encoding="utf-8")
for name, subtitle in [("wecandog_hipdog_sound.svg", "HIPDOG SOUND"), ("wecandog_dogtube.svg", "DOGTUBE")]:
    svg = f'''<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 900 300"><text x="450" y="145" text-anchor="middle" font-family="sans-serif" font-weight="900" font-style="italic" font-size="116" fill="#F5F5F2" stroke="#080A07" stroke-width="13" paint-order="stroke">WECANDOG</text><path d="M100 170 Q450 220 800 170" fill="none" stroke="#B7FF00" stroke-width="15" stroke-linecap="round"/><text x="450" y="255" text-anchor="middle" font-family="sans-serif" font-weight="800" font-style="italic" font-size="43" fill="#F5F5F2">{subtitle}</text></svg>'''
    (ASSETS / name).write_text(svg, encoding="utf-8")

# Register launcher icon without reserializing the manifest. ElementTree can
# rewrite namespace prefixes and formatting in ways that break Android's merger.
manifest = APP / "AndroidManifest.xml"
manifest_text = manifest.read_text(encoding="utf-8")
import re
match = re.search(r"<application\\b[^>]*>", manifest_text)
if not match:
    raise SystemExit("Manifest has no <application>; cannot safely set launcher icon.")
tag = match.group(0)
for attr, value in (("icon", "@mipmap/ic_launcher"), ("roundIcon", "@mipmap/ic_launcher")):
    pattern = rf'\\s+android:{attr}\\s*=\\s*["\\'][^"\\']*["\\']'
    if re.search(pattern, tag):
        tag = re.sub(pattern, f' android:{attr}="{value}"', tag)
    else:
        tag = tag[:-1] + f' android:{attr}="{value}">'
manifest.write_text(manifest_text[:match.start()] + tag + manifest_text[match.end():], encoding="utf-8")

print(f"Installed {len(vectors)} native WECANDOG vector icons, launcher resources, and SVG brand assets.")
print("Existing screens and feature code were left unchanged.")
