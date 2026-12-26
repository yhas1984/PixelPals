"""Validate and compare the seven seeded launcher cases, retaining every visit."""
import csv
from pathlib import Path
import sys

from energy_report import metrics
from soak_report import require

CASES = [('EXPLORER', 'BABY'), ('EXPLORER', 'ADULT'), ('COQUETTE', 'BABY'),
         ('MESSENGER', 'BABY'), ('MESSENGER', 'ADULT'), ('AVIATOR', 'ADULT'),
         ('PRINCESS', 'BABY')]
ROUNDS = (1, 2, 3, 4)
KEYS = [(str(n), *case) for n in ROUNDS for case in (CASES if n % 2 else CASES[::-1])]


def rows(folder, name):
    with (folder / f'{name}.csv').open() as stream:
        return list(csv.DictReader(stream))


def key(row):
    return row['round'], row['look'], row['stage']


def read(folder):
    require('OK (1 test)' in (folder / 'test.log').read_text(), 'Incomplete run')
    trace = rows(folder, 'timing')
    paths = rows(folder, 'paths')
    memory = rows(folder, 'measurements')
    require(len({r['pid'] for r in trace + memory}) == 1, 'Process changed')
    require(list(map(key, trace)) == list(map(key, paths)) == KEYS, 'Visit order mismatch')
    expected = []
    for index, visit in enumerate(KEYS, start=1):
        expected.extend((*visit, 'desktop', str(n)) for n in range(1, 5))
        if index % len(CASES) == 0:
            expected.append((visit[0], 'ALL', 'BOTH', 'released', '0'))
    require([(*key(r), r['host'], r['sample']) for r in memory] == expected, 'Missing samples')
    for row in memory:
        if row['host'] == 'released':
            require(all(row[k] == '0' for k in ('old_home', 'old_desktop', 'previous_motion_kib')),
                    'Previous views or bitmaps still present at release')
    endpoints = [r for r in memory if r['sample'] == '4']
    for visit, path, end in zip(trace, paths, endpoints):
        require(int(path['seed']) == 41 + int(visit['round']), 'Wrong seed')
        require(visit['host'] == 'desktop' and visit['wall_ms'] == end['wall_ms'], 'Wrong surface or time')
        require(int(visit['wall_ms']) >= 5980 and int(visit['cpu_ms']) > 0, 'Invalid CPU window')
        require(0 < int(visit['main_us']) <= int(visit['cpu_ms']) * 1000 + 20000, 'Invalid main CPU time')
        gaps = [int(x) for x in visit['gaps_us'].split('|')]
        require(0 < len(gaps) == int(visit['draws']) - 1 and min(gaps) > 0, 'Invalid intervals')
        require(sum(gaps) <= (int(visit['wall_ms']) + 1) * 1000, 'Trace exceeds visit')
        require(int(visit['draws']) <= sum(int(path[c]) for c in ('active', 'ambient', 'idle')),
                'Incomplete path counters')
        visit.update(path, gaps=gaps)
    return trace


def compare(folder):
    versions = {name: read(folder / name) for name in ('before', 'intermediate', 'after')}
    for metric in ('changes', 'travel_px'):
        differences = [abs(int(original[metric]) - int(final[metric]))
                       for original, final in zip(versions['before'], versions['after'])]
        print(metric, 'exact matches', differences.count(0), 'maximum difference', max(differences))
    with (folder / 'summary.csv').open('w') as stream:
        out = csv.writer(stream, lineterminator='\n')
        out.writerow(['look', 'stage', 'version', 'visits', 'wall_ms', 'cpu_ms_s', 'main_ms_s', 'draws_s',
                      'gaps', 'p50_ms', 'p95_ms', 'p99_ms', 'over_50ms', 'over_110ms', 'max_ms',
                      'max_thermal', 'frame_changes', 'delta_cpu_pct', 'delta_draws_pct', 'lower_cpu_visits'])
        for case in CASES + [('ALL', 'BOTH')]:
            for name, run in versions.items():
                sample = [r for r in run if case[0] == 'ALL' or key(r)[1:] == case]
                values = metrics(sample)
                if name == 'before':
                    base = values
                    reference = sample
                lower = sum(int(r['cpu_ms']) * int(b['wall_ms']) < int(b['cpu_ms']) * int(r['wall_ms'])
                            for r, b in zip(sample, reference))
                change = [round(100 * (values[i] / base[i] - 1), 2) for i in (2, 4)]
                out.writerow([*case, name, *values, sum(int(r['changes']) for r in sample), *change, lower])
    print((folder / 'summary.csv').read_text())


if __name__ == '__main__':
    compare(Path(sys.argv[1]))
