#!/usr/bin/env python3
"""Builds Bloop 2D overlay frames from the reviewed 4x2 behavior sheet.

The sheet is split into eight cells, each pose is cropped by a thresholded
alpha box with a small padding, and all poses share one scale factor so the
ghost keeps the same body size across frames. Output frames are 768x768 RGBA.
"""
from pathlib import Path
from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
SHEET = ROOT / "tools" / "bloop_2d" / "raw" / "behavior-sheet.png"
OUT_DIR = ROOT / "app" / "src" / "main" / "res" / "drawable-nodpi"
NAMES = ["float", "peek", "boo", "giggle", "shy", "tender", "poof", "sleep"]
CANVAS = 768
ALPHA_THRESHOLD = 32
PADDING = 8
MARGIN = 0.68

def main() -> None:
    sheet = Image.open(SHEET).convert("RGBA")
    width, height = sheet.size
    cell_width, cell_height = width / 4, height / 2
    crops = []
    for index in range(8):
        column, row = index % 4, index // 4
        left = int(round(column * cell_width))
        top = int(round(row * cell_height))
        right = int(round((column + 1) * cell_width))
        bottom = int(round((row + 1) * cell_height))
        cell = sheet.crop((left, top, right, bottom))
        mask = cell.getchannel("A").point(lambda a: 255 if a > ALPHA_THRESHOLD else 0)
        box = mask.getbbox()
        if box is None:
            raise SystemExit(f"empty pose cell {index + 1}")
        expanded = (
            max(0, box[0] - PADDING),
            max(0, box[1] - PADDING),
            min(cell.width, box[2] + PADDING),
            min(cell.height, box[3] + PADDING),
        )
        crops.append(cell.crop(expanded))
    max_width = max(crop.width for crop in crops)
    max_height = max(crop.height for crop in crops)
    scale = CANVAS * MARGIN / max(max_width, max_height)
    for name, crop in zip(NAMES, crops):
        output_width = max(1, int(round(crop.width * scale)))
        output_height = max(1, int(round(crop.height * scale)))
        resized = crop.resize((output_width, output_height), Image.LANCZOS)
        canvas = Image.new("RGBA", (CANVAS, CANVAS), (0, 0, 0, 0))
        canvas.alpha_composite(resized, ((CANVAS - output_width) // 2, (CANVAS - output_height) // 2))
        target = OUT_DIR / f"bloop_baby_2d_{name}.png"
        canvas.save(target)
        print(target.relative_to(ROOT), canvas.size)

if __name__ == "__main__":
    main()
