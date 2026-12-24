#!/usr/bin/env bash
set -euo pipefail
out=${1:?pass a work directory}
art=docs/companion/ginger-coquette
mkdir -p "$out"
# The generated sheet consists of two equal 887px cells. Keep the phase 3 camera height.
for stage in bebe adulta; do
  if [[ "$stage" == bebe ]]; then offset=0; side=391; else offset=887; side=383; fi
  magick "$art/fase4/arte-frontal.png" -crop "887x887+${offset}+0" +repage -resize "${side}x${side}" "PNG32:$out/$stage-front.png"
  magick "$art/fase3/$stage-movimiento.png" -crop 384x384+0+0 +repage -resize 128x128 "PNG32:$out/$stage-portrait.png"
done
g++ -std=c++20 -Wall -Wextra -O2 tools/ginger_coquette/pack/encode.cpp -o "$out/encode" -lpng -lwebp
"$out/encode" "$art/fase3" "$out" > "$out/metrics.csv"
