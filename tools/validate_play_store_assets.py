#!/usr/bin/env python3
"""Validate the versioned PixelPals Google Play listing and artwork."""

from __future__ import annotations

import hashlib
import json
import sys
import zipfile
from pathlib import Path

from PIL import Image


ROOT = Path(__file__).resolve().parents[1]
STORE = ROOT / "play-store"
FORBIDDEN = ("ocho mascotas", "eight pets", "15 mascotas", "15 pets", "tamagotchi", "correcto. aquí", "2.5.0")
# The retained editor project and tablet exports belong to the 2.7.18 campaign.
EDITOR_HEADLINES = {
    "es": (
        "Un compañero que se siente vivo",
        "Tu mascota también vive fuera de la app",
        "12 compañeros distintos",
        "Seis cuidados para cada día",
        "Un hogar a tu gusto",
        "Salid juntos de aventura",
        "Vuestra historia, día a día",
        "Su bienestar, de un vistazo",
    ),
    "en": (
        "A companion that feels alive",
        "Your pet also lives outside the app",
        "12 companions to meet",
        "Six ways to care, every day",
        "A home made your way",
        "Go on adventures together",
        "Your story, day by day",
        "Its well-being, at a glance",
    ),
}
ASSET_LOCALE = {"es-419": "es", "es-ES": "es", "en-US": "en", "ru-RU": "ru"}
EXPECTED_LISTING_LOCALES = set(ASSET_LOCALE)
EXPECTED_ASSET_LOCALES = set(ASSET_LOCALE.values())


def verify_phone_artwork(assets: dict, errors: list[str]) -> None:
    """Catch obsolete editor exports, including valid PNGs in the wrong order."""
    manifest = STORE / "phone-artwork.sha256"
    if not manifest.is_file():
        errors.append("Missing play-store/phone-artwork.sha256")
        return
    expected = manifest.read_text(encoding="utf-8").splitlines()
    files = []
    for locale in sorted(EXPECTED_ASSET_LOCALES):
        graphic = STORE / assets["featureGraphics"][locale]
        directory = STORE / assets["screenshots"][locale]
        if graphic.parent.name != locale or directory.name != locale:
            errors.append(f"Phone assets for {locale} must use the matching language directory")
        files.append(graphic)
        files.extend(directory / f"{index:02d}.png" for index in range(1, 9))
    actual = [
        f"{hashlib.sha256(path.read_bytes()).hexdigest()}  {path.relative_to(STORE).as_posix()}"
        for path in files if path.is_file()
    ]
    if sorted(actual) != sorted(expected):
        errors.append(
            "Phone artwork differs from the submitted set. "
            "Run 'cd play-store && sha256sum -c phone-artwork.sha256'."
        )


def dimensions(
    path: Path,
    expected: tuple[int, int],
    errors: list[str],
    require_rgb: bool = False,
) -> None:
    if not path.is_file():
        errors.append(f"Missing image: {path.relative_to(ROOT)}")
        return
    with Image.open(path) as image:
        if image.size != expected:
            errors.append(f"{path.relative_to(ROOT)} is {image.size}, expected {expected}")
        if require_rgb and image.mode != "RGB":
            errors.append(
                f"{path.relative_to(ROOT)} must be 24-bit RGB without alpha (found {image.mode})"
            )
        alpha = image.convert("RGBA").getchannel("A")
        if alpha.getextrema() != (255, 255):
            errors.append(f"{path.relative_to(ROOT)} contains transparent pixels")


def sequential_pngs(directory: Path, expected_count: int, errors: list[str]) -> list[Path]:
    shots = sorted(directory.glob("*.png")) if directory.is_dir() else []
    expected_names = [f"{index:02d}.png" for index in range(1, expected_count + 1)]
    actual_names = [path.name for path in shots]
    if actual_names != expected_names:
        errors.append(f"{directory.relative_to(ROOT)} must contain {expected_names}, found {actual_names}")
    return shots


def resolved_public_path(template: str, locale: str) -> Path:
    return ROOT / "screenshots-editor" / "public" / template.replace("{locale}", locale).lstrip("/")


def main() -> int:
    errors: list[str] = []
    metadata = json.loads((STORE / "metadata.json").read_text(encoding="utf-8"))
    locales = metadata.get("locales", {})
    if set(locales) != EXPECTED_LISTING_LOCALES:
        errors.append(f"metadata.json must provide exactly {sorted(EXPECTED_LISTING_LOCALES)}")
    assets = metadata["assets"]
    if all(set(assets[key]) == EXPECTED_ASSET_LOCALES for key in ("featureGraphics", "screenshots")):
        verify_phone_artwork(assets, errors)
    else:
        errors.append("Phone screenshots and feature graphics must each cover es, en and ru")

    all_copy: list[str] = []
    for locale in sorted(EXPECTED_LISTING_LOCALES):
        listing = locales.get(locale, {})
        title = listing.get("title", "")
        short = listing.get("shortDescription", "")
        description_path = STORE / listing.get("fullDescriptionFile", "missing")
        description = description_path.read_text(encoding="utf-8").strip() if description_path.is_file() else ""
        release_notes_path = STORE / listing.get("releaseNotesFile", "missing")
        release_notes = release_notes_path.read_text(encoding="utf-8").strip() if release_notes_path.is_file() else ""
        if not 1 <= len(title) <= 30:
            errors.append(f"{locale} title has {len(title)} characters; limit is 30")
        if not 1 <= len(short) <= 80:
            errors.append(f"{locale} short description has {len(short)} characters; limit is 80")
        if not 1 <= len(description) <= 4000:
            errors.append(f"{locale} full description has {len(description)} characters; limit is 4000")
        if "12" not in description:
            errors.append(f"{locale} full description must mention all 12 pets")
        if not 1 <= len(release_notes) <= 500:
            errors.append(f"{locale} release notes have {len(release_notes)} characters; limit is 500")
        asset_locale = listing.get("assetLocale", "")
        if asset_locale != ASSET_LOCALE[locale]:
            errors.append(f"{locale} must reference assetLocale {ASSET_LOCALE[locale]}")
        all_copy.extend((title, short, description, release_notes))

        screenshot_dir = STORE / metadata["assets"]["screenshots"].get(asset_locale, "missing")
        shots = sequential_pngs(screenshot_dir, 8, errors)
        if len(shots) != 8:
            errors.append(f"{locale} must contain 8 screenshots, found {len(shots)}")
        for shot in shots:
            dimensions(shot, (1080, 1920), errors, require_rgb=True)

    lowered = "\n".join(all_copy).lower()
    for phrase in FORBIDDEN:
        if phrase in lowered:
            errors.append(f"Obsolete or prohibited text found: {phrase}")

    dimensions(STORE / metadata["assets"]["icon"], (512, 512), errors)
    dimensions(ROOT / "app" / "src" / "main" / "res" / "mipmap-mdpi" / "ic_launcher.png", (48, 48), errors)
    for locale, asset in metadata["assets"]["featureGraphics"].items():
        dimensions(STORE / asset, (1024, 500), errors, require_rgb=True)

    tablet_sizes = {"android7": (1200, 1920), "android10": (1600, 2560)}
    for tablet, expected_size in tablet_sizes.items():
        for locale in ("es", "en"):
            screenshot_dir = STORE / metadata["assets"]["tabletScreenshots"][tablet][locale]
            shots = sequential_pngs(screenshot_dir, 8, errors)
            if len(shots) != 8:
                errors.append(f"{tablet} {locale} must contain 8 screenshots, found {len(shots)}")
            for shot in shots:
                dimensions(shot, expected_size, errors, require_rgb=True)

    for locale in ("es", "en"):
        raw_tablet_dir = ROOT / "screenshots-editor" / "public" / "screenshots" / "android" / "tablet" / locale
        raw_shots = sequential_pngs(raw_tablet_dir, 8, errors)
        if len(raw_shots) != 8:
            errors.append(f"tablet-10 source {locale} must contain 8 screenshots, found {len(raw_shots)}")
        for shot in raw_shots:
            dimensions(shot, (1600, 2560), errors)
        raw_tablet7_dir = ROOT / "screenshots-editor" / "public" / "screenshots" / "android" / "tablet-7" / locale
        raw_shots7 = sequential_pngs(raw_tablet7_dir, 8, errors)
        if len(raw_shots7) != 8:
            errors.append(f"tablet-7 source {locale} must contain 8 screenshots, found {len(raw_shots7)}")
        for shot in raw_shots7:
            dimensions(shot, (1200, 1920), errors)

    editor = json.loads((ROOT / "screenshots-editor" / "app-store-screenshots.json").read_text(encoding="utf-8"))
    if editor.get("schemaVersion") != 2:
        errors.append("screenshot editor must use schemaVersion 2")
    if not isinstance(editor.get("connectedCanvas"), bool):
        errors.append("screenshot editor connectedCanvas must be boolean")
    if editor.get("locales") != ["es", "en"]:
        errors.append("screenshot editor locales must be [es, en]")
    slides = editor.get("slidesByDevice", {}).get("android", [])
    if len(slides) != 8:
        errors.append(f"screenshot editor must define 8 Android phone slides, found {len(slides)}")
    for index, slide in enumerate(slides):
        for locale in ("es", "en"):
            expected = EDITOR_HEADLINES[locale][index]
            actual = slide.get("headline", {}).get(locale, "").replace("\n", " ")
            if actual != expected:
                errors.append(f"slide {index + 1} {locale} headline is {actual!r}, expected {expected!r}")
    for device in ("android-7", "android-10"):
        tablet_slides = editor.get("slidesByDevice", {}).get(device, [])
        if len(tablet_slides) != 8:
            errors.append(f"screenshot editor must define 8 {device} slides, found {len(tablet_slides)}")
        expected_source = "/screenshots/android/tablet-7/" if device == "android-7" else "/screenshots/android/tablet/"
        for index, slide in enumerate(tablet_slides):
            if expected_source not in slide.get("screenshot", ""):
                errors.append(f"{device} slide {index + 1} must use a real {device} capture")
            for locale in ("es", "en"):
                expected = EDITOR_HEADLINES[locale][index]
                actual = slide.get("headline", {}).get(locale, "").replace("\n", " ")
                if actual != expected:
                    errors.append(f"{device} slide {index + 1} {locale} headline is {actual!r}, expected {expected!r}")

    for device in ("android", "android-7", "android-10"):
        device_slides = editor.get("slidesByDevice", {}).get(device, [])
        layouts = [slide.get("layout") for slide in device_slides]
        if any(layout != "ui-showcase" for layout in layouts):
            errors.append(f"{device} must use the ui-showcase layout on every slide")
        if device_slides and not any(slide.get("inverted") for slide in device_slides):
            errors.append(f"{device} must include at least one inverted slide")
        for index, slide in enumerate(device_slides, start=1):
            focus = slide.get("focusY")
            if not isinstance(focus, (int, float)) or not 0 <= focus <= 100:
                errors.append(f"{device} slide {index} must define focusY between 0 and 100")
            for locale in ("es", "en"):
                if not slide.get("label", {}).get(locale, "").strip():
                    errors.append(f"{device} slide {index} is missing its {locale} label")
                if not slide.get("headline", {}).get(locale, "").strip():
                    errors.append(f"{device} slide {index} is missing its {locale} headline")
                source = resolved_public_path(slide.get("screenshot", ""), locale)
                if not source.is_file():
                    errors.append(f"{device} slide {index} references missing source {source.relative_to(ROOT)}")

    feature_slides = editor.get("slidesByDevice", {}).get("feature-graphic", [])
    if len(feature_slides) != 1:
        errors.append(f"screenshot editor must define one feature graphic, found {len(feature_slides)}")
    else:
        feature = feature_slides[0]
        if feature.get("layout") != "feature-graphic":
            errors.append("feature graphic deck must use the feature-graphic layout")
        for locale in ("es", "en"):
            source = resolved_public_path(feature.get("screenshot", ""), locale)
            dimensions(source, (1024, 500), errors)

    final_decks = {
        "phone": (1080, 1920),
        "tablet-7": (1200, 1920),
        "tablet-10": (1600, 2560),
    }
    for deck, expected_size in final_decks.items():
        for locale in ("es", "en"):
            final_dir = ROOT / "screenshots-editor" / "final-2.7.18" / "android" / deck / locale
            shots = sequential_pngs(final_dir, 8, errors)
            for shot in shots:
                dimensions(shot, expected_size, errors, require_rgb=True)
            bundle = (
                ROOT
                / "screenshots-editor"
                / "final-2.7.18"
                / "zips"
                / f"pixelpals-2.7.18-{deck}-{locale}.zip"
            )
            if not bundle.is_file():
                errors.append(f"Missing final bundle: {bundle.relative_to(ROOT)}")
                continue
            with zipfile.ZipFile(bundle) as archive:
                names = sorted(name for name in archive.namelist() if name.endswith(".png"))
                expected_names = [f"{index:02d}.png" for index in range(1, 9)]
                if names != expected_names:
                    errors.append(f"{bundle.relative_to(ROOT)} contains {names}, expected {expected_names}")

    if errors:
        print("Play Store validation failed:", file=sys.stderr)
        for error in errors:
            print(f"- {error}", file=sys.stderr)
        return 1
    print("Play Store listing and assets are valid for es-419, es-ES, en-US and ru-RU.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
