"""Validate the visit sequence and compare the OnePlus controls on identical hosts."""
import csv
from itertools import product
from pathlib import Path
from statistics import median
import sys

root = Path(sys.argv[1]) if len(sys.argv) > 1 else Path('build/looks12/peak')
runs = sys.argv[2:] or ['base-home', 'prior-home', 'fixed-home']
fields = ['pss_kib', 'native_kib', 'graphics_kib', 'hidden_tools_kib', 'signals_kib', 'previous_motion_kib']


def measure(name):
    folder = root / name
    if 'OK (1 test)' not in (folder / 'test.log').read_text():
        raise ValueError(f'Incomplete run {name}')
    with (folder / 'memory.csv').open() as stream:
        rows = list(csv.DictReader(stream))
    looks = ['ASTRAL', 'COQUETTE']
    if '-forward' in name:
        looks.reverse()
    hosts = ['home'] if name.endswith('-home') else ['home', 'desktop']
    keys = list(product(looks, ['BABY', 'ADULT'], hosts))
    sequence = [(*key, n) for key in keys for n in '1234'] + [('ALL', 'BOTH', 'released', '0')]
    expected = [(n, *key) for n in '123' for key in sequence]
    actual = [tuple(row[k] for k in ('round', 'look', 'stage', 'host', 'sample')) for row in rows]
    if actual != expected or len({row['pid'] for row in rows}) != 1:
        raise ValueError(f'Unexpected coverage in {name}')
    for row in rows:
        if row['sample'] == '4' and (int(row['draws']) < 2 or int(row['wall_ms']) < 2980):
            raise ValueError(row)
        if row['host'] == 'released' and any(int(row[k]) for k in ('old_home', 'old_desktop', 'previous_motion_kib')):
            raise ValueError(f'Retained after cleanup {row}')
        if row['host'] != 'released' and name.startswith('fixed-'):
            if int(row['hidden_tools_kib']) or int(row['signals_kib']) != 663:
                raise ValueError(f'Unexpected tool or signal allocation {row}')
    for key in keys:
        samples = [r for r in rows if (r['look'], r['stage'], r['host']) == key]
        if len({r['bitmap_kib'] for r in samples}) != 1:
            raise ValueError(f'Motion bank size changed for {key}')
        yield [name, *key, median(int(r['pss_kib']) for r in samples),
               *(max(int(r[k]) for r in samples) for k in fields)]


writer = csv.writer(sys.stdout, lineterminator='\n')
writer.writerow(['run', 'look', 'stage', 'host', 'median_pss_kib', *(f'max_{k}' for k in fields)])
for run in runs:
    writer.writerows(measure(run))
