#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../../.."
export MAGICK_THREAD_LIMIT=1
out=$PWD/docs/companion/bloop-ilusionista/fase4
cd build/bloop-ilusionista/fase4/encode
echo 'hoja,fondo,calidad,PSNR_dB' > "$out/calidad.csv"
for bank in {movimiento,cuidados}-{bebe,adulto}; do
    for bg in 252436 faf0df; do
        magick "$bank.png" -background "#$bg" -alpha remove -alpha off ref.png
        for q in 84 90 94; do
            magick "$bank-$q.webp" -background "#$bg" -alpha remove -alpha off candidate.png
            db=$(magick compare -metric PSNR ref.png candidate.png null: 2>&1 || [[ $? == 1 ]])
            echo "$bank,$bg,$q,${db%% *}" >> "$out/calidad.csv"
        done
    done
done
cat "$out/calidad.csv"
