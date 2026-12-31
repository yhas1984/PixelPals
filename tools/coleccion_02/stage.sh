#!/usr/bin/env bash
# Build the isolated QA APK from the workspace with the local Android dependency cache.
set -euo pipefail
cd "$(dirname "$0")/../.."
w=build/coleccion-02/android
mkdir -p "$w/app/src"
cp settings.gradle.kts build.gradle.kts "$w/"
cp app/{build.gradle.kts,proguard-rules.pro} "$w/app/"
rsync -rt --exclude=keys.env --exclude=gradle.properties app/src/{main,debug,carePreview,test,androidTest} "$w/app/src/"
rsync -rt app/schemas "$w/app/"
cache="$HOME/.gradle/caches/modules-2/files-2.1"
for module in androidx.recyclerview/recyclerview/1.4.0 androidx.viewpager2/viewpager2/1.1.0-beta02; do
    dest="$w/local-repo/${module/./\/}"
    mkdir -p "$dest"
    cp "$cache/$module"/*/* "$dest/"
done
sed -i '/repositoriesMode.set/,+2{s/google()/maven { url = uri("local-repo") }; google()/;}' "$w/settings.gradle.kts"
echo 'configurations.configureEach { resolutionStrategy.force("androidx.viewpager2:viewpager2:1.1.0-beta02") }' >> "$w/app/build.gradle.kts"
sed -i 's/applicationIdSuffix = ".debug"/applicationIdSuffix = ".backupqacollection2"/' "$w/app/build.gradle.kts"
grep -q 'applicationIdSuffix = ".backupqacollection2"' "$w/app/build.gradle.kts"
sed -i 's/>PixelPals Pruebas</>PixelPals Pruebas · Colección 2</' "$w/app/src/debug/res/values-es/strings.xml"
sed -i 's/>PixelPals Test</>PixelPals Test · Collection 2</' "$w/app/src/debug/res/values/strings.xml"
export ANDROID_HOME="$HOME/Android/Sdk" ANDROID_USER_HOME="$PWD/.audit-android-home"
gradle=("$HOME"/.gradle/wrapper/dists/gradle-8.13-bin/*/gradle-8.13/bin/gradle)
cd "$w"
"${gradle[0]}" --offline --max-workers=4 -Pandroid.useAndroidX=true -Pkotlin.code.style=official -Dorg.gradle.jvmargs=-Xmx4g :app:assembleDebug :app:assembleDebugAndroidTest :app:testDebugUnitTest --tests "*Imp*Test" --tests "*Yuki*Test" --tests "*Menta*Test" --tests "*Tela*Test" --tests "*Angel*Test" --tests "*Bloop*Test" --tests "*Patito*Test" --tests "*Taro*Test" --tests "*Moki*Test" --tests "*Lumi*Test" --tests "*Ginger*Test" --tests "*Corgi*Test" --tests "com.pixelpals.app.feature.store.*" --tests "*Wardrobe*Test" --tests "*HomeDepthTest" > build.log 2>&1 || { grep -E '^e: |^\* What went wrong|^> |^BUILD FAILED|^FAILURE| FAILED$' build.log|tail -18; exit 1; }
grep 'BUILD SUCCESSFUL' build.log
grep -h '<testsuite ' app/build/test-results/testDebugUnitTest/TEST-*.xml | sed -E 's#^.*name="([^"]*)" tests="([0-9]+)" skipped="([0-9]+)" failures="([0-9]+)" errors="([0-9]+)".*#\1,\2,\3,\4,\5#' > jvm.csv
awk -F, '{t+=$2; faults+=$3+$4+$5} END{print NR,t; if(t<129 || faults)exit 1}' jvm.csv
