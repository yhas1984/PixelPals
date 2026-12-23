#!/usr/bin/env python3
"""Read-only asset inventory for the third companion group, including legacy drawables."""
import argparse
from io import BytesIO
from pathlib import Path
import re
import subprocess
from zipfile import ZipFile

import numpy as np
from PIL import Image

if __package__:
    from .third_group_objects import CUTS, SHEETS
    from .audit_second_group import ROOT, SRC, check, extras, load, measure, write
else:
    from third_group_objects import CUTS, SHEETS
    from audit_second_group import ROOT, SRC, check, extras, load, measure, write

PETS = ("bloop", "angel", "diablillo")
BLOOP = ("float", "peek", "boo", "giggle", "shy", "tender", "poof", "sleep")
DRAWABLES = SRC / "main/res/drawable-nodpi"
OUT = ROOT / "artifacts/tercera-tanda/fase-1.1"


def legacy(pet, stage):
    if pet == "bloop":
        return [DRAWABLES / f"bloop_{stage}_2d_{pose}.png" for pose in BLOOP]
    if pet == "diablillo" and stage == "adult":
        return [DRAWABLES / f"diablillo_{i}.png" for i in range(10)]
    return []


def read_image(source):
    with Image.open(source) as image:
        return np.asarray(image.convert("RGBA"))


def inspect_cell(pixels, key, spec, frame):
    entry = measure(spec, pixels, frame)
    w, h = spec["frameWidth"], spec["frameHeight"]
    row, col = divmod(frame["index"], spec["columns"])
    alpha = pixels[row*h:(row+1)*h, col*w:(col+1)*w, 3]
    # Detect fragments separated from the body by an entirely transparent column.
    visible = alpha > 16
    columns = np.flatnonzero(visible.any(axis=0))
    runs = np.split(columns, np.where(np.diff(columns) > 1)[0] + 1)
    fragments = sum(int(visible[:, run].sum()) for run in runs
                    if (run[0] == 0 or run[-1] == w - 1) and len(run) < w // 4)
    if key["bank"] == "diablillo_frames":
        check(min(entry[k] for k in ("left", "right", "top", "bottom")) >= 8,
              f"Diablillo frame {frame['index']} crosses the guard")
    return dict(**key, **entry, area16=int(visible.sum()), edge_fragments=fragments)


def inspect(out):
    files = {SRC / "main/assets/home3d/care" / name
             for name in ("pet_hand.webp", "clean_sponge.webp", "medicine_spoon.webp")}
    files.update((SRC / "main/assets/home3d/decor").glob("*.webp"))
    rows, info = [], []
    for pet in PETS:
        files.update(extras(pet))
        for stage in ("baby", "adult"):
            folder = f"pets/{pet}" + ("/baby" if stage == "baby" else "")
            paths = legacy(pet, stage)
            for i, path in enumerate(paths):
                files.add(path)
                image = read_image(path)
                h, w = image.shape[:2]
                # Individual images have no JSON clips. Use their desktop order as the index.
                spec = dict(frameWidth=w, frameHeight=h, columns=1, clips=[], atlasPath=path.name)
                entry = inspect_cell(image, dict(pet=pet, stage=stage, bank="drawable"), spec,
                                     dict(index=0, name=path.stem))
                entry.update(index=i, clips="Kotlin")
                rows.append(entry)
            banks = ["care_v1"]
            if not paths:
                banks.append("angel_sheet_v4" if pet == "angel" else "diablillo_frames")
            for bank in banks:
                data, path, pixels = load(pet, folder, bank, False)
                debug, _, other = load(pet, folder, bank, True)
                check(data == debug and np.array_equal(pixels, other), f"Variant mismatch: {path}")
                files.update([path, path.with_suffix(".json")])
                key = dict(pet=pet, stage=stage, bank=bank)
                rows.extend(inspect_cell(pixels, key, data, frame) for frame in data["frames"])
    for path in sorted(files):
        if path.suffix == ".json":
            continue
        rgba = read_image(path)
        check(rgba[:, :, 3].max() > 16, path)
        visible = rgba[:, :, 3] > 16
        y = np.flatnonzero(visible.any(axis=1))
        spans = np.split(y, np.where(np.diff(y) > 1)[0] + 1)
        check(len(y), path)
        if path.suffix == ".webp" and (path.parent.name == "starters" or path.stem == "star_shelf"):
            check(visible.shape == (192, 192) and not visible[:5].any() and not visible[-5:].any()
                  and not visible[:, :5].any() and not visible[:, -5:].any(), path)
            # Angel's ring casts a detached shadow. A third band is stray harp material.
            check(len(spans) <= (2 if path.stem == "angel_toy" else 1), (path, len(spans)))
        bands = " ".join(f"{run[0]}-{run[-1]}({visible[run].sum()})" for run in spans)
        info.append(dict(path=path.relative_to(ROOT), width=rgba.shape[1], height=rgba.shape[0],
                         row_ranges_and_area16=bands))
    write(out / "images.csv", info)
    write(out / "frames.csv", rows)
    print(f"{len(files)} files, {len(rows)} poses, {sum(bool(r['sides']) for r in rows)} border contacts")
    return files


def inspect_seams(out):
    """Report silhouettes straddling a grid line, before compression or padding."""
    sources = dict(SHEETS)
    for group in ("bed", "bowl", "toy", "plant-v2", "lamp-v2"):
        sources[f"decor-{group}"] = ROOT / f"artifacts/codex/home-decor-3d/decor-{group}.png"
    rows = []
    for pet, path in sources.items():
        if not path.exists() and pet not in SHEETS:
            print(f"Skipped optional source: {path.name}")
            continue
        alpha = read_image(path)[:, :, 3]
        for axis, image in (("y", alpha), ("x", alpha.T)):
            mid = image.shape[0] // 2
            for half, strip in enumerate(np.array_split(image, 2, axis=1)):
                split = CUTS.get(pet, {}).get((axis, half), mid)
                previous = np.minimum(strip[mid - 1], strip[mid])
                touching = np.minimum(strip[split - 1], strip[split])
                if split != mid:
                    check(strip[split-1:split+1].max() <= 16, (path, axis, half, split))
                blank = np.flatnonzero(strip.max(axis=1) <= 16)
                nearby = blank[np.abs(blank - mid) < mid // 3]
                rows.append(dict(sheet=pet, axis=axis, half=half, split=split, midpoint_crosses16=int((previous > 16).sum()),
                                 crosses16=int((touching > 16).sum()),
                                 crosses128=int((touching >= 128).sum()),
                                 nearest_clear=int(nearby[np.argmin(abs(nearby-mid))]) if nearby.size else ""))
    if rows:
        write(out / "seams.csv", rows)


def drawable_paths(archive, package, aapt2):
    # The release APK shortens res filenames. Resolve each using the compiled resource table.
    if package.suffix == ".apk" and aapt2:
        text = subprocess.check_output([aapt2, "dump", "resources", str(package)], text=True)
        return dict(re.findall(r"resource 0x\w+ drawable/(\w+)\s+\([^)]+\) \(file\) (res/\S+)", text))
    return {Path(name).stem: name for name in archive.namelist() if "/drawable-" in name}


def verify(package, files, aapt2):
    with ZipFile(package) as archive:
        prefix = "base/" if package.suffix == ".aab" else ""
        resources = drawable_paths(archive, package, aapt2)
        for file in sorted(files):
            parts = file.relative_to(SRC).parts
            if parts[1] == "assets":
                name = prefix + "/".join(parts[1:])
                check(file.read_bytes() == archive.read(name), (package, name))
            else:
                check(file.stem in resources, f"{package}: missing {file.stem}, check --aapt2")
                actual = read_image(BytesIO(archive.read(resources[file.stem])))
                expected = read_image(file)
                check(actual.shape == expected.shape, (package, file))
                # aapt2 can discard RGB in fully transparent pixels.
                check(np.array_equal(actual[:, :, 3], expected[:, :, 3]) and
                      not ((actual != expected).any(axis=2) & (expected[:, :, 3] != 0)).any(), (package, file))
    print(f"{package}: {len(files)}/{len(files)} matched")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--out", type=Path, default=OUT)
    parser.add_argument("--package", type=Path, action="append", default=[])
    parser.add_argument("--aapt2", type=Path)
    args = parser.parse_args()
    args.out.mkdir(parents=True, exist_ok=True)
    files = inspect(args.out)
    inspect_seams(args.out)
    for package in args.package:
        verify(package, files, args.aapt2)


if __name__ == "__main__":
    main()
