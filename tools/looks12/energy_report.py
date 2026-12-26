"""Compare active-window CPU time and root drawing intervals. No battery extrapolation."""
import csv
from itertools import product
from math import ceil
from pathlib import Path
import sys

from soak_report import LOOKS, STAGES, HOSTS, require


def read(folder, rounds):
    require('OK (1 test)' in (folder / 'test.log').read_text(), 'Incomplete instrumentation')
    with (folder / 'timing.csv').open() as stream:
        rows = list(csv.DictReader(stream))
    keys = ('round', 'look', 'stage', 'host')
    expected = list(product(map(str, range(1, rounds + 1)), LOOKS, STAGES, HOSTS))
    require([tuple(r[k] for k in keys) for r in rows] == expected, 'Unexpected visit order')
    with (folder / 'measurements.csv').open() as stream:
        samples = list(csv.DictReader(stream))
    expected_samples = []
    for key in expected:
        expected_samples.extend((*key, str(n)) for n in range(1, 5))
        if key[1:] == (LOOKS[-1], STAGES[-1], HOSTS[-1]):
            expected_samples.append((key[0], 'ALL', 'BOTH', 'released', '0'))
    require([tuple(r[k] for k in (*keys, 'sample')) for r in samples] == expected_samples,
            'Unexpected memory sample order')
    require(len({r['pid'] for r in rows + samples}) == 1, 'Process restarted')
    frames = [r for r in samples if r['sample'] == '4']
    require(len(frames) == len(rows), 'Missing visit')
    for visit, sample in zip(rows, frames):
        require(all(visit[k] == sample[k] for k in (*keys, 'wall_ms')), 'Mismatched timing')
        # A draw can occur during the IO dispatch between timing and memory snapshots.
        require(int(sample['draws']) >= int(visit['draws']), 'Draw counter went backwards')
        gaps = [int(x) for x in visit.pop('gaps_us').split('|')]
        require(0 < len(gaps) == int(visit['draws']) - 1 and min(gaps) > 0, 'Invalid draw trace')
        require(sum(gaps) <= (int(visit['wall_ms']) + 1) * 1000, 'Trace exceeds visit')
        require(int(visit['wall_ms']) >= 5980 and int(visit['cpu_ms']) > 0, 'Invalid CPU window')
        require(0 < int(visit['main_us']) <= int(visit['cpu_ms']) * 1000 + 20000, 'Invalid thread CPU')
        visit['gaps'] = gaps
    return rows


def metrics(rows):
    elapsed = sum(int(r['wall_ms']) for r in rows)
    gaps = sorted(x for r in rows for x in r['gaps'])
    def rate(key):
        return sum(int(r[key]) for r in rows) * 1000 / elapsed
    def percentile(q):
        return gaps[ceil(q * len(gaps)) - 1] / 1000
    return [len(rows), elapsed, round(rate('cpu_ms'), 2), round(rate('main_us') / 1000, 2),
            round(rate('draws'), 2), len(gaps), percentile(.50), percentile(.95), percentile(.99),
            sum(x > 50000 for x in gaps), sum(x > 110000 for x in gaps), max(gaps) / 1000,
            max(int(r['thermal']) for r in rows)]


def compare(folder):
    before = read(folder / 'before', 1)
    after = read(folder / 'after', 4)
    versions = [('before', before), ('after', after)]
    if (folder / 'intermediate').exists():
        versions.append(('intermediate', read(folder / 'intermediate', 4)))
    if (folder / 'control').exists():
        control = read(folder / 'control', 1)
        versions.extend([('control', control), ('baseline', before + control)])
    groups = [*versions, ('first', after[:len(before)])]
    header = ['visits', 'wall_ms', 'cpu_ms_s', 'main_ms_s', 'draws_s', 'gaps',
              'p50_ms', 'p95_ms', 'p99_ms', 'over_50ms', 'over_110ms', 'max_ms', 'max_thermal']
    with (folder / 'summary.csv').open('w') as stream:
        out = csv.writer(stream, lineterminator='\n')
        out.writerow(['version', 'round', 'host', *header])
        for version, rows in versions:
            rounds = list(dict.fromkeys(r['round'] for r in rows)) if version in ('after', 'intermediate') else []
            for n in rounds + ['all']:
                for host in HOSTS:
                    group = [r for r in rows if r['host'] == host and n in (r['round'], 'all')]
                    out.writerow([version, n, host, *metrics(group)])
    with (folder / 'by-look.csv').open('w') as stream:
        out = csv.writer(stream, lineterminator='\n')
        out.writerow(['look', 'stage', 'host', 'version', *header])
        for look, stage, host in product(LOOKS, STAGES, HOSTS):
            for name, run in groups:
                group = [r for r in run if (r['look'], r['stage'], r['host']) == (look, stage, host)]
                out.writerow([look, stage, host, name, *metrics(group)])
    with (folder / 'by-stage.csv').open('w') as stream:
        out = csv.writer(stream, lineterminator='\n')
        out.writerow(['stage', 'host', 'version', *header])
        for stage, host in product(STAGES, HOSTS):
            for name, run in groups:
                group = [r for r in run if (r['stage'], r['host']) == (stage, host)]
                out.writerow([stage, host, name, *metrics(group)])
    print((folder / 'summary.csv').read_text())


if __name__ == '__main__':
    compare(Path(sys.argv[1]))
