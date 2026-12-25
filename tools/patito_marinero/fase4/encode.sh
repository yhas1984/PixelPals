#!/usr/bin/env bash
set -euo pipefail
export MAGICK_THREAD_LIMIT=1
src=docs/companion/patito-marinero/fase3
work=build/patito-marinero/fase4/encode
mkdir -p "$work"
encode_bank() {
    local age=$1 bank=$2 side=$3 rows=$4 file=$2-$1 q
    local dim="$((4*side))x$((rows*side))"
    # Every cell has a transparent guard band wider than the filter radius.
    magick "$src/$file.png" -filter Lanczos -resize "$dim!" -depth 8 "PNG32:$work/$file.png"
    for q in 84 90 94; do
        magick "$work/$file.png" -define webp:method=5 -define webp:use-sharp-yuv=true \
            -define webp:alpha-quality=100 -quality "$q" "$work/$file-$q.webp"
    done
}
pids=()
for age in bebe adulto; do
    size=192
    if [[ $age == adulto ]]; then size=224; fi
    encode_bank "$age" movimiento "$size" 4 & pids+=("$!")
    encode_bank "$age" cuidados "$size" 6 & pids+=("$!")
done
for id in "${pids[@]}"; do wait "$id"; done
du -b "$work"/*.webp
