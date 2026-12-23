#!/usr/bin/env python3
"""Rebuild baby care atlases that overflow their 4x6 cells.

The raw AI care sheets for these pets did not respect the 256 px grid: main
sprites touched cell borders and fragments of neighbouring poses sat at the top
of many cells. This builder cleans the white board, cuts each figure by
projection valleys (same method as the Corgi pack), scales all figures with one
factor, centres each figure in a 256 px cell with 16 px padding, remaps care
anchors from the adult pack onto the new baby content boxes, and runs the
one-shot halo cleanup.

Run from the repo root: python3 tools/rebuild_baby_care.py
"""
from __future__ import annotations

import argparse
import json
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[1]
if str(ROOT) not in sys.path:
    sys.path.insert(0, str(ROOT))
from tools.clean_pet_halo import clean_atlas  # noqa: E402

CELL = 256
COLUMNS = 4
ROWS = 6
PADDING = 16
ALPHA_CUT = 8
DEFAULT_PETS = ['diablillo','ginger','menta','moki','patito','taro','yuki','bloop']

# Ginger's baby poses turn and lower the muzzle independently of the adult poses.
# Pixel coordinates refer to the rebuilt 256px cells (feed, then medicine).
GINGER_MOUTHS = {
    0: (163, 204), 1: (121, 222), 2: (126, 144), 3: (121, 145),
    20: (126, 137), 21: (148, 130), 22: (119, 116), 23: (121, 143),
}


def _exterior_flood(passable: np.ndarray) -> np.ndarray:
    padded = np.pad(passable.astype(np.uint8) * 255, 1, constant_values=255)
    flood = Image.fromarray(padded).copy()
    ImageDraw.floodfill(flood, (0, 0), 128)
    return np.asarray(flood)[1:-1, 1:-1] == 128


def clean_board(image: Image.Image) -> Image.Image:
    rgba = image.convert('RGBA')
    alpha = np.asarray(rgba.getchannel('A'))
    if (alpha == 0).mean() > 0.01:
        return rgba
    rgb = np.asarray(image.convert('RGB'))
    vals = rgb.astype(np.int16)
    mx = vals.max(axis=2); mn = vals.min(axis=2)
    candidate = ((mx - mn) < 6) & (mn >= 228)
    exterior = _exterior_flood(candidate)
    out = np.dstack((rgb, np.where(exterior, 0, 255).astype(np.uint8)))
    out[exterior, :3] = 0
    return Image.fromarray(out)


def find_cuts(occupancy: np.ndarray, count: int) -> list[int]:
    extent = len(occupancy)
    cuts = [0]
    for index in range(1, count):
        center = round(extent * index / count)
        radius = round(extent / count * 0.40)
        candidates = np.arange(center - radius, center + radius + 1)
        scores = occupancy[candidates] * 1000 + abs(candidates - center)
        cuts.append(int(candidates[np.argmin(scores)]))
    return cuts + [extent]


def alpha_rect(image: Image.Image) -> tuple[int, int, int, int]:
    mask = np.asarray(image.getchannel('A')) > ALPHA_CUT
    ys, xs = np.where(mask)
    if not len(xs):
        raise ValueError('empty frame')
    return int(xs.min()), int(ys.min()), int(xs.max() + 1), int(ys.max() + 1)


def raw_path(pet: str) -> Path:
    if pet == 'bloop':
        return ROOT / 'tools/bloop_2d/raw/care-sheet.png'
    return ROOT / f'tools/{pet}_baby/raw/care-sheet.png'


def output_paths(pet: str) -> tuple[Path, Path]:
    if pet == 'bloop':
        base = ROOT / 'app/src/carePreview/assets/pets/bloop/baby'
    else:
        base = ROOT / f'app/src/main/assets/pets/{pet}/baby'
    return base / 'care_v1.png', base / 'care_v1.json'


def adult_paths(pet: str) -> tuple[Path, Path]:
    base = ROOT / f'app/src/carePreview/assets/pets/{pet}'
    return base / 'care_v1.json', base / 'care_v1.png'


def extract_cells(board: Image.Image) -> list[Image.Image]:
    mask = np.asarray(board.getchannel('A')) > ALPHA_CUT
    rows = find_cuts(mask.sum(axis=1), ROWS)
    cells: list[Image.Image] = []
    for top, bottom in zip(rows, rows[1:]):
        cols = find_cuts(mask[top:bottom].sum(axis=0), COLUMNS)
        for left, right in zip(cols, cols[1:]):
            cell = board.crop((left, top, right, bottom))
            x0, y0, x1, y1 = alpha_rect(cell)
            cells.append(cell.crop((x0, y0, x1, y1)))
    if len(cells) != COLUMNS * ROWS:
        raise ValueError(f'expected 24 care cells, got {len(cells)}')
    return cells


def map_anchors(adult_json: dict, adult_atlas: Image.Image, new_rects: list[tuple[int, int, int, int]]) -> list[dict]:
    anchors: list[dict] = []
    for index in range(COLUMNS * ROWS):
        x0, y0 = (index % COLUMNS) * CELL, (index // COLUMNS) * CELL
        adult_cell = adult_atlas.crop((x0, y0, x0 + CELL, y0 + CELL))
        ar = alpha_rect(adult_cell)
        br = new_rects[index]
        ad = adult_json['anchors'][index]
        mapped: dict[str, list[float]] = {}
        for name in ('mouth', 'head', 'body'):
            ax, ay = ad[name]
            u = min(1.0, max(0.0, ((ax * CELL) - ar[0]) / (ar[2] - ar[0])))
            v = min(1.0, max(0.0, ((ay * CELL) - ar[1]) / (ar[3] - ar[1])))
            mapped[name] = [
                round((br[0] + u * (br[2] - br[0])) / CELL, 5),
                round((br[1] + v * (br[3] - br[1])) / CELL, 5),
            ]
        mapped['ground'] = [round((br[0] + br[2]) / 2 / CELL, 5), round(br[3] / CELL, 5)]
        anchors.append({name: mapped[name] for name in ('mouth', 'head', 'body', 'ground')})
    return anchors


def rebuild(pet: str, out_dir: Path | None = None) -> Path:
    raw = raw_path(pet)
    if not raw.exists():
        raise FileNotFoundError(raw)
    board = clean_board(Image.open(raw))
    cells = extract_cells(board)
    max_dim = max(max(cell.size) for cell in cells)
    scale = (CELL - 2 * PADDING) / max_dim
    atlas = Image.new('RGBA', (CELL * COLUMNS, CELL * ROWS), (0, 0, 0, 0))
    new_rects: list[tuple[int, int, int, int]] = []
    for index, cell in enumerate(cells):
        size = (max(1, round(cell.width * scale)), max(1, round(cell.height * scale)))
        sprite = cell.resize(size, Image.Resampling.LANCZOS)
        arr = np.asarray(sprite).copy(); arr[arr[..., 3] == 0, :3] = 0
        sprite = Image.fromarray(arr, 'RGBA')
        ox = (CELL - size[0]) // 2
        oy = CELL - PADDING - size[1]
        x0, y0 = (index % COLUMNS) * CELL, (index // COLUMNS) * CELL
        atlas.alpha_composite(sprite, (x0 + ox, y0 + oy))
        frame = Image.new('RGBA', (CELL, CELL), (0, 0, 0, 0))
        frame.alpha_composite(sprite, (ox, oy))
        new_rects.append(alpha_rect(frame))
    _, spec_path = output_paths(pet)
    spec = json.loads(spec_path.read_text(encoding='utf-8'))
    adult_json_path, adult_png_path = adult_paths(pet)
    adult_json = json.loads(adult_json_path.read_text(encoding='utf-8'))
    adult_atlas = Image.open(adult_png_path).convert('RGBA')
    spec['anchors'] = map_anchors(adult_json, adult_atlas, new_rects)
    if pet == 'ginger':
        for index, (x, y) in GINGER_MOUTHS.items():
            spec['anchors'][index]['mouth'] = [x / CELL, y / CELL]
    spec['atlasPath'] = f'pets/{pet}/baby/care_v1.png'
    out_png, out_json = output_paths(pet)
    if out_dir is not None:
        out_dir.mkdir(parents=True, exist_ok=True)
        out_png = out_dir / f'care_{pet}.png'
        out_json = out_dir / f'care_{pet}.json'
    atlas.save(out_png, 'PNG', optimize=True)
    out_json.write_text(json.dumps(spec, indent=2, ensure_ascii=False) + '\n', encoding='utf-8')
    totals = clean_atlas(out_png, pet, remove_border_stray=False)
    print(f'{pet}: rebuilt 24 cells (max {max_dim}px, scale {scale:.3f}), cleaned {totals}')
    return out_png


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument('pets', nargs='*', default=None)
    parser.add_argument('--out-dir', type=Path)
    args = parser.parse_args()
    pets = args.pets or DEFAULT_PETS
    for pet in pets:
        rebuild(pet, args.out_dir)
    return 0


if __name__ == '__main__':
    raise SystemExit(main())
