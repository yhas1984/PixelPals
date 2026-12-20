#!/usr/bin/env python3
"""Audit raster assets: transparency hygiene, white matte residue, frame grids and ground lines."""
from __future__ import annotations

import json
from pathlib import Path
from typing import Any

import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
OUT = ROOT / 'artifacts' / 'asset-audit'
IMAGE_EXTS = {'.png', '.webp', '.jpg', '.jpeg'}

WHITE_MIN = 195
WHITE_MAX_SAT = 45
LIGHT_MIN = 170
LIGHT_MAX_SAT = 60


def _shift(mask: np.ndarray, dy: int, dx: int) -> np.ndarray:
    out = np.zeros_like(mask)
    h, w = mask.shape
    ys0, ys1 = max(0, dy), h + min(0, dy)
    xs0, xs1 = max(0, dx), w + min(0, dx)
    out[ys0:ys1, xs0:xs1] = mask[ys0 - dy:ys1 - dy, xs0 - dx:xs1 - dx]
    return out


def _dilate(mask: np.ndarray, rings: int = 1) -> np.ndarray:
    out = mask.copy()
    for _ in range(rings):
        cur = out.copy()
        for dy in (-1, 0, 1):
            for dx in (-1, 0, 1):
                if dy or dx:
                    out |= _shift(cur, dy, dx)
    return out


def _white_metrics(arr: np.ndarray) -> dict[str, Any]:
    r = arr[..., 0].astype(np.int32)
    g = arr[..., 1].astype(np.int32)
    b = arr[..., 2].astype(np.int32)
    a = arr[..., 3].astype(np.int32)
    mn = np.minimum(np.minimum(r, g), b)
    mx = np.maximum(np.maximum(r, g), b)
    sat = mx - mn
    opaque = a > 0
    white = opaque & (mn >= WHITE_MIN) & (sat <= WHITE_MAX_SAT)
    light = opaque & (mn >= LIGHT_MIN) & (sat <= LIGHT_MAX_SAT)
    trans = a == 0
    near1 = _dilate(trans, 1)
    near2 = _dilate(trans, 2)
    h = arr.shape[0]
    bottom = np.zeros_like(white)
    band = max(1, int(h * .78))
    bottom[band:, :] = True
    rgb_nonzero = int(((a == 0) & ((r != 0) | (g != 0) | (b != 0))).sum())
    return {
        'alpha_zero_pct': round(float((a == 0).mean() * 100), 2),
        'semi_pct': round(float(((a > 0) & (a < 255)).mean() * 100), 2),
        'transparent_rgb_nonzero': rgb_nonzero,
        'white_total': int(white.sum()),
        'white_near_bg1': int((white & near1).sum()),
        'white_near_bg2': int((white & near2).sum()),
        'light_near_bg2': int((light & near2).sum()),
        'white_bottom_band': int((white & bottom).sum()),
        'alpha_bbox': None if not opaque.any() else [int(v) for v in (
            np.where(opaque.any(axis=0))[0][0],
            np.where(opaque.any(axis=1))[0][0],
            np.where(opaque.any(axis=0))[0][-1],
            np.where(opaque.any(axis=1))[0][-1],
        )],
    }


def _atlas_metrics(arr: np.ndarray, spec: dict[str, Any]) -> dict[str, Any]:
    fw = int(spec.get('frameWidth', 0))
    fh = int(spec.get('frameHeight', 0))
    cols = int(spec.get('columns', 0))
    rows = int(spec.get('rows', 0))
    count = int(spec.get('frameCount', 0))
    issues: list[str] = []
    if fw <= 0 or fh <= 0 or cols <= 0 or rows <= 0:
        return {'issues': ['invalid grid spec']}
    if arr.shape[1] != cols * fw or arr.shape[0] != rows * fh:
        issues.append(f'size {arr.shape[1]}x{arr.shape[0]} != {cols * fw}x{rows * fh}')
    frame_meta = [int(f.get('index', -1)) for f in spec.get('frames', [])]
    if frame_meta != list(range(count)):
        issues.append(f'frames metadata not contiguous/matching frameCount: {frame_meta[:6]}...')
    cells: dict[str, Any] = {}
    bottoms: list[int | None] = []
    for index in range(min(count, cols * rows)):
        x0 = (index % cols) * fw; y0 = (index // cols) * fh
        cell = arr[y0:y0 + fh, x0:x0 + fw, :]
        if cell.shape[0] != fh or cell.shape[1] != fw:
            continue
        alpha = cell[..., 3]
        visible = alpha > 16
        if not visible.any():
            issues.append(f'empty cell {index}')
            bottoms.append(None); continue
        ys, xs = np.where(visible)
        top = int(ys.min()); bottom = int(ys.max()); left = int(xs.min()); right = int(xs.max())
        bottoms.append(bottom)
        border = int((visible[0, :] | visible[-1, :] | visible[:, 0] | visible[:, -1]).sum())
        cells[str(index)] = {'bbox': [left, top, right, bottom], 'touches_border': border > 0, 'content_px': int(visible.sum())}
    clips: dict[str, Any] = {}
    used: set[int] = set()
    for clip in spec.get('clips', []):
        cid = str(clip.get('id', '?'))
        idxs = [int(v) for v in clip.get('frames', [])]
        if not idxs or any(v < 0 or v >= count for v in idxs):
            issues.append(f'invalid clip {cid}: {idxs}')
            continue
        used.update(idxs)
        vals = [bottoms[v] for v in idxs if v < len(bottoms) and bottoms[v] is not None]
        if len(vals) == len(idxs) and vals:
            clips[cid] = {'frames': idxs, 'bottom_spread': int(max(vals) - min(vals)), 'bottoms': vals}
    unused = sorted(set(range(count)) - used)
    if unused:
        issues.append(f'unused frames: {unused}')
    return {'issues': issues, 'cells': cells, 'clips': clips}


def scan_image(path: Path, scope: str) -> dict[str, Any]:
    result: dict[str, Any] = {'scope': scope, 'path': str(path.relative_to(ROOT)), 'bytes': path.stat().st_size}
    try:
        image = Image.open(path)
        result['format'] = image.format
        result['size'] = list(image.size)
        result['mode'] = image.mode
        alpha = image.convert('RGBA').getchannel('A')
        result['has_alpha'] = alpha.getextrema()[0] < 255
        arr = np.asarray(image.convert('RGBA'))
        result.update(_white_metrics(arr))
        result['border_opaque'] = int(((arr[0, :, 3] > 16).sum() + (arr[-1, :, 3] > 16).sum() + (arr[:, 0, 3] > 16).sum() + (arr[:, -1, 3] > 16).sum()))
        spec_path = path.with_suffix('.json')
        if spec_path.exists():
            try:
                spec = json.loads(spec_path.read_text(encoding='utf-8'))
                if isinstance(spec, dict) and all(k in spec for k in ('frameWidth', 'frameHeight', 'columns', 'rows')):
                    result['atlas'] = _atlas_metrics(arr, spec)
            except Exception as exc:
                result['atlas'] = {'issues': [f'json error: {exc}']}
    except Exception as exc:
        result['error'] = str(exc)
    return result


def collect(scope: str, root: Path) -> list[dict[str, Any]]:
    rows: list[dict[str, Any]] = []
    if not root.exists():
        return rows
    for path in sorted(root.rglob('*')):
        if path.is_file() and path.suffix.lower() in IMAGE_EXTS:
            rows.append(scan_image(path, scope))
    return rows


def main() -> int:
    OUT.mkdir(parents=True, exist_ok=True)
    rows: list[dict[str, Any]] = []
    for scope, roots in (
        ('main-assets', [ROOT / 'app/src/main/assets', ROOT / 'app/src/carePreview/assets']),
        ('res-drawables', [ROOT / 'app/src/main/res']),
        ('debug-assets', [ROOT / 'app/src/debug/assets', ROOT / 'app/src/debug/res']),
        ('play-store', [ROOT / 'play-store']),
    ):
        for root in roots:
            rows.extend(collect(scope, root))
    (OUT / 'scan.json').write_text(json.dumps(rows, indent=2, ensure_ascii=False), encoding='utf-8')
    by_scope: dict[str, int] = {}
    issues = 0
    for row in rows:
        by_scope[row['scope']] = by_scope.get(row['scope'], 0) + 1
        if row.get('error'):
            issues += 1; continue
        atlas_issues = (row.get('atlas') or {}).get('issues') or []
        if atlas_issues:
            issues += 1
    print('scanned', len(rows), by_scope, 'images with structural issues:', issues)
    print('results:', (OUT / 'scan.json').relative_to(ROOT))
    return 0


if __name__ == '__main__':
    raise SystemExit(main())
