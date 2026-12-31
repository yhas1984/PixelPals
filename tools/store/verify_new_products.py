"""Check the proposal, pilot catalogues and optional OnePlus evidence without opening any private data."""
import argparse
import csv
import json
from collections import Counter
from itertools import product
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
DOC = ROOT / "docs/monetizacion/personalizacion/nuevos-productos"
ASSETS = ROOT / "app/src/main/assets"
PETS = "CORGI GINGER LUMI MOKI TARO PATITO BLOOP ANGEL DIABLILLO YUKI MENTA TELA".split()
WAVES = {
    "1": (6, 490), "2": (18, 1380), "3": (12, 1560), "4": (8, 1150), "5": (4, 1040),
    "6A": (3, 880), "6B": (3, 860), "6C": (3, 890), "6D": (3, 950),
}
COLLECTIONS = {
    "spring": (["R01", "A03", "E03", "T04"], 265),
    "lagoon": (["R02", "E04", "J02", "H03"], 560),
    "inventions": (["A04", "R06", "J03", "H04"], 630),
    "winter": (["A01", "E06", "J07", "H02"], 610),
}


def require(ok, message):
    if not ok:
        raise ValueError(message)


def image(path, w, h):
    with path.open("rb") as stream:
        header = stream.read(24)
    require(header[:8] == bytes.fromhex("89504e470d0a1a0a") and
            tuple(int.from_bytes(header[i:i+4], "big") for i in (16, 20)) == (w, h), path)


def verify_plan():
    with (DOC / "catalogo-propuesto.csv").open(encoding="utf-8-sig") as file:
        records = list(csv.DictReader(file))
    prices = {r["codigo"]: int(r["precio_monedas"]) for r in records}
    ids = {r["id_propuesto"] for r in records}
    require(len(records) == len(ids) == len(prices) == 60 and sum(prices.values()) == 9200, "Count or price")
    for phase, target in WAVES.items():
        subset = [r for r in records if r["fase"] == phase]
        require((len(subset), sum(prices[r["codigo"]] for r in subset)) == target, phase)
    for r in records:
        prefix = r["codigo"][0]
        require(bool(r["nombre_en"] and r["nombre_es"] and r["criterio_qa"]), r["codigo"])
        require(r["etapas"] == "Bebé y adulto", r["codigo"])
        home_only = prefix == "H" or r["codigo"] == "J08"
        require(home_only == (r["superficies"] == "Inicio"), r["codigo"])
        require((prefix in "GL") == (r["alcance_compra"] != "Las 12"), r["codigo"])
    for family in "GL":
        specific = Counter(r["alcance_compra"].upper().replace("Á", "A") for r in records if r["codigo"][0] == family)
        require(specific == Counter(PETS), family)
    for name, (pieces, total) in COLLECTIONS.items():
        require(len(set(pieces)) == 4 and sum(prices[k] for k in pieces) == total, name)
    print("Plan validado. 60 referencias, 9.200 monedas, 4 colecciones.")
    return [r for r in records if r["fase"] == "1"]


def verify_catalogue(pilot):
    previous = None
    for language, suffix in (("es", ""), ("en", "_en")):
        path = ASSETS / f"cosmetics_catalog{suffix}.json"
        data = json.loads(path.read_text(encoding="utf-8"))["cosmetics"]
        by_id = {i["id"]: i for i in data}
        require(len(data) == len(by_id) == len({i["productId"] for i in data}), f"Duplicate in {language}")
        identity = {k: (v["productId"], v["coinPrice"], v["effect"]) for k, v in by_id.items()}
        require(previous is None or previous == identity, "ES/EN SKU, effect or price mismatch")
        previous = identity
        for r in pilot:
            sku = r["id_propuesto"]
            item = by_id[sku]
            require(item["productId"] == "cos_" + sku, sku)
            require(item["displayName"] == r[f"nombre_{language}"] and item["description"].strip(), sku)
            require(item["coinPrice"] == int(r["precio_monedas"]), sku)
            require(item["effect"]["type"] == sku.split("_")[0], sku)
            if sku.startswith("aura_"):
                vector = ROOT / "app/src/main/res/drawable" / (sku.replace("aura_", "extra_") + ".xml")
                require(vector.is_file() and item["effect"]["count"] in (2, 3), sku)
    print("Piloto validado. Seis productos con los mismos precios, IDs y efectos en ES y EN.")


def verify_device(folder, pilot):
    expected = set(product(PETS, ["BABY", "ADULT"], ["false", "true"],
                           ["Home", "Desktop"], [r["id_propuesto"] for r in pilot]))
    with (folder / "pilot/matrix.tsv").open(encoding="utf-8") as file:
        for row in csv.DictReader(file, delimiter="\t"):
            key = tuple(row[k] for k in ["pet", "stage", "look", "surface", "item"])
            require(key in expected and int(row["changedPixels"]) >= 10, key)
            expected.remove(key)
    require(not expected, f"{len(expected)} missing samples")
    for name in PETS:
        require((folder / "pilot" / f"{name}.png").is_file(), name)
    print("576 diferencias visibles con respecto a la misma pose, 12 láminas.")
    if any((folder / "pilot").glob("*-moments.png")):
        for name in PETS:
            path = folder / "pilot" / f"{name}-moments.png"
            with path.open("rb") as stream:
                header = stream.read(24)
            require(header[:8] == b"\x89PNG\r\n\x1a\n" and
                    int.from_bytes(header[16:20], "big") == 2616 and
                    int.from_bytes(header[20:24], "big") == 1920, str(path))
        print("12 láminas de secuencias con 5 momentos por combinación.")
    if not (folder / "styles").is_dir():
        return
    variants = set(product(PETS, ["baby", "adult"], ["base", "look"]))
    for mark in (folder / "styles").glob("*.ok"):
        key = tuple(mark.stem.split("-")[1:])
        require(mark.read_text() == "home,desktop" and key in variants, str(mark))
        for host in ["home", "desktop"]:
            require(mark.with_name(f"{mark.stem}-{host}.png").stat().st_size > 100, str(mark))
        variants.remove(key)
    require(not variants, f"{len(variants)} missing launcher visits")
    print("48 recorridos en ventana real con sus 96 capturas.")


def verify_wardrobe(folder):
    from instrumentation_result import check_run
    for method in ("confirmTwiceAndSelect", "restartGrowAndRestore",
                   "failedSelectionCanRetryWithoutPayingAgain", "failedGrantRollsBackDebit"):
        check_run(folder / method / "log.txt", method)
    print("Cuatro casos de dos prendas con cobro en monedas y recuperación.")


def verify_glasshouse(folder, full=False):
    from instrumentation_result import check_run
    check_run(folder / "log.txt", "compareRoomAndVisits")
    expected = set(product(PETS, ["BABY", "ADULT"], ["false", "true"]))
    with (folder / "visits.tsv").open(encoding="utf-8") as file:
        for row in csv.DictReader(file, delimiter="\t"):
            key = row["pet"], row["stage"], row["look"]
            require(key in expected and row["slots"] == "15" and 0 < int(row["frames"]) < 950, key)
            if full:
                require(row.get("placed") == row["slots"], f"Missing placement for {key}")
            expected.remove(key)
    require(not expected, f"{len(expected)} missing room visits")
    for name in [*PETS, "grid"]:
        with (folder / f"{name}.png").open("rb") as stream:
            header = stream.read(24)
        dimensions = tuple(int.from_bytes(header[i:i+4], "big") for i in (16, 20))
        require(header[:8] == bytes.fromhex("89504e470d0a1a0a") and
                dimensions == ((1000, 760) if name == "grid" else (1650, 1410)), name)
    print("Invernadero de prueba. 48 recorridos, 15 posiciones y 12 láminas.",
          "15 objetos en cada recorrido." if full else "")


def verify_theme_profiles(folder):
    """Check cold starts, mixed ownership choices and the fallback wall in the H01 study."""
    from instrumentation_result import check_run
    for method in ("acquireAndSelect", "restoreAndChange", "delayedArtworkCannotReplaceALaterChoice",
                   "unavailableThemeRecoversTheFreeRoom", "compareRoomAndVisits"):
        check_run(folder / method / "log.txt", method)
    verify_glasshouse(folder, full=True)
    steps = ["bought", "mixed", "restart", "reversed", "legacy", "unowned", "restored",
             "missing", "all", "delayed", "fallback", "loaded", "played"]
    missing = set(product(steps, PETS))
    selected, bases = set(), {}
    with (folder / "persistence.tsv").open(encoding="utf-8") as file:
        for record in csv.DictReader(file, delimiter="\t"):
            key = record["step"], record["pet"]
            require(key in missing and record["coins"] == "37" and record["slots"] == "15", record)
            missing.remove(key)
            step, pet = key
            require(bases.setdefault(pet, record["base"]) == record["base"], key)
            require(record["theme"] in ("original", "room_conservatory"), key)
            if record["theme"] == "room_conservatory":
                selected.add(key)
    require(not missing and set(bases.values()) == {"COZY", "GARDEN", "NIGHT"}, missing)
    mixed = {p for p in PETS if ("mixed", p) in selected}
    require(len(mixed) == 6, mixed)
    for step in steps:
        if step == "bought":
            expected = set()
        elif step in ("reversed", "legacy", "unowned"):
            expected = set(PETS) - mixed
        elif step in ("mixed", "restart", "restored", "missing"):
            expected = mixed
        else:
            expected = set(PETS)
        require({p for p in PETS if (step, p) in selected} == expected, step)
    variants = set(product(PETS, ["BABY", "ADULT"]))
    with (folder / "fallback.tsv").open(encoding="utf-8") as file:
        for row in csv.DictReader(file, delimiter="\t"):
            key = row["pet"], row["stage"]
            require(key in variants and row["base"] == bases[key[0]], row)
            variants.remove(key)
            require(135000 < int(row["different"]) <= 270000 and
                    267300 <= int(row["restored"]) <= 270000, row)
    require(not variants, variants)
    require((folder / "fallback.png").stat().st_size > 100, "Missing fallback comparison")
    print("H01. Una compra, 156 controles de perfil y 24 comparaciones de recuperación.")


def verify_toys(folder):
    from instrumentation_result import check_run
    check_run(folder / "log.txt", "compareToys")
    variants = set(product(["BABY", "ADULT"], ["false", "true"]))
    expected = set(product(variants, ["toy_roly", "toy_spinner"], ["false", "true"]))
    landmarks = {}
    with (folder / "visits.tsv").open(encoding="utf-8") as file:
        for row in csv.DictReader(file, delimiter="\t"):
            key = (row["stage"], row["look"]), row["toy"], row["left"]
            require(key in expected and 0 < int(row["frames"]) < 480, key)
            require(0 <= float(row["gap"]) < .2 and abs(int(row["pixelGap"])) <= 2, key)
            require(0 <= int(row["overlap"]) <= 18 and int(row["otherOverlap"]) == 0, key)
            anchor = float(row["reach"]), float(row["height"])
            require(anchor == landmarks.setdefault(row["stage"], anchor), f"Landmark changed for {key}")
            expected.remove(key)
    require(not expected, f"Missing toy visits: {expected}")
    require(all(b < a for b, a in zip(landmarks["BABY"], landmarks["ADULT"])), landmarks)
    for stage, look in variants:
        name = f"{stage}_{'base' if look == 'false' else 'look'}"
        with (folder / f"{name}.png").open("rb") as stream:
            header = stream.read(24)
        require(header[:8] == bytes.fromhex("89504e470d0a1a0a") and
                tuple(int.from_bytes(header[i:i+4], "big") for i in (16, 20)) == (1600, 1316), name)
    print("Corgi en Android. 16 contactos de bellota y peonza, cuatro láminas.")


def verify_toy_access(folder, with_top=False):
    items = ["toy_roly", "toy_stage"] + (["toy_spinner"] if with_top else [])
    expected = {"ownedToyCardsAndPickerAgree", "purchasesAllowPlacementButDoNotGrantCareOrAForbiddenVisit"}
    for language in ("es15", "en13"):
        root = folder / language
        lines = (root / "log.txt").read_text(encoding="utf-8").splitlines()
        methods = [line.split("test=")[1] for line in lines if line.startswith("INSTRUMENTATION_STATUS: test=")]
        require(len(methods) == 4 and set(methods) == expected and methods[::2] == methods[1::2], root)
        require([line.split(": ")[1] for line in lines if line.startswith("INSTRUMENTATION_STATUS_CODE: ")]
                == ["1", "0", "1", "0"], root)
        require([line for line in lines if line.startswith("INSTRUMENTATION_CODE: ")]
                == ["INSTRUMENTATION_CODE: -1"] and lines.count("OK (2 tests)") == 1, root)
        missing = set(product(PETS, ["BABY", "ADULT"], items))
        with (root / "room/access.tsv").open(encoding="utf-8") as file:
            for row in csv.DictReader(file, delimiter="\t"):
                key = row["pet"], row["stage"], row["item"]
                require(key in missing and row["coins"] == "17" and row["placed"] == "true", row)
                require(row["visit"] == ("true" if row["item"] != "toy_stage" else "false")
                        and row["care"] == "false", row)
                missing.remove(key)
        require(not missing, missing)
        for name in items + ["selector"]:
            with (root / "room" / (name + ".png")).open("rb") as stream:
                header = stream.read(24)
            require(header[:8] == b"\x89PNG\r\n\x1a\n" and int.from_bytes(header[16:20], "big") == 640
                    and int.from_bytes(header[20:24], "big") == 1136, (root, name))
    print(f"Juguetes. {24 * len(items)} controles por idioma, compra y restauración en Android, "
          f"{2 * (len(items) + 1)} capturas de fichas y selector.")


def verify_routes(folder):
    from instrumentation_result import check_run
    check_run(folder / "log.txt", "physicalRoutes")
    versions = set(product(("BABY", "ADULT"), ("true", "false"), ("toy_roly", "toy_spinner")))
    missing = set(product(versions, range(6)))
    with (folder / "visits.tsv").open(encoding="utf-8") as file:
        for record in csv.DictReader(file, delimiter="\t"):
            variant = record["stage"], record["look"], record["toy"]
            case = int(record["case"])
            key = variant, case
            require(key in missing and 0 < int(record["frames"]) < 620, record)
            blocked = case == 2
            require(int(record["blocked"]) == int(blocked), record)
            require(int(record["contact"]) == int(not blocked), record)
            steps = int(record["steps"])
            require((steps == 0 if blocked else steps > 0) and (case != 0 or steps > 1), record)
            require(record["faceLeft"] == ("null" if blocked else "true" if case in (1, 4, 5) else "false"), record)
            require(8 < float(record["peak"]) <= 24.01, record)
            missing.remove(key)
    require(not missing, missing)
    for stage, look, item in versions:
        name = f"{stage}_{'look' if look == 'true' else 'base'}-{item}"
        with (folder / f"{name}.png").open("rb") as stream:
            header = stream.read(24)
        require(header[:8] == bytes.fromhex("89504e470d0a1a0a") and
                tuple(int.from_bytes(header[i:i+4], "big") for i in (16, 20)) == (2000, 1980), name)
    print("Corgi en Inicio. 48 recorridos, 40 contactos y 8 reacciones sin desplazamiento.")


def verify_visits(folder):
    from instrumentation_result import check_run
    check_run(folder / "log.txt", "visitsAndInput")
    booleans = ("true", "false")
    missing = set(product(("BABY", "ADULT"), booleans, ("toy_roly", "toy_spinner"), booleans))
    with (folder / "visits.tsv").open(encoding="utf-8") as file:
        for record in csv.DictReader(file, delimiter="\t"):
            key = record["stage"], record["look"], record["toy"], record["left"]
            require(key in missing and record["input"] == "tap+drag", record)
            width = 71.48 if key[0] == "BABY" else 97.92
            require(abs(float(record["width"]) - width) < .02 and 53 <= int(record["ticks"]) <= 56, record)
            missing.remove(key)
    require(not missing, missing)
    for stage, look in product(("BABY", "ADULT"), ("base", "look")):
        with (folder / f"{stage}_{look}.png").open("rb") as stream:
            header = stream.read(24)
        require(header[:8] == bytes.fromhex("89504e470d0a1a0a") and
                tuple(int.from_bytes(header[i:i+4], "big") for i in (16, 20)) == (1800, 1440), folder)
    print("Corgi en PetView. 16 visitas de escritorio, 16 toques y 16 arrastres.")


def room_screens():
    names = ["shelf", "garden", "earning", "back", "cancel", "confirm", "applied", "home-glass", "home-original"]
    return names + [f"trial-{age}-{hour}" for age, hour in product(("BABY", "ADULT"), (9, 18, 22))]


def verify_room_store(folder):
    """Check all theme thumbnails and two complete UI checkout runs in the isolated app."""
    from instrumentation_result import check_run
    matrix = folder / "matrix"
    check_run(matrix / "log.txt", "roomMatrix")
    missing = set(product(PETS, ("BABY", "ADULT"), ("true", "false"), ("9", "18", "22")))
    with (matrix / "visits.tsv").open(encoding="utf-8") as file:
        for record in csv.DictReader(file, delimiter="\t"):
            key = tuple(record[k] for k in ("pet", "stage", "look", "hour"))
            require(key in missing and record["positions"] == "4", record)
            require(200 < int(record["actor"]) < 400 * 304 and
                    20000 < int(record["wall"]) <= 400 * 120, record)
            missing.remove(key)
    require(not missing, missing)

    for pet in PETS:
        image(matrix / f"{pet}.png", 1600, 1360)

    expected = [("preview", "194", "false", "false"),
                ("cancel", "200", "false", "false"),
                ("stale", "201", "false", "false"),
                ("purchase", "1", "true", "false"),
                ("active", "1", "true", "true"),
                ("removed", "1", "true", "false")]
    for language in ("en", "es"):
        directory = folder / language
        check_run(directory / "log.txt", "roomCheckoutPreservesFreeRoomAndPosition")
        with (directory / "checkout/room.tsv").open(encoding="utf-8") as file:
            rows = list(csv.DictReader(file, delimiter="\t"))
        require([(row["step"], row["coins"], row["owned"], row["selected"]) for row in rows] == expected, rows)
        require(all(row["positions"] == "4" and row["base"] == "GARDEN" for row in rows), rows)
        for name in room_screens():
            image(directory / "checkout" / (name + ".png"), 640, 1136)
    print("H01. 144 vistas, 48 comparaciones con Jardín y dos recorridos de compra, selección y retirada.")


def verify_sales(folder):
    from instrumentation_result import check_run
    steps = [("legacy", "000"), ("purchase", "111")] + [
        ("partial", mask) for mask in ("011", "101", "110", "001", "100", "010")
    ] + [("closed", "000"), ("resume", "111")]
    with (folder / "updates.tsv").open(encoding="utf-8") as file:
        rows = list(csv.DictReader(file, delimiter="\t"))
    require([(r["step"], r["mask"]) for r in rows] == steps, rows)
    for row in rows:
        mask, step = row["mask"], row["step"]
        name = f"{step}-{mask}"
        check_run(folder / f"{name}.txt", "changingTheSaleWindowKeepsPurchases")
        image(folder / f"sale-{name}.png", 640, 1136)
        image(folder / f"coins-{name}.png", 640, 1136)
        goal = "touch_ripple" if mask[0] == "1" else "-"
        require(row["goal"] == goal and row["pets"] == str(len(PETS)), row)
        require((row["coins"], row["owned"]) == (("960", "1") if step == "legacy" else ("750", "4")), row)
        require((int(row["offers"]), int(row["blocked"])) == (mask.count("1"), mask.count("0")), row)
    image(folder / "resume-review.png", 640, 1136)
    print("Ventas. Ocho combinaciones, diez arranques, cuatro compras y saldo conservado en las doce mascotas.")


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--evidence", type=Path)
    parser.add_argument("--wardrobe", type=Path)
    parser.add_argument("--glasshouse", type=Path)
    parser.add_argument("--full-room", type=Path)
    parser.add_argument("--theme-profiles", type=Path)
    parser.add_argument("--toys-android", type=Path)
    parser.add_argument("--toy-access", type=Path)
    parser.add_argument("--toy-routes", type=Path)
    parser.add_argument("--toy-commerce", type=Path)
    parser.add_argument("--toy-visits", type=Path)
    parser.add_argument("--room-store", type=Path)
    parser.add_argument("--sales", type=Path)
    args = parser.parse_args()
    products = verify_plan()
    verify_catalogue(products)
    if args.evidence:
        verify_device(args.evidence, products)
    if args.wardrobe:
        verify_wardrobe(args.wardrobe)
    if args.glasshouse:
        verify_glasshouse(args.glasshouse)
    if args.full_room:
        verify_glasshouse(args.full_room, full=True)
    if args.theme_profiles:
        verify_theme_profiles(args.theme_profiles)
    if args.toys_android:
        verify_toys(args.toys_android)
    if args.toy_access:
        verify_toy_access(args.toy_access)
    if args.toy_routes:
        verify_routes(args.toy_routes)
    if args.toy_commerce:
        verify_toy_access(args.toy_commerce, with_top=True)
    if args.toy_visits:
        verify_visits(args.toy_visits)
    if args.room_store:
        verify_room_store(args.room_store)
    if args.sales:
        verify_sales(args.sales)
