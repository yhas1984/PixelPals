#!/usr/bin/env bash
set -euo pipefail
export ANDROID_SERIAL=dd68c88b
cd "$(dirname "$0")/../../../build/bloop-ilusionista/fase3/android"
p=com.pixelpals.app.backupqailusion3
[[ $(adb get-state) = device ]]
packages=$(adb shell pm list packages "$p")
[[ -z $packages ]]
main=app/build/outputs/apk/debug/app-debug.apk
testapk=app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
aapt="$HOME/Android/Sdk/build-tools/36.0.0/aapt2"
[[ $("$aapt" dump packagename "$main") == "$p" && $("$aapt" dump packagename "$testapk") == "$p.test" ]]
adb install -t --no-incremental "$main" | grep -x Success
cleanup() {
    adb uninstall "$p.test" || true
    adb uninstall "$p"
    adb shell pm list packages "$p"
}
trap cleanup EXIT
adb install -t --no-incremental "$testapk" | grep -x Success
runner="$p.test/androidx.test.runner.AndroidJUnitRunner"
h=com.pixelpals.app.feature.home
emotion="$h.InstinctEmotionRenderingTest"
classes="$h.IlusionistaReviewTest,$h.SignatureReviewTest,$h.RoomObjectReviewTest,$emotion#flyersConsumeInBothHosts,$emotion#flyersReverseHandoffContinuesIntoFlight"
adb shell am instrument -w -e class "$classes" -e disposablePackage "$p" -e reviewPets BLOOP "$runner" | tee tests.log
mapfile -t captures < <(adb shell run-as "$p" ls cache | tr -d '\r' | grep -E '^((object|unique)-BLOOP-[A-Za-z0-9-]+\.png|care|magic|signature.csv|objects.csv|flight-(emotions|reverse).png)$')
[[ ${#captures[@]} -gt 0 ]]
adb exec-out run-as "$p" tar -cf - -C cache "${captures[@]}" > render.tar
mkdir -p captures
tar -xf render.tar -C captures
grep -q 'OK (6 tests)' tests.log
