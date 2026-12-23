#!/usr/bin/env python3
"""Contract tests for the Corgi baby pack. No Android/Gradle required."""
from __future__ import annotations

import hashlib
import json
import sys
import unittest
from pathlib import Path

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
from build_pack import clean_board  # noqa: E402


ROOT = Path(__file__).resolve().parents[2]
PACK = ROOT / "app/src/main/assets/pets/corgi/baby"
ADULT = ROOT / "app/src/carePreview/assets/pets/corgi"
RAW = ROOT / "tools/corgi_baby/raw"
ICON = ROOT / "app/src/main/res/drawable-xxhdpi/pet_corgi_baby.png"
REPORT = ROOT / "tools/corgi_baby/build_report.json"
CELL = 256


def sha256(path: Path) -> str:
    return hashlib.sha256(path.read_bytes()).hexdigest()


def rect(alpha: np.ndarray) -> tuple[int, int, int, int]:
    ys, xs = np.where(alpha > 8)
    if not len(xs):
        raise AssertionError("empty frame")
    return int(xs.min()), int(ys.min()), int(xs.max() + 1), int(ys.max() + 1)


class CorgiBabyPackTest(unittest.TestCase):
    def test_care_pack_keeps_the_adult_action_contract(self) -> None:
        atlas = Image.open(PACK / "care_v1.png")
        self.assertEqual("RGBA", atlas.mode)
        self.assertEqual((1024, 1536), atlas.size)
        spec = json.loads((PACK / "care_v1.json").read_text())
        adult = json.loads((ADULT / "care_v1.json").read_text())
        self.assertEqual("corgi", spec["petId"])
        self.assertEqual("pets/corgi/baby/care_v1.png", spec["atlasPath"])
        self.assertEqual((spec["columns"], spec["rows"], spec["frameCount"]), (4, 6, 24))
        self.assertEqual(adult["clips"], spec["clips"])
        self.assertEqual(adult["careActions"], spec["careActions"])
        self.assertEqual(adult["pivot"], spec["pivot"])
        self.assertEqual(24, len(spec["anchors"]))
        alpha = np.asarray(atlas.getchannel("A"))
        for index, anchors in enumerate(spec["anchors"]):
            self.assertEqual({"mouth", "head", "body", "ground"}, set(anchors))
            for name, point in anchors.items():
                self.assertTrue(0.0 <= point[0] <= 1.0 and 0.0 <= point[1] <= 1.0, f"{index} {name}")
            x, y = index % 4 * CELL, index // 4 * CELL
            cell = alpha[y:y + CELL, x:x + CELL]
            x0, y0, x1, y1 = rect(cell)
            self.assertGreaterEqual(x1 - x0, 80, f"frame {index} too narrow")
            self.assertGreaterEqual(y1 - y0, 80, f"frame {index} too short")
            self.assertLessEqual(x1, CELL)
            self.assertLessEqual(y1, CELL)
            self.assertGreaterEqual(y1, CELL - 24, f"frame {index} does not sit on the care baseline")
            self.assertTrue(anchors["ground"][1] >= .88, f"frame {index} ground anchor")

    def test_motion_pack_matches_the_corgi_posture_contract(self) -> None:
        atlas = Image.open(PACK / "corgi_motion_v2.png")
        self.assertEqual("RGBA", atlas.mode)
        self.assertEqual((1024, 1536), atlas.size)
        spec = json.loads((PACK / "corgi_motion_v2.json").read_text())
        adult = json.loads((ADULT / "corgi_motion_v2.json").read_text())
        self.assertEqual("corgi", spec["petId"])
        self.assertEqual("pets/corgi/baby/corgi_motion_v2.png", spec["atlasPath"])
        self.assertEqual((spec["columns"], spec["rows"], spec["frameCount"]), (4, 6, 23))
        self.assertEqual(adult["clips"], spec["clips"])
        self.assertEqual(adult["renderHints"], spec["renderHints"])
        self.assertEqual(list(range(23)), [frame["index"] for frame in spec["frames"]])
        alpha = np.asarray(atlas.getchannel("A"))
        for index in range(23):
            x, y = index % 4 * CELL, index // 4 * CELL
            cell = alpha[y:y + CELL, x:x + CELL]
            x0, y0, x1, y1 = rect(cell)
            self.assertGreaterEqual(x1 - x0, 70, f"frame {index} too narrow")
            self.assertGreaterEqual(y1 - y0, 100, f"frame {index} too short")
            self.assertLessEqual(x1, CELL)
            self.assertLessEqual(y1, CELL)
            self.assertGreaterEqual(y1, 244, f"frame {index} below the motion baseline")
            self.assertLessEqual(y1, 248, f"frame {index} above the motion baseline")
        unused = alpha[5 * CELL:6 * CELL, 3 * CELL:4 * CELL]
        self.assertEqual(0, int(unused.max()), "cell 23 must stay empty")

    def test_icon_and_provenance(self) -> None:
        icon = Image.open(ICON)
        self.assertEqual((512, 512), icon.size)
        self.assertEqual("RGBA", icon.mode)
        alpha = np.asarray(icon.getchannel("A"))
        self.assertEqual(0, int(alpha[0, 0]))
        self.assertGreater(int((alpha > 128).sum()), 50_000)
        # Complete, centered character with the same safe margins as the other
        # baby catalog icons (no content touching or leaving the canvas).
        ys, xs = np.where(alpha > 8)
        self.assertGreaterEqual(int(xs.min()), 16, "icon content touches the left edge")
        self.assertGreaterEqual(int(ys.min()), 16, "icon content touches the top edge")
        self.assertLessEqual(int(xs.max()), 512 - 16, "icon content touches the right edge")
        self.assertLessEqual(int(ys.max()), 512 - 16, "icon content is cut at the bottom")
        self.assertGreaterEqual(int(ys.max() - ys.min() + 1), 440, "icon must show the full bust height")
        self.assertLessEqual(abs((int(xs.min()) + int(xs.max())) / 2 - 255.5), 2.0, "icon must be horizontally centered")
        self.assertLessEqual(abs((int(ys.min()) + int(ys.max())) / 2 - 255.5), 2.0, "icon must be vertically centered")
        for name in ("care-board.png", "walk-board.png", "turn-board.png", "sit-board.png",
                     "behavior-board.png", "identity-corgi-baby.png"):
            self.assertTrue((RAW / name).exists(), name)
        for name in ("care", "walk", "sit", "turn", "behavior"):
            self.assertTrue((RAW / "prompts" / f"{name}.md").read_text().strip(), name)
        report = json.loads(REPORT.read_text())
        self.assertEqual(sha256(PACK / "care_v1.png"), report["care"]["atlas"]["sha256"])
        self.assertEqual(sha256(PACK / "corgi_motion_v2.png"), report["motion"]["atlas"]["sha256"])
        self.assertEqual(sha256(ICON), report["icon"]["sha256"])

    def test_behavior_ground_shadows_are_removed(self) -> None:
        cleaned = clean_board(Image.open(RAW / "behavior-board.png"), floor_shadow=True)
        alpha = np.asarray(cleaned.getchannel("A"))
        # Soft white floor shadows under the paws/belly must become transparent.
        for x, y in ((140, 392), (145, 400), (200, 975), (600, 950)):
            self.assertEqual(0, int(alpha[y, x]), f"ground shadow retained at ({x}, {y})")
        # The pale tail tip and fur next to the removed shadow must stay intact.
        for x, y in ((116, 130), (880, 273), (720, 808)):
            self.assertEqual(255, int(alpha[y, x]), f"character pixel removed at ({x}, {y})")


if __name__ == "__main__":
    unittest.main()
