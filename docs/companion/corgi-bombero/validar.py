"""Compara las doce poses con los atlas sin modificar los originales."""
import argparse
import hashlib
import json
from pathlib import Path

from PIL import Image

HERE = Path(__file__).resolve().parent
ASSETS = HERE.parents[2] / "app/src"
POSES = ("M0", "M20", "M22", "M11", "M3", "C19")
STAGES = {"bebe": "main/assets/pets/corgi/baby", "adulto": "carePreview/assets/pets/corgi"}
ALPHA = 8


def cell(sheet, n, columns, side):
    x, y = n % columns * side, n // columns * side
    return sheet.crop((x, y, x + side, y + side))


def bounds(image):
    # Umbral de medición. No se aplica a los PNG ni a la vista de la galería.
    return image.getchannel("A").point(lambda x: 255 if x >= ALPHA else 0).getbbox()


def check_silhouette(alpha):
    """Cuenta el área y rechaza islas visibles a partir del 50 % de opacidad."""
    w = alpha.width
    stride = w + 2  # Los píxeles de los dos extremos no son vecinos.
    pixels = {i // w * stride + i % w for i, a in enumerate(alpha.tobytes()) if a >= 128}
    area = len(pixels)
    assert area > 0
    offsets = tuple(d * stride + x for d in (-1, 0, 1) for x in (-1, 0, 1) if d or x)
    pending = [pixels.pop()]
    while pending:
        p = pending.pop()
        for offset in offsets:
            neighbor = p + offset
            if neighbor in pixels:
                pixels.remove(neighbor)
                pending.append(neighbor)
    assert not pixels, f"Hay {len(pixels)} píxeles separados de la primera silueta"
    return area


def inspect(stage, folder, variant):
    src = HERE / f"poses{variant}-{stage}.png"
    art = Image.open(src)
    base = Image.open(HERE.parent / "corgi-explorador" / f"base-{stage}.png")
    assert art.size == (1536, 1024) and art.mode == "RGBA"
    assert base.size == (768, 512)
    frames = {}
    for bank, name in (("M", "corgi_motion_v2"), ("C", "care_v1")):
        spec = json.loads((folder / f"{name}.json").read_text())
        assert spec["frameWidth"] == spec["frameHeight"] == 256
        frames[bank] = Image.open(folder / f"{name}.png"), spec["columns"]
    poses = {}
    for idx, pose in enumerate(POSES):
        atlas, cols = frames[pose[0]]
        original = cell(atlas, int(pose[1:]), cols, 256)
        # La base adulta coincide al premultiplicar el color por el alfa.
        assert original.convert("RGBa").tobytes() == cell(base, idx, 3, 256).convert("RGBa").tobytes()
        sample = cell(art, idx, 3, 512)
        alpha = sample.getchannel("A")
        edge = max(alpha.crop(r).getextrema()[1] for r in (
            (0, 0, 1, 512), (511, 0, 512, 512), (0, 0, 512, 1), (0, 511, 512, 512)))
        x, y, right, bottom = bounds(sample)
        l, t, r, b = bounds(original)
        margin = min(x, y, 512 - right, 512 - bottom)
        assert margin >= 8 and edge <= 1, (stage, pose, margin, edge)
        assert right - x > 180 and bottom - y > 180
        # Calibración exclusiva del visor estático. El atlas de juego no se modifica.
        scale = min((b - t) / (bottom - y), (r - l) / (right - x))
        dx = ((l + r) - (x + right) * scale) / 2
        dy = b - bottom * scale
        poses[pose] = dict(base=[l, t, r, b], dibujo=[x, y, right, bottom], margen=margin,
                           alfaBorde=edge, areaVisible=check_silhouette(alpha),
                           visor=[round(v, 5) for v in (scale, dx, dy)])
        print(stage, pose, "margen", margin, "alfa del borde", edge,
              "alto de referencia", b-t, "alto en visor", round((bottom-y)*scale, 1))
    return dict(archivo=src.name, sha256=hashlib.sha256(src.read_bytes()).hexdigest(), poses=poses)


def validate(variant):
    data = {stage: inspect(stage, ASSETS / folder, variant) for stage, folder in STAGES.items()}
    for pose in POSES:
        dims = {}
        for stage, growth in (("bebe", .73), ("adulto", 1)):
            p = data[stage]["poses"][pose]
            x, y, right, bottom = p["dibujo"]
            s = p["visor"][0] * growth
            dims[stage] = ((right-x)*s, (bottom-y)*s, p["areaVisible"]*s*s)
        assert all(b < a for b, a in zip(dims["bebe"], dims["adulto"])), pose
    # Cargable directamente desde file://, sin servidor ni peticiones de red.
    (HERE / f"medidas{variant}.js").write_text("const medidas = " + json.dumps(data, indent=2) + ";\n")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--rojo", action="store_true", help="Validar la alternativa anterior")
    validate("" if parser.parse_args().rojo else "-rescate")
