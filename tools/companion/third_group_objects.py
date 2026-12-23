"""Source grid for the starter props and shared star shelf. Coordinates are exclusive."""
from pathlib import Path
import subprocess
import sys

import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
SOURCES = ROOT / "tools/companion/sources/third-group"
OUT = ROOT / "app/src/main/assets/home3d"
SHEETS = {
    "bloop": ROOT / "tools/bloop_objects_3d/raw/objects-sheet.png",
    "angel": SOURCES / "starters-angel.png",
    "diablillo": SOURCES / "starters-diablillo.png",
    "decor-display-v2": SOURCES / "decor-display-v2.png",
}
# axis, half (left/right for y, top/bottom for x) -> gap between silhouettes.
CUTS = {
    "bloop": {("y", 0): 587, ("y", 1): 571},
    "angel": {("y", 1): 591},
    "diablillo": {("x", 0): 670},
    "decor-display-v2": {("y", 1): 588},
}
# Row-major order. Keep the existing exports of the unaffected cells.
TARGETS = {
    "bloop": ("bed", "bowl", "toy", "signature"),
    "angel": (None, "toy", None, "signature"),
    "diablillo": ("bed", None, None, None),
    "decor-display-v2": (None, None, None, "star_shelf"),
}


def export(sheet):
    path = SHEETS[sheet]
    alpha = np.asarray(Image.open(path).getchannel("A"))
    if alpha.shape != (1254, 1254):
        raise ValueError(f"{path}: review grid for new source size")
    for index, name in enumerate(TARGETS[sheet]):
        if not name:
            continue
        row, col = divmod(index, 2)
        x = CUTS[sheet].get(("x", row), 627)
        y = CUTS[sheet].get(("y", col), 627)
        left, right = (x, 1254) if col else (0, x)
        top, bottom = (y, 1254) if row else (0, y)
        cell = alpha[top:bottom, left:right]
        if max(cell[[0, -1]].max(), cell[:, [0, -1]].max()) > 16:
            raise ValueError(f"{sheet} {name}: source cut touches artwork")
        yy, xx = np.where(cell > 8)
        # Keep a guard around soft shadows and highlights during downsampling.
        x0, x1 = max(0, xx.min()-3), min(cell.shape[1], xx.max()+4)
        y0, y1 = max(0, yy.min()-3), min(cell.shape[0], yy.max()+4)
        region = f"{x1-x0}x{y1-y0}+{left+x0}+{top+y0}"
        target = OUT / (f"decor/{name}.webp" if sheet.startswith("decor-") else f"starters/{sheet}_{name}.webp")
        layout = (["-resize", "176x176", "-gravity", "center"] if sheet == "bloop" else
                  ["-resize", "172x172", "-gravity", "south", "-extent", "192x182", "-gravity", "north"])
        subprocess.run(["magick", path, "-crop", region, "+repage", "-background", "none",
                        "-filter", "Lanczos", *layout, "-extent", "192x192",
                        "-define", "webp:method=6", "-quality", "92", target], check=True)
        print(target.relative_to(ROOT), region)


if __name__ == "__main__":
    for key in sys.argv[1:] or SHEETS:
        export(key)
