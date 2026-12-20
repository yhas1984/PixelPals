#!/usr/bin/env python3
"""Remove white matte residue from the Diablillo baby home atlas.

The generated atlas for Diablillo baby kept white background pixels around the
wings, neck, vest and legs: a white fringe connected to transparency plus
enclosed white gaps (for example between the wing and the body). This tool
removes those background pixels while preserving the character's intentional
white details: eye whites and their highlights, fangs, and the fire glow in the
breathing frame. It then trims 2 px of light fringe from the silhouette and
decontaminates the remaining semi-transparent edge pixels.

It is a one-shot cleanup for pets/diablillo/baby/diablillo_frames.png and is
also called by tools/evolution_baby/build_motion.py after regenerating it.
"""
from __future__ import annotations

import sys
from pathlib import Path

import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
DEFAULT_ATLAS = ROOT / "app/src/main/assets/pets/diablillo/baby/diablillo_frames.png"
FRAME = 384
COLUMNS = 5
ROWS = 2
WHITE_MIN = 195
WHITE_MAX_SATURATION = 45
EDGE_LIGHT_MIN = 180
EDGE_MAX_SATURATION = 55
EDGE_TRIM_RINGS = 2


def _shift(mask: np.ndarray, dy: int, dx: int) -> np.ndarray:
    out = np.zeros_like(mask)
    height, width = mask.shape
    ys0, ys1 = max(0, dy), height + min(0, dy)
    xs0, xs1 = max(0, dx), width + min(0, dx)
    out[ys0:ys1, xs0:xs1] = mask[ys0 - dy:ys1 - dy, xs0 - dx:xs1 - dx]
    return out


def _components(mask: np.ndarray, alpha: np.ndarray):
    """Yield (pixels, touches_background) for each 8-connected white component."""
    height, width = mask.shape
    seen = np.zeros_like(mask, dtype=bool)
    for y in range(height):
        for x in range(width):
            if not mask[y, x] or seen[y, x]:
                continue
            stack = [(y, x)]
            seen[y, x] = True
            pixels: list[tuple[int, int]] = []
            touches_background = False
            while stack:
                cy, cx = stack.pop()
                pixels.append((cy, cx))
                for dy in (-1, 0, 1):
                    ny = cy + dy
                    if ny < 0 or ny >= height:
                        continue
                    for dx in (-1, 0, 1):
                        nx = cx + dx
                        if nx < 0 or nx >= width:
                            continue
                        if alpha[ny, nx] == 0:
                            touches_background = True
                        if mask[ny, nx] and not seen[ny, nx]:
                            seen[ny, nx] = True
                            stack.append((ny, nx))
            yield pixels, touches_background


def _is_enclosed_gap(index: int, pixels: list[tuple[int, int]]) -> bool:
    """Identify enclosed background gaps without touching eyes, fangs or fire."""
    ys = [p[0] for p in pixels]
    xs = [p[1] for p in pixels]
    area = len(pixels)
    x1, y0, y1 = max(xs), min(ys), max(ys)
    # Frame 8 is the fire-breathing clip: the bright core is intentional.
    if index == 8 and x1 <= 115 and y0 >= 160 and y1 <= 200:
        return False
    if area >= 60 and y0 > 145:
        return True
    if area >= 25 and y0 > 200:
        return True
    if area >= 15 and y0 < 100:
        return True
    return False


def _trim_light_edge(frame: np.ndarray, changed_before: bool) -> int:
    rgb = frame[..., :3].astype(np.int32)
    alpha = frame[..., 3].astype(np.int32)
    low = rgb.min(axis=2)
    high = rgb.max(axis=2)
    near_light = (alpha > 0) & (low >= EDGE_LIGHT_MIN) & ((high - low) <= EDGE_MAX_SATURATION)
    current = alpha > 8
    ring_any = np.zeros_like(current)
    removed = 0
    for _ in range(EDGE_TRIM_RINGS):
        eroded = current.copy()
        for dy in (-1, 0, 1):
            for dx in (-1, 0, 1):
                if dy or dx:
                    eroded &= _shift(current, dy, dx)
        ring = current & ~eroded
        ring_any |= ring
        take = ring & near_light & (frame[..., 3] > 0)
        removed += int(take.sum())
        frame[take, 3] = 0
        current = eroded
    # Decontaminate only when this pass actually removed matte: re-running the
    # tool on an already clean atlas must be a no-op.
    if removed > 0 or changed_before:
        alpha_float = frame[..., 3].astype(np.float32) / 255.0
        semi = ring_any & (alpha_float > 0.02) & (alpha_float < 0.98)
        if semi.any():
            color = frame[..., :3].astype(np.float32)
            foreground = (color - (1.0 - alpha_float[..., None]) * 255.0) / np.maximum(alpha_float[..., None], 0.02)
            frame[..., :3][semi] = np.clip(foreground[semi], 0, 255).astype(np.uint8)
    frame[frame[..., 3] == 0, :3] = 0
    return removed


def clean_atlas(path: Path) -> tuple[int, int, int]:
    image = Image.open(path).convert("RGBA")
    if image.size != (COLUMNS * FRAME, ROWS * FRAME):
        raise ValueError(f"{path}: unexpected atlas size {image.size}")
    arr = np.asarray(image).copy()
    removed = 0
    edge_trimmed = 0
    components_removed = 0
    for index in range(COLUMNS * ROWS):
        column = index % COLUMNS
        row = index // COLUMNS
        frame = arr[row * FRAME:(row + 1) * FRAME, column * FRAME:(column + 1) * FRAME, :]
        rgb = frame[..., :3].astype(np.int32)
        alpha = frame[..., 3].astype(np.int32)
        low = rgb.min(axis=2)
        high = rgb.max(axis=2)
        candidate = (alpha > 0) & (low >= WHITE_MIN) & ((high - low) <= WHITE_MAX_SATURATION)
        remove = np.zeros_like(candidate, dtype=bool)
        for pixels, touches_background in _components(candidate, alpha):
            if touches_background or _is_enclosed_gap(index, pixels):
                components_removed += 1
                for py, px in pixels:
                    remove[py, px] = True
        component_pixels = int(remove.sum())
        removed += component_pixels
        frame[remove, 3] = 0
        edge_trimmed += _trim_light_edge(frame, changed_before=component_pixels > 0)
        frame[frame[..., 3] == 0, :3] = 0
    Image.fromarray(arr, "RGBA").save(path, "PNG")
    return removed, edge_trimmed, components_removed


def main() -> int:
    paths = [Path(arg) for arg in sys.argv[1:]] or [DEFAULT_ATLAS]
    for path in paths:
        removed, edge_trimmed, components = clean_atlas(path)
        print(
            f"{path}: removed {removed} white pixels in {components} background components "
            f"plus {edge_trimmed} light edge pixels"
        )
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
