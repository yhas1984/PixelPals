"""Build a self-contained review from verified screenshots, with no Android or network dependency."""
import argparse
from base64 import b64encode
from itertools import product
import json
from pathlib import Path

from verify_new_products import PETS, require, room_screens, verify_room_store


def package(source, output):
    verify_room_store(source)
    files = {pet: source / "matrix" / (pet + ".png") for pet in PETS}
    for lang, name in product(("es", "en"), room_screens()):
        files[lang + "/" + name] = source / lang / "checkout" / (name + ".png")
    images = {k: "data:image/png;base64," + b64encode(v.read_bytes()).decode("ascii") for k, v in files.items()}
    text = Path(__file__).with_suffix(".html").read_text(encoding="utf-8")
    output.parent.mkdir(parents=True, exist_ok=True)
    output.write_text(text.replace("__PETS__", json.dumps(PETS)).replace("__DATA__", json.dumps(images)), encoding="utf-8")


def check(output, browser_path):
    from playwright.sync_api import sync_playwright
    with sync_playwright() as pw:
        browser = pw.chromium.launch(executable_path=browser_path, headless=True,
                                     args=["--disable-background-networking", "--disable-dev-shm-usage"])
        try:
            page = browser.new_page(offline=True)
            errors = []
            page.on("pageerror", lambda e: errors.append(str(e)))
            page.set_default_timeout(6000)
            page.goto(output.resolve().as_uri())
            for width in (320, 412, 1280):
                page.set_viewport_size({"width": width, "height": 850})
                page.locator("#showScenes").click()
                for pet, age, look in product(PETS, range(2), range(2)):
                    page.locator("#pet").select_option(pet)
                    for key, index in [("ages", age), ("looks", look)]:
                        page.locator(f"#{key} button").nth(index).click()
                    correct = page.evaluate("""async ([pet,row])=>{
                        const photos=Array.from(document.querySelectorAll('#views img'));
                        await Promise.all(photos.map(img=>img.decode()));
                        return photos.length===4 && photos.every((img,i)=>{
                            const pane=img.parentNode.getBoundingClientRect(), sheet=img.getBoundingClientRect();
                            return img.src===files[pet] && pane.width>0 &&
                                Math.abs((pane.x-sheet.x)/sheet.width*1600-i*400)<.5 &&
                                Math.abs((pane.y-sheet.y)/sheet.height*1360-row*340-35)<.5;
                        }) && document.documentElement.scrollWidth<=innerWidth
                    }""", [pet, age * 2 + look])
                    require(correct, (width, pet, age, look))
                page.locator("#showPurchase").click()
                for step in room_screens():
                    page.locator("#step").select_option(step)
                    require(page.evaluate("""async key=>{
                        const pair=Array.from(document.querySelectorAll('#pair img'));
                        await Promise.all(pair.map(img=>img.decode()));
                        return pair.length===2 && pair.every((img,i)=>img.offsetWidth>0 &&
                            img.src===files[(i?'en/':'es/')+key]) && document.documentElement.scrollWidth<=innerWidth
                    }""", step), (width, step))
                print(width, "px · 48 combinaciones y 15 pares de capturas")
            require(not errors, errors)
        finally:
            browser.close()


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--evidence", type=Path, required=True)
    parser.add_argument("--output", type=Path, required=True)
    parser.add_argument("--check-with")
    args = parser.parse_args()
    package(args.evidence, args.output)
    if args.check_with:
        check(args.output, args.check_with)

