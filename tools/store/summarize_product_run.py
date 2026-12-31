"""Summarize paired LooksSoakTest folders. Draw intervals are not presentation times."""
import argparse
import csv
import re
from math import ceil
from pathlib import Path
from statistics import median
from instrumentation_result import check_run

LOOKS = ("EXPLORER COQUETTE ASTRAL NINJA GARDENER SAILOR ILLUSIONIST "
         "MESSENGER PIRATE AVIATOR PRINCESS SEAMSTRESS").split()


def load(path):
    with path.open(encoding="utf-8") as file:
        return list(csv.DictReader(file))


def validate(folder, rows, times, roster):
    def require(ok, message):
        if not ok:
            raise ValueError(f"{folder.name}: {message}")

    require(len({r["pid"] for r in rows + times}) == 1, "process changed or no samples")
    key = lambda row: tuple(row[k] for k in ("round", "look", "stage", "host"))
    visits = [key(t) for t in times]
    samples = [(key(r), r["sample"]) for r in rows if r["host"] != "released"]
    require(visits and samples == [(visit, str(i)) for visit in visits for i in range(1, 5)],
            "expected four consecutive memory samples per timed window")
    releases = [r for r in rows if r["host"] == "released"]
    rounds = list(dict.fromkeys(r["round"] for r in times))
    require(rounds == [r["round"] for r in releases], "missing release measurement")
    if roster:
        require(rounds == list("1234"), "the roster requires four complete rounds")
        variants = [(look, age) for look in LOOKS for age in ("BABY", "ADULT")]
        if "-reverse-" in folder.name:
            variants.reverse()
        require(visits == [(n, look, age, host) for n in rounds for look, age in variants
                           for host in ("home", "desktop")], "incomplete or misordered roster")
        require(all(int(r[k]) == 0 for r in releases for k in ("old_home", "old_desktop")),
                "previous views survived a release checkpoint")
    return releases


def epochs_report(folder, rows, times):
    """Keep autonomous activity separate from the cost of explicitly requesting reactions."""
    data = load(folder / "epochs.csv")
    expected = [(look, age, host, str(i)) for look in LOOKS for age in ("BABY", "ADULT")
                for host in ("home", "desktop") for i in range(1, 5)]
    if [(r["look"], r["stage"], r["host"], r["sample"]) for r in data] != expected:
        raise ValueError(f"{folder.name}: incomplete endurance session")
    if len({r["pid"] for r in rows + data + times}) != 1 or len(times) != 48:
        raise ValueError(f"{folder.name}: another process or wrong number of visits")
    active = folder.name.startswith("active-")
    for i, record in enumerate(data):
        baseline = (i % 4 in (0, 3)) != (i // 8 % 2 == 1)
        expected_mode = "active" if active else ("off" if baseline else "max")
        if (record["mode"] != expected_mode or int(record["ms"]) < 9375 or
                (int(record["requests"]) > 0) != active):
            raise ValueError(f"{folder.name}: invalid exposure at line {i+2}")
    samples = [r for r in rows if r["host"] != "released"]
    for sample, record in zip(samples, data):
        if any(sample[key] != record[key] for key in ("round", "look", "stage", "host", "sample")):
            raise ValueError(f"{folder.name}: memory and exposure windows do not match")
        for field in ("pss_kib", "native_kib", "graphics_kib"):
            record[field] = sample[field]
    print("session", "host", "mode", "seconds", "cpu_pct", "draws_per_s", "requests",
          "PSS_MiB", "native_MiB", "graphics_MiB", "cpu_ms_per_draw", sep="\t")
    for host in ("home", "desktop"):
        for mode in (["active"] if active else ["off", "max"]):
            subset = [r for r in data if r["host"] == host and r["mode"] == mode]
            ms = sum(int(r["ms"]) for r in subset)
            cpu = sum(int(r["cpu_ms"]) for r in subset)
            draws = sum(int(r["draws"]) for r in subset)
            requests = sum(int(r["requests"]) for r in subset)
            memory = [round(median(int(s[k]) for s in subset) / 1024, 2)
                      for k in ("pss_kib", "native_kib", "graphics_kib")]
            print(folder.name, host, mode, ms / 1000, round(100 * cpu / ms, 2),
                  round(draws * 1000 / ms, 2), requests, *memory,
                  round(cpu / draws, 2) if draws else "-", sep="\t")


def fixed_report(folder):
    data = load(folder / "stationary.csv")
    variants = [LOOKS[i] for i in [0, 1, 2, 6, 7, 11]]
    expected = [(look, age, str(index)) for look in variants for age in ("BABY", "ADULT")
                for index in range(1, 5)]
    if (len({r["pid"] for r in data}) != 1 or
            [(r["look"], r["stage"], r["epoch"]) for r in data] != expected):
        raise ValueError(f"{folder.name}: incomplete stationary sequence")
    for start in range(0, len(data), 4):
        epoch = data[start:start + 4]
        if [r["mode"] for r in epoch] not in [["off", "max", "max", "off"], ["max", "off", "off", "max"]]:
            raise ValueError(f"{folder.name}: unpaired exposures")
        if any(int(r["requested"]) != 14 or int(r["ms"]) < 1166 or int(r["draws"]) <= 0 for r in epoch):
            raise ValueError(f"{folder.name}: incomplete frame window")
    print("session", "mode", "seconds", "cpu_pct", "draws", "requested", sep="\t")
    for mode in ("off", "max"):
        subset = [r for r in data if r["mode"] == mode]
        ms, cpu, draws, requests = (sum(int(r[key]) for r in subset)
                                    for key in ("ms", "cpu_ms", "draws", "requested"))
        print(folder.name, mode, ms / 1000, round(100 * cpu / ms, 2), draws, requests, sep="\t")


def hwui_report(folder, pid):
    raw = (folder / "hwui.txt").read_text()
    if f"pid {pid} [" not in raw:
        raise ValueError(f"{folder.name}: Android counters from a different process")
    def count(label):
        match = re.search(rf"^{label}: (\d+)", raw, re.MULTILINE)
        if not match:
            raise ValueError(f"{folder.name}: missing {label}")
        return int(match[1])
    frames = count("Total frames rendered")
    missed = count("Janky frames")
    if not 0 <= missed <= frames or not frames:
        raise ValueError(f"{folder.name}: inconsistent frame counters")
    print(folder.name, "HWUI", frames, missed, round(100 * missed / frames, 2),
          count("95th percentile"), sep="\t")


def report(folder, roster=False):
    check_run(folder / "result.log", "cycle")
    if folder.name == "stationary" and not roster:
        return fixed_report(folder)
    rows = load(folder / "soak.csv")
    times = load(folder / "timing.csv")
    releases = validate(folder, rows, times, roster)
    for host in ("home", "desktop"):
        samples = [r for r in rows if r["host"] == host and r["sample"] == "4"]
        records = [r for r in times if r["host"] == host]
        if not records:
            continue
        gaps = sorted(int(g) / 1000 for r in records for g in r["gaps_us"].split("|") if g)
        fields = ["pss_kib", "native_kib", "graphics_kib"]
        memory = [round(median(int(s[k]) for s in samples) / 1024, 2) for k in fields]
        cpu = sum(int(t["cpu_ms"]) for t in records) / sum(int(t["wall_ms"]) for t in records)
        print(folder.name, host, len(samples), *memory, round(cpu * 100, 1),
              round(gaps[ceil(.95 * len(gaps)) - 1], 2),
              max(int(t["thermal"]) for t in records), sep="\t")
    for r in releases:
        print(folder.name, "released_" + r["round"], 0,
              *(round(int(r[k]) / 1024, 2) for k in fields), "", "", "", sep="\t")
    epochs = folder / "epochs.csv"
    if not epochs.is_file() and folder.name.startswith(("idle-", "active-")):
        raise ValueError(f"{folder.name}: missing exposure data")
    if epochs.is_file():
        epochs_report(folder, rows, times)
    if (folder / "hwui.txt").is_file():
        hwui_report(folder, rows[0]["pid"])


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--roster", action="store_true", help="Require four full rounds and no old views")
    parser.add_argument("folders", type=Path, nargs="+")
    args = parser.parse_args()
    print("run\thost\tvisits\tPSS_MiB\tnative_MiB\tgraphics_MiB\tCPU_pct\tp95_draw_ms\tthermal")
    for run in args.folders:
        report(run, args.roster)
