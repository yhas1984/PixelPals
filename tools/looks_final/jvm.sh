#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../.."
export ANDROID_USER_HOME="$PWD/.audit-android-home"
w=build/looks-final/qa
grep -q 'applicationIdSuffix = ".backupqalooks8"' "$w/app/build.gradle.kts"
mkdir -p "$w/app/src/test/java"
find app/src/test -type f -name "*Test.kt" | grep -E "(PetStageVisuals|FlightGesture|InstinctExpression|SignatureVisit|ExtraFilters|PetArtworkScale)Test.kt$" | while read -r file; do cp "$file" "$w/app/src/test/java/"; done
cd "$w"
sed -i '/testImplementation.*\(room-testing\|work-testing\|coroutines-test\)/d' app/build.gradle.kts
export ANDROID_HOME="${ANDROID_HOME:-$HOME/Android/Sdk}"
gradle=("$HOME"/.gradle/wrapper/dists/gradle-8.13-bin/*/gradle-8.13/bin/gradle)
"${gradle[0]}" --offline --max-workers=4 -Pandroid.useAndroidX=true -Pkotlin.code.style=official -Dorg.gradle.jvmargs=-Xmx4g :app:testDebugUnitTest --tests "*PetStageVisualsTest" --tests "*FlightGestureTest" --tests "*InstinctExpressionTest" --tests "*SignatureVisitTest" --tests "*ExtraFiltersTest" --tests "*PetArtworkScaleTest" > jvm.log 2>&1 || { grep -E '^e: |^\* What went wrong|^> |^BUILD FAILED|^FAILURE' jvm.log | tail -15; exit 1; }
grep 'BUILD SUCCESSFUL' jvm.log
