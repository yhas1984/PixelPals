#!/usr/bin/env bash
set -euo pipefail
out="$PWD/docs/companion/patito-marinero/fase5/oneplus"
work="$PWD/build/patito-marinero/fase5"
dir="$work/android/captures"
mkdir -p "$out"
# Keep the phase 3 camera and timing for direct comparison.
sed -e 's@patito-marinero/fase3@patito-marinero/fase5@g' -e 's/5 tests/10 tests/g' tools/patito_marinero/fase3/proof.sh > "$work/compose.sh"
bash "$work/compose.sh"
cp "$dir"/{integration,sailor}/*.csv "$dir/sailor/"*hardware.png "$out/"
cp "$dir"/integration/evolution-*.png "$out/"
bg='#252436'
magick montage "$out"/evolution-{0,1,2}.png -tile 3x1 -geometry 380x+1+1 -background "$bg" "$out/evolution.jpg"
magick montage "$dir"/integration/{BABY,ADULT}-desktop-{8,4,9,6,7}.png -tile 5x2 -crop 252x258+24+21 -geometry +0+0 -background "$bg" "$out/desktop-flight.png"
magick montage "$dir"/integration/{BABY,ADULT}-home-{8,4,9,6,7}.png -tile 5x2 -geometry 500x+1+1 -background "$bg" -quality 94 "$out/home-flight.jpg"
magick montage "$dir"/integration/{BABY,ADULT}-{plain,home}.png -tile 2x2 -geometry 650x+1+1 -background "$bg" -quality 94 "$out/switch.jpg"
magick montage "$dir"/sailor/{BABY,ADULT}-rest.png -tile 2x1 -geometry +0+0 -background "$bg" "$out/rest.png"
magick montage "$dir"/sailor/{BABY,ADULT}-{200,400,640}-{FEED,PLAY,PET,CLEAN,REST,MEDICINE}.png \
    -tile 6x6 -geometry 248x220+1+1 -background "$bg" "$out/sizes.png"
chmod 644 "$out"/*.{csv,png}
magick "$out/home-flight.jpg" -resize 1450x "$work/flight.jpg"
magick montage "$out"/{hogar.jpg,emociones.png} -tile 2x1 -geometry 710x+0+0 -background "$bg" "$work/views.jpg"
cmp "$out/samples.csv" docs/companion/patito-marinero/fase4/oneplus/samples.csv
cmp "$out/memory.csv" docs/companion/patito-marinero/fase4/oneplus/memory.csv
cmp "$out/touch.csv" docs/companion/patito-marinero/fase4/oneplus/touch.csv
