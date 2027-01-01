# App Store Screenshots skill audit · 2.7.18 archive

For the current phone screenshots and feature graphics, see the
[listing guide](README.md). The editor and ZIP files below describe the
earlier campaign. The tablet sets remain in use.

The PixelPals Google Play deck targets **PixelPals 2.7.18 (versionCode 53)**. The
canonical editor project is `screenshots-editor/app-store-screenshots.json` with
localized copy for `es` and `en`, dedicated decks for Android phones, 7-inch
tablets and 10-inch tablets, and the 1024 × 500 feature graphic.

## Final quality decisions

- **Real UI is the hero.** Every slide uses the `ui-showcase` layout: a compact
  uppercase label and two-line headline sit above a full-width, rounded-top card
  containing a real PixelPals 2.7.18 capture. The card bleeds past the bottom of
  the canvas so there is no poster-sized empty frame or small phone mockup.
- **No invented screens.** The eight scenes use the real localized captures in
  `screenshots-editor/public/screenshots/android/{phone,tablet}/{es,en}/01..08.png`:
  1. Corgi home — `Un compañero que se siente vivo` / `A companion that feels alive`
  2. Desktop overlay over a calculator — `Tu mascota también vive fuera de la app` / `Your pet also lives outside the app`
  3. Companion picker — `12 compañeros distintos` / `12 companions to meet`
  4. Care panel — `Seis cuidados para cada día` / `Six ways to care, every day`
  5. Home decoration mode — `Un hogar a tu gusto` / `A home made your way`
  6. Adventures — `Salid juntos de aventura` / `Go on adventures together`
  7. Memories timeline — `Vuestra historia, día a día` / `Your story, day by day`
  8. Well-being and bond — `Su bienestar, de un vistazo` / `Its well-being, at a glance`
- **Crop focus per slide.** `focusY` (0–100) selects which vertical window of the
  tall capture is visible inside the card. This keeps each scene's key controls
  on screen without stretching or faking the app.
- **Brand palette.** The `pixelpals` theme uses the app's cream, deep forest and
  terracotta palette with Nunito 800 display type. Light and dark backgrounds
  alternate so the deck reads as a designed set at thumbnail size.
- **Copy rules.** Short natural Spanish and English; no “IA”, “chat” or “Gratis”
  wording; only features present in the 2.7.18 binary (care, decoration,
  adventures, memories, bond/well-being and the optional desktop overlay).
- **Play formats.** Phone 1080 × 1920, tablet 7" 1200 × 1920, tablet 10"
  1600 × 2560. All 48 final PNGs and the six per-format/locale ZIPs are 24-bit
  RGB with no alpha channel and no 1080 × 2412 files.

## Outputs and verification

- Final deck: `screenshots-editor/final-2.7.18/android/{phone,tablet-7,tablet-10}/{es,en}/01..08.png`
- Bundles: `screenshots-editor/final-2.7.18/zips/pixelpals-2.7.18-{phone,tablet-7,tablet-10}-{es,en}.zip`
- Store slots: `play-store/assets/screenshots/`, `screenshots-tablet-7/`, `screenshots-tablet-10/`
- Backup of the previous editor state:
  `screenshots-editor/backup-2.7.18-rechazado-20261223-2050/` (the 2.5.2 backup
  directory is untouched).
- Run `python3 tools/validate_play_store_assets.py` to verify copy, dimensions,
  24-bit RGB mode, editor decks, final files and bundle contents.
