"""Summarize paired OnePlus runs without mixing captures with process measurements."""
import csv
import sys
from itertools import product
from pathlib import Path
from statistics import median

root = Path(sys.argv[1]) if len(sys.argv) > 1 else Path("build/looks12/peak")
looks = ("COQUETTE", "ASTRAL")
stages = ("BABY", "ADULT")
hosts = ("home", "desktop")
versions = ("base", "optimized")


def collect(name):
    folder = root / name
    if "OK (1 test)" not in (folder / "test.log").read_text():
        raise ValueError(f"{name} incomplete")
    with (folder / "memory.csv").open() as stream:
        rows = list(csv.DictReader(stream))
    order = looks[::-1] if name.endswith("-reverse") else looks
    keys = list(product(order, stages, hosts, ("1", "2", "3", "4"))) + [("ALL", "BOTH", "released", "0")]
    expected = [(n, *key) for n in ("1", "2", "3") for key in keys]
    actual = [tuple(row[k] for k in ("round", "look", "stage", "host", "sample")) for row in rows]
    if actual != expected or len({row["pid"] for row in rows}) != 1:
        raise ValueError(f"{name} unexpected coverage")
    for row in rows:
        if row["sample"] == "4" and (int(row["draws"]) < 2 or int(row["wall_ms"]) < 2980):
            raise ValueError(row)
        if row["host"] == "released":
            print(name, row["round"], "retired:", row["old_home"], row["old_desktop"])
    return rows


def metrics(data, key):
    group = [r for r in data if (r["look"], r["stage"], r["host"]) == key]
    if len({r["bitmap_kib"] for r in group}) != 1:
        raise ValueError(key)
    pss = [int(r["pss_kib"]) for r in group]
    return [int(group[0]["bitmap_kib"]), median(pss), max(pss),
            max(int(r["native_kib"]) for r in group), max(int(r["graphics_kib"]) for r in group)]


reverse = "--reverse" in sys.argv[2:]
data = {v: collect(v + "-reverse") if reverse else collect(v) + collect(v + "-repeat") for v in versions}
filename = "reverse.csv" if reverse else "comparison.csv"
with (root / filename).open("w") as stream:
    writer = csv.writer(stream, lineterminator="\n")
    fields = ("motion", "median_pss", "max_pss", "max_native", "max_graphics")
    writer.writerow(["look", "stage", "host", *(f"{v}_{m}_kib" for v in versions for m in fields)])
    for key in product(looks, stages, hosts):
        values = [metrics(data[v], key) for v in versions]
        writer.writerow([*key, *values[0], *values[1]])
        print(*key, [[round(n / 1024, 2) for n in result] for result in values])

for v in versions:
    for host in hosts:
        rows = [r for r in data[v] if r["host"] == host]
        print(v, host, "samples", len(rows))
        for field in ("pss_kib", "native_kib", "graphics_kib"):
            observations = [int(r[field]) / 1024 for r in rows]
            print(field, "median", round(median(observations), 2), "max", round(max(observations), 2))
