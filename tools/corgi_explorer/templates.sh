#!/usr/bin/env bash
# Extract unchanged 256 px cells from the original atlases, in painting order.
set -euo pipefail
out=${1:?output directory}
mkdir -p "$out"
for age in bebe adulto; do
  dir=app/src/main/assets/pets/corgi/baby
  if [[ $age == adulto ]]; then dir=app/src/carePreview/assets/pets/corgi; fi
  motion="$dir/corgi_motion_v2.png"
  care="$dir/care_v1.png"
  magick montage -background none -tile 4x3 -geometry +0+0 \
    '(' "$motion" -crop 256x256 +repage -delete 0,2,3,10-13,15-23 ')' \
    '(' "$care" -crop 256x256 +repage -delete 4-23 ')' "$out/$age-motion.png"
  magick montage -background none -tile 4x3 -geometry +0+0 \
    '(' "$care" -crop 256x256 +repage -delete 0-3,8-11,16-19 ')' "$out/$age-care.png"
done
