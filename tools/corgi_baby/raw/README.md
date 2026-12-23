# Corgi baby raw generation sources

These boards were generated with the built-in image generation tool (via Codex) on 2026-12-15.
Every board used `identity-corgi-baby.png` as the exact character reference (the approved
Corgi baby from the evolution cutscene prototype). Exact prompts are preserved in `prompts/`.

| File | Size / mode | SHA-256 | Used for |
| --- | --- | --- | --- |
| `identity-corgi-baby.png` | 1024x1024 RGBA | `d8b3fa4fe59eabcd306236d9c04fbc688d778e8447eb8b77f39772a7ee8b61c8` | Identity reference + icon source |
| `care-board.png` | 1024x1536 RGBA | `5d406425d4fbd2a13812c80e982ffca4a1d147006fc9a4f16fd4fc26a59abbae` | Care atlas source (24 poses, transparent exterior) |
| `walk-board.png` | 1254x1254 RGB | `07b638462516ecf14f04663d4e8a69366049216572e58252be7666fa744410f6` | Motion frames 10-13 |
| `sit-board.png` | 1536x1024 RGBA | `d2fa0ac6c28a60cf87f31b46e468748bc4711e813bae0340854ade5bb9e376f4` | Motion frames 14-19, plus rest fallback 6-7 |
| `turn-board.png` | 1254x1254 RGB | `8bebd14bc856223506a2ba1ead1a2080edc1fce940fd9766a596c5efd5de79b5` | Motion frames 0, 20-22 |
| `behavior-board.png` | 1536x1024 RGB | `9f0d25d2d300590d4162f84547caef4eafe056e29fa47de93721eede92a50d91` | Motion frames 2-5 and 8 |

## Alternates

- `alternates/care-board-rgb.png` (`73793e7f...`): a second 4x6 care generation with an opaque white
  background. It is not used by the build; `care-board.png` was chosen for its true alpha channel.

## Review notes from generation

- **Walk, turn and behavior boards** came back on flat white backgrounds; `build_pack.py` floods
  the exterior white to alpha. The behavior board also carries soft, warm **ground shadows** under
  the paws; a plain white flood left them baked into the frames, so `build_pack.py` removes them
  with a two-zone exterior flood (strict barrier above the floor band to keep the pale tail tip,
  looser barrier at floor level where the dark outline still protects paws, bone, dirt and belly
  fur). The raw board is kept exactly as generated. Its belly-rub pose is slightly reclined
  instead of fully flat; that remains acceptable at pack scale.
- **Sit board** was flagged by the generating agent as having a gradient background and being
  "not production-ready". Verification of the actual PNG showed an RGBA image with 55.6% of
  pixels at alpha 0 and transparent corners; the six poses are present in the expected order.
  It is accepted as-is. Frame 2 is almost seated, so the stand-to-sit transition is short.
- **Care board** has paws close to the nominal cell boundaries; the occupancy-valley splitter in
  `build_pack.py` separates all 24 poses cleanly and the build tests assert 24 non-empty cells.

## Rebuilding

The generated boards are checked in here; no network access is needed to rebuild the pack:

```bash
python3 tools/corgi_baby/build_pack.py
python3 -m unittest -v tools/corgi_baby/test_pack.py
```

To regenerate a board from scratch, run the corresponding prompt in `prompts/` with the built-in
image generation tool, passing `identity-corgi-baby.png` as identity reference and the adult board
paths named inside the prompt as pose/layout references. Then replace the matching raw board and
rebuild.
