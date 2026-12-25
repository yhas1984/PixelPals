#!/usr/bin/env bash
# Run from repository root after retrieving the instrumentation's files directory.
set -euo pipefail
b=build/lumi-astral-review/fase3
d=docs/companion/lumi-guardian-astral/fase3
src="$b/files"
grep -q 'PASS model=.*atlas=128 panels=64' "$b/instrument.log"
node tools/lumi_astral/fase3/check.mjs "$src"
opts=(-loglevel error -y -an -c:v libx264 -threads 4 -crf 16 -pix_fmt yuv420p -movflags +faststart)
count=$(awk 'END{print NR-1}' "$src/timeline.csv")
ffmpeg -framerate 25 -start_number 0 -i "$src/movie/%d.jpg" -frames:v "$count" "${opts[@]}" "$d/rituales.mp4"
awk -F, '$2~/^C[0-9]+$/ {print "file panels/" $2 ".png";print "option framerate 50";print "duration " $3/1000; end=$2}
END{print "file panels/" end ".png";print "option framerate 50"}' "$src/clips.csv" > "$src/care.ffconcat"
ffmpeg -f concat -safe 0 -i "$src/care.ffconcat" -vf fps=50 -t 24 "${opts[@]}" "$d/cuidados.mp4"
install -m 644 "$src"/*.csv "$b/instrument.log" "$d/"
install -m 644 "$src/movie/370.jpg" "$d/arbol.jpg"
for path in "$d"/*.mp4; do
  ffprobe -v error -show_entries stream=width,height,duration,nb_frames -of csv "$path"
done
