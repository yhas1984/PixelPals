#!/usr/bin/env bash
# Run from the repository root with the pulled files/ directory.
set -euo pipefail
src=$(realpath "${1:?pass the files directory from the test package}")
dest=docs/companion/ginger-coquette/fase3
node tools/ginger_coquette/full/check.mjs "$src"
install -m 644 "$src"/*.csv "$src"/*.png "$dest/"
n=$(awk -F, 'END{print $1+1}' "$src/timeline.csv")
opts=(-loglevel error -y -an -c:v libx264 -crf 16 -pix_fmt yuv420p -movflags +faststart)
ffmpeg -framerate 25 -i "$src/movie/%04d.jpg" -frames:v "$n" "${opts[@]}" "$dest/hogar.mp4"
# Keep the timeline in centiseconds. The last duplicate closes the final hold.
awk -F, 'NR>1 {
  file="file panels/" $2 ".png"
  print file; print "option framerate 100"; print "duration " $3/1000
} END{print file; print "option framerate 100"}' "$src/clips.csv" > "$src/detail.ffconcat"
ffmpeg -f concat -safe 0 -i "$src/detail.ffconcat" -vf fps=50 "${opts[@]}" "$dest/detalle.mp4"
install -m 644 "$src"/panels/M1.png "$dest/aseo.png"
install -m 644 "$src"/panels/M12.png "$dest/salto.png"
for path in "$dest"/*.mp4; do
  ffprobe -v error -show_entries stream=width,height,duration,nb_frames -of csv "$path"
done
