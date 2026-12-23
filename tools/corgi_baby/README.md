# Corgi baby pack (stage 2, Corgi only)

Visual pack that lets **Corgi Bebé** perform every activity Corgi already performs, without
changing gameplay. It is built from reviewed baby pose boards and follows the adult Corgi atlas
contract, so the existing Casa, Cuidados and Overlay loaders pick it up through
`PetStageVisuals` when the stage is `BABY`.

Part 3 now activates growth for Corgi: a fresh Corgi starts as BABY, existing adult Corgi homes
stay ADULT, and the user decides when to evolve once the growth checklist is complete. The rules,
UX and persistence live in [`docs/EVOLUTION-STAGES.md`](../../docs/EVOLUTION-STAGES.md). The
debug-only stage switcher in the labs below remains available for pure art review.

## Outputs

| Output | Purpose |
| --- | --- |
| `app/src/main/assets/pets/corgi/baby/care_v1.json` + `.png` | 24-frame 4x6 care atlas (feed, play, pet, clean, rest, medicine) |
| `app/src/main/assets/pets/corgi/baby/corgi_motion_v2.json` + `.png` | 23-frame 4x6 motion/posture atlas (idle, walk, turn, play, sit_down, sit, stand_up, sleep, wake) |
| `app/src/main/res/drawable-xxhdpi/pet_corgi_baby.png` | 512x512 catalog icon (registered in `PetStageVisuals.babyIconRes`) |
| `tools/corgi_baby/review/*.png` | Contact sheets for visual review (care anchors, motion frames) |
| `tools/corgi_baby/build_report.json` | Source list, output hashes, frame rects and anchors |
| `docs/companion/evidence/corgi-baby-2026-12-15/` | Device evidence: home, five care actions, overlay frame sheet |

## Build and test

```bash
python3 tools/corgi_baby/build_pack.py
python3 -m unittest -v tools/corgi_baby/test_pack.py
```

`build_pack.py` splits each raw board on alpha/whitespace valleys, normalizes each frame into a
256x256 cell, writes both atlases and keeps the adult care clip timing/actions exact. The
behavior board ships soft ground shadows on white; the builder strips them with a two-zone
exterior flood (see `FLOOR_SHADOW_*` in `build_pack.py` and the regression test in `test_pack.py`)
so the motion pack has no white floor patches.
Raw sources and exact prompts are documented in [`raw/README.md`](raw/README.md).

## Motion frame mapping (adult contract preserved)

| Frame(s) | Content | Raw source |
| --- | --- | --- |
| 0 | stand / alert | turn board 0 |
| 1 / 9 | unused duplicates of 0 | turn board 0 |
| 2 | play bow | behavior board 0 |
| 3 | sniff | behavior board 1 |
| 4 | dig | behavior board 2 |
| 5 | bone | behavior board 3 |
| 6 / 7 | rest open / closed (unused legacy fallback; posture artwork uses 17-19) | sit board 3 / 5 |
| 8 | belly rub | behavior board 4 |
| 10-13 | walk cycle | walk board 0-3 |
| 14-19 | stand-to-sit transition + sit/blink/closed | sit board 0-5 |
| 20-22 | standing turn | turn board 1-3 |

Frame heights are fitted to the adult Corgi frame content heights in a 256 cell, so the existing
`CorgiArtworkScale` camera corrections (`originalFrame`), `frameGround`, `CorgiPostureMotion`
(frames 0/15/16/17 and 17-19) and `CorgiTurnMotion` (0, 20-22) continue to apply unchanged.
No stage-specific Corgi metrics were needed for the pack; existing `Home*`, `CorgiDesktopCare*`
and overlay code paths were validated with the baby assets.

## Care anchors

Care anchors keep the reviewed adult landmark position **relative to the character content box**
and map it into the baby content box; ground is recomputed from the baby content baseline. This
keeps props aligned with the changed baby proportions in the room and desktop care renderers.
Anchors are a visual calibration, not a gameplay value; they live only in `care_v1.json`.

## Debug preview (not shipped in release)

Both debug labs accept a `stage` extra and include an `Adulto` / `Bebé (Corgi)` switcher:

```bash
# Home: idle, walk, turn, sit, sleep, play, wake
adb shell am start -n com.pixelpals.app.debug/com.pixelpals.app.debug.HomeMotionPreviewActivity \
  --es pet CORGI --es stage baby

# Care lab: FEED / PLAY / PET / CLEAN / REST / MEDICINE
adb shell am start -n com.pixelpals.app.debug/com.pixelpals.app.debug.CareScenePreviewActivity \
  --es pet CORGI --es action PLAY --es stage baby
```

Build and install commands used during validation are the same as for the rest of the project
(debug variant). Instrumented checks:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell am instrument -w -e class com.pixelpals.app.feature.care.CorgiBabyPackTest \
  com.pixelpals.app.debug.test/androidx.test.runner.AndroidJUnitRunner
```

`CorgiBabyPackTest` checks: the care pack parses/renders all six actions with one completion,
home rest/locomotion load for baby, the icon is registered, and `CorgiBehavior` loads the baby
motion atlas with `petType=CORGI, petStage=BABY`, renders all 23 overlay frames and uses baby
sit-transition frames for rest. It also writes `overlay-frames.png` to the app external files
directory for review.

## Known limits / follow-ups

- **Activation is Corgi-only**: fresh Corgi homes start BABY; existing adult Corgi homes stay
  ADULT. The debug labs can still switch stage explicitly for art review without altering progress.
- **Corgi only** for now. Other pets keep resolving Adult and have no baby pack.
- Some generated poses are simplified/reused: the sit transition has only three distinct poses
  before seated, the rest fallback frames 6/7 reuse sit poses, and the behavior board includes a
  spare sitting pose that is not used. Overlay secondary actions use dedicated baby frames
  (sniff, dig, bone, belly rub) or the baby sit/stand frames; legacy `corgi_0..13` resources are
  not replaced because the posture atlas takes precedence.
- Anchors are mapped automatically and visually checked; they can be hand-tuned in
  `tools/corgi_baby/build_pack.py` if a future care prop needs finer alignment.
- The "complete pack before enabling baby" guard and persisted stage state were added in part 3.
- The legacy adult overlay frame behind the cutscene (`corgi_6.png`) already had white puffs/glow
  around the muzzle; the production cutscene adult asset inherits that legacy artwork.
