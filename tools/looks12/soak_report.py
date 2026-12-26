"""Validate the full 4-round device run and summarize like-for-like measurements."""
import csv
import sys
from itertools import product
from pathlib import Path
from statistics import median

LOOKS = ("EXPLORER", "COQUETTE", "ASTRAL", "NINJA", "GARDENER", "SAILOR",
         "ILLUSIONIST", "MESSENGER", "PIRATE", "AVIATOR", "PRINCESS", "SEAMSTRESS")
HOSTS = ("home", "desktop")
STAGES = ("BABY", "ADULT")
ROUNDS = range(1, 5)
MEASURES = ("pss_kib", "native_kib", "graphics_kib", "java_used_kib")


def require(ok, message):
    if not ok:
        raise ValueError(message)


def parse(row):
    return {key: value if key in ("host", "look", "stage") else int(value)
            for key, value in row.items()}


def load(folder, interrupted=None):
    log = (folder / (f"{interrupted}.log" if interrupted else "test.log")).read_text()
    if interrupted:
        require("FAILURES!!!" in log and "checkLauncher" in log, "Expected foreground interruption")
    else:
        require("OK (1 test)" in log, "Instrumented test failed")
    with (folder / (f"{interrupted}.csv" if interrupted else "measurements.csv")).open() as stream:
        rows = [parse(row) for row in csv.DictReader(stream)]
    require(len({row["pid"] for row in rows}) == 1, "Process changed")
    if interrupted:
        end = max((i + 1 for i, row in enumerate(rows) if row["host"] == "released"), default=0)
        require(0 < end < 772 and end % 193 == 0, "Invalid checkpoint")
        rows = rows[:end]
    else:
        require(len(rows) == 772, f"Unexpected row count {len(rows)}")
    expected = []
    for number in ROUNDS:
        expected.extend(product([number], LOOKS, STAGES, HOSTS, range(1, 5)))
        expected.append((number, "ALL", "BOTH", "released", 0))
    last = 0
    sizes = {}
    for row, key in zip(rows, expected):
        number, look, stage, host, sample = key
        require(tuple(row[k] for k in ("round", "look", "stage", "host", "sample")) == key, key)
        require(row["elapsed_ms"] > last and row["pss_kib"] > 0, key)
        last = row["elapsed_ms"]
        if host == "released":
            continue
        interval = 4000 if interrupted == "second" else 1500
        require(row["wall_ms"] >= sample * interval - 20, key)
        require(row["bitmap_kib"] > 0, key)
        size = sizes.setdefault((look, stage, host), row["bitmap_kib"])
        require(row["bitmap_kib"] == size, f"Motion size changed at {key}")
        if sample == 4:
            require(row["draws"] > 1, key)
    return rows


def summarize(folder, rows):
    def group(host, number):
        return [r for r in rows if r["host"] == host and r["round"] == number]

    with (folder / "summary.csv").open("w") as stream:
        writer = csv.writer(stream, lineterminator="\n")
        writer.writerow(["round", "host", "samples", "end_ms", "median_pss_kib", "max_pss_kib",
                         "median_native_kib", "median_graphics_kib", "median_java_used_kib",
                         "max_graphics_kib", "old_home_at_end", "old_desktop_at_end"])
        for number, host in product(ROUNDS, HOSTS + ("released",)):
            subset = group(host, number)
            last = subset[-1]
            writer.writerow([number, host, len(subset), last["elapsed_ms"],
                             median(r["pss_kib"] for r in subset), max(r["pss_kib"] for r in subset),
                             *(median(r[k] for r in subset) for k in MEASURES[1:]),
                             max(r["graphics_kib"] for r in subset), last["old_home"], last["old_desktop"]])
    with (folder / "paired.csv").open("w") as stream:
        writer = csv.writer(stream, lineterminator="\n")
        writer.writerow(["look", "stage", "host", "bitmap_kib", "min_draws_per_visit",
                         *(f"median_pss_kib_{n}" for n in ROUNDS), "delta_4_minus_2_kib", "peak_pss_kib"])
        for look, stage, host in product(LOOKS, STAGES, HOSTS):
            subset = [r for r in rows if (r["look"], r["stage"], r["host"]) == (look, stage, host)]
            values = [median(r["pss_kib"] for r in subset if r["round"] == n) for n in ROUNDS]
            draws = min(r["draws"] for r in subset if r["sample"] == 4)
            writer.writerow([look, stage, host, subset[0]["bitmap_kib"], draws, *values,
                             values[-1] - values[1], max(r["pss_kib"] for r in subset)])
    print((folder / "summary.csv").read_text())


def checkpoints(folder):
    """Keep process boundaries. Never promote an interrupted test to a pass."""
    sessions = {name: load(folder, name) for name in ("second", "third", "fourth")}
    sizes = {}
    with (folder / "checkpoints.csv").open("w") as stream:
        writer = csv.writer(stream, lineterminator="\n")
        writer.writerow(["session", "pid", "round", "elapsed_ms", "home_median_pss_kib",
                         "desktop_median_pss_kib", "released_pss_kib", "released_native_kib",
                         "released_graphics_kib", "released_java_used_kib", "old_home", "old_desktop"])
        for name, rows in sessions.items():
            for end in rows[192::193]:
                values = [median(r["pss_kib"] for r in rows if r["round"] == end["round"] and r["host"] == h)
                          for h in HOSTS]
                writer.writerow([name, end["pid"], end["round"], end["elapsed_ms"], *values,
                                 *(end[k] for k in MEASURES), end["old_home"], end["old_desktop"]])
    with (folder / "by-look.csv").open("w") as stream:
        writer = csv.writer(stream, lineterminator="\n")
        writer.writerow(["look", "stage", "host", "visits", "bitmap_kib", "min_draws",
                         "median_pss_kib", "max_pss_kib", "max_graphics_kib"])
        for key in product(LOOKS, STAGES, HOSTS):
            part = [r for rows in sessions.values() for r in rows
                    if (r["look"], r["stage"], r["host"]) == key]
            sizes[key] = {r["bitmap_kib"] for r in part}
            require(len(sizes[key]) == 1, f"Motion size differs between sessions for {key}")
            writer.writerow([*key, len(part) // 4, part[0]["bitmap_kib"],
                             min(r["draws"] for r in part if r["sample"] == 4),
                             median(r["pss_kib"] for r in part), max(r["pss_kib"] for r in part),
                             max(r["graphics_kib"] for r in part)])
    print("Interrupted tests. Complete rounds only.")
    print((folder / "checkpoints.csv").read_text())


if __name__ == "__main__":
    path = Path(sys.argv[1])
    if sys.argv[2:] == ["--interrupted"]:
        checkpoints(path)
    else:
        summarize(path, load(path))
