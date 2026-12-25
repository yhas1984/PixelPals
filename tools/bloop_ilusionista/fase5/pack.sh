#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../../.."
out=app/src/main/assets/looks/bloop_ilusionista
src=docs/companion/bloop-ilusionista
for age in baby adult; do
    from=bebe
    folder=pets/bloop/baby
    height=260
    if [[ $age == adult ]]; then from=adulto; folder=pets/bloop; height=330; fi
    mkdir -p "$out/$age"
    cp "$src/fase4/pack/$from/"*.webp "$out/$age/"
    for name in bloop_motion_v2 care_v1; do
        sed "s|$folder/|looks/bloop_ilusionista/$age/|g" "$src/fase4/pack/$from/$name.json" > "$out/$age/$name.json"
    done
    # Export F0 from the lossless master with the same floating baseline at both ages.
    magick "$src/fase2/atlas-$from.png" -crop 384x384+0+0 +repage -trim +repage \
        -resize "x$height" -background none -gravity south -extent 384x356 \
        -gravity north -extent 384x384 -quality 94 -define webp:method=5 \
        -define webp:use-sharp-yuv=true "$out/$age/evolution.webp"
done
du -cb "$out"/*/*
