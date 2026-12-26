#!/usr/bin/env bash
set -euo pipefail
tool=tools/patito_marinero
dir=docs/companion/patito-marinero/fase4
work=build/patito-marinero/fase4
out="$dir/oneplus"
mkdir -p "$out"
# Use the same camera, timing, crop and sampling criteria as the previous proof.
sed -e 's@patito-marinero/fase3@patito-marinero/fase4@g' -e 's/5 tests/7 tests/g' "$tool/fase3/proof.sh" > "$work/compose.sh"
bash "$work/compose.sh"
cp "$work/android/captures/sailor/"{*.csv,*.png} "$out/"
magick montage "$out"/{BABY,ADULT}-rest.png -background '#252436' -tile 2x1 -geometry +0+0 "$out/rest.png"
magick montage "$out"/{BABY,ADULT}-hardware.png -tile 2x1 -geometry 600x+1+1 -background '#252436' "$work/hardware.jpg"
magick montage "$out"/{hogar.jpg,emociones.png} -tile 2x1 -geometry 760x+0+0 -background '#252436' "$work/views.jpg"
magick montage "$work/android/captures/care/"{BABY,ADULT}-desktop-{FEED-05,FEED-13,PET-19,REST-21,MEDICINE-10}.png \
    -tile 5x2 -crop 205x244+48+54 -geometry +1+1 -background '#252436' "$out/detail.png"
magick montage "$work/android/captures/sailor/"{BABY,ADULT}-{200,400,640}-{FEED,PLAY,PET,CLEAN,REST,MEDICINE}.png \
    -tile 6x6 -geometry 248x220+1+1 -background '#252436' "$out/sizes.png"
chmod 644 "$out"/*.csv "$out"/*.png
awk -F, 'NR>1 && ($3 < 0.97 || ($5-$4)^2>4) {exit 1} END{if(NR!=33)exit 1}' "$out/touch.csv"
for age in bebe adulto; do
    for bank in cuidados movimiento; do
        original="$work/encode/$bank-$age.png"
        compressed="$work/encode/$bank-$age-90.webp"
        magick compare -metric AE -channel A "$original" "$compressed" null:
    done
done
echo "Verified alpha on all four banks."
