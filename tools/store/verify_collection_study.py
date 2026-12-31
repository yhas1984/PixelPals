"""Run offline against the local collections simulator in a disposable Chromium profile."""

import argparse
import csv
from pathlib import Path

from playwright.sync_api import sync_playwright
from verify_new_products import COLLECTIONS, DOC, verify_plan


def run(view, width, evidence):
    errors = []
    view.on("pageerror", lambda exc: errors.append(str(exc)))
    view.set_default_timeout(4000)
    view.goto((DOC / "simulador.html").as_uri() + "#colecciones")
    view.locator("#editions button").first.wait_for()
    with (DOC / "catalogo-propuesto.csv").open(encoding="utf-8-sig") as file:
        rows = list(csv.DictReader(file))
    prices = {r["codigo"]: int(r["precio_monedas"]) for r in rows}
    expected = {r["codigo"]: (r["id_propuesto"], r["nombre_es"], r["nombre_en"],
                              r["superficies"], prices[r["codigo"]]) for r in rows}
    cards = view.evaluate("data.map(x => [x.code, x.id, x.name, x.en, x.location, x.price])")
    assert len(cards) == 60 and {code: tuple(parts) for code, *parts in cards} == expected


    def no_overflow():
        assert view.evaluate("document.documentElement.scrollWidth <= innerWidth"), width

    def snapshot(label):
        if evidence:
            view.screenshot(path=evidence / f"{label}-{width}.png", full_page=True)

    def verify_due(expected):
        actual = view.locator("#due").inner_text()
        assert actual == f"{expected} monedas", (actual, expected)

    # Toggle the checkboxes, including removals, without depending on the DOM ordering.
    for index, (codes, full) in enumerate(COLLECTIONS.values(), start=1):
        view.locator(f'[data-edition="{index}"]').click()
        verify_due(full)
        found = view.locator("[data-owned]").evaluate_all("nodes => nodes.map(n => n.dataset.owned)")
        assert len(found) == len(set(found)) == 4 and set(found) == set(codes)
        for mask in range(16):
            have = [c for i, c in enumerate(codes) if mask & (1 << i)]
            view.evaluate("""have => {
                for (const box of document.querySelectorAll('[data-owned]')) {
                    if (box.checked !== have.includes(box.dataset.owned)) box.click();
                }
            }""", have)
            verify_due(full - sum(prices[c] for c in have))
            assert view.locator("#progress").evaluate("el => el.value") == len(have)
            if index == mask == 1:
                verify_due(205)
                snapshot("primavera")
        view.locator("#useQuote").click()
        assert view.locator("#visiblePieces li").count() == 4
        view.locator("#place").select_option(label="Escritorio")
        view.locator("#dressed").check()
        notes = view.locator("#visiblePieces").inner_text()
        if index == 1:
            assert "tinte queda guardado" in notes
        else:
            assert "solo se ve en Inicio" in notes and "visita de escritorio" in notes
        no_overflow()
        if index == 3:
            snapshot("noche")
        view.locator("#place").select_option(label="Inicio")
        view.locator("#dressed").uncheck()
        assert "tinte queda guardado" not in view.locator("#visiblePieces").inner_text()
        view.locator("#clearOwned").click()
        verify_due(full)
        assert not view.locator("#compatibility").is_visible()

    view.locator('[data-edition="1"]').click()
    view.locator("#own-R01").check()
    view.locator("#useQuote").click()
    assert view.locator("#total").inner_text() == "205 monedas"
    assert view.locator("#chosen button").count() == 3
    view.locator("#addShown").click()
    assert view.locator("#chosen button").count() == 59
    assert view.locator("#total").inner_text().replace(".", "") == "9140 monedas"
    view.locator("#addSeason").click()
    assert view.locator("#total").inner_text() == "205 monedas"
    no_overflow()
    view.locator('[data-pick="R01"]').click()
    verify_due(205)
    assert view.evaluate("document.activeElement.id === 'own-R01'")
    view.locator("#tabMoney").click()
    assert view.locator("#contribution").is_visible()
    no_overflow()
    view.goto((DOC / "simulador.html").as_uri())
    view.reload()
    assert view.locator("#total").inner_text() == "490 monedas"
    assert not errors, errors
    print(f"{width} px · 60 fichas, 64 estados, 4 combinaciones, 205 tras R01, 59 pendientes, ingresos y reinicio correctos")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--browser", help="Path to a local Chrome or Chromium executable")
    parser.add_argument("--evidence", type=Path)
    args = parser.parse_args()
    if args.evidence:
        args.evidence.mkdir(parents=True, exist_ok=True)
    verify_plan()
    with sync_playwright() as pw:
        browser = pw.chromium.launch(executable_path=args.browser, headless=True,
                                     args=["--disable-background-networking", "--disable-dev-shm-usage"])
        try:
            for w, h in ((320, 640), (412, 915), (1200, 850)):
                profile = browser.new_context(offline=True, viewport={"width": w, "height": h})
                try:
                    run(profile.new_page(), w, args.evidence)
                finally:
                    profile.close()
        finally:
            browser.close()
