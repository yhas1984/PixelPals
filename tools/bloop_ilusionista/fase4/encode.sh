#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../../.."
export MAGICK_THREAD_LIMIT=1
d=docs/companion/bloop-ilusionista
b=build/bloop-ilusionista/fase4/encode
mkdir -p "$b"
encode_bank() {
    local age=$1 bank=$2 side=$3 field=$4 name=$2-$1 q
    local source="$d/fase3/cuidados-$age.png"
    if [[ $bank == movimiento ]]; then
        source="$d/fase2/atlas-$age.png"
        local pad=$(((384-field)/2))
        # Descartar solo el borde vacío común de las doce poses.
        magick "$source" +repage -crop 384x384 +repage -shave "${pad}x${pad}" +repage \
            -filter Lanczos -resize "${side}x${side}!" -depth 8 "PNG32:$b/$age-%02d.png"
        magick montage "$b/$age-"??.png -tile 4x3 -background none -geometry +0+0 "PNG32:$b/$name.png"
    else
        magick "$source" -filter Lanczos -resize "$((4*side))x$((6*side))!" -depth 8 "PNG32:$b/$name.png"
    fi
    for q in 84 90 94; do
        magick "$b/$name.png" -define webp:method=5 -define webp:use-sharp-yuv=true \
            -define webp:alpha-quality=100 -quality "$q" "$b/$name-$q.webp"
        cmp <(magick "$b/$name.png" -alpha extract -depth 8 gray:-) <(magick "$b/$name-$q.webp" -alpha extract -depth 8 gray:-)
    done
}
encode_bank bebe movimiento 176 352 & p1=$!
encode_bank adulto movimiento 192 320 & p2=$!
encode_bank bebe cuidados 160 256 & p3=$!
encode_bank adulto cuidados 208 256 & p4=$!
for id in "$p1" "$p2" "$p3" "$p4"; do wait "$id"; done
du -b "$b"/*.webp
