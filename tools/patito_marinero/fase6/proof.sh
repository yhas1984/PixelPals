#!/usr/bin/env bash
set -euo pipefail
out=docs/companion/patito-marinero/fase6
w=build/patito-marinero/fase6/android
src=$w/captures
mkdir -p "$out/oneplus"
for method in previewBounds rollbackAndConcurrentAdultPurchase buyAndGrow reopenAdultWardrobe; do
    grep -q 'OK (1 test)' "$src/$method.log"
    cp "$src/$method.log" "$out/oneplus/"
done
grep -q 'OK (14 tests)' "$src/growth.log"
cp "$src/growth.log" "$out/oneplus/"
cp "$src"/wardrobe/*.{csv,png} "$out/oneplus/"
awk -F'"' '/^<testsuite / {s++;n+=$4;k+=$6;f+=$8;e+=$10} END {print "task,suites,tests,skipped,failures,errors";print "testDebugUnitTest,"s","n","k","f","e; if (!n || f || e) exit 1}' "$w"/app/build/test-results/testDebugUnitTest/TEST-*.xml > "$out/jvm.csv"
cd "$out/oneplus"
awk -F, 'FNR>1 {n++; if (!top || $3<top) top=$3; if (!bottom || $4<bottom) bottom=$4} END {print n,top,bottom; if (n!=96 || top<=0 || bottom<=0) exit 1}' {baby,adult}-{sailor,original}.csv
magick montage {catalog-baby,baby-walk,adult-fly}.png -background '#eee9e1' -tile 3x1 -geometry 350x690+5+5 ../probador.jpg
magick montage {short,confirm,owned,equipped-baby,catalog-adult,equipped-adult,removed,adult-swim}.png -background '#eee9e1' -tile 4x2 -geometry 312x600+4+4 ../compra.jpg
magick montage {baby-original,baby-swim,adult-original,adult-swim}.png -background '#eee9e1' -tile 4x1 -geometry 280x560+3+3 ../comparacion.jpg
