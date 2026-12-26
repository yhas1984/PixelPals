"""Compare equal-length samples from the last historical run and a full 4-round run."""
import csv
import sys
from itertools import product
from pathlib import Path
from statistics import median

from soak_report import HOSTS, LOOKS, STAGES, load, require


def active(rows, key):
    return [r for r in rows if (r['look'], r['stage'], r['host']) == key]


def stats(rows):
    return [median(r['pss_kib'] for r in rows), max(r['pss_kib'] for r in rows),
            max(r['graphics_kib'] for r in rows), rows[0]['bitmap_kib']]


def native_report(folder, reference, current):
    """Report allocated native heap separately from PSS and graphics."""
    def measure(rows):
        native = [r['native_kib'] for r in rows]
        old = [r['previous_motion_kib'] for r in rows]
        return [median(native), max(native), sum(value > 0 for value in old), max(old)]

    fields = ('median_native_kib', 'peak_native_kib', 'samples_with_previous_motion', 'peak_previous_motion_kib')
    with (folder / 'native.csv').open('w') as stream:
        writer = csv.writer(stream, lineterminator='\n')
        writer.writerow(['look', 'stage', 'host', 'samples',
                         *(f'{name}_{m}' for name in ('before', 'after') for m in fields)])
        for host in HOSTS:
            before, after = [[r for r in run if r['host'] == host] for run in (reference, current)]
            writer.writerow(['ALL', 'BOTH', host, len(after), *measure(before), *measure(after)])
        for key in product(LOOKS, STAGES, HOSTS):
            before, after = active(reference, key), active(current, key)
            writer.writerow([*key, len(after), *measure(before), *measure(after)])
    with (folder / 'checkpoints.csv').open('w') as stream:
        writer = csv.writer(stream, lineterminator='\n')
        fields = ('round', 'pss_kib', 'native_kib', 'graphics_kib', 'java_used_kib',
                  'old_home', 'old_desktop', 'previous_motion_kib')
        writer.writerow(['session', *fields])
        for name, run in [('before', reference), ('after', current)]:
            for r in run:
                if r['host'] == 'released':
                    writer.writerow([name, *(r[k] for k in fields)])


def compare(history, current, full=False, native=False):
    reference = load(history) if full else load(history, 'fourth')
    measured = load(current)
    rounds = max(r['round'] for r in reference)
    require(rounds == (4 if full else 3), 'Unexpected historical coverage')
    paired = [r for r in measured if r['round'] <= rounds]
    for r in measured:
        if r['host'] == 'released':
            require(not (r['old_home'] or r['old_desktop'] or r['previous_motion_kib']),
                    f"Retired objects remain after round {r['round']}")
        else:
            require(r['hidden_tools_kib'] == 0, 'Hidden panel loaded tools')
    metrics = ('median_pss', 'peak_pss', 'peak_graphics', 'motion')
    with (current / 'comparison.csv').open('w') as stream:
        writer = csv.writer(stream, lineterminator='\n')
        writer.writerow(['look', 'stage', 'host', *(f'{name}_{m}_kib' for name in ('before', 'after')
                                                     for m in metrics)])
        for key in product(LOOKS, STAGES, HOSTS):
            before, after = active(reference, key), active(paired, key)
            require(len(before) == len(after) == rounds * 4, key)
            require(before[0]['bitmap_kib'] == after[0]['bitmap_kib'], f'Motion size changed for {key}')
            writer.writerow([*key, *stats(before), *stats(after)])
    if native:
        native_report(current, reference, paired)
    for host in HOSTS:
        for name, run in [('before', reference), ('after', paired), ('full', measured)]:
            group = [r for r in run if r['host'] == host]
            print(name, host, len(group), 'median PSS, peak PSS, peak graphics (MiB)',
                  *(round(v / 1024, 2) for v in stats(group)[:3]))


if __name__ == '__main__':
    compare(Path(sys.argv[1]), Path(sys.argv[2]), '--full' in sys.argv[3:], '--native' in sys.argv[3:])
