#!/usr/bin/env python3
"""Compare the two focused three-round tests, separate from the long memory validation."""
import argparse
from pathlib import Path

from long_run import load, summary, write_csv


def compare(root):
    records = []
    summaries = []
    for look, stage, host, suffix in (("CLOCKMAKER", "ADULT", "home", "t"),
                                      ("EXPLORER", "BABY", "desktop", "c")):
        for version, prefix in (("antes", "b"), ("despues", "a")):
            visits, _ = load(root / (prefix + suffix), False, benchmark_look=look)
            focus = [v for v in visits if v["stage"] == stage and v["host"] == host]
            common = dict(version=version, look=look, stage=stage, host=host)
            for visit in focus:
                records.append(dict(**common, round=visit["round"], **summary([visit])))
            summaries.append(dict(**common, **summary(focus)))
    write_csv(root / "comparacion.csv", summaries)
    write_csv(root / "repeticiones.csv", records)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("folder", type=Path, help="Contains bt, bc (before), at, ac (after)")
    compare(parser.parse_args().folder)
