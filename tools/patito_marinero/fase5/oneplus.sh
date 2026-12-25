#!/usr/bin/env bash
set -euo pipefail
export ANDROID_SERIAL=dd68c88b
cd build/patito-marinero/fase5/android
p=com.pixelpals.app.backupqamarino5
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
h=com.pixelpals.app.feature.home
emotion="$h.InstinctEmotionRenderingTest"
classes="$h.PatitoSailorIntegrationTest,$h.SailorMemoryTest,$h.MarineroReviewTest,$h.SignatureReviewTest,$h.RoomObjectReviewTest,$emotion#bothHostsConsumeOnlyTheNextVisibleDecision,$emotion#reverseHandoffUsesTheSamePosesAndPlayContinues"
adb shell am instrument -w -e class "$classes" -e disposablePackage "$p" -e reviewPets PATITO "$runner" | tee tests.log
adb exec-out run-as "$p" tar -cf - -C cache integration sailor care signature.csv objects.csv emotions.png reverse.png $(adb shell run-as "$p" ls cache | tr -d '\r' | grep -E '^(object|unique)-PATITO-[A-Za-z0-9-]+\.png$') > render.tar
out="$(mktemp -d "$PWD/run-XXXXXX")"
tar -xf render.tar -C "$out"
echo "$out"
grep -q 'OK (10 tests)' tests.log
test -s "$out/sailor/ADULT-hardware.png"
test -s "$out/sailor/BABY-hardware.png"
test "$(wc -l < "$out/sailor/sizes.csv")" -eq 37
ln -sfn "$out" captures
