#!/usr/bin/env python3
"""Apply the safe, source-backed WECANDOG Android identity patch.

This script runs after CraftAnything-Android-Phase10.zip is extracted by CI.
It intentionally does not redraw or replace the approved bulldog artwork and
does not substitute fonts: those original assets are not present in this repo.
"""
from pathlib import Path
import re
import sys
import xml.etree.ElementTree as ET

ROOT = Path("craft-anything-android/app/src/main")
if not ROOT.is_dir():
    raise SystemExit(f"Android source directory not found: {ROOT}")

strings_files = list(ROOT.rglob("strings.xml"))
if not strings_files:
    raise SystemExit("No strings.xml found; refusing to guess the app label location.")

updated_label = False
for path in strings_files:
    tree = ET.parse(path)
    root = tree.getroot()
    changed = False
    for node in root.findall("string"):
        if node.attrib.get("name") in {"app_name", "application_name"}:
            node.text = "WECANDOG"
            changed = updated_label = True
        elif node.attrib.get("name") in {"app_slogan", "tagline"}:
            node.text = "YOU DREAM. AI BUILDS."
            changed = True
    if changed:
        ET.indent(tree, space="    ")
        tree.write(path, encoding="utf-8", xml_declaration=True)

if not updated_label:
    # Do not inject an app label under an unknown resource name. Add a standard
    # app_name string only when the manifest uses the conventional @string/app_name.
    manifests = list(ROOT.rglob("AndroidManifest.xml"))
    manifest_text = "\n".join(p.read_text(encoding="utf-8") for p in manifests)
    if '@string/app_name' not in manifest_text:
        raise SystemExit("Could not identify the app label resource safely.")
    path = strings_files[0]
    tree = ET.parse(path)
    ET.SubElement(tree.getroot(), "string", {"name": "app_name"}).text = "WECANDOG"
    ET.indent(tree, space="    ")
    tree.write(path, encoding="utf-8", xml_declaration=True)

# Keep the approved slogan available as a resource for screens to consume.
for path in strings_files:
    tree = ET.parse(path)
    root = tree.getroot()
    if root.find("./string[@name='wecandog_slogan']") is None:
        ET.SubElement(root, "string", {"name": "wecandog_slogan"}).text = "YOU DREAM. AI BUILDS."
        ET.indent(tree, space="    ")
        tree.write(path, encoding="utf-8", xml_declaration=True)

# Apply the agreed palette to existing named color resources only. Never
# introduce arbitrary theme references that could break the Compose source.
palette = {
    "wecandog_black": "#080A07",
    "wecandog_charcoal": "#151914",
    "wecandog_lime": "#B7FF00",
    "wecandog_white": "#F5F5F2",
    "wecandog_muted": "#A6AAA0",
}
for path in ROOT.rglob("colors.xml"):
    tree = ET.parse(path)
    root = tree.getroot()
    existing = {node.attrib.get("name") for node in root.findall("color")}
    changed = False
    for name, value in palette.items():
        if name in existing:
            node = root.find(f"./color[@name='{name}']")
            node.text = value
            changed = True
    if changed:
        ET.indent(tree, space="    ")
        tree.write(path, encoding="utf-8", xml_declaration=True)

print("WECANDOG app label and slogan resources applied.")
