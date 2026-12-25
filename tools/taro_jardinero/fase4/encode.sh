#!/usr/bin/env bash
# From the repository root. Masters remain unchanged.
set -euo pipefail
out=${1:-build/taro-jardinero/fase4}
art=docs/companion/taro-jardinero
mkdir -p "$out/native"
g++ -std=c++20 -O2 -Wall -Wextra tools/lumi_astral/fase4/encode.cpp -lpng -lwebp -o "$out/encode"
for age in bebe adulto; do
  magick "$art/fase3/movimiento-$age.png" -crop 384x384 +repage "$out/native/$age-M%d.png"
  magick "$art/fase3/cuidados-$age.png" -crop 256x256 +repage "$out/native/$age-C%d.png"
  for i in 1 2 3 4; do
    magick "$art/fase2/atlas-$age.png" -crop "384x384+$(((i-1)*384))+768" +repage "$out/native/$age-G$i.png"
  done
  # One texture for equal and reflected cells. Check before encoding.
  for pair in G1:M12 G3:M13 M30:M2 M31:M3 M14:M13 M15:M12; do
    key=${pair%:*}; source=${pair#*:}
    flip=()
    if [[ $key == M14 || $key == M15 ]]; then flip=(-flop); fi
    magick "$out/native/$age-$source.png" "${flip[@]}" -depth 8 rgba:- | cmp - <(magick "$out/native/$age-$key.png" -depth 8 rgba:-)
  done
  magick "$out/native/$age-M24.png" -trim +repage -resize 106x106 -background none -gravity center -extent 128x128 -depth 8 PNG32:"$out/native/$age-P0.png"
done
for size in 384 288 240; do
  dir="$out/$size"
  mkdir -p "$dir"/{0,95,90,85,ref,rows}
  for age in bebe adulto; do
    for k in M{0..13} M{16..29} M{32..39} G2 G4 C{0..23} P0; do
      if [[ $size != 384 && ( $k == C* || $k == P* ) ]]; then
        cp "$out/384/rows/$age-$k.csv" "$dir/rows/"
        continue
      fi
      case "$k" in C*) side=256;; P*) side=128;; *) side=$size;; esac
      echo "$dir" "$age-$k" "$side" "$out"
    done
  done | xargs -P 6 -n4 bash -euc '
    d=$1; name=$2; side=$3; out=$4
    if [[ $side == 288 || $side == 240 ]]; then
      magick "$out/native/$name.png" -filter Mitchell -resize "$side"x"$side" -depth 8 PNG32:"$d/ref/$name.png"
    else
      cp "$out/native/$name.png" "$d/ref/"
    fi
    "$out/encode" "$d" "$name" "$side" > "$d/rows/$name.csv"
  ' _
  echo "name,side,x,y,w,h,ground,b0,sse0,n0,b95,sse95,n95,b90,sse90,n90,b85,sse85,n85" > "$dir/metrics.csv"
  LC_ALL=C
  cat "$dir"/rows/*.csv >> "$dir/metrics.csv"
  awk -F, 'NR>1{a+=$8;b+=$11;c+=$14;d+=$17}END{print NR-1,a,b,c,d}' "$dir/metrics.csv"
done
