#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../../.."
w=build/bloop-ilusionista/fase7/android
[[ ! -e "$w" ]]
mkdir -p "$w/app"
cp settings.gradle.kts build.gradle.kts "$w/"
cp app/{build.gradle.kts,proguard-rules.pro} "$w/app/"
rsync -r --exclude=keys.env --exclude=gradle.properties app/src app/schemas "$w/app/"
sed -i 's/applicationIdSuffix = ".debug"/applicationIdSuffix = ".backupqailusion7"/' "$w/app/build.gradle.kts"
grep -q 'applicationIdSuffix = ".backupqailusion7"' "$w/app/build.gradle.kts"
# Solo se compilan los casos de revisión visual. Room Testing y UI Automator no se usan aquí.
sed -i '/androidTestImplementation.*\(uiautomator\|room-testing\)/d' "$w/app/build.gradle.kts"
tests=app/src/androidTest/java/com/pixelpals/app
mv "$w/app/src/androidTest/java" "$w/unusedTestSources"
mkdir -p "$w/$tests/feature/home" "$w/$tests/behavior"
cp "$tests"/feature/home/{DesktopReplay,IsolatedHomeContext}.kt "$w/$tests/feature/home/"
cp "$tests/behavior/TestPetBridge.kt" "$w/$tests/behavior/"
# Resolver AAR ya presentes en la caché local, sin peticiones de red.
cache="$HOME/.gradle/caches/modules-2/files-2.1"
for module in androidx.recyclerview/recyclerview/1.4.0 androidx.viewpager2/viewpager2/1.1.0-beta02; do
    dest="$w/local-repo/${module/./\/}"
    mkdir -p "$dest"
    cp "$cache/$module"/*/* "$dest/"
done
sed -i '/repositoriesMode.set/,+2{s/google()/maven { url = uri("local-repo") }; google()/;}' "$w/settings.gradle.kts"
echo 'configurations.configureEach { resolutionStrategy.force("androidx.viewpager2:viewpager2:1.1.0-beta02") }' >> "$w/app/build.gradle.kts"
mkdir -p "$w/$tests/feature/store"
cp "$tests"/feature/store/{SailorWardrobeTest,SailorMemoryReport}.kt "$w/$tests/feature/store/"
sed -i 's/>PixelPals Pruebas</>PixelPals Pruebas · Bloop 7</' "$w/app/src/debug/res/values-es/strings.xml"
sed -i 's/>PixelPals Test</>PixelPals Test · Bloop 7</' "$w/app/src/debug/res/values/strings.xml"
cp "$tests/feature/home/SailorLauncherTest.kt" "$w/$tests/feature/home/"
