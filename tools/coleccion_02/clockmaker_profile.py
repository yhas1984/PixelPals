"""Summarize complete adult clockmaker sessions. Keep Android clocks independent."""

import csv
import gzip
import math
import sys
from pathlib import Path
from statistics import median


def read(path, tag):
    source = path / ("looks-" + tag + ".csv")
    with (
        source.open()
        if source.exists()
        else gzip.open(source.with_suffix(".csv.gz"), "rt")
    ) as file:
        return list(csv.DictReader(file))


def quant(data, p):
    return round(sorted(data)[math.ceil(len(data) * p / 100) - 1], 3)


def summarize(path):
    if "OK (1 test)" not in (path / "results.log").read_text():
        raise ValueError(f"Incomplete run {path}")
    datasets = {
        t: read(path, t) for t in ["power", "soak", "display", "render", "timing"]
    }
    yield from summarize_case(path, datasets, "CLOCKMAKER", "home")


def summarize_case(path, datasets, look, host):
    """One adult look and host. Only Activity windows expose FrameMetrics."""
    timings = datasets["timing"]
    if len(timings) < 3 or [int(row["round"]) for row in timings] != list(
        range(1, len(timings) + 1)
    ):
        raise ValueError("Missing visits")
    rounds = [r["round"] for r in timings]
    pid = timings[0]["pid"]
    for tag, data in datasets.items():
        for row in data:
            if row["round"] not in rounds:
                raise ValueError("Unexpected visit")
            if row["pid"] != pid:
                raise ValueError("Process change")
            if tag == "soak" and row["look"] == "ALL":
                continue
            if (row["look"], row["stage"], row["host"]) != (look, "ADULT", host):
                raise ValueError("Wrong scene")
    for visit in rounds + ["all"]:

        def select(tag):
            return [
                r
                for r in datasets[tag]
                if r["host"] == host and (visit == "all" or r["round"] == visit)
            ]

        package, window, draws, memory, power = map(
            select, ("display", "render", "timing", "soak", "power")
        )
        if not (
            len(memory) == 4 * len(draws)
            and len(draws) == len(power)
            and (len(window) > 80 if host == "home" else not window)
            and len(package) > 80
        ):
            raise ValueError("Incomplete samples")
        if visit != "all" and [r["sample"] for r in memory] != ["1", "2", "3", "4"]:
            raise ValueError("Missing or unordered samples")
        if any(int(r["wall_ms"]) < 9000 for r in draws):
            raise ValueError("Too short")
        unique = {}
        for r in package:
            key = r["round"], r["vsync"]
            if unique.setdefault(key, r) != r:
                raise ValueError("Conflicting frame")
        frames = list(unique.values())
        if any(int(r["actual_ns"]) <= 0 or int(r["budget_ns"]) <= 0 for r in frames):
            raise ValueError("Invalid surface timings")
        # Android can report both original and revised deadlines for one frame.
        # Compare work durations only once, joined on the real surface timeline.
        matched = {}
        for row in window:
            key = row["round"], row["vsync"]
            if key not in unique:
                continue
            old = matched.setdefault(key, row)
            if any(row[k] != old[k] for k in row if k not in ("budget_ns", "lost")):
                raise ValueError(f"Inconsistent phase durations for {key}")
        window = list(matched.values())
        if host == "home" and len(window) < len(frames) * 0.95:
            raise ValueError("Insufficient window coverage")
        stats = dict(
            version=path.name,
            visit=visit,
            frames=len(frames),
            render=len(window),
            lost=max((int(r["lost"]) for r in window), default=None),
        )
        stats["app_pct"] = round(
            sum(bool(int(r["mask"]) & 2) for r in frames) * 100 / len(frames), 2
        )
        stats["pss_mib"] = round(max(int(r["pss_kib"]) for r in memory) / 1024, 2)
        ms = sum(int(r["wall_ms"]) for r in draws)
        stats["cpu_pct"] = round(100 * sum(int(r["cpu_ms"]) for r in draws) / ms, 2)
        stats["draws_s"] = round(1000 * sum(int(r["draws"]) for r in draws) / ms, 2)
        stats["temp_c"] = max(int(r["temp_deci_c"]) for r in power) / 10
        gaps = [int(x) / 1000 for r in draws for x in r["gaps_us"].split("|")]
        stats["gap_max_ms"] = max(gaps)
        stats["gap_p95_ms"] = quant(gaps, 95)
        stats["pss_med_mib"] = round(
            median(int(r["pss_kib"]) for r in memory) / 1024, 2
        )
        stats["thermal"] = max(int(r["thermal"]) for r in draws)
        stats["frames_gt_16_67_pct"] = round(
            sum(int(r["actual_ns"]) > 16_666_667 for r in frames) * 100 / len(frames), 2
        )
        stats["frames_gt_33_33"] = sum(int(r["actual_ns"]) > 33_333_333 for r in frames)
        stats["main_pct"] = round(sum(int(r["main_us"]) for r in draws) / (10 * ms), 2)
        for part in (
            "actual",
            "budget",
            "wait",
            "animation",
            "layout",
            "draw",
            "sync",
            "issue",
            "swap",
            "gpu",
            "total",
        ):
            seq = frames if part in ("actual", "budget") else window
            data = [
                int(r[part + "_ns"]) / 1e6
                for r in seq
                if int(r[part + "_ns"]) >= (1 if part in ("budget", "actual") else 0)
            ]
            for p in (50, 95, 99):
                stats[f"{part}_p{p}"] = quant(data, p) if data else None
        yield stats


if __name__ == "__main__":
    if len(sys.argv) < 2:
        raise SystemExit(
            "Pass one or more result directories from LooksSoakTest -e focus clockmaker."
        )
    records = [r for path in sys.argv[1:] for r in summarize(Path(path))]
    output = csv.DictWriter(
        sys.stdout, fieldnames=records[0].keys(), lineterminator="\n"
    )
    output.writeheader()
    output.writerows(records)
