# Taro V2 Motion Atlas

Canonical Taro pipeline preserving the baby sea turtle identity from
`/home/yhas/Pictures/pixelpals_refs/taro.png` while replacing the sparse V1
atlas with a reviewed 40-frame candidate.

## Generate

```bash
source ~/.config/pixelpals/load_keys.sh
python3 tools/taro/pipeline/generate_boards.py --all --quality low
```

Generated boards remain under `tools/taro/pipeline/raw/`.

## Build and validate

```bash
python3 tools/taro/pipeline/build_atlas_v2.py
python3 tools/taro/pipeline/validate_atlas_v2.py
```

The builder writes the candidate atlas, individual frames, review preview, and
debug copy under `app/src/debug/assets/pets/taro/`. Locomotion remains fully
quadruped. The approved front-facing poses are exposed as one-shot wave,
delight, and surprise clips; `front_social` remains a compatibility alias.

## Quadruped walk candidate

Taro must never walk upright. The approved atlas remains untouched as the
rollback source while the replacement walk cycle is built and validated in an
isolated directory:

```bash
python3 tools/taro/pipeline/build_quadruped_walk_candidate.py
python3 tools/taro/pipeline/build_quadruped_walk_candidate.py --publish-debug
```

The second command publishes the same validated PNG and JSON to `src/debug`
only. Historical candidates remain isolated for provenance and rollback.

## Full runtime candidate

The runtime candidate keeps locomotion and recovery in normal turtle anatomy.
The runtime selects the front-facing gestures contextually and applies a
20-30 second cooldown so they never form a social animation loop:

```bash
python3 tools/taro/pipeline/build_quadruped_full_candidate.py
python3 tools/taro/pipeline/build_quadruped_full_candidate.py --publish-debug
```

The image-generation sources are versioned separately. RGB checkerboards are
converted to real alpha by removing only neutral light pixels connected to the
cell border; enclosed eye, claw, and highlight details remain part of Taro. A
one-pixel source fringe is discarded before normalization to avoid baked matte.
The full candidate and canonical pipeline output remain byte-identical.
Both app variants ship the same derived pair. `runtime_assets.py` removes
the residual matte once and makes sleep hold the last frame. The validator
rebuilds that pair in a temporary directory before comparing both variants.
