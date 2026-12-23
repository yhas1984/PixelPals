#!/usr/bin/env python3
"""Exports the four redesigned Bloop personal objects to 192x192 WebP."""
from pathlib import Path
from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
SHEET = ROOT / "tools" / "bloop_objects_3d" / "raw" / "objects-sheet.png"
OUT_DIR = ROOT / "app" / "src" / "main" / "assets" / "home3d" / "starters"
NAMES = ["bed", "bowl", "toy", "signature"]
CANVAS = 192
ALPHA_THRESHOLD = 24
CONTENT_BOX = 176

def main() -> None:
    sheet = Image.open(SHEET).convert("RGBA")
    cell_width, cell_height = sheet.width / 2, sheet.height / 2
    for index, name in enumerate(NAMES):
        column, row = index % 2, index // 2
        cell = sheet.crop((
            int(round(column * cell_width)),
            int(round(row * cell_height)),
            int(round((column + 1) * cell_width)),
            int(round((row + 1) * cell_height)),
        ))
        mask = cell.getchannel("A").point(lambda a: 255 if a > ALPHA_THRESHOLD else 0)
        box = mask.getbbox()
        if box is None:
            raise SystemExit(f"empty object cell {index + 1}")
        crop = cell.crop(box)
        scale = min(CONTENT_BOX / crop.width, CONTENT_BOX / crop.height)
        width = max(1, int(round(crop.width * scale)))
        height = max(1, int(round(crop.height * scale)))
        resized = crop.resize((width, height), Image.LANCZOS)
        canvas = Image.new("RGBA", (CANVAS, CANVAS), (0, 0, 0, 0))
        canvas.alpha_composite(resized, ((CANVAS - width) // 2, (CANVAS - height) // 2))
        target = OUT_DIR / f"bloop_{name}.webp"
        canvas.save(target, "WEBP", quality=92, method=6)
        print(target.relative_to(ROOT), canvas.size)

if __name__ == "__main__":
    main()
