#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../.."
mode=${1:-qa}
[[ $mode == qa || $mode == debug ]]
w=build/looks-final/$mode
mkdir -p "$w/app"
cp settings.gradle.kts build.gradle.kts "$w/"
cp app/{build.gradle.kts,proguard-rules.pro} "$w/app/"
rsync -ac --exclude=keys.env --exclude=gradle.properties app/src/main app/src/debug app/src/carePreview "$w/app/src/"
rsync -ac app/schemas "$w/app/"
tasks=(:app:assembleDebug)
if [[ $mode == qa ]]; then
    sed -i 's/applicationIdSuffix = ".debug"/applicationIdSuffix = ".backupqalooks8"/; /androidTestImplementation.*\(uiautomator\|room-testing\)/d' "$w/app/build.gradle.kts"
    grep -q 'applicationIdSuffix = ".backupqalooks8"' "$w/app/build.gradle.kts"
    tests=app/src/androidTest/java/com/pixelpals/app
    # Resolver AAR ya presentes en la caché local, sin peticiones de red.
    cache="$HOME/.gradle/caches/modules-2/files-2.1"
    for module in androidx.recyclerview/recyclerview/1.4.0 androidx.viewpager2/viewpager2/1.1.0-beta02; do
        dest="$w/local-repo/${module/./\/}"
        mkdir -p "$dest"
        cp "$cache/$module"/*/* "$dest/"
    done
    sed -i '/repositoriesMode.set/,+2{s/google()/maven { url = uri("local-repo") }; google()/;}' "$w/settings.gradle.kts"
    echo 'configurations.configureEach { resolutionStrategy.force("androidx.viewpager2:viewpager2:1.1.0-beta02") }' >> "$w/app/build.gradle.kts"
    mkdir -p "$w/$tests"/{feature/home,feature/store,behavior}
    cp "$tests"/feature/home/{DesktopReplay,IsolatedHomeContext}.kt "$w/$tests/feature/home/"
    cp "$tests/behavior/TestPetBridge.kt" "$w/$tests/behavior/"
    if [[ -f "$tests/feature/store/AtlasOutfitTest.kt" ]]; then
        cp "$tests/feature/store/AtlasOutfitTest.kt" "$w/$tests/feature/store/"
        tasks+=(:app:assembleDebugAndroidTest)
    fi
fi
export ANDROID_HOME="$HOME/Android/Sdk" ANDROID_USER_HOME="$PWD/.audit-android-home"
cd "$w"
"$HOME"/.gradle/wrapper/dists/gradle-8.13-bin/*/gradle-8.13/bin/gradle --offline --max-workers=4 -Pandroid.useAndroidX=true -Pkotlin.code.style=official -Dorg.gradle.jvmargs=-Xmx4g "${tasks[@]}" >compile.log 2>&1 || { tail -38 compile.log;exit 1; }
grep 'BUILD SUCCESSFUL' compile.log
