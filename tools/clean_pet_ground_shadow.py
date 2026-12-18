#!/usr/bin/env python3
"""Remove the baked white ground shadow from selected pet care atlases.

Patito and Taro have a large, neutral-white drop shadow under their feet in
the care frames. The same care frames are played by DesktopCarePlayback in the
overlay, so cleaning the care atlas fixes both the care room and the desktop.

The mask removes only near-neutral light pixels in the bottom contact band
(y >= 78% of the frame). It is a one-shot cleanup: do not run it on an already
cleaned atlas because it would start trimming white paws/claws.
"""
from __future__ import annotations

import json
import sys
from pathlib import Path

import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parent.parent

# (atlas, sibling json with frame grid, label)
TARGETS = [
    ("app/src/carePreview/assets/pets/patito/care_v1.png", "app/src/carePreview/assets/pets/patito/care_v1.json", "patito"),
    ("app/src/carePreview/assets/pets/taro/care_v1.png", "app/src/carePreview/assets/pets/taro/care_v1.json", "taro"),
]

# Neutral light pixels in the lower contact band.
MAX_SATURATION = 35
MIN_VALUE = 160
MIN_ALPHA = 8
BAND_START = 0.78
BOTTOM_GUARD = 2


def clean_care_atlas(atlas_path: Path, spec_path: Path, label: str) -> int:
    spec = json.loads(spec_path.read_text(encoding="utf-8"))
    frame_w = int(spec["frameWidth"])
    frame_h = int(spec["frameHeight"])
    columns = int(spec["columns"])
    count = int(spec["frameCount"])
    if frame_w * columns > Image.open(atlas_path).width:
        raise ValueError(f"{atlas_path}: grid wider than atlas")
    atlas = Image.open(atlas_path).convert("RGBA")
    arr = np.asarray(atlas).copy()
    removed = 0
    band_start = int(frame_h * BAND_START)
    band_end = frame_h - BOTTOM_GUARD
    if band_start >= band_end:
        raise ValueError(f"{atlas_path}: empty contact band")
    for idx in range(count):
        x0 = (idx % columns) * frame_w
        y0 = (idx // columns) * frame_h
        frame = arr[y0:y0 + frame_h, x0:x0 + frame_w]
        rgb = frame[..., :3].astype(np.int32)
        alpha = frame[..., 3].astype(np.int32)
        sat = rgb.max(axis=2) - rgb.min(axis=2)
        val = rgb.max(axis=2)
        yy = np.indices(alpha.shape)[0]
        mask = (alpha > MIN_ALPHA) & (sat < MAX_SATURATION) & (val > MIN_VALUE) & (yy >= band_start) & (yy < band_end)
        removed += int(mask.sum())
        frame[mask, 3] = 0
        frame[frame[..., 3] == 0, :3] = 0
    Image.fromarray(arr, "RGBA").save(atlas_path, "PNG")
    return removed


def main() -> int:
    for atlas, spec, label in TARGETS:
        atlas_path = ROOT / atlas
        spec_path = ROOT / spec
        removed = clean_care_atlas(atlas_path, spec_path, label)
        print(f"{label}: removed {removed} ground-shadow pixels from {atlas}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())