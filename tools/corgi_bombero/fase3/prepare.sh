#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../../.."
w=build/corgi-bombero/fase3/android
if [[ ${1:-} == --fase4 ]]; then w=build/corgi-bombero/fase4/android; fi
if [[ ${1:-} == --fase5 ]]; then w=build/corgi-bombero/fase5/android; fi
if [[ ${1:-} == --fase6 ]]; then w=build/corgi-bombero/fase6/android; fi
if [[ ${1:-} == --fase7 ]]; then w=build/corgi-bombero/fase7/android; fi
[[ ! -e "$w" ]]
mkdir -p "$w/app"
cp settings.gradle.kts build.gradle.kts "$w/"
cp app/{build.gradle.kts,proguard-rules.pro} "$w/app/"
mkdir -p "$w/app/src"
rsync -r --exclude=keys.env --exclude=gradle.properties app/src/main app/src/debug app/src/carePreview "$w/app/src/"
rsync -r app/schemas "$w/app/"
sed -i 's/applicationIdSuffix = ".debug"/applicationIdSuffix = ".backupqabombero3"/' "$w/app/build.gradle.kts"
grep -q 'applicationIdSuffix = ".backupqabombero3"' "$w/app/build.gradle.kts"
if [[ ${1:-} != --fase6 && ${1:-} != --fase7 ]]; then
# Solo se compilan los casos de revisión visual. Room Testing y UI Automator no se usan aquí.
sed -i '/androidTestImplementation.*\(uiautomator\|room-testing\)/d' "$w/app/build.gradle.kts"
tests=app/src/androidTest/java/com/pixelpals/app
mkdir -p "$w/$tests/feature/home" "$w/$tests/behavior"
cp "$tests"/feature/home/{DesktopReplay,IsolatedHomeContext,BondReactionTest,ContextRenderingTest,CorgiBoneRenderingTest}.kt "$w/$tests/feature/home/"
cp "$tests/behavior/TestPetBridge.kt" "$w/$tests/behavior/"
fi
# Resolver AAR ya presentes en la caché local, sin peticiones de red.
cache="$HOME/.gradle/caches/modules-2/files-2.1"
for module in androidx.recyclerview/recyclerview/1.4.0 androidx.viewpager2/viewpager2/1.1.0-beta02; do
    dest="$w/local-repo/${module/./\/}"
    mkdir -p "$dest"
    cp "$cache/$module"/*/* "$dest/"
done
sed -i '/repositoriesMode.set/,+2{s/google()/maven { url = uri("local-repo") }; google()/;}' "$w/settings.gradle.kts"
echo 'configurations.configureEach { resolutionStrategy.force("androidx.viewpager2:viewpager2:1.1.0-beta02") }' >> "$w/app/build.gradle.kts"
sed -i 's/>PixelPals Pruebas</>PixelPals Pruebas · Bombero 3</' "$w/app/src/debug/res/values-es/strings.xml"
sed -i 's/>PixelPals Test</>PixelPals Test · Bombero 3</' "$w/app/src/debug/res/values/strings.xml"
if [[ ${1:-} == --fase4 ]]; then
    sed -i 's/backupqabombero3/backupqabombero4/g' "$w/app/build.gradle.kts"
    sed -i 's/Bombero 3/Bombero 4/g' "$w"/app/src/debug/res/values{,-es}/strings.xml
fi
if [[ ${1:-} == --fase5 ]]; then
    sed -i 's/backupqabombero3/backupqabombero5/g' "$w/app/build.gradle.kts"
    sed -i 's/Bombero 3/Bombero 5/g' "$w"/app/src/debug/res/values{,-es}/strings.xml
fi
if [[ ${1:-} == --fase6 ]]; then
    sed -i 's/backupqabombero3/backupqabombero6/g' "$w/app/build.gradle.kts"
fi
if [[ ${1:-} == --fase7 ]]; then
    sed -i 's/backupqabombero3/backupqabombero7/g' "$w/app/build.gradle.kts"
fi
