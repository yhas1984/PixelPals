#!/usr/bin/env bash
# Pack the original starter boards. Each row has its own gap between objects.
set -euo pipefail
cd "$(dirname "$0")"/../..
src=tools/companion/sources/fourth-group
out=app/src/main/assets/home3d/starters
pack_row() {
    local pet=$1 y=$2 cut=$3 x=0 width=$3
    shift 3
    local -a mask=()
    if [[ $pet == tela ]]; then
        # The source contains a translucent gray veil. Match the staging alpha thresholds.
        mask=(-channel A -fx 'a*255<96 || (a*255<190 && (max(r,max(g,b))-min(r,min(g,b)))*255<24) ? 0 : a' +channel)
    fi
    for name in "$@"; do
        magick "$src/starters-$pet.png" -crop "${width}x627+$x+$y" +repage "${mask[@]}" \
            -channel A -fx 'a*255<12 ? 0 : a' +channel -background none -bordercolor none -border 1 \
            -trim +repage -border 3 -filter Lanczos -resize 172x172 -gravity south -extent 192x182 \
            -gravity north -extent 192x192 -define webp:method=6 -quality 92 "$out/${pet}_$name.webp"
        x=$cut
        width=$((1254-cut))
    done
}
while read -r name row split left right; do
    pack_row "$name" "$row" "$split" "$left" "$right"
done < "$src/rows.txt"
