#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../../../build/bloop-ilusionista/fase5/android"
export ANDROID_HOME="${ANDROID_HOME:-$HOME/Android/Sdk}"
gradle=("$HOME"/.gradle/wrapper/dists/gradle-8.13-bin/*/gradle-8.13/bin/gradle)
"${gradle[0]}" --offline --max-workers=4 -Pandroid.useAndroidX=true -Pkotlin.code.style=official -Dorg.gradle.jvmargs=-Xmx4g :app:assembleDebug :app:assembleDebugAndroidTest > build.log 2>&1 || { grep -E '^e: |^\* What went wrong|^> |^BUILD FAILED|^FAILURE' build.log | tail -15; exit 1; }
grep 'BUILD SUCCESSFUL' build.log
