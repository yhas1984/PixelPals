#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../../.."
t=tools/bloop_ilusionista/fase4
d=docs/companion/bloop-ilusionista
w=build/bloop-ilusionista/fase4/android
grep -q 'applicationIdSuffix = ".backupqailusion4"' "$w/app/build.gradle.kts"
[[ ! "$w/app/build.gradle.kts" -ef app/build.gradle.kts ]]
node "$t/stage.mjs"
cp "$t/BloopSheet.kt" "$w/app/src/main/java/com/pixelpals/app/core/visuals/"
cp "$t/"*Test.kt "$w/app/src/androidTest/java/com/pixelpals/app/feature/home/"
# Reproducir la referencia de fase 3 solo en la APK instrumentada.
for age in bebe adulto; do
    for i in {0..7}; do
        magick "$d/fase2/atlas-$age.png" -crop "384x384+$((384*(i%4)))+$((384*(i/4)))" +repage -resize 768x768 \
            "$w/app/src/androidTest/assets/source/legacy$i-$age.png"
    done
done
