#!/usr/bin/env python3
"""Rebuild baby home atlases from raw component-separated sheets.

Supported pets:
- tela: 40 frames, 8x5 cells of 384 px (raw sheet has ghost fragments).
- yuki: 16 frames, 4x4 cells of 256 px (raw sheet clips the frame borders and
  leaves stray white bands at the top of several cells).

The tool keeps the 40/16 main components, normalises their alpha, preserves
their relative positions and uniform scale, clamps each sprite into its cell
with padding, and then runs the thin-matte halo cleanup. Frame order, clips and
the JSON spec are unchanged.

Run from the repo root: python3 tools/rebuild_baby_home.py [tela] [yuki]
"""
from __future__ import annotations

import argparse
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageFilter

ROOT = Path(__file__).resolve().parents[1]
if str(ROOT) not in sys.path:
    sys.path.insert(0, str(ROOT))
from tools.clean_pet_halo import clean_atlas  # noqa: E402

CONFIGS = {
    'tela': {
        'raw': ROOT / 'tools/tela_baby/raw/tela_motion_v2.png',
        'target': ROOT / 'app/src/main/assets/pets/tela/baby/tela_motion_v2.png',
        'json': ROOT / 'app/src/main/assets/pets/tela/baby/tela_motion_v2.json',
    },
    'yuki': {
        'raw': ROOT / 'tools/yuki_baby/raw/yuki_sheet_v1.png',
        'target': ROOT / 'app/src/main/assets/pets/yuki/baby/yuki_sheet_v1.png',
        'json': ROOT / 'app/src/main/assets/pets/yuki/baby/yuki_sheet_v1.json',
    },
}


def rebuild(pet: str, out_path: Path) -> None:
    import json
    cfg = CONFIGS[pet]
    spec = json.loads(cfg['json'].read_text(encoding='utf-8'))
    cols, rows = int(spec['columns']), int(spec['rows'])
    target_w, target_h = int(spec['frameWidth']), int(spec['frameHeight'])
    frame_count = int(spec['frameCount'])
    padding = int((spec.get('renderHints') or {}).get('innerTransparentPaddingPx', 16))
    if cols * rows != frame_count:
        raise ValueError(f'{pet}: frameCount {frame_count} != grid {cols}x{rows}')
    arr = np.asarray(Image.open(cfg['raw']).convert('RGBA')).copy()
    height, width = arr.shape[:2]
    alpha = arr[..., 3]
    mask = alpha > 64
    seen = np.zeros_like(mask, dtype=bool)
    comps = []
    for y in range(height):
        for x in range(width):
            if not mask[y, x] or seen[y, x]:
                continue
            stack = [(y, x)]; seen[y, x] = True; xs = []; ys = []
            while stack:
                cy, cx = stack.pop(); xs.append(cx); ys.append(cy)
                for dy in (-1, 0, 1):
                    ny = cy + dy
                    if ny < 0 or ny >= height: continue
                    for dx in (-1, 0, 1):
                        nx = cx + dx
                        if nx < 0 or nx >= width: continue
                        if mask[ny, nx] and not seen[ny, nx]:
                            seen[ny, nx] = True; stack.append((ny, nx))
            if len(xs) >= 100:
                comps.append((min(xs), min(ys), max(xs) + 1, max(ys) + 1))
    if len(comps) != frame_count:
        raise ValueError(f'{pet}: expected {frame_count} large components, got {len(comps)}')
    centers = [((y0 + y1) / 2, (x0 + x1) / 2, x0, y0, x1, y1) for x0, y0, x1, y1 in comps]
    centers.sort()
    grouped_rows = []
    for cy, cx, x0, y0, x1, y1 in centers:
        if not grouped_rows or abs(cy - grouped_rows[-1][0]) > height / (rows * 3):
            grouped_rows.append([cy, []])
        grouped_rows[-1][1].append((cx, x0, y0, x1, y1))
    if len(grouped_rows) != rows or any(len(row[1]) != cols for row in grouped_rows):
        raise ValueError(f'{pet}: unexpected grid rows: {[len(r[1]) for r in grouped_rows]}')
    ordered = []
    for _, row in grouped_rows:
        row.sort()
        ordered.extend(row)
    raw_cell_w, raw_cell_h = width / cols, height / rows
    base_x, base_y = target_w / raw_cell_w, target_h / raw_cell_h
    max_dim = max(max(x1 - x0, y1 - y0) for _, x0, y0, x1, y1 in ordered)
    scale = min(1.0, (target_w - 2 * padding) / (base_x * max_dim),
                (target_h - 2 * padding) / (base_y * max_dim))
    keep = np.zeros((height, width), dtype=bool)
    for _, x0, y0, x1, y1 in ordered:
        keep[y0:y1, x0:x1] |= alpha[y0:y1, x0:x1] > 64
    fringe = np.asarray(Image.fromarray((keep * 255).astype(np.uint8)).filter(ImageFilter.MaxFilter(5))) > 0
    out_arr = arr.copy()
    orig = arr[..., 3].astype(np.float32)
    norm = np.clip((orig - 32.0) / (224.0 - 32.0), 0, 1) * 255.0
    norm[~fringe] = 0; norm[orig <= 32] = 0
    out_arr[..., 3] = norm.astype(np.uint8)
    out_arr[out_arr[..., 3] == 0, :3] = 0
    sprites = Image.fromarray(out_arr, 'RGBA')
    out = Image.new('RGBA', (target_w * cols, target_h * rows), (0, 0, 0, 0))
    for i, (cx0, x0, y0, x1, y1) in enumerate(ordered):
        col, row = i % cols, i // cols
        ncx, ncy = (col + .5) * raw_cell_w, (row + .5) * raw_cell_h
        crop = sprites.crop((max(0, x0 - 3), max(0, y0 - 3), min(width, x1 + 3), min(height, y1 + 3)))
        nw = max(1, round(crop.width * base_x * scale))
        nh = max(1, round(crop.height * base_y * scale))
        crop = crop.resize((nw, nh), Image.Resampling.LANCZOS)
        ccx, ccy = (x0 + x1) / 2, (y0 + y1) / 2
        tx = col * target_w + target_w / 2 + (ccx - ncx) * base_x
        ty = row * target_h + target_h / 2 + (ccy - ncy) * base_y
        half_w, half_h = nw / 2, nh / 2
        min_x, max_x = col * target_w + padding + half_w, (col + 1) * target_w - padding - half_w
        min_y, max_y = row * target_h + padding + half_h, (row + 1) * target_h - padding - half_h
        tx = min(max(tx, min_x), max_x) if min_x <= max_x else col * target_w + target_w / 2
        ty = min(max(ty, min_y), max_y) if min_y <= max_y else row * target_h + target_h / 2
        out.alpha_composite(crop, (round(tx - half_w), round(ty - half_h)))
    out_path.parent.mkdir(parents=True, exist_ok=True)
    out.save(out_path, 'PNG', optimize=True)
    totals = clean_atlas(out_path, pet, remove_border_stray=False)
    print(f'{pet} baby home: rebuilt {frame_count} frames (scale {scale:.3f}), cleaned {totals}')


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument('pets', nargs='*', default=['tela', 'yuki'])
    parser.add_argument('--out', type=Path, help='dry-run output for a single pet')
    args = parser.parse_args()
    if args.out and len(args.pets) != 1:
        parser.error('--out requires exactly one pet')
    for pet in args.pets:
        if pet not in CONFIGS:
            parser.error(f'unsupported pet: {pet}')
        target = args.out if args.out else CONFIGS[pet]['target']
        if args.out:
            # dry-run: place a sibling spec next to the output for the cleaner
            target.with_suffix('.json').write_text(CONFIGS[pet]['json'].read_text(encoding='utf-8'), encoding='utf-8')
        rebuild(pet, target)
    return 0


if __name__ == '__main__':
    raise SystemExit(main())
