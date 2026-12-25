#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../../../build/bloop-ilusionista/fase6/android"
grep -q 'applicationIdSuffix = ".backupqailusion6"' app/build.gradle.kts
if [[ ! -d unusedUnitTests ]]; then
    mv app/src/test unusedUnitTests
    mkdir -p app/src/test/java
    find unusedUnitTests -type f -name "*Test.kt" | grep -E "(PetStageVisuals|FlightGesture|InstinctExpression|SignatureVisit|ExtraFilters|PetArtworkScale)Test.kt$" | while read -r file; do cp "$file" app/src/test/java/; done
    sed -i '/testImplementation.*\(room-testing\|work-testing\|coroutines-test\)/d' app/build.gradle.kts
fi
export ANDROID_HOME="${ANDROID_HOME:-$HOME/Android/Sdk}"
gradle=("$HOME"/.gradle/wrapper/dists/gradle-8.13-bin/*/gradle-8.13/bin/gradle)
"${gradle[0]}" --offline --max-workers=4 -Pandroid.useAndroidX=true -Pkotlin.code.style=official -Dorg.gradle.jvmargs=-Xmx4g :app:testDebugUnitTest --tests "*PetStageVisualsTest" --tests "*FlightGestureTest" --tests "*InstinctExpressionTest" --tests "*SignatureVisitTest" --tests "*ExtraFiltersTest" --tests "*PetArtworkScaleTest" > jvm.log 2>&1 || { grep -E '^e: |^\* What went wrong|^> |^BUILD FAILED|^FAILURE' jvm.log | tail -15; exit 1; }
grep 'BUILD SUCCESSFUL' jvm.log
