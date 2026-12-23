#!/usr/bin/env python3
"""Build the Corgi baby visual pack from the reviewed generation boards.

Outputs:
  app/src/main/assets/pets/corgi/baby/care_v1.{png,json}
  app/src/main/assets/pets/corgi/baby/corgi_motion_v2.{png,json}
  app/src/main/res/drawable-xxhdpi/pet_corgi_baby.png
  tools/corgi_baby/review/*.png (contact sheets for visual review)
  tools/corgi_baby/build_report.json

Run from the repository root: python3 tools/corgi_baby/build_pack.py
"""
from __future__ import annotations

import hashlib
import json
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw


ROOT = Path(__file__).resolve().parents[2]
RAW = ROOT / "tools/corgi_baby/raw"
REVIEW = ROOT / "tools/corgi_baby/review"
REPORT = ROOT / "tools/corgi_baby/build_report.json"
OUT = ROOT / "app/src/main/assets/pets/corgi/baby"
ADULT = ROOT / "app/src/carePreview/assets/pets/corgi"
ICON = ROOT / "app/src/main/res/drawable-xxhdpi/pet_corgi_baby.png"

CELL = 256
CARE_PADDING = 16
MOTION_BASELINE = 247
MOTION_MAX_WIDTH = 238
MOTION_MAX_HEIGHT = 224
ALPHA_CUT = 8

# The behavior board arrives on an opaque white background with soft, warm
# ground shadows. A plain white flood leaves those shadows baked into the
# sprites, so the behavior board uses a two-zone exterior flood: above the
# floor band the strict white/neutral barrier protects the pale tail tip, and
# from the floor band down a looser barrier lets the shadow pass while the
# dark outline still protects paws, bone, dirt and belly fur.
FLOOR_SHADOW_ROW = 300
UPPER_SAT = 38
UPPER_DARK = 170
FLOOR_SAT = 60
FLOOR_DARK = 150

# Motion frames follow the adult Corgi contract exactly: same 23 frame indices,
# same clips, same CorgiArtworkScale camera corrections. The target heights are
# the adult frame content heights in a 256 cell, so the existing Home/Corgi
# metrics keep working while every visible pixel comes from the baby boards.
MOTION_PLAN = [
    # (source board, cell index, target content height, frame name)
    ("turn", 0, 180, "stand_alert"),
    ("turn", 0, 180, "stand_alert_unused"),
    ("behavior", 0, 172, "play_bow"),
    ("behavior", 1, 124, "sniff"),
    ("behavior", 2, 189, "dig"),
    ("behavior", 3, 182, "bone"),
    ("sit", 3, 207, "rest_open"),
    ("sit", 5, 207, "rest_closed"),
    ("behavior", 4, 204, "belly_rub"),
    ("turn", 0, 180, "stand_alert_unused_2"),
    ("walk", 0, 208, "walk_0"),
    ("walk", 1, 220, "walk_1"),
    ("walk", 2, 205, "walk_2"),
    ("walk", 3, 213, "walk_3"),
    ("sit", 0, 182, "sit_stand"),
    ("sit", 1, 176, "sit_lower_1"),
    ("sit", 2, 176, "sit_lower_2"),
    ("sit", 3, 182, "sit_open"),
    ("sit", 4, 182, "sit_half_lid"),
    ("sit", 5, 182, "sit_closed"),
    ("turn", 1, 174, "turn_1"),
    ("turn", 2, 181, "turn_2"),
    ("turn", 3, 181, "turn_3"),
]

BOARDS = {
    "walk": ("walk-board.png", 2, 2),
    "turn": ("turn-board.png", 2, 2),
    "sit": ("sit-board.png", 3, 2),
    "behavior": ("behavior-board.png", 3, 2),
}


def sha256(path: Path) -> str:
    return hashlib.sha256(path.read_bytes()).hexdigest()


def exterior_flood(passable: np.ndarray) -> np.ndarray:
    """True for border-connected passable pixels (padded border = passable)."""
    padded = np.pad(passable.astype(np.uint8) * 255, 1, constant_values=255)
    flood = Image.fromarray(padded).copy()
    ImageDraw.floodfill(flood, (0, 0), 128)
    return np.asarray(flood)[1:-1, 1:-1] == 128


def clean_board(image: Image.Image, *, floor_shadow: bool = False) -> Image.Image:
    """Return RGBA with a transparent exterior. RGBA sources keep their alpha."""
    rgba = image.convert("RGBA")
    alpha = np.asarray(rgba.getchannel("A"))
    if (alpha == 0).mean() > 0.01:
        return rgba
    rgb = np.asarray(image.convert("RGB"))
    if floor_shadow:
        values = rgb.astype(np.int16)
        maximum = values.max(axis=2)
        minimum = values.min(axis=2)
        saturation = maximum - minimum
        rows = np.arange(rgb.shape[0])[:, None]
        barrier = np.where(
            rows < FLOOR_SHADOW_ROW,
            (saturation > UPPER_SAT) | (maximum < UPPER_DARK),
            (saturation > FLOOR_SAT) | (maximum < FLOOR_DARK),
        )
        exterior = exterior_flood(~barrier)
    else:
        neutral = rgb.max(axis=2).astype(int) - rgb.min(axis=2).astype(int) < 6
        candidate = neutral & (rgb.min(axis=2) >= 228)
        exterior = exterior_flood(candidate)
    out = np.dstack((rgb, np.where(exterior, 0, 255).astype(np.uint8)))
    out[exterior, :3] = 0
    return Image.fromarray(out)


def find_cuts(occupancy: np.ndarray, count: int) -> list[int]:
    extent = len(occupancy)
    cuts = [0]
    for index in range(1, count):
        center = round(extent * index / count)
        radius = round(extent / count * 0.40)
        candidates = np.arange(center - radius, center + radius + 1)
        scores = occupancy[candidates] * 1000 + abs(candidates - center)
        cuts.append(int(candidates[np.argmin(scores)]))
    return cuts + [extent]


def alpha_rect(image: Image.Image) -> tuple[int, int, int, int]:
    mask = np.asarray(image.getchannel("A")) > ALPHA_CUT
    ys, xs = np.where(mask)
    if not len(xs):
        raise ValueError("Empty frame")
    return int(xs.min()), int(ys.min()), int(xs.max() + 1), int(ys.max() + 1)


def split_board(name: str) -> list[Image.Image]:
    filename, cols, rows = BOARDS[name]
    board = clean_board(Image.open(RAW / filename), floor_shadow=(name == "behavior"))
    mask = np.asarray(board.getchannel("A")) > ALPHA_CUT
    row_cuts = find_cuts(mask.sum(axis=1), rows)
    cells: list[Image.Image] = []
    for top, bottom in zip(row_cuts, row_cuts[1:]):
        col_cuts = find_cuts(mask[top:bottom].sum(axis=0), cols)
        for left, right in zip(col_cuts, col_cuts[1:]):
            cell = board.crop((left, top, right, bottom))
            x0, y0, x1, y1 = alpha_rect(cell)
            cells.append(cell.crop((x0, y0, x1, y1)))
    expected = cols * rows
    if len(cells) != expected:
        raise ValueError(f"{filename}: expected {expected} cells, got {len(cells)}")
    return cells


def paste_frame(sprite: Image.Image, x: int, y: int) -> Image.Image:
    frame = Image.new("RGBA", (CELL, CELL), (0, 0, 0, 0))
    frame.alpha_composite(sprite, (x, y))
    return frame


def fit_motion_cell(cell: Image.Image, target_height: int) -> Image.Image:
    width, height = cell.size
    scale = min(target_height / height, MOTION_MAX_WIDTH / width, MOTION_MAX_HEIGHT / height)
    new_width = max(1, round(width * scale))
    new_height = max(1, round(height * scale))
    sprite = cell.resize((new_width, new_height), Image.Resampling.LANCZOS)
    return paste_frame(sprite, (CELL - new_width) // 2, MOTION_BASELINE - new_height)


def build_icon() -> dict:
    source = Image.open(RAW / "identity-corgi-baby.png").convert("RGBA")
    # Full body like the other baby catalog icons. The previous head-and-chest
    # crop (96, 0, 928, 832) cut the paws at the canvas bottom and pushed the
    # character out of the circular avatar; fit the complete character with the
    # same 25-ish px margins other catalog icons use.
    x0, y0, x1, y1 = alpha_rect(source)
    sprite = source.crop((x0, y0, x1, y1))
    target_height = 460
    scale = min(target_height / sprite.height, target_height / sprite.width)
    width = max(1, round(sprite.width * scale))
    height = max(1, round(sprite.height * scale))
    sprite = sprite.resize((width, height), Image.Resampling.LANCZOS)
    canvas = Image.new("RGBA", (512, 512), (0, 0, 0, 0))
    canvas.alpha_composite(sprite, ((512 - width) // 2, (512 - height) // 2))
    ICON.parent.mkdir(parents=True, exist_ok=True)
    canvas.save(ICON, optimize=True)
    return {"path": str(ICON.relative_to(ROOT)), "size": [512, 512], "sha256": sha256(ICON)}


def build_care() -> dict:
    board = clean_board(Image.open(RAW / "care-board.png"))
    mask = np.asarray(board.getchannel("A")) > ALPHA_CUT
    row_cuts = find_cuts(mask.sum(axis=1), 6)
    cells: list[Image.Image] = []
    for top, bottom in zip(row_cuts, row_cuts[1:]):
        col_cuts = find_cuts(mask[top:bottom].sum(axis=0), 4)
        for left, right in zip(col_cuts, col_cuts[1:]):
            cell = board.crop((left, top, right, bottom))
            x0, y0, x1, y1 = alpha_rect(cell)
            cells.append(cell.crop((x0, y0, x1, y1)))
    if len(cells) != 24:
        raise ValueError(f"care-board.png: expected 24 cells, got {len(cells)}")

    scale = (CELL - 2 * CARE_PADDING) / max(max(cell.size) for cell in cells)
    atlas = Image.new("RGBA", (CELL * 4, CELL * 6), (0, 0, 0, 0))
    baby_rects: list[tuple[int, int, int, int]] = []
    for index, cell in enumerate(cells):
        size = (round(cell.width * scale), round(cell.height * scale))
        sprite = cell.resize(size, Image.Resampling.LANCZOS)
        offset = ((CELL - size[0]) // 2, CELL - CARE_PADDING - size[1])
        atlas.alpha_composite(sprite, (index % 4 * CELL + offset[0], index // 4 * CELL + offset[1]))
        frame = Image.new("RGBA", (CELL, CELL), (0, 0, 0, 0))
        frame.alpha_composite(sprite, offset)
        baby_rects.append(alpha_rect(frame))

    # Carry the reviewed adult anchor landmarks over by pose: each landmark keeps
    # its position relative to the character content box. Ground is recomputed
    # from the baby content baseline so props sit on the floor.
    adult = json.loads((ADULT / "care_v1.json").read_text())
    adult_atlas = Image.open(ADULT / "care_v1.png").convert("RGBA")
    adult_rects: list[tuple[int, int, int, int]] = []
    for index in range(24):
        cell = adult_atlas.crop((index % 4 * CELL, index // 4 * CELL, index % 4 * CELL + CELL, index // 4 * CELL + CELL))
        adult_rects.append(alpha_rect(cell))

    anchors = []
    for index in range(24):
        adult_anchor = adult["anchors"][index]
        ar = adult_rects[index]
        br = baby_rects[index]
        mapped: dict[str, list[float]] = {}
        for name in ("mouth", "head", "body"):
            ax, ay = adult_anchor[name]
            u = ((ax * CELL) - ar[0]) / (ar[2] - ar[0])
            v = ((ay * CELL) - ar[1]) / (ar[3] - ar[1])
            u = min(1.0, max(0.0, u))
            v = min(1.0, max(0.0, v))
            bx = br[0] + u * (br[2] - br[0])
            by = br[1] + v * (br[3] - br[1])
            mapped[name] = [round(bx / CELL, 5), round(by / CELL, 5)]
        mapped["ground"] = [round((br[0] + br[2]) / 2 / CELL, 5), round(br[3] / CELL, 5)]
        anchors.append({name: mapped[name] for name in ("mouth", "head", "body", "ground")})

    spec = dict(adult)
    spec["atlasPath"] = "pets/corgi/baby/care_v1.png"
    spec["anchors"] = anchors
    OUT.mkdir(parents=True, exist_ok=True)
    atlas.save(OUT / "care_v1.png", optimize=True)
    (OUT / "care_v1.json").write_text(json.dumps(spec, indent=2, ensure_ascii=False) + "\n")

    review = Image.new("RGB", (4 * 280, 6 * 290), (242, 233, 247))
    draw = ImageDraw.Draw(review)
    colors = {"mouth": (230, 40, 60), "head": (50, 100, 240), "body": (30, 160, 80), "ground": (140, 70, 190)}
    for index, frame in enumerate([atlas.crop((i % 4 * CELL, i // 4 * CELL, i % 4 * CELL + CELL, i // 4 * CELL + CELL)) for i in range(24)]):
        x, y = index % 4 * 280 + 12, index // 4 * 290 + 24
        review.paste(frame, (x, y), frame)
        draw.text((x, y - 20), f"{index}", fill=(20, 20, 20))
        for name, color in colors.items():
            px, py = anchors[index][name]
            draw.ellipse((x + px * CELL - 4, y + py * CELL - 4, x + px * CELL + 4, y + py * CELL + 4), fill=color)
    review.save(REVIEW / "care_v1-contact.png")

    return {
        "atlas": {"path": str((OUT / "care_v1.png").relative_to(ROOT)), "sha256": sha256(OUT / "care_v1.png")},
        "spec": {"path": str((OUT / "care_v1.json").relative_to(ROOT)), "sha256": sha256(OUT / "care_v1.json")},
        "frames": 24,
        "anchors": anchors,
    }


def build_motion() -> dict:
    sources = {name: split_board(name) for name in BOARDS}
    atlas = Image.new("RGBA", (CELL * 4, CELL * 6), (0, 0, 0, 0))
    frames = []
    rects = []
    for index, (board_name, cell_index, target_height, name) in enumerate(MOTION_PLAN):
        frame = fit_motion_cell(sources[board_name][cell_index], target_height)
        rects.append(alpha_rect(frame))
        atlas.alpha_composite(frame, (index % 4 * CELL, index // 4 * CELL))
        frames.append({
            "index": index,
            "name": name,
            "sourceHint": f"raw/{BOARDS[board_name][0]}#{cell_index}",
        })

    adult = json.loads((ADULT / "corgi_motion_v2.json").read_text())
    spec = {
        "version": adult.get("version", 2),
        "petId": "corgi",
        "atlasPath": "pets/corgi/baby/corgi_motion_v2.png",
        "frameWidth": CELL,
        "frameHeight": CELL,
        "columns": 4,
        "rows": 6,
        "frameCount": 23,
        "pivot": {"x": 128, "y": 128},
        "renderHints": adult["renderHints"],
        "clips": adult["clips"],
        "frames": frames,
    }
    OUT.mkdir(parents=True, exist_ok=True)
    atlas.save(OUT / "corgi_motion_v2.png", optimize=True)
    (OUT / "corgi_motion_v2.json").write_text(json.dumps(spec, indent=2, ensure_ascii=False) + "\n")

    review = Image.new("RGB", (4 * 280, 6 * 290), (242, 233, 247))
    draw = ImageDraw.Draw(review)
    for index in range(23):
        frame = atlas.crop((index % 4 * CELL, index // 4 * CELL, index % 4 * CELL + CELL, index // 4 * CELL + CELL))
        x, y = index % 4 * 280 + 12, index // 4 * 290 + 24
        review.paste(frame, (x, y), frame)
        draw.text((x, y - 20), f"{index} {frames[index]['name']}", fill=(20, 20, 20))
    review.save(REVIEW / "motion-contact.png")

    return {
        "atlas": {"path": str((OUT / "corgi_motion_v2.png").relative_to(ROOT)), "sha256": sha256(OUT / "corgi_motion_v2.png")},
        "spec": {"path": str((OUT / "corgi_motion_v2.json").relative_to(ROOT)), "sha256": sha256(OUT / "corgi_motion_v2.json")},
        "frames": 23,
        "frame_rects": rects,
    }


def main() -> None:
    REVIEW.mkdir(parents=True, exist_ok=True)
    care = build_care()
    motion = build_motion()
    icon = build_icon()
    report = {
        "generatedBy": "tools/corgi_baby/build_pack.py",
        "raw": {
            "care": "raw/care-board.png",
            "walk": "raw/walk-board.png",
            "turn": "raw/turn-board.png",
            "sit": "raw/sit-board.png",
            "behavior": "raw/behavior-board.png",
            "identity": "raw/identity-corgi-baby.png",
        },
        "care": care,
        "motion": motion,
        "icon": icon,
    }
    REPORT.write_text(json.dumps(report, indent=2, ensure_ascii=False) + "\n")
    print("Built Corgi baby pack:")
    for item in (care["atlas"], care["spec"], motion["atlas"], motion["spec"], icon):
        print(" ", item["path"], item["sha256"][:16])
    print("  motion frames:", motion["frames"], "| care frames:", care["frames"])


if __name__ == "__main__":
    main()
