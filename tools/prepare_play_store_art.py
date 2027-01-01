#!/usr/bin/env python3
"""Prepare the approved store artwork and Android launcher icon variants."""

from __future__ import annotations

import argparse
import shutil
import subprocess
from pathlib import Path

from PIL import Image


ROOT = Path(__file__).resolve().parents[1]
STORE = ROOT / "play-store"
SOURCE = STORE / "source"
CORAL = (239, 102, 88, 255)


def cover(image: Image.Image, size: tuple[int, int]) -> Image.Image:
    scale = max(size[0] / image.width, size[1] / image.height)
    resized = image.resize((round(image.width * scale), round(image.height * scale)), Image.Resampling.LANCZOS)
    left = (resized.width - size[0]) // 2
    top = (resized.height - size[1]) // 2
    return resized.crop((left, top, left + size[0], top + size[1]))


def prepare_icon(source: Image.Image) -> None:
    source = cover(source.convert("RGBA"), (512, 512))
    solid = Image.new("RGBA", source.size, CORAL)
    solid.alpha_composite(source)
    store_icon = solid.convert("RGB")
    icon_dir = STORE / "assets" / "icon"
    icon_dir.mkdir(parents=True, exist_ok=True)
    store_icon.save(icon_dir / "pixelpals-icon-512.png", quality=95)
    store_icon.save(ROOT / "screenshots-editor" / "public" / "app-icon.png", quality=95)

    adaptive = Image.new("RGBA", (432, 432), (0, 0, 0, 0))
    foreground = source.resize((356, 356), Image.Resampling.LANCZOS)
    adaptive.alpha_composite(foreground, ((432 - 356) // 2, (432 - 356) // 2))
    adaptive.save(ROOT / "app" / "src" / "main" / "res" / "drawable" / "ic_launcher_foreground.png")

    density_sizes = {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}
    for density, pixels in density_sizes.items():
        directory = ROOT / "app" / "src" / "main" / "res" / f"mipmap-{density}"
        directory.mkdir(parents=True, exist_ok=True)
        resized = store_icon.resize((pixels, pixels), Image.Resampling.LANCZOS)
        resized.save(directory / "ic_launcher.png")
        resized.save(directory / "ic_launcher_round.png")


def main() -> None:
    parser = argparse.ArgumentParser()
    icons = parser.add_mutually_exclusive_group()
    icons.add_argument("--icon-source", type=Path)
    icons.add_argument("--features-only", action="store_true", help="Leave store and launcher icons untouched")
    parser.add_argument("--feature-source", type=Path)
    args = parser.parse_args()
    SOURCE.mkdir(parents=True, exist_ok=True)
    icon_source = SOURCE / "aso-icon-source.png"
    feature_source = SOURCE / "aso-feature-base-source.png"
    if args.icon_source:
        shutil.copy2(args.icon_source, icon_source)
    if args.feature_source:
        shutil.copy2(args.feature_source, feature_source)
    if not feature_source.is_file() or (not args.features_only and not icon_source.is_file()):
        parser.error("Provide the missing source images on the first run")
    renderer = ROOT / "screenshots-editor" / "scripts" / "export-feature-graphics.mjs"
    subprocess.run(["node", str(renderer)], check=True)
    if not args.features_only:
        with Image.open(icon_source) as icon:
            prepare_icon(icon)


if __name__ == "__main__":
    main()
