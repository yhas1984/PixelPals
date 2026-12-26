#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../.."
mode=${1:-qa}
[[ $mode == qa || $mode == debug ]]
w=build/looks12/$mode
mkdir -p "$w/app"
cp settings.gradle.kts build.gradle.kts "$w/"
cp app/{build.gradle.kts,proguard-rules.pro} "$w/app/"
rsync -ac --exclude=keys.env --exclude=gradle.properties app/src/main app/src/debug app/src/carePreview "$w/app/src/"
rsync -ac app/schemas "$w/app/"
tasks=(:app:assembleDebug)
if [[ $mode == qa ]]; then
    sed -i 's/applicationIdSuffix = ".debug"/applicationIdSuffix = ".backupqaall12"/; /androidTestImplementation.*\(uiautomator\|room-testing\)/d' "$w/app/build.gradle.kts"
    grep -q 'applicationIdSuffix = ".backupqaall12"' "$w/app/build.gradle.kts"
    # Only the disposable replay build accepts a process-local motion seed.
    if [[ ${DESKTOP_REPLAY:-0} == 1 ]]; then
        service="$w/app/src/main/java/com/pixelpals/app/PetService.kt"
        sed -i '/petStage = stage,/a\            motionRandom = System.getProperty("pixelpals.qa.seed")?.let { com.pixelpals.app.core.motion.SeededPetRandom(it.toInt()) } ?: com.pixelpals.app.core.motion.DefaultPetRandom(),' "$service"
        grep -q 'pixelpals.qa.seed' "$service"
    fi
    sed -i "s/>PixelPals Pruebas</>PixelPals Pruebas · 12 looks</" "$w/app/src/debug/res/values-es/strings.xml"
    sed -i "s/>PixelPals Test</>PixelPals Test · 12 looks</" "$w/app/src/debug/res/values/strings.xml"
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
    mkdir -p "$w/$tests"/{feature/home,feature/store,behavior,core/motion}
    cp "$tests/core/motion/DisplayFrameClockTest.kt" "$w/$tests/core/motion/"
    cp "$tests"/feature/home/{HomeScenePauseLifecycleTest,QuietRenderingTest,DesktopReplay,IsolatedHomeContext,LookPeakTest,Home3dArtworkTest,Phase4ArtworkTest,GingerYarnPlaySceneTest,RoomToySceneTest,HomeArtworkMemoryTest,HomeDecorationEditTest,LookHandoffTest}.kt "$w/$tests/feature/home/"
    cp "$tests/behavior/TestPetBridge.kt" "$w/$tests/behavior/"
    cp "$tests"/feature/store/{AllLooksTest,SailorMemoryReport,LooksSoakTest,DesktopMotionProbe}.kt "$w/$tests/feature/store/"
    tasks+=(:app:assembleDebugAndroidTest)
fi
export ANDROID_HOME="$HOME/Android/Sdk" ANDROID_USER_HOME="$PWD/.audit-android-home"
cd "$w"
"$HOME"/.gradle/wrapper/dists/gradle-8.13-bin/*/gradle-8.13/bin/gradle --offline --max-workers=4 -Pandroid.useAndroidX=true -Pkotlin.code.style=official -Dorg.gradle.jvmargs=-Xmx4g "${tasks[@]}" >compile.log 2>&1 || { tail -38 compile.log;exit 1; }
grep 'BUILD SUCCESSFUL' compile.log
