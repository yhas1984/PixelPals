"""Derive the two shipped files without altering Taro's reviewed candidate."""
import json
from pathlib import Path
import shutil
import tempfile

from clean_pet_halo import clean_atlas


def runtime_assets(candidate: Path) -> tuple[bytes, dict]:
    spec = json.loads((candidate / 'taro_motion_v2.json').read_text(encoding='utf-8'))
    # Hold the last shell pose until wake instead of looping sleep entry.
    next(clip for clip in spec['clips'] if clip['id'] == 'sleep')['loop'] = False
    with tempfile.TemporaryDirectory() as folder:
        atlas = Path(folder) / 'taro_motion_v2.png'
        shutil.copyfile(candidate / atlas.name, atlas)
        atlas.with_suffix('.json').write_text(json.dumps(spec), encoding='utf-8')
        clean_atlas(atlas, 'taro')
        return atlas.read_bytes(), spec
