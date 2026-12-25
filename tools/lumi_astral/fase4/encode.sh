#!/usr/bin/env bash
# From the repository root. Masters remain unchanged.
set -euo pipefail
out=${1:-build/lumi-astral-review/fase4}
art=docs/companion/lumi-guardian-astral
mkdir -p "$out/native"
g++ -std=c++20 -O2 -Wall -Wextra tools/lumi_astral/fase4/encode.cpp -lpng -lwebp -o "$out/encode"
for age in bebe adulto; do
  magick "$art/fase3/movimiento-$age.png" -crop 384x384 +repage "$out/native/$age-M%d.png"
  magick "$art/fase3/cuidados-$age.png" -crop 256x256 +repage "$out/native/$age-C%d.png"
  magick "$art/fase2/arte-$age.png" -crop 384x384+0+1152 +repage "$out/native/$age-S0.png"
  magick "$art/fase2/arte-$age.png" -crop 384x384+768+1152 +repage "$out/native/$age-S1.png"
  magick "$out/native/$age-M0.png" -resize 128x128 -depth 8 PNG32:"$out/native/$age-P0.png"
done
cp "$art/fase4/contacto.png" "$out/native/adulto-M38.png"
magick "$out/native/adulto-C14.png" -flop -depth 8 PNG32:"$out/native/adulto-C14.png"
for size in 384 288 240; do
  dir="$out/$size"
  mkdir -p "$dir"/{0,95,90,85,ref,rows}
  for age in bebe adulto; do
    for k in M{0..39} S{0..1} C{0..23} P0; do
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
  awk -F, 'NR>1 && $1!~/-M(15|35)$/{a+=$8;b+=$11;c+=$14;d+=$17}END{print NR-1,a,b,c,d}' "$dir/metrics.csv"
done
