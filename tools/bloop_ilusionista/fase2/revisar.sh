#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../../.."
d=docs/companion/bloop-ilusionista/fase2
b=build/bloop-ilusionista/fase2
mkdir -p "$b"
root=${DEBUG_ROOT:-.}
if [[ -z "${DEBUG_ROOT:-}" && -d build/welcome-install-debug/app/build/tmp/kotlin-classes/debug ]]; then
    root=build/welcome-install-debug
fi
if [[ "$root" != "." ]]; then
    for f in motion/PetArtworkScale domain/PetType stage/PetStage; do
        source_file=app/src/main/java/com/pixelpals/app/core/$f.kt
        cmp "$source_file" "$root/$source_file"
    done
fi
classes=$root/app/build/tmp/kotlin-classes/debug
resources=$root/app/build/intermediates/compile_and_runtime_not_namespaced_r_class_jar/debug/processDebugResources/R.jar
kotlin=("$HOME"/.gradle/wrapper/dists/gradle-8.13-bin/*/gradle-8.13/lib/kotlin-stdlib-*.jar)
classpath="$classes:$resources:${KOTLIN_STDLIB:-${kotlin[0]}}"
javac -encoding UTF-8 -cp "$classpath" -d "$b" tools/bloop_ilusionista/fase2/Ilusionista.java
magick app/src/main/assets/home3d/backdrops/bloop_cozy.webp "$b/hogar.png"
function render_bloop() {
    java -Djava.awt.headless=true -Xmx512m -cp "$b:$classpath" Ilusionista "$@"
}
render_bloop
if [[ ${1:-} == --check ]]; then exit 0; fi
for speed in normal lento; do
    render_bloop "$speed" | ffmpeg -y -v error -f rawvideo -pixel_format bgr24 -video_size 1280x720 \
        -framerate 30 -i - -an -c:v libx264 -threads 4 -crf 15 -preset veryfast -pix_fmt yuv420p \
        -movflags +faststart "$d/$speed.mp4"
    ffprobe -v error -show_entries stream=codec_name,width,height,nb_frames,duration "$d/$speed.mp4"
done
