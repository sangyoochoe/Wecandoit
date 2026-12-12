#!/usr/bin/env python3
"""Contract tests for the Android Sprite Stacking integration.

These checks guard the in-app converter's safety limits and the project lifecycle
contract. They do not claim to validate visual quality or Android UI interaction.
"""
from pathlib import Path
import unittest

SOURCE = Path("scripts/BrowserGameBuilder.kt").read_text(encoding="utf-8")


class SpriteStackContractTests(unittest.TestCase):
    def test_image_and_voxel_limits_are_enforced(self):
        self.assertIn("source.width <= 4096", SOURCE)
        self.assertIn("source.height <= 4096", SOURCE)
        self.assertIn("16_000_000", SOURCE)
        self.assertIn("4_000_000", SOURCE)
        self.assertIn("l in 4..256", SOURCE)

    def test_four_view_visual_hull_intersection_is_present(self):
        self.assertIn("mask(top,x,y,w,l)", SOURCE)
        self.assertIn("mask(side,y,row,l,h)", SOURCE)
        self.assertIn("mask(front,x,row,w,h)||mask(back,x,row,w,h)", SOURCE)

    def test_generated_project_preserves_and_exposes_sprite_assets(self):
        self.assertIn('"sprite-stack.png"', SOURCE)
        self.assertIn("existing.copyTo(File(staging, name)", SOURCE)
        self.assertIn("spriteStackRuntimeJs()", SOURCE)
        self.assertIn("window.WecandoitSpriteStack", SOURCE)
        self.assertIn("setRotation(degrees)", SOURCE)
        self.assertIn("setZoom(value)", SOURCE)

    def test_converter_emits_metadata_and_preview(self):
        self.assertIn('"sprite-stack.json"', SOURCE)
        self.assertIn('"sprite-stack-viewer.html"', SOURCE)
        self.assertIn('"sprite-stack.png"', SOURCE)


if __name__ == "__main__":
    unittest.main(verbosity=2)
