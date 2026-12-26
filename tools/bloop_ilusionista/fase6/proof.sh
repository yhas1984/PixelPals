#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../../.."
out="$PWD/docs/companion/bloop-ilusionista/fase6/oneplus"
mkdir -p "$out"
cd build/bloop-ilusionista/fase6/android
grep 'BUILD SUCCESSFUL' build.log jvm.log > "$out/pruebas.txt"
awk -F'"' '/<testsuite / {print $2,"tests=" $4,"skipped=" $6,"failures=" $8,"errors=" $10; count += $4; bad += $6+$8+$10} END {if(count!=24 || bad)exit 1}' app/build/test-results/testDebugUnitTest/TEST-*.xml >> "$out/pruebas.txt"
cd latest
for log in *.log; do
    grep -Fq 'OK (1 test)' "$log"
    echo "$log" >> "$out/pruebas.txt"
    cat "$log" >> "$out/pruebas.txt"
done
test "$(grep -c 'OK (1 test)' "$out/pruebas.txt")" -eq 8
cp hosts/hosts.csv "$out/"
bg='#252436'
magick montage hosts/{BABY,ADULT}.png -tile 2x1 -geometry 460x+3+3 -background "$bg" -quality 94 "$out/inicio.jpg"
cd wardrobe
cp shop.csv "$out/"
awk -F, 'FNR==1 {next} {print FILENAME "," $0} $3<=0 || $4<=0 {exit 1}' {baby,adult}-{original,illusionist}.csv > "$out/margenes.csv"
test "$(wc -l < "$out/margenes.csv")" -eq 88
sed -i '1i sheet,pose,step,top,bottomMargin' "$out/margenes.csv"
test "$(wc -l < shop.csv)" -eq 37
magick montage {baby,adult}-{original,illusionist}-{0,1,2,3}.png -tile 4x4 -geometry 430x+2+2 -background "$bg" -quality 96 "$out/poses.jpg"
magick montage baby-love.png adult-magic.png -tile 2x1 -geometry 460x+4+4 -background "$bg" -quality 96 "$out/probador.jpg"
magick montage short.png confirm.png owned.png equipped-baby.png equipped-adult.png removed.png -tile 3x2 -geometry 405x+3+3 -background "$bg" -quality 95 "$out/compra.jpg"
magick montage catalog-{baby,adult}.png -tile 2x1 -geometry 420x+3+3 -background "$bg" -quality 95 "$out/tienda.jpg"
magick montage {baby,adult}-sleep.png adult-original-sleep.png -tile 3x1 -geometry 361x+3+3 -background "$bg" -quality 95 "$out/descanso.jpg"
