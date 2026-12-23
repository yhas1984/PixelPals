#!/usr/bin/env python3
"""Read-only inventory of Yuki, Menta and Tela. Optionally compare a debug APK."""
import argparse
from pathlib import Path

import numpy as np

if __package__:
    from .audit_second_group import ROOT, SRC, check, extras, load, write
    from .audit_third_group import inspect_cell, read_image, verify
else:
    from audit_second_group import ROOT, SRC, check, extras, load, write
    from audit_third_group import inspect_cell, read_image, verify

OUT = ROOT / "artifacts/cuarta-tanda/fase-1.1"
PETS = ("yuki", "menta", "tela")


def active_bank(pet, stage):
    if pet == "tela":
        return "tela_motion_v2" if stage == "baby" else "tela_rest_v2"
    return f"{pet}_sheet_v1"


def inspect_banks(files, out):
    rows = []
    for pet in PETS:
        files.update(extras(pet))
        for stage in ("baby", "adult"):
            folder = f"pets/{pet}" + ("/baby" if stage == "baby" else "")
            selected = active_bank(pet, stage)
            banks = [selected, "care_v1"]
            if pet == "tela" and stage == "adult":
                banks.extend(("tela_motion_v2", "tela_sheet_v1"))
            for bank in banks:
                data, path, rgba = load(pet, folder, bank, True)
                release, _, other = load(pet, folder, bank, False)
                equal = data == release and np.array_equal(rgba, other)
                files.update([path, path.with_suffix(".json")])
                key = dict(pet=pet, stage=stage, bank=bank, active=bank in (selected, "care_v1"),
                           variants_match=equal)
                for frame in data["frames"]:
                    row = inspect_cell(rgba, key, data, frame)
                    h, w = data["frameHeight"], data["frameWidth"]
                    y, x = divmod(frame["index"], data["columns"])
                    pixels = rgba[y*h:(y+1)*h, x*w:(x+1)*w]
                    cell = pixels[:, :, 3]
                    # Pale edges can also be intentional, especially on snow.
                    clear = np.pad(cell < 16, 1, constant_values=True)
                    edge = (cell >= 128) & (clear[1:-1, :-2] | clear[1:-1, 2:] |
                                            clear[:-2, 1:-1] | clear[2:, 1:-1])
                    rgb = pixels[:, :, :3]
                    pale = (rgb.min(axis=2) > 185) & (np.ptp(rgb, axis=2) < 25)
                    row["hard_edge"] = int(edge.sum())
                    row["pale_edge"] = int((edge & pale).sum())
                    row["top_run128"] = longest_run(cell[row["top"]] >= 128)
                    rows.append(row)
    write(out / "frames.csv", rows)
    for row in rows:
        check(row["variants_match"], row["bank"])
        if row["active"]:
            check(not row["sides"], (row["bank"], row["index"]))
        if row["stage"] == "adult" and row["pose"] in ("melt_recover", "climb_03"):
            check(row["top_run128"] < 20, (row["bank"], row["pose"], "flat cut"))
    for stage in ("baby", "adult"):
        edges = [r for r in rows if r["stage"] == stage and r["bank"] == "menta_sheet_v1"]
        ratio = sum(r["pale_edge"] for r in edges) / sum(r["hard_edge"] for r in edges)
        print(f"Menta {stage} pale hard edge: {ratio:.2%}")
        check(ratio < .10, "Menta matte")
    for active in (True, False):
        group = [r for r in rows if r["active"] == active]
        print(f"active={active}: {len(group)} cells, {sum(bool(r['sides']) for r in group)} touching an edge")
    print("Different banks between variants:", sorted({r["bank"] for r in rows if not r["variants_match"]}))


def longest_run(mask):
    ends = np.flatnonzero(np.diff(np.r_[False, mask, False]))
    return max(ends[1::2] - ends[::2], default=0)


def inspect_images(files, out):
    info = []
    for path in sorted(files):
        if path.suffix == ".json":
            continue
        alpha = read_image(path)[:, :, 3]
        mask = alpha > 16
        y, x = np.where(mask)
        check(len(x), path)
        columns = np.unique(x)
        runs = np.split(columns, np.flatnonzero(np.diff(columns) > 1) + 1)
        if path.name == "menta_bowl.webp":
            check(len(runs) == 1, "Detached piece next to Menta's bowl")
        bands = " ".join(f"{r[0]}-{r[-1]}({mask[:, r].sum()})" for r in runs)
        info.append(dict(path=path.relative_to(ROOT), width=alpha.shape[1], height=alpha.shape[0],
                         left=x.min(), top=y.min(), right=alpha.shape[1]-1-x.max(),
                         bottom=alpha.shape[0]-1-y.max(), column_ranges_and_area16=bands))
    write(out / "images.csv", info)


def inspect_objects(out):
    rows = []
    cuts = {}
    for line in (ROOT / "tools/companion/sources/fourth-group/rows.txt").read_text().splitlines():
        name, top, cut, *_ = line.split()
        cuts[name, int(top) // 627] = int(cut)
    for pet in PETS:
        path = ROOT / f"tools/companion/sources/fourth-group/starters-{pet}.png"
        rgba = read_image(path)
        # Reproduce the extractor's rejection of the pale veil on Tela's sheet.
        alpha = rgba[:, :, 3]
        if pet == "tela":
            keep = (alpha >= 96) & ((alpha >= 190) | (np.ptp(rgba[:, :, :3], axis=2) >= 24))
            alpha = np.where(keep, alpha, 0)
        for axis, image in (("x", alpha.T), ("y", alpha)):
            for half in (0, 1):
                mid = cuts.get((pet, half), 627) if axis == "x" else 627
                strip = image[:, half * (image.shape[1] // 2):None if half else image.shape[1] // 2]
                line = np.minimum(strip[mid - 1], strip[mid])
                blank = np.flatnonzero(strip.max(axis=1) <= 16)
                near = blank[np.abs(blank - mid) < mid // 3]
                rows.append(dict(pet=pet, axis=axis, half=half, coordinate=mid,
                                 crosses16=int((line > 16).sum()), crosses128=int((line >= 128).sum()),
                                 nearest_clear=int(near[np.argmin(abs(near-mid))]) if near.size else ""))
    write(out / "seams.csv", rows)
    check(all(r["crosses16"] == 0 for r in rows), "Source cut crosses artwork")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--out", type=Path, default=OUT)
    parser.add_argument("--debug-apk", type=Path)
    parser.add_argument("--aapt2", type=Path)
    args = parser.parse_args()
    args.out.mkdir(parents=True, exist_ok=True)
    files = set((SRC / "main/assets/home3d/care").glob("*.webp"))
    files.update((SRC / "main/assets/home3d/decor").glob("*.webp"))
    inspect_banks(files, args.out)
    inspect_images(files, args.out)
    inspect_objects(args.out)
    print(f"{len(files)} files inventoried")
    if args.debug_apk:
        verify(args.debug_apk, files, args.aapt2)


if __name__ == "__main__":
    main()
