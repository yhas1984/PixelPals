#!/usr/bin/env python3
"""Builds baby motion atlases from generated sheets using the adult grid contract."""
import json, subprocess, sys, tempfile
from pathlib import Path
from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
ASSETS = ROOT / 'app/src/main/assets/pets'
PREVIEW = ROOT / 'app/src/carePreview/assets/pets'
MATTE = ROOT / 'tools/bloop_2d/remove_white_background.py'

CONFIG = {
    'patito': ('patito_motion_v2.png', 'patito_motion_v2.png', PREVIEW / 'patito/patito_motion_v2.json'),
    'angel': ('angel_sheet_v4.png', 'angel_sheet_v4.png', ASSETS / 'angel/angel_sheet_v4.json'),
    'ginger': ('ginger_motion_v2.png', 'ginger_motion_v2.png', PREVIEW / 'ginger/ginger_motion_v2.json'),
    'lumi': ('lumi_motion_v2.png', 'lumi_motion_v2.png', ASSETS / 'lumi/lumi_motion_v2.json'),
    'menta': ('menta_sheet_v1.png', 'menta_sheet_v1.png', ASSETS / 'menta/menta_sheet_v1.json'),
    'moki': ('moki_sheet_v1.png', 'moki_sheet_v1.png', ASSETS / 'moki/moki_sheet_v1.json'),
    'taro': ('taro_motion_v2.png', 'taro_motion_v2.png', ASSETS / 'taro/taro_motion_v2.json'),
    'tela': ('tela_motion_v2.png', 'tela_motion_v2.png', ASSETS / 'tela/tela_motion_v2.json'),
    'yuki': ('yuki_sheet_v1.png', 'yuki_sheet_v1.png', ASSETS / 'yuki/yuki_sheet_v1.json'),
}

def matte_if_needed(raw: Path, scratch: Path) -> Path:
    image = Image.open(raw)
    has_alpha = 'A' in image.getbands() and image.getchannel('A').getextrema()[0] < 255
    if has_alpha:
        return raw
    out = scratch / (raw.stem + '_rgba.png')
    subprocess.run([sys.executable, str(MATTE), str(raw), str(out)], check=True)
    return out

def validate_cells(path: Path, cols: int, rows: int, fw: int, fh: int, empty: set[int]) -> None:
    image = Image.open(path).convert('RGBA')
    if image.size != (cols * fw, rows * fh):
        raise SystemExit(f'{path}: size {image.size} != {(cols*fw, rows*fh)}')
    low = []
    for i in range(cols * rows):
        if i in empty:
            continue
        cell = image.crop(((i % cols) * fw, (i // cols) * fh, (i % cols + 1) * fw, (i // cols + 1) * fh))
        alpha = cell.getchannel('A').point(lambda v: 255 if v > 128 else 0)
        count = sum(1 for v in alpha.getdata() if v)
        if count < 200:
            low.append((i, count))
    if low:
        print(f'WARNING {path}: low-content cells {low}')
    else:
        print(f'{path}: all cells have content')

def load_sheet(raw: Path, size: tuple[int, int]) -> Image.Image:
    with tempfile.TemporaryDirectory() as scratch:
        source = matte_if_needed(raw, Path(scratch))
        return Image.open(source).convert('RGBA').resize(size, Image.Resampling.LANCZOS)


def pack_reviewed_cells(sheet: Image.Image, pet: str, spec: dict) -> Image.Image:
    """Reframe before removing neighbouring fragments. All offsets are integer source pixels."""
    import numpy as np
    sys.path.insert(0, str(ROOT / 'tools'))
    from clean_pet_halo import clean_cell

    w, h = spec['frameWidth'], spec['frameHeight']
    packed = Image.new('RGBA', sheet.size)
    # Keep one vertical offset per bank so the walking rhythm is unchanged.
    dy = {'taro': -8, 'patito': 4}.get(pet, 0)
    if pet == 'patito':
        spec['pivot']['y'] += dy
    for index in range(spec['frameCount']):
        row, col = divmod(index, spec['columns'])
        x, y = col * w, row * h
        # Moki's tails extend up to 12 px into the previous column.
        dx = {13: 30, 14: 18, 17: 18, 19: 16}.get(index, 0) if pet == 'moki' else 0
        # Taro's feet extend into the next row by one pixel.
        bottom = y + h - max(0, dy) + (2 if pet == 'taro' else 0)
        source = (x - dx, y + max(0, -dy), x + w - dx, bottom)
        cell = Image.new('RGBA', (w, h))
        cell.paste(sheet.crop(source), (0, max(0, dy)))
        pixels = np.array(cell)
        clean_cell(pixels, pet)
        # Android also decodes at half resolution. Leave two decoded pixels
        # clear for filtering, and reject real cuts instead of hiding them.
        for edge in (pixels[:4], pixels[-4:], pixels[:, :4], pixels[:, -4:]):
            if edge[..., 3].max() > 16:
                raise ValueError(f'{pet} frame {index}: reposition the source, insufficient margin')
            edge[:] = 0
        packed.paste(Image.fromarray(pixels), (x, y))
    return packed


def build_regular(pet: str) -> None:
    raw_name, out_name, adult_json_path = CONFIG[pet]
    raw = ROOT / 'tools' / f'{pet}_baby' / 'raw' / raw_name
    if not raw.exists():
        print(f'{pet}: missing raw {raw}')
        return
    adult = json.loads(adult_json_path.read_text())
    cols, rows = adult['columns'], adult['rows']
    fw, fh = adult['frameWidth'], adult['frameHeight']
    sheet = load_sheet(raw, (cols * fw, rows * fh))
    if pet in ('moki', 'taro', 'patito'):
        sheet = pack_reviewed_cells(sheet, pet, adult)
    out_dir = ASSETS / pet / 'baby'
    out_dir.mkdir(parents=True, exist_ok=True)
    out_png = out_dir / out_name
    sheet.save(out_png, optimize=True)
    spec = dict(adult)
    spec['petId'] = pet
    spec['atlasPath'] = f'pets/{pet}/baby/{out_name}'
    out_json = out_dir / (Path(out_name).with_suffix('.json').name)
    out_json.write_text(json.dumps(spec, indent=2, ensure_ascii=False) + '\n')
    empty = {adult['frameCount']} if pet == 'ginger' else set()
    validate_cells(out_png, cols, rows, fw, fh, empty)
    print(f'{pet}: wrote {out_png.relative_to(ROOT)} and {out_json.relative_to(ROOT)}')

def build_diablillo() -> None:
    raw = ROOT / 'tools/diablillo_baby/raw/diablillo_frames.png'
    if not raw.exists():
        print(f'diablillo: missing raw {raw}')
        return
    cols, rows, cell = 5, 2, 384
    sheet = load_sheet(raw, (cols * cell, rows * cell))
    out_dir = ASSETS / 'diablillo' / 'baby'
    out_dir.mkdir(parents=True, exist_ok=True)
    out_png = out_dir / 'diablillo_frames.png'
    # Matte cleanup uses the original 384px coordinate system. Repartition only
    # after cleanup: both tips of the wings belong to 1, the flame belongs to 8.
    cuts = ((0, 368, 783, 1152, 1536, 1920), (0, 384, 768, 1136, 1536, 1920))
    pad = 16
    packed = cell + 2 * pad
    with tempfile.TemporaryDirectory() as scratch:
        source = Path(scratch) / out_png.name
        sheet.save(source)
        subprocess.run([sys.executable, str(ROOT / 'tools/clean_diablillo_baby.py'), source], check=True)
        args = ['magick', '-size', f'{cols*packed}x{rows*packed}', 'xc:none']
        for row, boundaries in enumerate(cuts):
            for col, (start, end) in enumerate(zip(boundaries, boundaries[1:])):
                # All original pivots receive the same translation, with no resampling.
                dx = col * packed + pad + start - col * cell
                dy = row * packed + pad
                args.extend(['(', source, '-crop', f'{end-start}x{cell}+{start}+{row*cell}',
                             '+repage', ')', '-geometry', f'+{dx}+{dy}', '-composite'])
        result = Path(scratch) / 'packed.png'
        subprocess.run([*args, '-strip', '-depth', '8', f'PNG32:{result}'], check=True)
        # Re-read the packed PNG. A changed input or a bad seam must fail the build
        # before the shipped atlas is replaced.
        import numpy as np
        original = np.asarray(Image.open(source))
        output = np.asarray(Image.open(result))
        for row, boundaries in enumerate(cuts):
            for col, (start, end) in enumerate(zip(boundaries, boundaries[1:])):
                frame = output[row*packed:(row+1)*packed, col*packed:(col+1)*packed]
                offset = pad + start - col * cell
                before = original[row*cell:(row+1)*cell, start:end]
                after = frame[pad:pad+cell, offset:offset+end-start]
                if not np.array_equal(before, after):
                    raise ValueError(f"Diablillo row {row} col {col}: pixels changed during packing")
                y, x = np.where(frame[:, :, 3] > 16)
                if not x.size or min(x.min(), y.min(), packed-1-x.max(), packed-1-y.max()) < 8:
                    raise ValueError(f"Diablillo row {row} col {col}: review source boundaries")
        out_png.write_bytes(result.read_bytes())
    cell = packed
    hints = json.loads((ASSETS / 'moki/moki_sheet_v1.json').read_text()).get('renderHints', {})
    clips = [
        {'id': 'idle', 'frames': [0, 1], 'loop': True, 'frameDurationMs': 500},
        {'id': 'walk', 'frames': [2, 3], 'loop': True, 'frameDurationMs': 180},
        {'id': 'turn', 'frames': [2, 3], 'loop': False, 'frameDurationMs': 160},
        {'id': 'play', 'frames': [4, 5], 'loop': True, 'frameDurationMs': 220},
        {'id': 'sleep', 'frames': [0], 'loop': False, 'frameDurationMs': 500},
        {'id': 'wake', 'frames': [0], 'loop': False, 'frameDurationMs': 300},
    ]
    spec = {
        'version': 2,
        'petId': 'diablillo',
        'atlasPath': 'pets/diablillo/baby/diablillo_frames.png',
        'frameWidth': cell, 'frameHeight': cell,
        'columns': cols, 'rows': rows, 'frameCount': 10,
        'pivot': {'x': cell // 2, 'y': cell // 2},
        'renderHints': hints,
        'clips': clips,
        'frames': [{'index': i, 'name': f'diablillo_{i}'} for i in range(10)],
    }
    out_json = out_dir / 'diablillo_frames.json'
    out_json.write_text(json.dumps(spec, indent=2, ensure_ascii=False) + '\n')
    validate_cells(out_png, cols, rows, cell, cell, set())
    print(f'diablillo: wrote {out_png.relative_to(ROOT)} and {out_json.relative_to(ROOT)}')

def main() -> None:
    pets = sys.argv[1:] or list(CONFIG) + ['diablillo']
    for pet in pets:
        if pet == 'diablillo':
            build_diablillo()
        else:
            build_regular(pet)

if __name__ == '__main__':
    main()
