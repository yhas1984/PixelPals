#!/usr/bin/env bash
set -euo pipefail
export ANDROID_SERIAL=dd68c88b
cd build/patito-marinero/fase6/android
p=com.pixelpals.app.backupqamarino6
[[ $(adb get-state) = device ]]
packages=$(adb shell pm list packages "$p")
[[ -z $packages ]]
adb install -t --no-incremental app/build/outputs/apk/debug/app-debug.apk | grep -x Success
cleanup() {
    adb uninstall "$p.test" || true
    adb uninstall "$p"
    adb shell pm list packages "$p"
}
trap cleanup EXIT
adb install -t --no-incremental app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk | grep -x Success
runner="$p.test/androidx.test.runner.AndroidJUnitRunner"
testcase="com.pixelpals.app.feature.store.SailorWardrobeTest"
out=$(mktemp -d "$PWD/run-XXXXXX")
echo "$out"
ln -sfn "$out" latest
for method in previewBounds rollbackAndConcurrentAdultPurchase buyAndGrow reopenAdultWardrobe; do
    echo "$method"
    adb shell am instrument -w -e class "$testcase#$method" "$runner" | tee "$out/$method.log"
    adb exec-out run-as "$p" tar -cf - -C cache wardrobe > "$out/render.tar"
    tar -xf "$out/render.tar" -C "$out"
    grep -q 'OK (1 test)' "$out/$method.log"
done
test -s "$out/wardrobe/equipped-adult.png"
adb shell am instrument -w -e class com.pixelpals.app.feature.growth.CorgiGrowthTest "$runner" | tee "$out/growth.log"
grep -q 'OK (14 tests)' "$out/growth.log"
ln -sfn "$out" captures
