"""Bundle the existing Android pilot sheets without re-encoding them or sending review data."""
import argparse
from base64 import b64encode
import csv
from hashlib import sha256
from html import escape
from itertools import product
import json
from pathlib import Path
import struct

from verify_new_products import PETS, require, verify_plan, verify_catalogue, verify_device


def package(folder, output, device="el emulador Android 33"):
    pilot = verify_plan()
    verify_catalogue(pilot)
    verify_device(folder, pilot)
    table = folder / "pilot" / "matrix.tsv"
    with table.open(encoding="utf-8") as file:
        rows = list(csv.DictReader(file, delimiter="\t"))
    keys = ("pet", "stage", "look", "surface", "item")
    order = [r["item"] for r in rows[:6]]
    require(len(set(order)) == 6, "Expected six different products in the first row")
    by_id = {r["id_propuesto"]: r for r in pilot}
    products = [by_id[key] for key in order]
    # ProductsPilotDeviceTest uses different cell sizes for the stills and the five samples.
    # The matrix records the product order actually used for each sheet.
    for pet in PETS:
        actual = [tuple(r[k] for k in keys) for r in rows if r["pet"] == pet]
        require(actual == list(product([pet], ["BABY", "ADULT"], ["false", "true"],
                                       ["Home", "Desktop"], order)), f"Unexpected layout for {pet}")
    sheets, digest = {}, sha256(json.dumps(products, sort_keys=True).encode())
    for pet in PETS:
        sheets[pet] = []
        for suffix, size in (("", (1236, 1792)), ("-moments", (2616, 1920))):
            source = table.parent / f"{pet}{suffix}.png"
            png = source.read_bytes()
            require(png[:8] == b"\x89PNG\r\n\x1a\n" and struct.unpack(">II", png[16:24]) == size, str(source))
            digest.update(pet.encode() + png)
            sheets[pet].append(b64encode(png).decode("ascii"))
    review = {"revision": digest.hexdigest()[:16], "products": products, "sheets": sheets}
    template = Path(__file__).with_suffix(".html").read_text(encoding="utf-8")
    template = template.replace("__DEVICE__", escape(device))
    require(template.count("__REVIEW__") == 1, "Missing review data slot")
    data = json.dumps(review, ensure_ascii=False, separators=(",", ":")).replace("<", "\\u003c")
    output.parent.mkdir(exist_ok=True, parents=True)
    output.write_text(template.replace("__REVIEW__", data), encoding="utf-8")
    print(output, review["revision"], output.stat().st_size, "bytes")
    return review["revision"]


def check(output, browser_path, evidence, revision):
    from playwright.sync_api import sync_playwright
    evidence.mkdir(parents=True, exist_ok=True)
    with sync_playwright() as pw:
        browser = pw.chromium.launch(executable_path=browser_path, headless=True,
                                     args=["--disable-background-networking", "--disable-dev-shm-usage"])
        try:
            profile = browser.new_context(offline=True)
            page = profile.new_page()
            page.set_default_timeout(5000)
            errors = []
            page.on("pageerror", lambda e: errors.append(str(e)))
            page.goto(output.resolve().as_uri())
            for width in (320, 412, 1280):
                page.set_viewport_size({"width": width, "height": 850})
                page.locator("#pet").select_option("GINGER")
                page.locator("#products button").first.click()
                page.locator("#samples button").first.click()
                page.evaluate("async () => Promise.all(Array.from(document.images, img => img.decode()))")
                assert page.locator("#grid .frame").count() == 8
                assert page.evaluate("document.documentElement.scrollWidth <= innerWidth")
                page.screenshot(path=evidence / f"piloto-{width}.png", full_page=True)
                page.locator("#samples button").last.click()
                assert page.evaluate("document.documentElement.scrollWidth <= innerWidth")
            # Exercise each product and selector, verifying the coordinates inside the original PNG.
            for pet in PETS:
                page.locator("#pet").select_option(pet)
                page.evaluate("async () => Promise.all(Array.from(document.images, img => img.decode()))")
                page.evaluate("""() => {
                  for (const [col, btn] of [...document.querySelectorAll('#products button')].entries()) {
                    btn.click()
                    for (const [sample, phase] of [...document.querySelectorAll('#samples button')].entries()) {
                      phase.click()
                      const cells=[...document.querySelectorAll('#grid .frame')]
                      if (cells.length !== 8) throw Error('Missing rows')
                      for (const [row, cell] of cells.entries()) {
                        const src=cell.firstElementChild.style, size=sample?128:204
                        const x=sample ? Math.floor(row/2)*654 + (sample-1)*130 : col*206
                        const y=sample ? (row%2*6+col)*160 : row*224
                        if (Math.abs(parseFloat(src.left)*size/100+x)>.05 ||
                            Math.abs(parseFloat(src.top)*size/100+y)>.05) throw Error('Wrong cell')
                      }
                    }
                  }
                }""")
            page.locator("#note").fill("Revisar el contraste sobre un fondo claro.")
            page.locator("#decision").select_option("revisar")
            page.locator("#next").click()
            assert not page.locator("#note").input_value() and page.locator("#decision").input_value() == ""
            page.reload()
            page.locator("#pet").select_option(PETS[-1])
            page.locator("#products button").last.click()
            assert page.locator("#decision").input_value() == "revisar"
            with page.expect_download() as save:
                page.locator("#export").click()
            obj = json.loads(save.value.path().read_text())
            assert obj["revision"] == revision and len(obj["fichas"]) == 72
            assert sum(bool(row["decision"]) for row in obj["fichas"]) == 1
            assert obj["fichas"][-1]["nota"].startswith("Revisar")
            assert not errors, errors
            profile.close()
            print("72 fichas, 576 vistas, 2.880 muestras, 3 anchos, persistencia y exportación verificadas.")
        finally:
            browser.close()


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--evidence", type=Path, required=True, help="Folder containing pilot/matrix.tsv")
    parser.add_argument("--output", type=Path, required=True)
    parser.add_argument("--check-with", help="Local Chromium executable for offline verification")
    parser.add_argument("--device", default="el emulador Android 33", help="Source of the off-screen Android images")
    args = parser.parse_args()
    version = package(args.evidence, args.output, args.device)
    if args.check_with:
        check(args.output, args.check_with, args.output.parent / "revision-visual", version)
