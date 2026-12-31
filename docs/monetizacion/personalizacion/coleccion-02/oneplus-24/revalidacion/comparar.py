"""Recompute paired results from two complete runs of tools/coleccion_02/long_run.py."""

import csv
import json
from pathlib import Path

HERE = Path(__file__).resolve().parent
OLD = HERE.parent / "fluidez"
KEY = ("look", "stage", "host")
METRICS = (
    "frame_p95_ms",
    "frame_p99_ms",
    "gap_p95_ms",
    "gap_max_ms",
    "gaps_gt110",
    "pss_med_mib",
    "pss_max_mib",
    "native_med_mib",
    "app_pct",
    "draws_per_sec",
    "cpu_core_pct",
)


def read(folder, table):
    with (folder / f"{table}.csv").open(encoding="utf-8", newline="") as stream:
        return list(csv.DictReader(stream))


def index(folder):
    visits = read(folder, "recorridos")
    if len(visits) != 384:
        raise ValueError(f"{folder} has {len(visits)} visits")
    keys = [(r["round"], *(r[k] for k in KEY)) for r in visits]
    variants = read(folder, "variantes")
    result = {tuple(r[k] for k in KEY): r for r in variants}
    expected = {(str(i), *key) for key in result for i in range(1, 5)}
    if len(variants) != 96 or set(keys) != expected or len(set(keys)) != 384:
        raise ValueError(f"Incorrect visit coverage in {folder}")
    if any(int(r["samples"]) != 16 or int(r["visits"]) != 4 for r in variants):
        raise ValueError("Incomplete visit samples")
    return result, keys


def compare():
    old, order = index(OLD)
    new, current = index(HERE)
    if order != current:
        raise ValueError("Different visit order")
    for key, after in new.items():
        before = old[key]
        item = {k: after[k] for k in ("title", *KEY)}
        for name in METRICS:
            a, b = float(before[name]), float(after[name])
            item[name + "_before"] = a
            item[name + "_after"] = b
            item[name + "_change"] = round(b - a, 5)
        yield item


if __name__ == "__main__":
    data = list(compare())
    with (HERE / "comparacion.csv").open("w", encoding="utf-8", newline="") as target:
        writer = csv.DictWriter(target, fieldnames=data[0].keys(), lineterminator="\n")
        writer.writeheader()
        writer.writerows(data)
    baseline = [
        [
            r["title"],
            r["stage"],
            r["host"],
            r["frame_p95_ms_before"],
            r["pss_med_mib_before"],
            r["frame_p95_ms_change"],
            r["pss_med_mib_change"],
        ]
        for r in data
    ]
    (HERE / "anterior.js").write_text(
        "const previous = "
        + json.dumps(baseline, ensure_ascii=False, separators=(",", ":"))
        + ";\n",
        encoding="utf-8",
    )
