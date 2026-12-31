"""Audit per-product controls. Command CPU, rendered frames and visual evidence are distinct."""
import argparse
import csv
from collections import Counter, defaultdict
from itertools import product
from pathlib import Path
from math import ceil
from statistics import median

from instrumentation_result import check_run
from verify_new_products import PETS, image, require

MODES = "off touch_bloom touch_ripple trail_honey trail_comet aura_lanterns aura_prism max".split()
PASSES = {"forward": 0, "reverse": 3, "rotate": 5}
HOSTS = ("Home", "Desktop")
KEYS = ("pet", "stage", "look", "surface")
VARIANTS = list(product(PETS, ("BABY", "ADULT"), ("false", "true"), HOSTS))


def read(path, separator=","):
    with path.open(encoding="utf-8") as src:
        return list(csv.DictReader(src, delimiter=separator))


def check_scale(root, folders):
    """Do not mix the historical 288 px reference with the phone's dp-based measurements."""
    files = [root / folder / "scale.tsv" for folder in folders]
    if not any(path.exists() for path in files):
        return
    require(all(path.is_file() for path in files), "Missing display calibration")
    tables = [read(path, "\t") for path in files]
    require(len(tables[0]) == 1 and all(t == tables[0] for t in tables), "Mixed display calibrations")
    scale = tables[0][0]
    require(scale["deviceScale"] in ("true", "false") and int(scale["densityDpi"]) > 0, scale)
    expected = int(scale["densityDpi"]) * 80 // 160 if scale["deviceScale"] == "true" else 288
    require(int(scale["spritePx"]) == expected, scale)


def report_cpu(root):
    pairs = {}
    check_scale(root, ("cost", "cost2", "cost3"))
    for folder in ("cost", "cost2", "cost3"):
        path = root / folder
        check_run(path / "log.txt", "clothingStageAndSurfaceMatrix")
        draws = read(path / "matrix.tsv", "\t")
        missing = set(product(VARIANTS, "012", MODES))
        order = Counter()
        for row in draws:
            variant = tuple(row[k] for k in KEYS)
            key = variant, row["round"], row["mode"]
            require(key in missing and row["frames"] == "48" and int(row["threadNs"]) > 0, row)
            missing.remove(key)
            order[row["surface"], row["mode"], row["slot"]] += 1
            pairs[folder, variant, row["round"], row["mode"]] = int(row["threadNs"]) / 48_000
        require(not missing and len(order) == 128 and set(order.values()) == {18}, folder)
    print("surface\tmode\tframes\tmedian_us\tpaired_diff_us\tsession1_us\tsession2_us\tsession3_us")
    for host, mode in product(HOSTS, MODES):
        observed = {k: v for k, v in pairs.items() if k[1][-1] == host and k[-1] == mode}
        deltas = {k: v - pairs[(*k[:-1], "off")] for k, v in observed.items()}
        scores = [median(observed.values()), median(deltas.values())]
        scores.extend(median(v for k, v in deltas.items() if k[0] == name) for name in ("cost", "cost2", "cost3"))
        print(host, mode, 48 * len(observed), *(f"{v:.2f}" for v in scores), sep="\t")


def report_bounds(root, strict=False):
    check_scale(root, ("contour", "trails"))
    for directory in ("contour", "trails"):
        check_run(root / directory / "log.txt", "clothingStageAndSurfaceMatrix")
        margins = read(root / directory / "margins.tsv", "\t")
        missing = set(product(VARIANTS, MODES[1:-1]))
        for row in margins:
            key = tuple(row[k] for k in KEYS), row["item"]
            require(key in missing and int(row["marginPx"]) >= 0 and int(row["changedPixels"]) >= 10, row)
            require(all(0 <= int(row[k]) <= int(row["changedPixels"]) for k in ("clearDark", "clearLight")), row)
            missing.remove(key)
        require(not missing, directory)
    rows = read(root / "trails/trails.tsv", "\t")
    missing = set(product([v for v in VARIANTS if v[-1] == "Desktop"], MODES[3:5], ("-1", "1"), ("6", "10", "12")))
    for r in rows:
        key = tuple(r[k] for k in KEYS), r["id"], r["direction"], r["stepPercent"]
        require(key in missing and int(r["inside"]) > 0 and int(r["outside"]) >= 0, r)
        require((int(r["outside"]) > 0) == (int(r["maxOffset"]) > 0), r)
        if strict:
            require(int(r["outside"]) == 0, f"Trail clipped: {r}")
        missing.remove(key)
    require(not missing, "Incomplete trail samples")
    print("mode\tstage\tstepPercent\tcases\tclipped\tmaxOffset\tpets")
    for mode, stage, step in product(MODES[3:5], ("BABY", "ADULT"), ("6", "10", "12")):
        subset = [r for r in rows if (r["id"], r["stage"], r["stepPercent"]) == (mode, stage, step)]
        cut = [r for r in subset if int(r["outside"])]
        print(mode, stage, step, len(subset), len(cut), max(int(r["maxOffset"]) for r in subset),
              ",".join(sorted({r["pet"] for r in cut})) or "-", sep="\t")


def variants(path, rooms_only=False):
    missing = {v for v in VARIANTS if not rooms_only or v[-1] == "Home"}
    indices = set()
    for marker in sorted(path.glob("*.ok")):
        index, pet, stage, look = marker.stem.split("-")
        require(index not in indices and marker.read_text() == ("home" if rooms_only else "home,desktop"), marker)
        indices.add(index)
        require(look in ("look", "base") and stage in ("baby", "adult"), marker)
        for surface in HOSTS[:1] if rooms_only else HOSTS:
            variant = pet, stage.upper(), str(look == "look").lower(), surface
            require(variant in missing, marker)
            missing.remove(variant)
            yield variant, path / (marker.stem + "-" + surface.lower())
    require(not missing and indices == {f"{i:02}" for i in range(48)}, f"Missing windows: {len(missing)}")


def report_art(path, rooms_only=False):
    values = defaultdict(list)
    for variant, prefix in variants(path, rooms_only):
        size = (1380, 600) if variant[-1] == "Home" else (1056, 704)
        image(prefix.with_suffix(".png"), *size)
        rows = read(prefix.with_suffix(".csv"))
        require([r["id"] for r in rows] == MODES[1:-1], prefix)
        for r in rows:
            require(r["committed"] == "true" and int(r["delta"]) >= 10 and 1 <= int(r["attempt"]) <= 7, (prefix, r))
            values[variant[-1], r["id"]].append((int(r["delta"]), int(r["attempt"])))
    print("surface\tmode\tvisits\tmin_changed_pixels\tretried")
    for (host, mode), samples in values.items():
        print(host, mode, len(samples), min(v for v, _ in samples), sum(n > 1 for _, n in samples), sep="\t")


def timed_window(prefix):
    timestamps = {}
    for entry in read(prefix.with_name(prefix.name + "-frames.csv")):
        t, completed, due = (int(entry[k]) for k in ("intended", "completed", "deadline"))
        if completed > t and completed < (1 << 63) - 1:
            timestamps[t] = max((completed, due), timestamps.get(t, (0, 0)))
    rows = read(prefix.with_suffix(".csv"))
    require(Counter(r["id"] for r in rows) == Counter(MODES) and len({r["pid"] for r in rows}) == 1, prefix)
    if prefix.parent.name in PASSES:
        offset = int(prefix.name.split("-")[0]) + PASSES[prefix.parent.name]
        require([r["id"] for r in rows] == [MODES[(n + offset) % 8] for n in (0, 1, 7, 2, 6, 3, 5, 4)], prefix)
    previous_end = 0
    for row in rows:
        t0, t1 = int(row["startNs"]), int(row["endNs"])
        require(t0 >= previous_end and (t1 - t0) // 1_000_000 == int(row["ms"]) >= 470, (prefix, row))
        require(0 <= int(row["thermal"]) < 3 and int(row["pid"]) > 0, (prefix, row))
        previous_end = t1
        require(all(int(row[k]) >= 0 for k in ("draws", "graphicsKb", "cpuMs", "nativeKb", "pssKb")), row)
        require(row["active"] in ("true", "false"), row)
        frames = [(t, completed, due) for t, (completed, due) in timestamps.items() if t0 <= t < t1]
        yield row, frames


def report_times(root, rooms_only=False, passes=PASSES):
    results = defaultdict(list)
    for pass_name in passes:
        for variant, prefix in variants(root / pass_name, rooms_only):
            for row, frames in timed_window(prefix):
                results[variant[-1], row["id"]].append((row, frames))
    print("surface\tmode\tvisits\tinactive\tdraws\tframes\tp95ms\twithDeadline\tlatePct\tcpuPct\tpssMiB\tnativeMiB\tgraphicsMiB")
    for surface, mode in product(HOSTS[:1] if rooms_only else HOSTS, MODES):
        pairs = results[surface, mode]
        valid = [(r, f) for r, f in pairs if r["active"] == "true"]
        require(valid, f"No active samples for {surface} {mode}")
        timings = [frame for _, frames in valid for frame in frames]
        elapsed = sorted((end - begin) / 1e6 for begin, end, _ in timings)
        deadlines = [done > due for start, done, due in timings if start < due < start + 500_000_000]
        total = lambda k: sum(int(r[k]) for r, _ in valid)
        print(surface, mode, len(pairs), len(pairs)-len(valid), total("draws"), len(elapsed),
              round(elapsed[ceil(len(elapsed)*.95)-1], 2) if elapsed else "NA", len(deadlines),
              round(100 * sum(deadlines)/len(deadlines), 2) if deadlines else "NA",
              round(100 * total("cpuMs") / total("ms"), 2),
              *(round(median(int(r[k]) for r, _ in valid) / 1024, 2)
                for k in ("pssKb", "nativeKb", "graphicsKb")), sep="\t")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("folder", type=Path)
    parser.add_argument("--rooms-only", action="store_true", help="Require only real activity windows")
    parser.add_argument("--strict", action="store_true", help="Fail if any painted trail pixels leave the view")
    parser.add_argument("--session", choices=PASSES, action="append", help="Inspect specified complete passes only")
    mode = parser.add_mutually_exclusive_group()
    mode.add_argument("--art", action="store_true", help="Check all pairs of attached windows")
    mode.add_argument("--bounds", action="store_true", help="Validate the test buffers with extra margins")
    mode.add_argument("--timed", action="store_true", help="Summarize three runs without screenshots")
    args = parser.parse_args()
    if args.strict and not args.bounds:
        parser.error("--strict requires --bounds")
    if args.session and not args.timed:
        parser.error("--session requires --timed")
    if args.session and len(args.session) != len(set(args.session)):
        parser.error("Cannot count a timing pass twice")
    if args.art:
        report_art(args.folder, args.rooms_only)
    elif args.timed:
        report_times(args.folder, args.rooms_only, args.session or PASSES)
    elif args.bounds:
        report_bounds(args.folder, args.strict)
    else:
        report_cpu(args.folder)
