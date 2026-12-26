#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../.."
b=build/looks12
d=docs/companion/looks12
mkdir -p "$d"
pets=(CORGI GINGER LUMI MOKI TARO PATITO BLOOP ANGEL DIABLILLO YUKI MENTA TELA)
printf 'pet,stage,pass,host,bitmap_kib,pss_kib,native_kib,graphics_kib\n' > "$d/memory.csv"
for pet in "${pets[@]}"; do
    grep -Fq 'OK (1 test)' "$b/$pet.log"
    path="$b/all-looks/$pet"
    awk -v pet="$pet" -F, 'NR>1 {if ($4<=0 || $5<=0 || $6<=0 || records[$1,$3]++) exit 1; print pet "," $0} END {if(NR!=5)exit 1}' "$path/memory.csv" >> "$d/memory.csv"
    for file in "$path"/{BABY,ADULT}-{desktop,next,shop,special}.png; do
        test -s "$file"
    done
done
awk -F'"' 'BEGIN {print "suite,tests,skipped,failures,errors"} /<testsuite / {print $2 "," $4 "," $6 "," $8 "," $10; count += $4; bad += $6+$8+$10} END {if(count<59 || bad)exit 1}' "$b"/qa/app/build/test-results/testDebugUnitTest/TEST-*.xml > "$d/jvm.csv"
for group in 0 1; do
    store=()
    moves=()
    for pet in "${pets[@]:group*6:6}"; do
        path="$b/all-looks/$pet"
        store+=("$path"/{BABY,ADULT}-{shop,special}.png)
        moves+=("$path"/{BABY,ADULT}-{desktop,next}.png)
    done
    magick montage "${store[@]}" -tile 4x -geometry 380x675+4+4 -background '#332f49' -quality 89 "$d/store-$group.jpg"
    magick montage "${moves[@]}" -tile 4x -geometry 300x300+4+4 -background '#332f49' -quality 93 "$d/launcher-$group.jpg"
done
magick montage "$b"/all-looks/{CORGI,GINGER,LUMI,MOKI,TARO}/{BABY,ADULT}-desktop.png -tile 2x -geometry 260x260+2+2 -background '#332f49' -quality 92 "$d/recovered.jpg"
if [[ -d "$b/repeat/all-looks" ]]; then
    for pet in CORGI GINGER LUMI MOKI TARO; do
        grep -Fq 'OK (1 test)' "$b/repeat/$pet.log"
        awk -v pet="$pet" -F, 'BEGIN {OFS=","} NR>1 {if ($4<=0 || $5<=0 || $6<=0 || records[$1,$3]++) exit 1; $2=2; print pet,$0} END {if(NR!=5)exit 1}' "$b/repeat/all-looks/$pet/memory.csv" >> "$d/memory.csv"
    done
fi
