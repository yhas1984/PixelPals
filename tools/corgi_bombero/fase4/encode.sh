#!/usr/bin/env bash
# Exportación de atlas RGBA. No se escribe sobre el arte original.
set -euo pipefail
cd "$(dirname "$0")/../../.."
export MAGICK_THREAD_LIMIT=1
d=docs/companion/corgi-bombero
b=build/corgi-bombero/fase4/encode
mkdir -p "$b"
encode() {
    local age=$1 name=$2 side=$3 cols=3 rows=3 q stem="$b/$1-$2-$3" source="$d/fase-3/$2-$1.png"
    if [[ $name == movimiento || $name == cuidados ]]; then cols=4; rows=6; fi
    local -a filter=(-filter Lanczos)
    if [[ $name == movimiento || $name == opuesto ]]; then
        # Conservar el contraste del escudo y de las bandas al reducir las dos hojas de marcha.
        filter+=(-define filter:blur=.84)
    fi
    if [[ $side == 256 ]]; then
        cp "$source" "$stem.png"
    else
        magick "$source" "${filter[@]}" -resize "$((cols*side))x$((rows*side))!" -depth 8 "PNG32:$stem.png"
    fi
    for q in 84 90 94; do
        [[ $side != 256 || $q == 90 ]] || continue
        magick "$stem.png" -define webp:method=6 -define webp:use-sharp-yuv=true \
            -define webp:alpha-quality=100 -quality "$q" "$stem-$q.webp"
        cmp <(magick "$stem.png" -alpha extract -depth 8 gray:-) <(magick "$stem-$q.webp" -alpha extract -depth 8 gray:-)
    done
}
for age in bebe adulto; do
    size=176; if [[ $age == adulto ]]; then size=208; fi
    for side in "$size" 256; do
        jobs=()
        for bank in movimiento cuidados salto salto-i opuesto; do
            encode "$age" "$bank" "$side" & jobs+=("$!")
        done
        for pid in "${jobs[@]}"; do wait "$pid"; done
    done
done
