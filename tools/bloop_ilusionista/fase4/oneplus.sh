#!/usr/bin/env bash
set -euo pipefail
export PATH="$HOME/Android/Sdk/platform-tools:$PATH"
export ANDROID_SERIAL=dd68c88b
cd "$(dirname "$0")/../../../build/bloop-ilusionista/fase4/android"
p=com.pixelpals.app.backupqailusion4
[[ $(adb get-state) = device ]]
packages=$(adb shell pm list packages "$p")
[[ -z $packages ]]
main=app/build/outputs/apk/debug/app-debug.apk
testapk=app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
aapt="$HOME/Android/Sdk/build-tools/36.0.0/aapt2"
[[ $("$aapt" dump packagename "$main") == "$p" && $("$aapt" dump packagename "$testapk") == "$p.test" ]]
adb install -t --no-incremental "$main" | grep -x Success
cleanup() {
    if [[ ${log:-} =~ ^/data/local/tmp/ilusion4\.[a-zA-Z0-9]+$ ]]; then adb shell rm -f "$log" || true; fi
    adb uninstall "$p.test" || true
    adb uninstall "$p"
    adb shell pm list packages "$p"
}
trap cleanup EXIT
adb install -t --no-incremental "$testapk" | grep -x Success
runner="$p.test/androidx.test.runner.AndroidJUnitRunner"
h=com.pixelpals.app.feature.home
emotion="$h.InstinctEmotionRenderingTest"
classes="$h.IllusionMemoryTest,$h.IlusionistaReviewTest,$h.SignatureReviewTest,$h.RoomObjectReviewTest,$emotion#flyersConsumeInBothHosts,$emotion#flyersReverseHandoffContinuesIntoFlight"
# Mantener la instrumentación en el teléfono si se reinicia el servidor ADB local.
log=$(adb shell mktemp /data/local/tmp/ilusion4.XXXXXXXX | tr -d '\r')
[[ $log =~ ^/data/local/tmp/ilusion4\.[a-zA-Z0-9]+$ ]]
adb shell "nohup am instrument -w -e class '$classes' -e disposablePackage '$p' -e reviewPets BLOOP '$runner' > '$log' 2>&1 </dev/null &"
for attempt in {1..50}; do
    sleep 3
    if adb shell cat "$log" > tests.log && grep -qE 'OK \(|FAILURES!!!|INSTRUMENTATION_FAILED|Process crashed' tests.log; then break; fi
done
cat tests.log
grep -qE "OK \([0-9]+ tests?\)|FAILURES!!!" tests.log || { echo "Instrumentación interrumpida"; exit 1; }
mapfile -t captures < <(adb shell run-as "$p" ls cache | tr -d '\r' | grep -E '^((object|unique)-BLOOP-[A-Za-z0-9-]+\.png|illusion|care|magic|signature.csv|objects.csv|flight-(emotions|reverse).png)$')
[[ ${#captures[@]} -gt 0 ]]
for attempt in 1 2 3; do
    adb exec-out run-as "$p" tar -cf - -C cache "${captures[@]}" > render.tar && tar -tf render.tar > /dev/null && break
    sleep 2
done
tar -tf render.tar > /dev/null
mkdir -p captures
tar -xf render.tar -C captures
grep -q 'OK (8 tests)' tests.log
