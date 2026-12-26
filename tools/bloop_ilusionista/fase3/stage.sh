#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../../.."
t=tools/bloop_ilusionista/fase3
d=docs/companion/bloop-ilusionista/fase3
w=build/bloop-ilusionista/fase3/android
grep -q 'applicationIdSuffix = ".backupqailusion3"' "$w/app/build.gradle.kts"
[[ ! "$w/app/build.gradle.kts" -ef app/build.gradle.kts ]]
java -Djava.awt.headless=true "$t/Cuidados.java"
node "$t/stage.mjs"
poses=(float peek boo giggle shy tender poof sleep)
for age in baby adult; do
    label=adulto
    if [[ $age == baby ]]; then label=bebe; fi
    for i in "${!poses[@]}"; do
        magick "$d/../fase2/atlas-$label.png" -crop "384x384+$((384*(i%4)))+$((384*(i/4)))" +repage -resize 768x768 \
            "$w/app/src/main/res/drawable-nodpi/bloop_${age}_2d_${poses[i]}.png"
    done
done
cp "$t/IlusionistaReviewTest.kt" "$w/app/src/androidTest/java/com/pixelpals/app/feature/home/"
