#!/usr/bin/env bash
# Assemble the QA panels from the PNG files re-exported by the Android loader.
set -euo pipefail
device=${1:?pass pulled files directory}
out=docs/companion/corgi-explorador/fase4
old=docs/companion/corgi-explorador/fase3
work=${2:?pass a scratch directory}
mkdir -p "$work"
font=DejaVu-Sans
for age in bebe adulto; do
  for sheet in care_v1 corgi_motion_v2; do
    key=C
    if [[ $sheet == corgi_motion_v2 ]]; then key=M; fi
    for src in old device; do
      magick "${!src}/$age-$sheet.png" -crop 256x256 +repage "$work/$age-$src-$key%d.png"
    done
  done
done
# C13 at 2x, on the same background in both columns.
magick montage "$work/"adulto-{old,device}-C13.png -tile 2x1 -geometry +0+0 -background '#222438' "$work/pair.png"
magick "$work/pair.png" -filter point -resize 200% -background '#222438' -gravity north -splice 0x60 \
  -gravity northwest -fill '#ffcf80' -font "${font}-Bold" -pointsize 24 -annotate +60+28 'Antes  /  C13' -annotate +572+28 'Explorador  /  C13' "$out/aseo.png"
: > "$work/sequence.txt"
index=0
for key in M10 M11 M12 M13 C8 C9 C10 C11 C12 C13 C14 C15 C20 C21 C22 C23; do
  for tone in dark light; do
    bg='#222438'; ink='#f9f4e3'; accent='#ffcf80'
    if [[ $tone == light ]]; then bg='#f9f4e3'; ink='#202339'; accent='#306451'; fi
    args=()
    for age in bebe adulto; do
      size=256
      if [[ $age == bebe ]]; then size=187; fi
      for src in old device; do
        args+=( '(' "$work/$age-$src-$key.png" -resize "${size}x${size}" -background "$bg" -gravity south -extent 384x280 ')' )
      done
    done
    magick montage "${args[@]}" -tile 2x2 -geometry +0+0 -background "$bg" "$work/current.png"
    magick "$work/current.png" -background "$bg" -gravity north -splice 0x82 -gravity south -splice 0x30 \
      -gravity northwest -font "${font}-Bold" -pointsize 19 -fill "$accent" \
      -annotate +26+23 "CORGI   /   $key" -annotate +26+56 'Fase 3' -annotate +408+56 'Paquete optimizado' \
      -fill "$ink" -pointsize 15 -annotate +26+120 'BEBÉ' -annotate +26+402 'ADULTO' \
      -stroke "$accent" -strokewidth 1 -draw "line 26,92 740,92" "$work/$tone-$key.png"
  done
done
for tone in dark light; do
  for key in M10 M11 M12 M13 M10 M11 M12 M13 M10 M11 M12 M13 M10 M11 M12 M13 C8 C9 C10 C9 C10 C11 C12 C13 C13 C13 C14 C14 C14 C15 C20 C21 C21 C22 C22 C23; do
    duration=0.50
    if [[ $key == M* ]]; then duration=0.13; fi
    printf "file '%s-%s.png'\noption framerate 100\nduration %s\n" "$tone" "$key" "$duration" >> "$work/sequence.txt"
  done
done
printf "file 'light-C23.png'\noption framerate 100\n" >> "$work/sequence.txt"
ffmpeg -v error -y -f concat -safe 0 -i "$work/sequence.txt" -an -vf 'fps=50,format=yuv420p' -t 24.16 -c:v libx264 -threads 4 -crf 15 -movflags +faststart "$out/comparativa.mp4"
cp "$work/dark-M11.png" "$out/marcha.png"
magick montage "$work/"adulto-{old,device}-C{2,3,12,14}.png -tile 4x2 -crop 87x50+106+190 -geometry '261x150+2+2' -background '#222438' "$out/patas.png"
