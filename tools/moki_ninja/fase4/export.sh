#!/usr/bin/env bash
set -euo pipefail
out=build/moki-ninja-bambu/fase4
dest=docs/companion/moki-ninja-bambu/fase4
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
install -m 644 "$src/frame-032.png" "$dest/lengua.png"
magick montage "$src"/contact-{8,9,10,11,13,14,15,16}.png -tile 2x4 -geometry 704x422+2+2 -background '#181a2b' -quality 94 "$dest/contactos.jpg"
