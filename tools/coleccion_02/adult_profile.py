"""Compare complete adult-four runs with the same ABBA route on the OnePlus."""

import argparse
import csv
import sys
from pathlib import Path

from clockmaker_profile import read, summarize_case

LOOKS = ("SEAMSTRESS", "MESSENGER", "PAINTER", "FIREFIGHTER")


def summarize(path, rounds, *, crossing=False):
    if "OK (1 test)" not in (path / "results.log").read_text().splitlines():
        raise ValueError(f"Unfinished instrumentation in {path}")
    tables = {
        tag: read(path, tag)
        for tag in ("timing", "power", "soak", "render", "display", "pauses")
    }
    pid = tables["timing"][0]["pid"]
    looks = ("MESSENGER", "PAINTER") if crossing else LOOKS
    expected = [
        (str(n), look, "ADULT", host)
        for n in range(1, rounds + 1)
        for look in (looks[::-1] if n % 4 in (2, 3) else looks)
        for host in (("home", "desktop") if look == "FIREFIGHTER" else ("home",))
    ]
    ends = [r for r in tables["soak"] if r["look"] == "ALL"]
    if [(r["round"], r["host"]) for r in ends] != [
        (str(n), "settled") for n in range(1, rounds + 1)
    ] + [(str(rounds), "released")]:
        raise ValueError("Missing or unordered memory checkpoints")
    for tag, rows in tables.items():
        if any(r["pid"] != pid for r in rows):
            raise ValueError(f"Process changed in {tag}")
        if tag == "pauses":
            for pause in rows:
                start, stop, resume = (
                    int(pause[k])
                    for k in ("discard_from_ms", "interrupted_ms", "resumed_ms")
                )
                if not start <= stop <= resume or any(
                    start < int(t["elapsed_ms"]) < resume + int(t["wall_ms"])
                    for t in tables["timing"]
                ):
                    raise ValueError("Interrupted visit included")
            continue
        keys = [
            (r["round"], r["look"], r["stage"], r["host"])
            for r in rows
            if tag != "soak" or r["look"] != "ALL"
        ]
        if tag in ("soak", "render", "display"):
            keys = list(dict.fromkeys(keys))
        order = [k for k in expected if tag != "render" or k[-1] == "home"]
        if keys != order:
            raise ValueError(f"Unexpected visit sequence in {tag}")
    for look, host in dict.fromkeys((k[1], k[3]) for k in expected):
        data = {
            tag: [r for r in rows if r["look"] == look and r["host"] == host]
            for tag, rows in tables.items()
            if tag != "pauses"
        }
        for item in summarize_case(path, data, look, host):
            yield dict(look=look, host=host, **item)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--rounds", type=int, default=5, choices=range(3, 11))
    parser.add_argument("--crossing", action="store_true")
    parser.add_argument("folders", nargs="+", type=Path)
    args = parser.parse_args()
    results = [
        r
        for folder in args.folders
        for r in summarize(folder, args.rounds, crossing=args.crossing)
    ]
    out = csv.DictWriter(sys.stdout, fieldnames=results[0], lineterminator="\n")
    out.writeheader()
    out.writerows(results)
