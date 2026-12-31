#!/usr/bin/env bash
cd "$(dirname "$0")/../../.."
set -e
w=build/corgi-bombero/fase7/android
rsync -rt app/src/test "$w/app/src/"
cd "$w"
export ANDROID_HOME="$HOME/Android/Sdk"
export ANDROID_USER_HOME="$PWD/../../../../.audit-android-home"
gradle=("$HOME"/.gradle/wrapper/dists/gradle-8.13-bin/*/gradle-8.13/bin/gradle)
"${gradle[0]}" --offline --max-workers=4 -Pandroid.useAndroidX=true -Pkotlin.code.style=official -Dorg.gradle.jvmargs=-Xmx4g :app:testDebugUnitTest --tests "*Corgi*Test" --tests "com.pixelpals.app.feature.store.*" --tests "*Wardrobe*Test" --tests "*HomeDepthTest" > unit.log 2>&1 || { grep -E '^e: |^\* What went wrong|^> |^BUILD FAILED|^FAILURE| FAILED$' unit.log|tail -18; exit 1; }
tail -3 unit.log
report=../../../../docs/companion/corgi-bombero/fase-7/oneplus
mkdir -p "$report"
{
    echo 'class,tests,skipped,failures,errors'
    grep -h '<testsuite ' app/build/test-results/testDebugUnitTest/TEST-*.xml |
        sed -E 's#^.*name="([^"]*)" tests="([0-9]+)" skipped="([0-9]+)" failures="([0-9]+)" errors="([0-9]+)".*#\1,\2,\3,\4,\5#'
} > "$report/jvm.csv"
awk -F, 'NR>1 {t+=$2; faults+=$3+$4+$5} END{print NR-1,t; if(t<47 || faults)exit 1}' "$report/jvm.csv"
