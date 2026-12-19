#!/usr/bin/env python3
"""Flood-fills the flat white sheet background from the borders and writes RGBA.

The characters have a closed dark outline, so interior white body pixels survive
the exterior flood fill. Smoke/cloud effects retain their drawn contours.
"""
import sys
from pathlib import Path
from PIL import Image, ImageDraw

BACKGROUND = (255, 0, 255)
NEAR_WHITE = 28

def main() -> None:
    if len(sys.argv) != 3:
        raise SystemExit("usage: remove_white_background.py INPUT OUTPUT")
    source = Path(sys.argv[1])
    target = Path(sys.argv[2])
    image = Image.open(source).convert("RGB")
    work = image.copy()
    width, height = work.size
    seeds = []
    for x in range(width):
        seeds.append((x, 0))
        seeds.append((x, height - 1))
    for y in range(1, height - 1):
        seeds.append((0, y))
        seeds.append((width - 1, y))
    for seed in seeds:
        r, g, b = work.getpixel(seed)
        if r >= 255 - NEAR_WHITE and g >= 255 - NEAR_WHITE and b >= 255 - NEAR_WHITE:
            ImageDraw.floodfill(work, seed, BACKGROUND, thresh=NEAR_WHITE)
    rgba = image.convert("RGBA")
    pixels = rgba.load()
    work_pixels = work.load()
    background_pixels = 0
    for y in range(height):
        for x in range(width):
            if work_pixels[x, y] == BACKGROUND:
                pixels[x, y] = (pixels[x, y][0], pixels[x, y][1], pixels[x, y][2], 0)
                background_pixels += 1
    rgba.save(target)
    print(f"{target}: removed {background_pixels} background pixels")

if __name__ == "__main__":
    main()
