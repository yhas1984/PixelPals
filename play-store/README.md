# PixelPals Google Play listing

This directory is the versioned source of truth for the `es-419`, `es-ES`,
`en-US`, and `ru-RU` Google Play listings. The two Spanish listings currently share
the same copy and visual assets, with separate metadata entries.

- `metadata.json` contains titles, short descriptions and asset paths.
- `listing/` contains the full descriptions uploaded to Google Play.
- `release-notes/` contains the localized 2.7.38 notes.
- `assets/icon/` contains the 512 px store icon.
- `assets/feature-graphic/` contains localized 1024×500 graphics.
- `assets/screenshots/` contains eight localized 1080×1920 screenshots per language.
- `phone-artwork.sha256` records the 24 phone images and three feature graphics
  checked against Google Play for 2.7.38. The file names encode the display order.
- `assets/screenshots-tablet-7/` and `assets/screenshots-tablet-10/` contain the Spanish and English tablet campaigns.
- `measurement/ru-RU-keywords.csv` maps Russian search terms to the phone listing.
- `measurement/` records the baseline and the decision rule for later experiments.
- `data-safety-review.md` records the privacy impact of the Google Play review library.

## Reproduce the feature graphics

From the repository root, run `python3 tools/prepare_play_store_art.py --features-only`
to render `source/feature-graphic.html` in all three languages without touching
the icons. This uses Pillow, Node.js, the Playwright dependency installed in
`screenshots-editor/` and local Chrome (`CHROME_PATH` defaults to
`/usr/bin/google-chrome`). The artwork and Nunito font are local.

## Check the listing

Run `python3 tools/validate_play_store_assets.py` before preparing a release.
The phone slides and feature graphic in the 2.7.18 editor project are historical.
Reimporting that bundle would overwrite the current phone campaign.
Use `cd play-store && sha256sum -c phone-artwork.sha256` to identify changed files.
When replacing a campaign, compare the new files and their order with the
reviewed set before updating the manifest from the `play-store/` directory.

```sh
sha256sum assets/feature-graphic/*/*.png assets/screenshots/*/*.png > phone-artwork.sha256
```

Uploads may be saved as pending Play Console changes, but publishing the store
listing or promoting a bundle to production requires explicit approval.
