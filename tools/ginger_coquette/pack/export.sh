#!/usr/bin/env bash
set -euo pipefail
src=$(realpath "${1:?pass the pulled files directory}")
dest=docs/companion/ginger-coquette/fase4
install -m 644 "$src"/{memory,sequence,pixels}.csv "$dest/"
awk -F, 'NR>1 {
  file=sprintf("file frame-%03d.png",$1)
  print file; print "option framerate 200"; print "duration " $5/1000
} END{print file; print "option framerate 200"}' "$src/sequence.csv" > "$src/detail.ffconcat"
ffmpeg -loglevel error -y -f concat -safe 0 -i "$src/detail.ffconcat" -vf fps=50 -an -c:v libx264 -crf 15 -pix_fmt yuv420p -movflags +faststart "$dest/comparativa.mp4"
install -m 644 "$src/frame-006.png" "$dest/frente.png"
install -m 644 "$src/frame-002.png" "$dest/marcha.png"
install -m 644 "$src/frame-022.png" "$dest/aseo.png"
ffprobe -v error -show_entries stream=width,height,duration,nb_frames -of csv "$dest/comparativa.mp4"
