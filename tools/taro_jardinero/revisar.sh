#!/usr/bin/env bash
# Ejecutar desde la raíz. Las salidas se generan solo en build/.
set -euo pipefail
out=build/taro-jardinero/fase2/revision
src=app/src/main/java/com/pixelpals/app
art=docs/companion/taro-jardinero/fase2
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
  grep 'const val TURN_SECONDS:' "$src/feature/home/CompanionMotion.kt"
} > "$out/Timing.kt"
{
  echo 'package com.pixelpals.app.core.motion'
  grep -E 'const val (WALK_SPEED_PIXELS_PER_SECOND|MOTION_SPEED_MULTIPLIER):' "$src/core/runtime/pets/TaroRuntimeDefinition.kt"
} > "$out/Speed.kt"
java -cp "$libs/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect \
  -cp "$libs/kotlin-stdlib-2.0.21.jar" -d "$out/check.jar" "$out"/{Timing,PetType,Speed}.kt \
  "$src"/core/motion/{PetArtworkScale,CorgiGait,DuckGait,GroundGait}.kt \
  "$src"/core/stage/PetStage.kt "$src"/feature/home/HomeGait.kt tools/taro_jardinero/Review.kt
java -Djava.awt.headless=true -cp "$out/check.jar:$libs/*" ReviewKt "$art" "$out" |
  ffmpeg -loglevel error -y -f rawvideo -pix_fmt bgr24 -s 1280x824 -framerate 50 -i - \
  -c:v libx264 -threads 4 -crf 16 -pix_fmt yuv420p -movflags +faststart -an "$out/taro-jardinero.mp4"
