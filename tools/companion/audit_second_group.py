#!/usr/bin/env python3
"""Measure the production and debug art for Moki, Taro and Patito. Never rewrite source images."""
import argparse
import csv
import hashlib
import json
from pathlib import Path
import sys
from zipfile import ZipFile

import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "tools"))
from audit_assets import _white_metrics

OUT = ROOT / "artifacts/segunda-tanda/recursos"
SRC = ROOT / "app/src"
BANKS = {"moki": "moki_sheet_v1", "taro": "taro_motion_v2", "patito": "patito_motion_v2"}
ACTIONS = {"feed", "play", "pet", "clean", "rest", "medicine"}


def asset(name, debug):
    candidates = [SRC / source / "assets" / name for source in ("main", "carePreview")]
    base = [path for path in candidates if path.is_file()]
    override = SRC / ("debug" if debug else "release") / "assets" / name
    if override.is_file():
        return override
    if len(base) != 1:
        raise ValueError(f"Missing or ambiguous source for {name}: {base}")
    return base[0]


def check(condition, location):
    if not condition:
        raise ValueError(str(location))


def load(pet, folder, name, debug):
    path = asset(f"{folder}/{name}.json", debug)
    data = json.loads(path.read_text())
    check(data["petId"] == pet and data["atlasPath"] == f"{folder}/{name}.png", path)
    png = asset(data["atlasPath"], debug)
    with Image.open(png) as bitmap:
        image = np.asarray(bitmap.convert("RGBA"))
    count = data["frameCount"]
    w, h = data["frameWidth"], data["frameHeight"]
    check(image.shape[:2] == (data["rows"] * h, data["columns"] * w), png)
    check(count <= data["columns"] * data["rows"], path)
    check([f["index"] for f in data["frames"]] == list(range(count)), path)
    check(0 <= data["pivot"]["x"] <= w and 0 <= data["pivot"]["y"] <= h, path)
    clips = {c["id"]: c for c in data["clips"]}
    check(clips and len(clips) == len(data["clips"]), path)
    for clip in clips.values():
        check(clip["frameDurationMs"] > 0 and clip["frames"] and
              all(i in range(count) for i in clip["frames"]), (path, clip))
    if name == "care_v1":
        check(set(clips) == set(data["careActions"]) == ACTIONS, path)
        check(len(data["anchors"]) == count == 24, path)
        for anchor in data["anchors"]:
            for key in ("mouth", "head", "body", "ground"):
                point = anchor[key]
                check(len(point) == 2 and all(0 <= v <= 1 for v in point), (path, anchor))
    return data, png, image


def measure(data, image, frame):
    index = frame["index"]
    row, col = divmod(index, data["columns"])
    w, h = data["frameWidth"], data["frameHeight"]
    cell = image[row*h:(row+1)*h, col*w:(col+1)*w]
    alpha = cell[:, :, 3]
    y, x = np.where(alpha > 16)
    check(len(x) > 0 and alpha.min() == 0, (data["atlasPath"], index))
    boundary = np.concatenate((alpha[0], alpha[-1], alpha[1:-1, 0], alpha[1:-1, -1]))
    sides = [key for key, edge in zip("LTRB", [alpha[:, 0], alpha[0], alpha[:, -1], alpha[-1]])
             if edge.max() > 16]
    clips = [c["id"] for c in data["clips"] if index in c["frames"]]
    return dict(index=index, pose=frame["name"], clips=" ".join(clips),
                width=x.max()-x.min()+1, height=y.max()-y.min()+1,
                left=x.min(), top=y.min(), right=w-1-x.max(), bottom=h-1-y.max(),
                sides="".join(sides), edge16=int((boundary > 16).sum()),
                edge128=int((boundary >= 128).sum()), edge255=int((boundary == 255).sum()),
                edge_max=boundary.max(), white_near_bg1=_white_metrics(cell)["white_near_bg1"])


def write(path, rows):
    with path.open("w", newline="", encoding="utf-8") as file:
        writer = csv.DictWriter(file, fieldnames=rows[0], lineterminator="\n")
        writer.writeheader()
        writer.writerows(rows)


def extras(pet):
    assets = SRC / "main/assets"
    for label in ("bowl", "toy", "bed", "signature"):
        yield assets / f"home3d/starters/{pet}_{label}.webp"
    yield assets / f"home3d/backdrops/{pet}_cozy.webp"
    yield assets / f"home3d/portraits/{pet}.webp"
    for stage in ("baby", "adult"):
        yield assets / f"evolution/{pet}_{stage}.png"
        suffix = "_baby" if stage == "baby" else ""
        icon, = (SRC / "main/res").glob(f"drawable*/pet_{pet}{suffix}.png")
        yield icon


def verify_package(variant, package):
    prefix = "base/assets/" if package.suffix == ".aab" else "assets/"
    with ZipFile(package) as archive:
        for pet, motion in BANKS.items():
            for stage in ("baby", "adult"):
                folder = f"pets/{pet}" + ("/baby" if stage == "baby" else "")
                for bank in (motion, "care_v1"):
                    for extension in ("json", "png"):
                        name = f"{folder}/{bank}.{extension}"
                        expected = asset(name, variant == "debug").read_bytes()
                        check(archive.read(prefix + name) == expected, (package, name))
    print(f"{variant} {package.name}: 24/24 PNG and JSON files match")


def audit():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--out", type=Path, default=OUT)
    for variant in ("debug", "release"):
        parser.add_argument(f"--{variant}", type=Path, action="append", default=[], metavar="APK_OR_AAB")
    args = parser.parse_args()
    args.out.mkdir(parents=True, exist_ok=True)
    records, banks, supporting = [], [], []
    for pet, motion in BANKS.items():
        for path in extras(pet):
            with Image.open(path) as image:
                image.load()
                check(image.convert("RGBA").getbbox(), path)
                supporting.append(dict(pet=pet, path=path.relative_to(ROOT), width=image.width, height=image.height))
        for stage in ("baby", "adult"):
            folder = f"pets/{pet}" + ("/baby" if stage == "baby" else "")
            for name in (motion, "care_v1"):
                data, png, image = load(pet, folder, name, False)
                override, debug_path, debug = load(pet, folder, name, True)
                check(data == override, f"Inspect divergent metadata: {folder}/{name}")
                diff = np.any(image != debug, axis=2)
                changes = (image[:, :, 3] != debug[:, :, 3])
                for path, pixels, variant in [(png, image, "release"), (debug_path, debug, "debug")]:
                    key = dict(pet=pet, stage=stage, bank=name, variant=variant)
                    entries = [measure(data, pixels, f) for f in data["frames"]]
                    records.extend({**key, **entry} for entry in entries)
                    banks.append(dict(**key, path=path.relative_to(ROOT), frames=len(entries),
                                      clips=len(data["clips"]), edge_frames=sum(bool(e["sides"]) for e in entries),
                                      unused=" ".join(str(e["index"]) for e in entries if not e["clips"]),
                                      rgba_diff=int(diff.sum()), alpha_diff=int(changes.sum()),
                                      sha256=hashlib.sha256(path.read_bytes()).hexdigest()))
                print(pet, stage, name, "RGBA Δ", int(diff.sum()), "alpha Δ", int(changes.sum()))
    write(args.out / "atlas.csv", banks)
    write(args.out / "frames.csv", records)
    write(args.out / "extras.csv", supporting)
    for bank in banks:
        check(bank["rgba_diff"] == 0, f"Debug artwork diverges: {bank['path']}")
    for record in records:
        if record["bank"] != "care_v1":
            margin = min(record[key] for key in ("top", "bottom", "left", "right"))
            check(margin >= 4, f"Insufficient filtering margin: {record}")
    for variant in ("debug", "release"):
        for package in getattr(args, variant):
            verify_package(variant, package)


if __name__ == "__main__":
    audit()
