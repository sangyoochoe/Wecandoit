#!/usr/bin/env python3
"""Contract and reference-algorithm tests for Sprite Stacking.

The reference tests exercise the documented visual-hull rule with synthetic masks.
They do not execute Android Bitmap code or certify visual quality on a device.
"""
from pathlib import Path
import unittest

SOURCE = Path("scripts/BrowserGameBuilder.kt").read_text(encoding="utf-8")
GEOMETRY = Path("scripts/SpriteStackGeometry.kt").read_text(encoding="utf-8")
KOTLIN_TESTS = Path("scripts/SpriteStackGeometryTest.kt").read_text(encoding="utf-8")


def visual_hull(top, side, front, back):
    """Reference projection: arrays are [vertical][horizontal] for each view.

    top: [length][width], side: [height][length],
    front/back: [height][width]. Returns [height][length][width].
    """
    length, width = len(top), len(top[0])
    height = len(side)
    volume = [[[False for _ in range(width)] for _ in range(length)]
              for _ in range(height)]
    for z in range(height):
        row = height - 1 - z
        for y in range(length):
            for x in range(width):
                volume[z][y][x] = (
                    top[y][x] and side[row][y]
                    and (front[row][x] or back[row][x])
                )
    return volume


class SpriteStackContractTests(unittest.TestCase):
    def test_image_and_voxel_limits_are_enforced(self):
        for token in ("source.width <= 4096", "source.height <= 4096",
                      "16_000_000", "4_000_000", "l in 4..256"):
            with self.subTest(token=token):
                self.assertIn(token, SOURCE)

    def test_four_view_visual_hull_intersection_is_present(self):
        for token in ("SpriteStackGeometry.buildVisualHull", "SpriteStackGeometry.sampleIndex",
                      "volume[(z*l+y)*w+x]"):
            with self.subTest(token=token):
                self.assertIn(token, SOURCE)

    def test_sheet_layout_and_foreground_rules_are_guarded(self):
        self.assertIn("source.width % 4 == 0", SOURCE)
        self.assertIn("Bitmap.createBitmap(source,it*pw,0,pw,source.height)", SOURCE)
        self.assertIn("SpriteStackGeometry.isForeground", SOURCE)
        self.assertIn("alpha >= 128", GEOMETRY)
        self.assertIn("red > 238 && green > 238 && blue > 238", GEOMETRY)
        self.assertIn("panels.map(::crop)", SOURCE)

    def test_generated_project_preserves_and_exposes_sprite_assets(self):
        for token in ('"sprite-stack.png"', "existing.copyTo(File(staging, name)",
                      "spriteStackRuntimeJs()", "window.WecandoitSpriteStack",
                      "setRotation(degrees)", "setZoom(value)"):
            with self.subTest(token=token):
                self.assertIn(token, SOURCE)

    def test_converter_emits_metadata_and_preview(self):
        for token in ('"sprite-stack.json"', '"sprite-stack-viewer.html"',
                      '"sprite-stack.png"', "Bitmap.CompressFormat.PNG"):
            with self.subTest(token=token):
                self.assertIn(token, SOURCE)

    def test_pure_kotlin_geometry_has_executable_jvm_tests(self):
        self.assertIn("buildVisualHull", GEOMETRY)
        self.assertIn("solidCubeProducesFullVolume", KOTLIN_TESTS)
        self.assertIn("foregroundRejectsTransparentAndNearWhitePixels", KOTLIN_TESTS)
        self.assertIn("nearestNeighborSamplingStaysInBounds", KOTLIN_TESTS)

    def test_runtime_project_export_includes_generated_files(self):
        self.assertIn("root.walkTopDown().filter { it.isFile }", SOURCE)
        self.assertIn("ZipEntry(\"browser-game/", SOURCE)


class VisualHullReferenceTests(unittest.TestCase):
    def test_solid_cube_projection_produces_full_volume(self):
        top = [[True] * 3 for _ in range(2)]
        side = [[True] * 2 for _ in range(4)]
        front = [[True] * 3 for _ in range(4)]
        back = [[False] * 3 for _ in range(4)]
        result = visual_hull(top, side, front, back)
        self.assertEqual(4, len(result))
        self.assertTrue(all(cell for layer in result for row in layer for cell in row))
        self.assertEqual(24, sum(sum(sum(row) for row in layer) for layer in result))

    def test_front_or_back_projection_can_supply_width_silhouette(self):
        top = [[True, True]]
        side = [[True]]
        front = [[False, False]]
        back = [[True, False]]
        result = visual_hull(top, side, front, back)
        self.assertEqual([[[True, False]]], result)

    def test_top_and_side_silhouettes_both_constrain_voxels(self):
        top = [[True, False], [True, True]]
        side = [[True, True]]
        front = [[True, True]]
        back = [[False, False]]
        result = visual_hull(top, side, front, back)
        self.assertEqual([[[True, False], [True, True]]], result)

    def test_empty_projection_intersection_produces_no_voxels(self):
        top = [[True, True]]
        side = [[False]]
        front = [[True, True]]
        back = [[False, False]]
        result = visual_hull(top, side, front, back)
        self.assertEqual(0, sum(sum(sum(row) for row in layer) for layer in result))


if __name__ == "__main__":
    unittest.main(verbosity=2)
