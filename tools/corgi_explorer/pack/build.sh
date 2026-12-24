#!/usr/bin/env bash
# Build the isolated Android comparison with both candidates and the exact PNG masters.
set -euo pipefail
out=${1:?pass the directory used for encode.sh}
node tools/corgi_explorer/pack/manifest.mjs "$out"
mkdir -p "$out/test/assets"
for dir in A B masters; do cp -R "$out/$dir" "$out/test/assets/"; done
bash tools/corgi_explorer/build.sh "$out/test" pack
