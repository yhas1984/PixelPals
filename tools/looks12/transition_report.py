"""Verify the paired Patito and Bloop runs in either direction and print comparable measurements in MiB."""
import csv
from pathlib import Path
from statistics import median
import sys


def read_run(folder, reverse=False):
    if 'OK (1 test)' not in (folder / 'test.log').read_text():
        raise ValueError(f'Incomplete run {folder}')
    with (folder / 'memory.csv').open() as stream:
        rows = list(csv.DictReader(stream))
    keys = ('round', 'pair', 'look', 'stage', 'host', 'sample')
    visits = [('SAILOR', 'ADULT'), ('ILLUSIONIST', 'BABY')]
    if reverse:
        visits.reverse()
    expected = []
    for n in range(1, 4):
        for pair in range(n * 3 - 2, n * 3 + 1):
            for look, stage in visits:
                for host in ('home', 'desktop'):
                    expected.extend((str(n), str(pair), look, stage, host, s) for s in '1234')
        expected.append((str(n), str(n * 3), 'ALL', 'BOTH', 'released', '0'))
    if [tuple(row[k] for k in keys) for row in rows] != expected or len({r['pid'] for r in rows}) != 1:
        raise ValueError(f'Incorrect sequence or process restart in {folder}')
    for row in rows:
        if row['host'] == 'released':
            if any(int(row[k]) for k in ('old_home', 'old_desktop', 'previous_motion_kib', 'previous_room_kib')):
                raise ValueError(f'Unreleased images or views after collection {row}')
            continue
        if row['sample'] == '4' and (int(row['draws']) < 2 or int(row['wall_ms']) < 3950):
            raise ValueError(f'Insufficient drawing time {row}')
        if int(row['bitmap_kib']) != {'ILLUSIONIST': 1452, 'SAILOR': 3136}[row['look']]:
            raise ValueError(f'Unexpected motion size {row}')
        if folder.name == 'reverse-final' and (int(row['previous_motion_kib']) or int(row['previous_room_kib'])):
            raise ValueError(f'Retired room or motion still present {row}')
        if folder.name == 'duck-final':
            if int(row['previous_room_kib']) or (row['look'] == 'ILLUSIONIST' and int(row['previous_motion_kib'])):
                raise ValueError(f'Retired room or Patito motion still present {row}')
    return rows


def summary(root, reverse=False):
    writer = csv.writer(sys.stdout, lineterminator='\n')
    writer.writerow(['run', 'look', 'host', 'samples', 'pss_median_mib', 'pss_peak_mib',
                     'native_median_mib', 'native_peak_mib', 'graphics_peak_mib',
                     'samples_with_previous_motion', 'samples_with_retired_room'])
    runs = ('reverse-before', 'reverse-final') if reverse else ('duck-before', 'duck-after', 'duck-final')
    for run in runs:
        rows = read_run(root / run, reverse)
        for look in ('SAILOR', 'ILLUSIONIST'):
            for host in ('home', 'desktop'):
                samples = [r for r in rows if r['look'] == look and r['host'] == host]
                metrics = [(median, 'pss'), (max, 'pss'), (median, 'native'), (max, 'native'), (max, 'graphics')]
                values = [f"{stat(int(r[k + '_kib']) for r in samples) / 1024:.2f}" for stat, k in metrics]
                counts = [sum(int(r[k]) > 0 for r in samples) for k in ('previous_motion_kib', 'previous_room_kib')]
                writer.writerow([run, look, host, len(samples), *values, *counts])


if __name__ == '__main__':
    summary(Path(sys.argv[1]) if len(sys.argv) > 1 else Path('build/looks12/peak'), '--reverse' in sys.argv[2:])
