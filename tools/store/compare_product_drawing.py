"""Check the pose/slot rotation before comparing Android UI thread command costs."""
import argparse
import csv
from pathlib import Path
from statistics import median
from instrumentation_result import check_run


MODES = ("off", "touch", "trail", "prism", "lanterns", "max")
LOOKS = ("EXPLORER", "COQUETTE", "ASTRAL")
AURAS = ("aura_lanterns", "aura_prism", "aura_hearts", "aura_leaves")


def rows(path):
    with path.open(encoding="utf-8") as src:
        return list(csv.DictReader(src))


def collect(folder, reference=None):
    expected = [(look, age, str(r), str(i), MODES[(r+i) % 6])
                for look in LOOKS for age in ("BABY", "ADULT")
                for r in range(6) for i in range(6)]
    samples = [(a, str(w), b, str(s)) for w in (160, 404) for a in AURAS
               for b in ("false", "true") for s in range(24)]
    paired = {m: {} for m in MODES}
    for session in ("1", "2", "3"):
        path = folder / session
        check_run(path / "log.txt", "stationaryCommandsBySlot")
        pixels = rows(path / "pixels.csv")
        if [(r["id"], r["size"], r["bubble"], r["step"]) for r in pixels] != samples:
            raise ValueError(f"{path}: incomplete or misordered artwork")
        if reference is None:
            reference = pixels
        if reference != pixels:
            raise ValueError(f"{path}: unexpected pixel differences")
        measurements = rows(path / "draw.csv")
        if [(r["look"], r["age"], r["round"], r["position"], r["mode"]) for r in measurements] != expected:
            raise ValueError(f"{path}: incomplete or unbalanced series")
        for r in measurements:
            if int(r["frames"]) != 120 or int(r["thread_ns"]) <= 0:
                raise ValueError(f"{path}: invalid CPU time or frame count")
            key = session, r["look"], r["age"], r["round"]
            paired[r["mode"]][key] = int(r["thread_ns"]) / 120_000
    return paired, reference


def windows(folder):
    """Report a separate process CPU score. Reject dropped or extra draws, not just missing rows."""
    for name in ("1", "2", "3"):
        path = folder / name
        entries = rows(path / "stationary.csv")
        check_run(path / "log.txt", "cycle")
        if len({r["pid"] for r in entries}) != 1:
            raise ValueError(f"{path}: incomplete run or process change")
        cases = [(look, age) for look in LOOKS for age in ("BABY", "ADULT")]
        if name == "2":
            cases.reverse()
        expected = [(look, age, str(pos + 1), MODES[(i+n) % 6])
                    for i, (look, age) in enumerate(cases)
                    for pos, n in enumerate((0, 1, 5, 2, 4, 3))]
        actual = [(r["look"], r["stage"], r["epoch"], r["mode"]) for r in entries]
        if expected != actual:
            raise ValueError(f"{path}: missing or misordered window")
        for r in entries:
            if (r["draws"] != r["requested"] or r["draws"] != "14" or r["round"] != "1" or
                    int(r["ms"]) < 1166 or int(r["cpu_ms"]) < 0):
                raise ValueError(f"{path}: incomplete exposure {r}")
        for mode in MODES:
            subset = [r for r in entries if r["mode"] == mode]
            cpu = sum(int(r["cpu_ms"]) for r in subset)
            elapsed = sum(int(r["ms"]) for r in subset)
            yield name, mode, elapsed, cpu, sum(int(r["draws"]) for r in subset)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("folders", type=Path, nargs="+")
    parser.add_argument("--windows", action="store_true", help="Overlay process CPU instead of UI commands")
    args = parser.parse_args()
    if args.windows:
        print("folder\tsession\tmode\tms\tcpu_ms\tdraws\tprocess_cpu_percent")
        for folder in args.folders:
            for n, mode, ms, cpu, draws in list(windows(folder)):
                print(folder.name, n, mode, ms, cpu, draws, round(100 * cpu / ms, 2), sep="\t")
        return
    reference = None
    print("build\tmode\tframes\tmedian_us\tpaired_delta_us\tsession_1_delta\tsession_2_delta\tsession_3_delta")
    for folder in args.folders:
        paired, reference = collect(folder, reference)
        for mode, data in paired.items():
            differences = {k: v - paired["off"][k] for k, v in data.items()}
            values = [median(data.values()), median(differences.values())]
            values.extend(median(v for k, v in differences.items() if k[0] == n) for n in ("1", "2", "3"))
            print(folder.name, mode, 120 * len(data), *(f"{v:.2f}" for v in values), sep="\t")


if __name__ == "__main__":
    main()
