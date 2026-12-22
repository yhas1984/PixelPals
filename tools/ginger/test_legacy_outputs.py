"""Historical boards must never replace Ginger's packaged art."""
import unittest
from pathlib import Path

from tools.ginger import build_atlas, build_motion_atlas, build_rest_atlas, build_turn_atlas


class GingerLegacyOutputsTest(unittest.TestCase):
    def test_builders_write_only_under_ignored_preview_directory(self):
        root = Path(__file__).resolve().parents[2] / "artifacts/ginger-legacy"
        for path in (
            build_atlas.CLEAN_DIR, build_atlas.ATLAS_PATH, build_atlas.SPEC_PATH,
            build_atlas.PREVIEW_PATH, build_motion_atlas.OUTPUT, build_motion_atlas.EVIDENCE,
            build_rest_atlas.OUTPUT_ATLAS, build_rest_atlas.OUTPUT_SPEC,
            build_rest_atlas.REVIEW_PATH, build_turn_atlas.ASSETS,
        ):
            with self.subTest(path=path):
                self.assertTrue(path.resolve().is_relative_to(root))

    def test_successive_builders_use_the_legacy_chain(self):
        self.assertEqual(build_atlas.ASSET_DIR, build_motion_atlas.OUTPUT)
        self.assertEqual(build_motion_atlas.OUTPUT, build_rest_atlas.SOURCE_ATLAS.parent)
        self.assertEqual(build_motion_atlas.OUTPUT, build_rest_atlas.SOURCE_SPEC.parent)
        self.assertEqual(build_rest_atlas.OUTPUT_DIR, build_turn_atlas.ASSETS)
