import { mkdir, readFile, writeFile } from "node:fs/promises";
import path from "node:path";
import { fileURLToPath } from "node:url";
import { chromium } from "playwright";

const store = new URL("../../play-store/", import.meta.url);
const template = new URL("source/feature-graphic.html", store);
const { assets } = JSON.parse(await readFile(new URL("metadata.json", store), "utf8"));
const browser = await chromium.launch({
  executablePath: process.env.CHROME_PATH ?? "/usr/bin/google-chrome",
});
try {
  const page = await browser.newPage({ viewport: { width: 1024, height: 500 }, offline: true });
  const rendered = new Map();
  for (const [locale, file] of Object.entries(assets.featureGraphics)) {
    await page.goto(new URL(`#${locale}`, template).href);
    await page.evaluate(async () => {
      const image = new Image();
      image.src = "aso-feature-base-source.png";
      await image.decode();
      const fonts = await document.fonts.load("900 45px Nunito");
      if (!fonts.length) throw new Error("Missing Nunito 900");
      const range = document.createRange();
      range.selectNodeContents(document.querySelector("p:target"));
      const lines = [...range.getClientRects()].filter(rect => rect.width > 0);
      if (lines.length !== 2 || lines.some(rect => rect.right > 446 || rect.bottom > 370)) {
        throw new Error(`Feature text outside safe area: ${location.hash}`);
      }
    });
    rendered.set(fileURLToPath(new URL(file, store)), await page.screenshot());
  }
  // Keep the previous set intact if one of the localized layouts fails.
  for (const [file, png] of rendered) {
    await mkdir(path.dirname(file), { recursive: true });
    await writeFile(file, png);
  }
} finally {
  await browser.close();
}
