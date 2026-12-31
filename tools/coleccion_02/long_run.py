#!/usr/bin/env python3
"""Check a single 24-look ABBA soak on the OnePlus and export comparable visit summaries."""
import argparse
import csv
import gzip
import json
import math
import re
from collections import Counter, defaultdict
from pathlib import Path
from statistics import median

CATALOG = Path(__file__).resolve().parents[2] / "docs/monetizacion/personalizacion/coleccion-02/oneplus-24"
HOSTS = ("home", "desktop")
STAGES = ("BABY", "ADULT")
FIELDS = ("round", "look", "stage", "host")


def check(ok, msg):
    if not ok:
        raise ValueError(msg)


def rows(path):
    if path.exists():
        stream = path.open(newline="", encoding="utf-8")
    else:
        stream = gzip.open(str(path) + ".gz", "rt", newline="", encoding="utf-8")
    with stream:
        for i, row in enumerate(csv.DictReader(stream), 2):
            check(None not in row and None not in row.values(), f"Incomplete row {path}:{i}")
            yield row


def write_csv(path, records):
    with path.open("w", newline="", encoding="utf-8") as file:
        writer = csv.DictWriter(file, fieldnames=records[0], lineterminator="\n")
        writer.writeheader()
        for row in records:
            writer.writerow({k: round(v, 5) if isinstance(v, float) else v for k, v in row.items()})


def weights(path):
    """Match Android's mA per core to every time_in_state column, including its cluster."""
    profile = (path / "profile.txt").read_text()
    props = {k: json.loads(v) for k, v in re.findall(r"(cpu\.[\w.]+)=(\[[^]]+])", profile)}
    base, result = 0, {}
    for idx, n in enumerate(props["cpu.clusters.cores"]):
        speeds = props[f"cpu.core_speeds.cluster{idx}"]
        amps = props[f"cpu.core_power.cluster{idx}"]
        check(len(speeds) == len(amps), f"Invalid power table {idx}")
        for khz, ma in zip(speeds, amps):
            result[f"cpu{base}_{int(khz)}"] = ma
        base += int(n)
    labels = (path / "looks-khz.txt").read_text().strip().split("|")
    check(set(labels) == result.keys() and len(labels) == len(result), "Frequency table mismatch")
    return [result[name] for name in labels]


def key(row):
    return tuple(row[k] for k in FIELDS)


def grouped(data):
    groups = defaultdict(list)
    for row in data:
        groups[key(row)].append(row)
    return groups


def pct(values, p):
    return sorted(values)[math.ceil(p * len(values)) - 1]


def plan(looks, rounds=4):
    pairs = [(look, stage) for look in looks for stage in STAGES]
    return [(str(n), look, stage, host) for n in range(1, rounds + 1)
            for look, stage in (pairs if n in (1, 4) else pairs[::-1]) for host in HOSTS]


def load(path, preview, *, benchmark_look=None):
    inventory = {r["look"]: r for r in rows(CATALOG / "inventario.csv")}
    titles = json.JSONDecoder().raw_decode((CATALOG / "datos.js").read_text().split("=", 1)[1].strip())[0]
    names = {r["product"]: r["title"] for r in titles}
    check(len(inventory) == 24 and len({r["pet"] for r in inventory.values()}) == 12, "Invalid catalog")
    ma = weights(path)
    timing = list(rows(path / "looks-timing.csv"))
    power = list(rows(path / "looks-power.csv"))
    memory = list(rows(path / "looks-soak.csv"))
    mem = grouped(r for r in memory if r["host"] in HOSTS)
    checkpoints = [r for r in memory if r["host"] not in HOSTS]
    display = grouped(rows(path / "looks-display.csv"))
    process_ids = {row["pid"] for table in (timing, power, memory) for row in table}
    process_ids.update(row["pid"] for group in display.values() for row in group)
    check(len(process_ids) == 1, f"Mixed processes {process_ids}")
    # The optional short benchmark is separate from the four-round certification.
    rounds = 3 if benchmark_look else 4
    expected = plan([benchmark_look] if benchmark_look else inventory, rounds)
    if preview:
        # A snapshot can include an incomplete visit at the end. Never certify a partial run.
        size = min(len(timing), len(power))
        while size and key(timing[size - 1]) not in display:
            size -= 1
        check(size, "Empty snapshot")
        timing, power, expected = timing[:size], power[:size], expected[:size]
    else:
        result = (path / "results.log").read_text()
        check(re.search(r"^OK \(1 test\)", result, re.M), "Instrumentation did not finish")
        check(list(mem) == list(display) == expected, "Missing or misordered windows")
        check([(r["round"], r["host"]) for r in checkpoints] ==
              [(str(n), "settled") for n in range(1, rounds + 1)] + [(str(rounds), "released")],
              "Missing checkpoints")
        check(all(int(t["wall_ms"]) >= 9000 for t in timing), "Short window")
    check(list(map(key, timing)) == list(map(key, power)) == expected, "Unexpected visit sequence")
    check(all(int(a["elapsed_ms"]) < int(b["elapsed_ms"]) for a, b in zip(memory, memory[1:])),
          "Memory samples out of order")
    check(all(int(a["t1_ms"]) < int(b["t0_ms"]) for a, b in zip(power, power[1:])), "Overlapping windows")
    if (path / "looks-pauses.csv").exists():
        for pause in rows(path / "looks-pauses.csv"):
            start = int(pause["discard_from_ms"])
            stop = int(pause["interrupted_ms"])
            resume = int(pause["resumed_ms"])
            check(pause["pid"] in process_ids and start <= stop < resume, "Invalid pause")
            check(all(int(t["elapsed_ms"]) <= start or
                      int(t["elapsed_ms"]) - int(t["wall_ms"]) >= resume for t in timing),
                  "Paused time included in a visit")
    visits = []
    for t, p in zip(timing, power):
        k = key(t)
        attrs = inventory[t["look"]]
        samples = mem[k]
        check([s["sample"] for s in samples] == list("1234"), f"Invalid memory samples {k}")
        check(len({int(s["bitmap_kib"]) for s in samples}) == 1 and int(samples[0]["bitmap_kib"]) > 0,
              f"Motion bank changed {k}")
        gaps = [int(g) for g in t["gaps_us"].split("|")]
        check(len(gaps) == int(t["draws"]) - 1 and min(gaps) > 0, f"Invalid draw intervals {k}")
        check(int(t["wall_ms"]) == int(samples[-1]["wall_ms"]), f"Measurement range mismatch {k}")
        raw = display[k]
        unique = {}
        for r in raw:
            frame = (int(r["mask"]), int(r["actual_ns"]), int(r["budget_ns"]))
            check(unique.setdefault(r["vsync"], frame) == frame, f"Conflicting vsync IDs {k}")
        check(unique, f"No compositor callbacks {k}")
        cycles = [int(c) for c in p["cycles"].split("|")]
        check(len(cycles) == len(ma) and min(cycles) >= 0 and sum(cycles) > 0, f"Invalid tick data {k}")
        hz = int(p["hz"])
        visits.append(dict(
            **dict(zip(FIELDS, k)), title=names[attrs["product"]], collection=attrs["collection"],
            t=t, p=p, samples=samples, gaps=gaps, frames=list(unique.values()),
            duplicates=len(raw) - len(unique), seconds=sum(cycles) / hz,
            mah=sum(c * w for c, w in zip(cycles, ma)) / hz / 3600))
    return visits, checkpoints


def summary(block):
    samples = [s for visit in block for s in visit["samples"]]
    frames = [f for visit in block for f in visit["frames"]]
    valid = [a / 1e6 for _, a, b in frames if a > 0 and b > 0]
    masks = Counter(m for m, _, _ in frames)
    check(all(0 <= m <= 7 for m in masks), f"Unexpected Android flags {masks}")

    def flags(bits):
        return sum(n for m, n in masks.items() if m & bits == bits)

    def mem_mib(name):
        return [int(s[name + "_kib"]) / 1024 for s in samples]

    gaps = [g / 1000 for v in block for g in v["gaps"]]
    draws = sum(int(v["t"]["draws"]) for v in block)
    ms = sum(int(v["t"]["wall_ms"]) for v in block)
    cpu = sum(int(v["t"]["cpu_ms"]) for v in block)
    main = sum(int(v["t"]["main_us"]) for v in block)
    power_ms = sum(int(v["p"]["t1_ms"]) - int(v["p"]["t0_ms"]) for v in block)
    power_cpu = sum(int(v["p"]["cpu_ms"]) for v in block)
    charge = sum(v["mah"] for v in block)
    temperatures = [int(v["p"]["temp_deci_c"]) / 10 for v in block]
    return dict(
        visits=len(block), seconds=ms / 1000, samples=len(samples),
        pss_med_mib=median(mem_mib("pss")), pss_p95_mib=pct(mem_mib("pss"), .95),
        pss_max_mib=max(mem_mib("pss")), native_med_mib=median(mem_mib("native")),
        native_max_mib=max(mem_mib("native")), graphics_max_mib=max(mem_mib("graphics")),
        java_max_mib=max(mem_mib("java_used")), atlas_max_mib=max(mem_mib("bitmap")),
        old_motion_max_mib=max(mem_mib("previous_motion")), cpu_core_pct=100 * cpu / ms,
        main_core_pct=main / (10 * ms), power_seconds=power_ms / 1000,
        cpu_coverage_pct=100000 * sum(v["seconds"] for v in block) / power_cpu,
        cpu_partial_mah=charge, cpu_partial_ma=charge * 3600000 / power_ms,
        temp_min_c=min(temperatures), temp_max_c=max(temperatures),
        thermal_max=max(int(v["t"]["thermal"]) for v in block),
        draws=draws, draws_per_sec=draws * 1000 / ms, gap_p50_ms=median(gaps),
        gap_p95_ms=pct(gaps, .95), gap_p99_ms=pct(gaps, .99), gap_max_ms=max(gaps),
        gaps_gt110=sum(g > 110 for g in gaps), gaps_gt250=sum(g > 250 for g in gaps),
        callbacks=len(frames), duplicate_ids=sum(v["duplicates"] for v in block),
        flagged=len(frames)-masks[0], app=flags(2), composer=flags(1), both=flags(3), other=flags(4),
        app_pct=100*flags(2)/len(frames), composer_pct=100*flags(1)/len(frames),
        flagged_pct=100*(len(frames)-masks[0])/len(frames), invalid_times=len(frames)-len(valid),
        frame_p50_ms=median(valid) if valid else "", frame_p95_ms=pct(valid, .95) if valid else "",
        frame_p99_ms=pct(valid, .99) if valid else "",
        over_budget=sum(a > b > 0 for _, a, b in frames))


def groups(visits, *keys):
    blocks = defaultdict(list)
    for visit in visits:
        blocks[tuple(visit[k] for k in keys)].append(visit)
    return [dict(zip(keys, k), **summary(v)) for k, v in blocks.items()]


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("raw", type=Path)
    parser.add_argument("output", type=Path)
    parser.add_argument("--preview", action="store_true", help="Inspect a partial prefix of a run")
    args = parser.parse_args()
    visits, checkpoints = load(args.raw, args.preview)
    out = args.output / "preview" if args.preview else args.output
    out.mkdir(parents=True, exist_ok=True)
    by_round = groups(visits, "round")
    overall = groups(visits)
    hosts = groups(visits, "host")
    tables = {
            "total": overall, "vueltas": by_round, "superficies": hosts,
            "edades": groups(visits, "host", "stage"),
            "colecciones": groups(visits, "collection", "host"),
            "recorridos": groups(visits, "round", "collection", "look", "title", "stage", "host"),
            "variantes": groups(visits, "collection", "look", "title", "stage", "host"),
            "por-vuelta": groups(visits, "round", "host")}
    for filename, rows_out in tables.items():
        write_csv(out / (filename + ".csv"), rows_out)
    if checkpoints:
        write_csv(out / "cierres.csv", checkpoints)
        # A compact offline view. Keep the CSV files authoritative and the page usable over file://.
        columns = ("title", "collection", "stage", "host", "pss_med_mib", "pss_max_mib", "cpu_core_pct",
                   "cpu_partial_ma", "draws_per_sec", "frame_p95_ms", "app_pct", "composer_pct", "gaps_gt110")
        cards = [[round(r[k], 3) if isinstance(r[k], float) else r[k] for k in columns]
                 for r in tables["variantes"]]
        trend = [[int(s["elapsed_ms"]), round(int(s["pss_kib"]) / 1024, 2),
                  round(int(s["native_kib"]) / 1024, 2)] for v in visits for s in v["samples"]]
        ends = [[int(c["elapsed_ms"]), round(int(c["pss_kib"]) / 1024, 2)] for c in checkpoints]
        path = args.raw / "looks-pauses.csv"
        pauses = [[int(p["discard_from_ms"]), int(p["resumed_ms"])] for p in rows(path)] if path.exists() else []
        payload = dict(columns=columns, cards=cards, trend=trend, ends=ends, pauses=pauses, preview=args.preview,
                       visits=len(visits), rounds=sum(r["host"] == "settled" for r in checkpoints))
        (out / "datos.js").write_text("const run = " + json.dumps(payload, ensure_ascii=False,
                                     separators=(",", ":")) + ";\n", encoding="utf-8")
    for row in by_round + hosts + overall:
        print(row.get("round", row.get("host", "all")),
              " ".join(f"{k}={row[k]:.2f}" for k in ("visits", "pss_med_mib", "pss_max_mib", "cpu_core_pct",
                       "cpu_coverage_pct", "cpu_partial_ma", "draws_per_sec", "gap_p95_ms", "app_pct")))
    print("PID", visits[0]["t"]["pid"], "samples", overall[0]["samples"], "frames", overall[0]["callbacks"])
    print("Budget (ns)", Counter(b for v in visits for _, _, b in v["frames"]))
    if args.preview:
        print("PREVIEW ONLY")


if __name__ == "__main__":
    main()
