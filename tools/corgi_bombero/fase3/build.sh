#!/usr/bin/env bash
set -euo pipefail
phase=fase3
if [[ ${1:-} == --fase4 ]]; then phase=fase4; fi
if [[ ${1:-} == --fase5 ]]; then phase=fase5; fi
if [[ ${1:-} == --fase6 ]]; then phase=fase6; fi
if [[ ${1:-} == --fase7 ]]; then phase=fase7; fi
cd "$(dirname "$0")/../../../build/corgi-bombero/$phase/android"
export ANDROID_HOME="${ANDROID_HOME:-$HOME/Android/Sdk}"
export ANDROID_USER_HOME="$PWD/../../../../.audit-android-home"
gradle=("$HOME"/.gradle/wrapper/dists/gradle-8.13-bin/*/gradle-8.13/bin/gradle)
"${gradle[0]}" --offline --max-workers=4 -Pandroid.useAndroidX=true -Pkotlin.code.style=official -Dorg.gradle.jvmargs=-Xmx4g :app:assembleDebug :app:assembleDebugAndroidTest > build.log 2>&1 || { grep -E '^e: |^\* What went wrong|^> |^BUILD FAILED|^FAILURE' build.log | tail -15; exit 1; }
grep 'BUILD SUCCESSFUL' build.log
