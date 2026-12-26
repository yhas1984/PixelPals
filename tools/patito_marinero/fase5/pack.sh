#!/usr/bin/env bash
set -euo pipefail
out=app/src/main/assets/looks/patito_marinero
src=docs/companion/patito-marinero/fase4/pack
work=build/patito-marinero/fase5
mkdir -p "$work" "$out"/{baby,adult}
javac -d "$work" tools/patito_marinero/{fase3/CareAtlas,fase5/EvolutionPack}.java
java -Djava.awt.headless=true -cp "$work" EvolutionPack "$work"
for age in baby adult; do
    from=bebe
    folder=pets/patito/baby
    if [[ $age == adult ]]; then from=adulto; folder=pets/patito; fi
    cp "$src/$from/"*.webp "$out/$age/"
    for name in patito_motion_v2 care_v1; do
        sed "s|$folder/|looks/patito_marinero/$age/|g" "$src/$from/$name.json" > "$out/$age/$name.json"
    done
    magick "$work/$from.png" -quality 94 -define webp:method=5 -define webp:use-sharp-yuv=true "$out/$age/evolution.webp"
done
