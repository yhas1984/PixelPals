# Ginger artwork

Use the packaged art to review the current Ginger. The kitten has teal eyes, a cream forehead heart and a folded ear.

- Baby motion and care live in `app/src/main/assets/pets/ginger/baby/`.
- Adult motion uses `ginger_turn_v2` in `app/src/carePreview/assets/pets/ginger/`. This folder also contains the adult care poses and fallback motion banks. Gradle includes it in the main source set.
- The base adult sheet lives in `app/src/main/assets/pets/ginger/`. The standalone illustration under `tools/ginger_adult_2d/` is a design study.

The boards in `raw/`, the frames in `clean/` and the collar prompt in `generate_frames.py` belong to an earlier design. For historical comparisons only, run the following modules in order from the repository root.

```sh
python3 -m tools.ginger.build_atlas
python3 -m tools.ginger.build_motion_atlas
python3 -m tools.ginger.build_rest_atlas
python3 -m tools.ginger.build_turn_atlas
```

These four builders share the ignored `artifacts/ginger-legacy/` directory. Keep their output out of Android source sets. `validate_assets.py` still checks the packaged base atlas.
