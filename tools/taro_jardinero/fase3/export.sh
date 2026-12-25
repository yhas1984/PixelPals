#!/usr/bin/env bash
# Run from repository root after retrieving the instrumentation's files directory.
set -euo pipefail
b=build/taro-jardinero/fase3
d=docs/companion/taro-jardinero/fase3
src="$b/files"
grep -q 'PASS model=.*atlas=128 panels=64' "$b/instrument.log"
node tools/taro_jardinero/fase3/check.mjs "$src"
opts=(-loglevel error -y -an -c:v libx264 -threads 4 -crf 16 -pix_fmt yuv420p -movflags +faststart)
count=$(awk -F, '$3~/^care-/{print $1;exit}' "$src/timeline.csv")
ffmpeg -framerate 25 -start_number 0 -i "$src/movie/%d.jpg" -frames:v "$count" "${opts[@]}" "$d/rituales.mp4"
ffmpeg -framerate 25 -start_number "$count" -i "$src/movie/%d.jpg" -frames:v 600 "${opts[@]}" "$d/objetos.mp4"
awk -F, '$3>0 && $2~/^C[0-9]+$/ {print "file panels/" $2 ".png";print "option framerate 50";print "duration " $3/1000; end=$2}
END{print "file panels/" end ".png";print "option framerate 50"}' "$src/clips.csv" > "$src/care.ffconcat"
ffmpeg -f concat -safe 0 -i "$src/care.ffconcat" -vf fps=50 -t 24 "${opts[@]}" "$d/cuidados.mp4"
install -m 644 "$src"/*.csv "$b/instrument.log" "$d/"
magick montage "$src/movie/"{106,170,235,435,870,1120}.jpg -tile 2x3 -geometry "590x+2+2" -background "#171b33" -quality 94 "$d/previa.jpg"
magick montage "$src/movie/"{1274,1420,1488,1566,1715,1804}.jpg -tile 2x3 -geometry "590x+2+2" -background "#171b33" -quality 94 "$d/objetos.jpg"
magick montage "$src/movie/"{416,428,436,448,852,860,870,880}.jpg -tile 2x -crop 1200x340+0+212 -geometry "600x+1+1" -background "#171b33" -quality 95 "$d/molinillo.jpg"
for path in "$d"/*.mp4; do
  ffprobe -v error -show_entries stream=width,height,duration,nb_frames -of csv "$path"
done
