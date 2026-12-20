#!/usr/bin/env python3
"""Remove white matte residue and neighbour bleed from 2D pet atlases.

Designed as a one-shot cleanup for imported/generated atlases. It works per
frame cell and:
- drops detached fragments that touch the cell border (bleed from a neighbour),
- drops halo-thin near-white components connected to transparent background
  (deep pets); thick pale body highlights are preserved,
- trims 2 rings of light fringe and decontaminates semi-transparent edges,
- clears RGB under fully transparent pixels.
White-bodied pets (Bloop, Yuki, Angel) skip near-white/ring trimming so their
white anatomy survives; they only lose border fragments and get alpha edge
decontamination.
"""
from __future__ import annotations

import json
import sys
from collections import deque
from pathlib import Path
from typing import Any

import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
DEEP_PETS = {'corgi','diablillo','ginger','lumi','menta','moki','patito','taro','tela'}
LIGHT_PETS = {'angel','bloop','yuki'}


def _shift(mask: np.ndarray, dy: int, dx: int) -> np.ndarray:
    out = np.zeros_like(mask)
    h, w = mask.shape
    ys0, ys1 = max(0, dy), h + min(0, dy)
    xs0, xs1 = max(0, dx), w + min(0, dx)
    out[ys0:ys1, xs0:xs1] = mask[ys0 - dy:ys1 - dy, xs0 - dx:xs1 - dx]
    return out


def _erode(mask: np.ndarray) -> np.ndarray:
    out = mask.copy()
    for dy in (-1, 0, 1):
        for dx in (-1, 0, 1):
            if dy or dx:
                out &= _shift(mask, dy, dx)
    return out


def _label(mask: np.ndarray) -> list[tuple[list[tuple[int, int]], bool]]:
    """8-connected components; returns (pixels, touches_cell_border)."""
    h, w = mask.shape
    seen = np.zeros_like(mask, dtype=bool)
    out: list[tuple[list[tuple[int, int]], bool]] = []
    for y in range(h):
        for x in range(w):
            if not mask[y, x] or seen[y, x]:
                continue
            stack = [(y, x)]; seen[y, x] = True; pix: list[tuple[int, int]] = []; border = False
            while stack:
                cy, cx = stack.pop(); pix.append((cy, cx))
                if cy == 0 or cy == h - 1 or cx == 0 or cx == w - 1:
                    border = True
                for dy in (-1, 0, 1):
                    ny = cy + dy
                    if ny < 0 or ny >= h: continue
                    for dx in (-1, 0, 1):
                        nx = cx + dx
                        if nx < 0 or nx >= w: continue
                        if mask[ny, nx] and not seen[ny, nx]:
                            seen[ny, nx] = True; stack.append((ny, nx))
            out.append((pix, border))
    return out


def clean_cell(frame: np.ndarray, pet: str, *, remove_border_stray: bool = True,
               remove_bg_white: bool | None = None, trim_rings: int | None = None) -> dict[str, int]:
    """Mutates one RGBA cell in place. Returns pixel counters."""
    light_body = pet in LIGHT_PETS
    if remove_bg_white is None:
        remove_bg_white = not light_body
    if trim_rings is None:
        trim_rings = 0 if light_body else 2
    stats = {'border': 0, 'white_components': 0, 'trimmed': 0}
    if remove_border_stray:
        comps = _label(frame[..., 3] > 16)
        if len(comps) > 1:
            main = max(range(len(comps)), key=lambda i: len(comps[i][0]))
            for i, (pix, border) in enumerate(comps):
                if i != main and border:
                    stats['border'] += len(pix)
                    for cy, cx in pix:
                        frame[cy, cx, 3] = 0
    if remove_bg_white:
        rgb = frame[..., :3].astype(np.int32); alpha = frame[..., 3].astype(np.int32)
        low = rgb.min(axis=2); high = rgb.max(axis=2)
        near_white = (alpha > 0) & (low >= 195) & ((high - low) <= 45)
        trans = alpha == 0
        near_trans = np.zeros_like(trans)
        for dy in (-1, 0, 1):
            for dx in (-1, 0, 1):
                if dy or dx:
                    near_trans |= _shift(trans, dy, dx)
        # Only thin near-white components touching transparency are matte halo.
        # A thick pale body highlight (for example Moki's forehead or Tela's
        # knee highlights) survives the double erosion and is left untouched.
        remove = np.zeros_like(near_white, dtype=bool)
        for pix, _ in _label(near_white):
            if not any(near_trans[y, x] for y, x in pix):
                continue
            ys = [p[0] for p in pix]; xs = [p[1] for p in pix]
            y0, y1, x0, x1 = min(ys), max(ys), min(xs), max(xs)
            local = np.zeros((y1 - y0 + 1, x1 - x0 + 1), dtype=bool)
            for y, x in pix:
                local[y - y0, x - x0] = True
            if not _erode(_erode(local)).any():
                for y, x in pix:
                    remove[y, x] = True
        if remove.any():
            stats['white_components'] += int(remove.sum())
            frame[remove, 3] = 0
            frame[remove, :3] = 0
    rgb = frame[..., :3].astype(np.int32); alpha = frame[..., 3].astype(np.int32)
    low = rgb.min(axis=2); high = rgb.max(axis=2)
    near_light = (alpha > 0) & (low >= 180) & ((high - low) <= 55)
    cur = alpha > 8
    ring_any = np.zeros_like(cur)
    for _ in range(trim_rings):
        eroded = _erode(cur)
        ring = cur & ~eroded
        ring_any |= ring
        take = ring & near_light & (frame[..., 3] > 0)
        stats['trimmed'] += int(take.sum())
        frame[take, 3] = 0
        cur = eroded
    if trim_rings == 0:
        ring_any = (alpha > 8) & ~_erode(alpha > 8)
    a = frame[..., 3].astype(np.float32) / 255.0
    semi = ring_any & (a > 0.02) & (a < 0.98)
    if semi.any():
        c = frame[..., :3].astype(np.float32)
        fg = (c - (1.0 - a[..., None]) * 255.0) / np.maximum(a[..., None], 0.02)
        frame[..., :3][semi] = np.clip(fg[semi], 0, 255).astype(np.uint8)
    frame[frame[..., 3] == 0, :3] = 0
    return stats


def clean_atlas(path: Path, pet: str, *, remove_border_stray: bool = True,
                remove_bg_white: bool | None = None, trim_rings: int | None = None) -> dict[str, int]:
    path = Path(path)
    spec_path = path.with_suffix('.json')
    if not spec_path.exists():
        raise FileNotFoundError(f'missing atlas spec for {path}')
    spec = json.loads(spec_path.read_text(encoding='utf-8'))
    fw, fh = int(spec['frameWidth']), int(spec['frameHeight'])
    cols, count = int(spec['columns']), int(spec['frameCount'])
    image = Image.open(path).convert('RGBA')
    if image.size != (cols * fw, ((count + cols - 1) // cols) * fh):
        raise ValueError(f'{path}: {image.size} does not match grid {cols}x{count} of {fw}x{fh}')
    arr = np.asarray(image).copy()
    totals = {'border': 0, 'white_components': 0, 'trimmed': 0}
    for idx in range(count):
        x0, y0 = (idx % cols) * fw, (idx // cols) * fh
        stats = clean_cell(arr[y0:y0 + fh, x0:x0 + fw], pet,
                           remove_border_stray=remove_border_stray,
                           remove_bg_white=remove_bg_white, trim_rings=trim_rings)
        for key, value in stats.items(): totals[key] += value
    Image.fromarray(arr, 'RGBA').save(path, 'PNG', optimize=True)
    return totals


# (atlas, pet, remove_bg_white override, trim_rings override, remove_border_stray)
TARGETS: list[tuple[str, str, bool | None, int | None, bool]] = [
    # Baby home atlases with white residue / neighbour fragments.
    ('app/src/main/assets/pets/ginger/baby/ginger_motion_v2.png', 'ginger', None, None, True),
    ('app/src/main/assets/pets/moki/baby/moki_sheet_v1.png', 'moki', None, None, True),
    ('app/src/main/assets/pets/taro/baby/taro_motion_v2.png', 'taro', None, None, True),
    ('app/src/main/assets/pets/patito/baby/patito_motion_v2.png', 'patito', None, None, True),
    ('app/src/main/assets/pets/yuki/baby/yuki_sheet_v1.png', 'yuki', None, None, True),
    # Adult home atlases with white residue.
    ('app/src/main/assets/pets/taro/taro_motion_v2.png', 'taro', None, None, True),
    ('app/src/carePreview/assets/pets/tela/tela_rest_v2.png', 'tela', None, None, True),
    # Adult care atlases with white halos.
    ('app/src/carePreview/assets/pets/corgi/care_v1.png', 'corgi', None, None, False),
    ('app/src/carePreview/assets/pets/patito/care_v1.png', 'patito', None, None, False),
    ('app/src/carePreview/assets/pets/taro/care_v1.png', 'taro', None, None, False),
    ('app/src/carePreview/assets/pets/moki/care_v1.png', 'moki', None, None, False),
    ('app/src/carePreview/assets/pets/tela/care_v1.png', 'tela', None, None, False),
]


def main() -> int:
    targets = [Path(arg) for arg in sys.argv[1:]] if len(sys.argv) > 1 else []
    if targets:
        for path in targets:
            pet = path.parent.parent.name.lower()
            totals = clean_atlas(path, pet)
            print(f'{path}: {totals}')
        return 0
    for rel, pet, bg_white, rings, border in TARGETS:
        path = ROOT / rel
        totals = clean_atlas(path, pet, remove_border_stray=border,
                             remove_bg_white=bg_white, trim_rings=rings)
        print(f'{rel}: {totals}')
    return 0


if __name__ == '__main__':
    raise SystemExit(main())
