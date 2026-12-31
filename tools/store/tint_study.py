"""Package the Android-rendered tint comparison as a portable, offline study. No user data."""
import argparse
from base64 import b64encode
import csv
from itertools import product
import json
from pathlib import Path
import struct

from verify_new_products import ASSETS, PETS


def dataset(folder):
    catalogue = json.loads((ASSETS / "cosmetics_catalog.json").read_text(encoding="utf-8"))
    current = [item["id"] for item in catalogue["cosmetics"] if item["effect"]["type"] == "tint"]
    if len(set(current)) != 8 or len(current) != 8:
        raise ValueError("Expected the eight existing tints")
    variants = list(product(PETS, ("BABY", "ADULT")))
    colours = ["original", "T01", "T02", "T03", *current]
    expected = {(pet, stage, str(i), tone) for pet, stage in variants for i, tone in enumerate(colours)}
    with (folder / "manifest.csv").open(encoding="utf-8") as file:
        for record in csv.DictReader(file):
            key = tuple(record[k] for k in ("pet", "stage", "index", "tint"))
            if key not in expected:
                raise ValueError(f"Unexpected or duplicated {key}")
            expected.remove(key)
    if expected:
        raise ValueError(f"Missing {len(expected)} colour samples")
    sheets = []
    for pet, stage in variants:
        data = (folder / f"{pet}-{stage}.png").read_bytes()
        if data[:8] != b"\x89PNG\r\n\x1a\n" or struct.unpack(">II", data[16:24]) != (768, 576):
            raise ValueError(f"Invalid Android sheet for {pet}/{stage}")
        sheets.append([pet, stage, "data:image/png;base64," + b64encode(data).decode("ascii")])
    return {"sheets": sheets, "tones": colours, "blocks": blocks()}


def blocks():
    # Rotate the species/age shown for each pair across the 24 sessions.
    pairs = list(product(range(1, 4), range(4, 12))) + [(1, 0), (2, 0), (3, 0)]
    result = []
    for offset in range(24):
        trials = [[(offset + 7 * i) % 24, left, right] for i, (left, right) in enumerate(pairs)]
        for i in range(3):
            index = (i * 4 + offset) % 12
            trials.append([(offset + i * 7 + 4) % 24, index, index])
        result.append(trials)
    return result


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("folder", type=Path)
    parser.add_argument("output", type=Path)
    args = parser.parse_args()
    template = Path(__file__).with_name("tint_study.html").read_text(encoding="utf-8")
    payload = json.dumps(dataset(args.folder), separators=(",", ":")).replace("<", "\\u003c")
    args.output.write_text(template.replace("/*DATA*/null", payload), encoding="utf-8")
    print("288 poses. 24 bloques de 30 pares. 576 comparaciones con los ocho tintes, 72 con Original y 72 controles.")
