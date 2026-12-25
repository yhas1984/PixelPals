#!/usr/bin/env bash
# Desde la raíz del proyecto. Solo genera ficheros en build/.
set -euo pipefail
out=build/lumi-astral-review/fase2/validacion
src=app/src/main/java/com/pixelpals/app
arte=docs/companion/lumi-guardian-astral/fase2
libs=( "$HOME"/.gradle/wrapper/dists/gradle-8.13-bin/*/gradle-8.13/lib )
mkdir -p "$out"
cat > "$out/PetType.kt" <<'KT'
package com.pixelpals.app.core.domain
enum class PetType { CORGI, GINGER, LUMI, BLOOP, PATITO, MOKI, TARO, ANGEL, DIABLILLO, YUKI, MENTA, TELA }
KT
{
  echo 'package com.pixelpals.app.feature.home'
  echo 'object CompanionRestPreview {'
  grep 'const val HOME_ACTOR_SIZE:' "$src/feature/home/CompanionRestPreview.kt"
  echo '}'
  grep -E 'const val (TURN_SECONDS|WAKE_SECONDS):' "$src/feature/home/CompanionMotion.kt"
  grep 'const val WAKE_FRAME_DURATION_SECONDS ' "$src/core/motion/LumiMotionController.kt" | sed 's/private //'
  grep 'stride = drawSize' "$src/core/motion/LumiMotionController.kt" | sed 's/stride =/fun desktopStride(drawSize: Float, growth: Float) =/'
} > "$out/Timing.kt"
java -cp "$libs/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect \
  -cp "$libs/kotlin-stdlib-2.0.21.jar" -d "$out/check.jar" "$out"/{Timing,PetType}.kt \
  "$src"/core/motion/{PetArtworkScale,CorgiGait,DuckGait,GroundGait}.kt \
  "$src"/core/stage/PetStage.kt "$src"/core/visuals/LumiOrb.kt "$src"/feature/home/HomeGait.kt tools/lumi_astral/Review.kt
java -Djava.awt.headless=true -cp "$out/check.jar:$libs/*" ReviewKt "$arte" "$out" |
  ffmpeg -loglevel error -y -f rawvideo -pix_fmt bgr24 -s 1280x720 -framerate 50 -i - \
  -c:v libx264 -threads 4 -crf 16 -pix_fmt yuv420p -movflags +faststart -an "$out/lumi-astral.mp4"
