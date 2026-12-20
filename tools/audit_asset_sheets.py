#!/usr/bin/env python3
"""Build visual contact sheets for shipped pet home/care atlases."""
from __future__ import annotations

import json
from pathlib import Path
from typing import Any

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parents[1]
MERGED = ROOT / 'app/build/intermediates/assets/release/mergeReleaseAssets'
OUT = ROOT / 'artifacts/asset-audit/contact'
PETS = ['corgi','bloop','angel','patito','diablillo','ginger','lumi','menta','moki','taro','tela','yuki']
DRAWABLES = ROOT / 'app/src/main/res/drawable-nodpi'
BG = (42, 39, 36, 255)
try:
    FONT = ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf', 12)
    FONT_BIG = ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf', 17)
except Exception:
    FONT = FONT_BIG = ImageFont.load_default()


def runtime_home_json(pet: str, stage: str) -> tuple[str | None, list[str]]:
    folder = f'pets/{pet}' + ('/baby' if stage == 'baby' else '')
    folder_path = MERGED / folder
    available = sorted(p.name for p in folder_path.glob('*') if p.is_file()) if folder_path.exists() else []
    if pet == 'corgi' and 'corgi_motion_v2.json' not in available:
        return None, available
    if pet == 'ginger':
        for name in ('ginger_turn_v2.json','ginger_rest_v2.json','ginger_motion_v2.json'):
            if name in available:
                return folder + '/' + name, available
    if pet == 'tela' and 'tela_rest_v2.json' in available:
        return folder + '/tela_rest_v2.json', available
    candidates = [n for n in available if n.endswith('.json') and not n.startswith('care')]
    candidates.sort(key=lambda n: (('motion_v2' in n), n), reverse=True)
    return (folder + '/' + candidates[0], available) if candidates else (None, available)


def make_sheet(items: list[tuple[str, Image.Image]], cols: int, cell: int, out: Path, title: str) -> None:
    label_h = 28
    rows = (len(items) + cols - 1) // cols
    header = 28
    sheet = Image.new('RGB', (cols * cell, header + rows * (cell + label_h)), (28, 26, 24))
    d = ImageDraw.Draw(sheet)
    d.text((8, 4), title, fill=(250, 240, 225), font=FONT_BIG)
    for i, (label, img) in enumerate(items):
        x = (i % cols) * cell; y = header + (i // cols) * (cell + label_h)
        if img.size != (cell, cell):
            img = img.resize((cell, cell), Image.Resampling.LANCZOS)
        sheet.paste(img, (x, y))
        d.text((x + 4, y + cell + 2), label, fill=(235, 230, 220), font=FONT)
    out.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(out, quality=90)
    print('saved', out.relative_to(ROOT), sheet.size)


def frame_img(source: Image.Image, spec: dict[str, Any], index: int, cell: int) -> Image.Image:
    fw = int(spec['frameWidth']); fh = int(spec['frameHeight']); cols = int(spec['columns'])
    x0 = (index % cols) * fw; y0 = (index // cols) * fh
    crop = source.crop((x0, y0, x0 + fw, y0 + fh)).convert('RGBA')
    crop.thumbnail((cell - 12, cell - 12), Image.Resampling.LANCZOS)
    canvas = Image.new('RGBA', (cell, cell), BG)
    canvas.alpha_composite(crop, ((cell - crop.width) // 2, (cell - crop.height) // 2))
    return canvas.convert('RGB')


def atlas_items(rel_json: str, cell: int) -> list[tuple[str, Image.Image]]:
    spec_path = MERGED / rel_json
    spec = json.loads(spec_path.read_text(encoding='utf-8'))
    atlas_rel = str(spec['atlasPath'])
    base = rel_json.rsplit('/', 1)[0]
    if '/baby/' in rel_json and '/baby/' not in atlas_rel:
        pet = rel_json.split('/')[1]
        atlas_rel = f'pets/{pet}/baby/' + atlas_rel.removeprefix(f'pets/{pet}/')
    atlas_path = MERGED / atlas_rel
    if not atlas_path.exists():
        atlas_path = ROOT / 'app/src/carePreview/assets' / atlas_rel
    source = Image.open(atlas_path).convert('RGBA')
    clip_map: dict[int, list[str]] = {}
    for clip in spec.get('clips', []):
        for f in clip.get('frames', []):
            clip_map.setdefault(int(f), []).append(str(clip['id']))
    items = []
    for idx in range(int(spec['frameCount'])):
        clips = ','.join(sorted(set(clip_map.get(idx, [])))) or 'unused'
        items.append((f'{idx}: {clips[:26]}', frame_img(source, spec, idx, cell)))
    return items


def legacy_items(pet: str, stage: str, cell: int) -> list[tuple[str, Image.Image]]:
    if pet == 'bloop':
        paths = sorted(DRAWABLES.glob(f'bloop_{stage}_2d_*.png'))
    elif pet == 'corgi':
        paths = [DRAWABLES / f'corgi_{i}.png' for i in range(14)]
    elif pet == 'diablillo':
        paths = [DRAWABLES / f'diablillo_{i}.png' for i in range(10)]
    elif pet == 'patito':
        paths = [DRAWABLES / f'patito_{i}.png' for i in range(10)]
    else:
        paths = []
    items = []
    for p in paths:
        if not p.exists():
            continue
        im = Image.open(p).convert('RGBA'); im.thumbnail((cell - 12, cell - 12), Image.Resampling.LANCZOS)
        canvas = Image.new('RGBA', (cell, cell), BG); canvas.alpha_composite(im, ((cell - im.width) // 2, (cell - im.height) // 2))
        items.append((p.stem.replace('bloop_' + stage + '_2d_', ''), canvas.convert('RGB')))
    return items


def main() -> int:
    OUT.mkdir(parents=True, exist_ok=True)
    cell = 150
    for stage in ('baby','adult'):
        for pet in PETS:
            rel, avail = runtime_home_json(pet, stage)
            title = f'{pet} / {stage} home'
            if rel:
                spec = json.loads((MERGED / rel).read_text(encoding='utf-8'))
                title += f" — {Path(rel).name} ({spec['frameCount']} frames)"
                items = atlas_items(rel, cell)
                cols = min(6, max(1, len(items)))
                make_sheet(items, cols, cell, OUT / f'home_{stage}_{pet}.jpg', title)
            else:
                items = legacy_items(pet, stage, cell)
                if items:
                    title += ' — legacy drawables'
                    make_sheet(items, min(6, len(items)), cell, OUT / f'home_{stage}_{pet}_legacy.jpg', title)
                else:
                    print('NO HOME SOURCE', pet, stage, 'available:', avail)
    # Legacy sheets for all legacy packs (both stages, for overlay audit)
    for pet, stages in (('corgi',('adult',)), ('diablillo',('adult',)), ('patito',('adult',)), ('bloop',('adult','baby'))):
        for stage in stages:
            items = legacy_items(pet, stage, cell)
            if items:
                make_sheet(items, min(6, len(items)), cell, OUT / f'legacy_{pet}_{stage}.jpg', f'{pet} / {stage} legacy frames')
    # Care atlases (adult and baby)
    for stage in ('baby', 'adult'):
        for pet in PETS:
            rel = f'pets/{pet}' + ('/baby' if stage == 'baby' else '') + '/care_v1.json'
            if not (MERGED / rel).exists():
                print('NO CARE SOURCE', pet, stage, rel)
                continue
            spec = json.loads((MERGED / rel).read_text(encoding='utf-8'))
            items = atlas_items(rel, 120)
            make_sheet(items, 8, 120, OUT / f'care_{stage}_{pet}.jpg', f'{pet} / {stage} care — {spec["frameCount"]} frames')
    return 0


if __name__ == '__main__':
    raise SystemExit(main())
