"""Optional offline checks of the J01/J03 storyboard. Requires Playwright and local Chrome."""

from shutil import which
from playwright.sync_api import sync_playwright, expect
from pathlib import Path

out = Path("artifacts/new-products-pilot/juguetes").resolve()
out.mkdir(exist_ok=True)
with sync_playwright() as pw:
    chrome = pw.chromium.launch(
        executable_path=which("google-chrome") or which("chromium"),
        headless=True,
        args=["--disable-background-networking", "--disable-dev-shm-usage"],
    )
    try:
        for w, h in [(320, 675), (412, 915), (1090, 830)]:
            ctx = chrome.new_context(
                viewport={"width": w, "height": h},
                offline=True,
                reduced_motion="no-preference",
            )
            page = ctx.new_page()
            errors, urls = [], []
            page.on("pageerror", lambda e: errors.append(str(e)))
            page.on(
                "request",
                lambda r: urls.append(r.url[:70]) if r.url.startswith("http") else None,
            )
            page.goto(
                Path("docs/monetizacion/personalizacion/nuevos-productos/juguetes.html")
                .resolve()
                .as_uri()
            )
            expect(page.locator("#play")).to_be_enabled(timeout=4000)
            assert page.locator("body").evaluate("e => e.scrollWidth") <= w

            def seek(ms):
                page.locator("#meter").evaluate(
                    "(e,t)=>{e.value=t;e.dispatchEvent(new Event('input'))}", ms
                )

            if w == 1090:
                checks = page.evaluate("""()=>{
                  let count=0
                  for(const baby of [true,false])for(const acorn of [true,false])for(const blocked of [true,false]){
                    const opts={baby,acorn,blocked,cancel:null,reduced:false}
                    let crossings=0,last=0,spin=0
                    for(let i=0;i<=420;i++){
                      const t=i*.01,v=sample(t,opts)
                      if(t<contact&&!blocked&&(v.spin||v.tilt))throw Error('early')
                      if(v.tilt&&Math.abs(v.tilt)>1e-5){
                         if(last*v.tilt<0)crossings++
                         last=v.tilt
                      }
                      if(!acorn&&v.move&&v.spin<spin)throw Error('reverse')
                      spin=v.spin
                      if(blocked&&v.actorX!==170)throw Error('walk')
                      if(Math.abs(v.tilt)>.43 || v.actorX<169||v.actorX>465)throw Error('bound')
                      const still=sample(t,{...opts,reduced:true})
                      if(still.tilt||still.spin||still.actorX!==170)throw Error('reduce')
                      if(!blocked&&sample(t,{...opts,cancel:.84}).touching)throw Error('cancel')
                      if(t>1.82&&sample(t,{...opts,cancel:1.82}).tilt!==v.tilt)throw Error('settling')
                      count++
                    }
                    if(acorn&&crossings!==3)throw Error('crossings '+crossings)
                    if(sample(end,opts).move)throw Error('end')
                  }
                  return count
                }""")
                assert checks == 3368
                print("Muestras de movimiento", checks)
            for age in ["baby", "adult"]:
                page.locator("#" + age).click()
                for kind in ["acorn", "topToy"]:
                    page.locator("#" + kind).click()
                    seek(1300)
                    assert page.locator("#state").text_content() == "Contacto"
                    if w == 1090:
                        page.screenshot(path=str(out / (age + "-" + kind + ".png")))
                    if w == 320 and age == "adult" and kind == "acorn":
                        page.screenshot(path=str(out / "movil.png"), full_page=True)
            page.locator("#flip").check()
            # A second tap during playback must not restart or accelerate the spin.
            seek(1530)
            page.locator("#play").click()
            page.locator("canvas").evaluate("""e => {
                const b=e.getBoundingClientRect()
                e.dispatchEvent(new MouseEvent("click",{clientX:b.left+b.width*.32,clientY:b.top+b.height*.7}))
            }""")
            assert page.evaluate("running && time>=1.53 && time<end")
            page.locator("#play").click()
            page.locator("#blocked").check()
            seek(1060)
            if w == 412:
                page.screenshot(path=str(out / "baul.png"))
            page.locator("#blocked").uncheck()
            seek(600)
            page.locator("#cancel").click()
            page.wait_for_timeout(140)
            assert "Cancelado" in page.locator("#state").text_content()
            page.locator("#reduce").check()
            page.locator("#play").click()
            assert "sin desplazamiento" in page.locator("#state").text_content()
            assert not errors and not urls, (errors, urls)
            print(w, "OK")
            ctx.close()
    finally:
        chrome.close()
