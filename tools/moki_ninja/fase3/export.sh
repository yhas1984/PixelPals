#!/usr/bin/env bash
# Run from repository root after retrieving the instrumentation's files directory.
set -euo pipefail
b=build/moki-ninja-bambu/fase3
d=docs/companion/moki-ninja-bambu/fase3
src="$b/files"
grep -q 'PASS model=.*atlas=88 panels=44' "$b/instrument.log"
node tools/moki_ninja/fase3/check.mjs "$src"
opts=(-loglevel error -y -an -c:v libx264 -threads 4 -crf 16 -pix_fmt yuv420p -movflags +faststart)
count=$(awk -F, '$3~/^care-/{print $1;exit}' "$src/timeline.csv")
ffmpeg -framerate 25 -start_number 0 -i "$src/movie/%d.jpg" -frames:v "$count" "${opts[@]}" "$d/rituales.mp4"
ffmpeg -framerate 25 -start_number "$count" -i "$src/movie/%d.jpg" -frames:v 600 "${opts[@]}" "$d/objetos.mp4"
awk -F, '$3>0 && $2~/^C[0-9]+$/ {print "file panels/" $2 ".png";print "option framerate 50";print "duration " $3/1000; end=$2}
END{print "file panels/" end ".png";print "option framerate 50"}' "$src/clips.csv" > "$src/care.ffconcat"
ffmpeg -f concat -safe 0 -i "$src/care.ffconcat" -vf fps=50 -t 24 "${opts[@]}" "$d/cuidados.mp4"
install -m 644 "$src"/*.csv "$b/instrument.log" "$d/"
magick montage "$src/movie/"{158,276,411,421,672,840}.jpg -tile 2x3 -geometry "590x+2+2" -background "#171b33" -quality 94 "$d/previa.jpg"
magick montage "$src/movie/"{1003,1138,1241,1316,1444,1530}.jpg -tile 2x3 -geometry "590x+2+2" -background "#171b33" -quality 94 "$d/objetos.jpg"
magick montage "$src/movie/"{409,410,418,419}.jpg -tile 1x -crop 1200x275+0+300 -geometry "900x+1+1" -background "#171b33" -quality 95 "$d/captura.jpg"
for path in "$d"/*.mp4; do
  ffprobe -v error -show_entries stream=width,height,duration,nb_frames -of csv "$path"
done
