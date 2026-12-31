#!/usr/bin/env bash
cd "$(dirname "$0")/../../.."
set -e
w=build/corgi-bombero/fase5/android
for file in $(find app/src/test/java/com/pixelpals/app -type f -name 'Corgi*Test.kt'); do mkdir -p "$w/$(dirname "$file")"; cp "$file" "$w/$file"; done
cd "$w"
export ANDROID_HOME="$HOME/Android/Sdk"
export ANDROID_USER_HOME="$PWD/../../../../.audit-android-home"
gradle=("$HOME"/.gradle/wrapper/dists/gradle-8.13-bin/*/gradle-8.13/bin/gradle)
"${gradle[0]}" --offline --max-workers=4 -Pandroid.useAndroidX=true -Pkotlin.code.style=official -Dorg.gradle.jvmargs=-Xmx4g :app:testDebugUnitTest > unit.log 2>&1 || { grep -E '^e: |^\* What went wrong|^> |^BUILD FAILED|^FAILURE| FAILED$' unit.log|tail -18; exit 1; }
tail -3 unit.log
report=../../../../docs/companion/corgi-bombero/fase-5/oneplus
mkdir -p "$report"
{
    echo 'class,tests,skipped,failures,errors'
    grep -h '<testsuite ' app/build/test-results/testDebugUnitTest/TEST-*Corgi*Test.xml |
        sed -E 's#^.*name="([^"]*)" tests="([0-9]+)" skipped="([0-9]+)" failures="([0-9]+)" errors="([0-9]+)".*#\1,\2,\3,\4,\5#'
} > "$report/jvm.csv"
awk -F, 'NR>1 {t+=$2; faults+=$3+$4+$5} END{print NR-1,t; if(t<47 || faults)exit 1}' "$report/jvm.csv"
