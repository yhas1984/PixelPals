#!/usr/bin/env bash
set -euo pipefail
out=build/lumi-astral-review/fase4
dest=docs/companion/lumi-guardian-astral/fase4
src="$out/files"
for name in review-bebe film-bebe {hardware,software,sheets}-{adulto,bebe}; do
  grep -q 'result=PASS' "$out/$name.log"
  echo "$name"
  cat "$out/$name.log"
done > "$dest/instrument.log"
install -m 644 "$src"/{hardware,sequence,pixels,{software,hardware,sheets}-{bebe,adulto}}.csv "$dest/"
awk -F, 'NR>1 {
  file=sprintf("file frame-%03d.png",$1)
  print file; print "option framerate 100"; print "duration " $5/1000; total+=$5
} END{print file; print "option framerate 100"}' "$src/sequence.csv" > "$src/detail.ffconcat"
duration=$(awk -F, 'NR>1{sum+=$5}END{print sum/1000}' "$src/sequence.csv")
ffmpeg -loglevel error -y -f concat -safe 0 -i "$src/detail.ffconcat" -vf fps=50 -t "$duration" -an -c:v libx264 -threads 4 -crf 15 -pix_fmt yuv420p -movflags +faststart "$dest/comparativa.mp4"
install -m 644 "$src/frame-036.png" "$dest/magia.png"
install -m 644 "$src/frame-070.png" "$dest/limpieza.png"
