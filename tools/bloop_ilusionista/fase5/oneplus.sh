#!/usr/bin/env bash
set -euo pipefail
export PATH="$HOME/Android/Sdk/platform-tools:$PATH"
export ANDROID_SERIAL=dd68c88b
cd "$(dirname "$0")/../../../build/bloop-ilusionista/fase5/android"
p=com.pixelpals.app.backupqailusion5
[[ $(adb get-state) = device ]]
packages=$(adb shell pm list packages "$p")
[[ -z $packages ]]
main=app/build/outputs/apk/debug/app-debug.apk
testapk=app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
aapt="$HOME/Android/Sdk/build-tools/36.0.0/aapt2"
[[ $("$aapt" dump packagename "$main") == "$p" && $("$aapt" dump packagename "$testapk") == "$p.test" ]]
adb install -t --no-incremental "$main" | grep -x Success
cleanup() {
    if [[ ${log:-} =~ ^/data/local/tmp/ilusion5\.[a-zA-Z0-9]+$ ]]; then adb shell rm -f "$log" || true; fi
    adb uninstall "$p.test" || true
    adb uninstall "$p"
    adb shell pm list packages "$p"
}
trap cleanup EXIT
adb install -t --no-incremental "$testapk" | grep -x Success
runner="$p.test/androidx.test.runner.AndroidJUnitRunner"
h=com.pixelpals.app.feature.home
emotion="$h.InstinctEmotionRenderingTest"
classes="$h.IllusionMemoryTest,$h.BloopIllusionistIntegrationTest,$h.IlusionistaReviewTest,$h.SignatureReviewTest,$h.RoomObjectReviewTest,$emotion#flyersConsumeInBothHosts,$emotion#flyersReverseHandoffContinuesIntoFlight"
expected="OK (11 tests)"
output=captures
if [[ ${1:-} == hosts ]]; then
    classes="$h.BloopHostTest"
    expected="OK (1 test)"
    output=attached
fi
if [[ ${1:-} == first ]]; then
    classes="$h.IllusionMemoryTest,$h.BloopIllusionistIntegrationTest,$h.IlusionistaReviewTest#care,$h.IlusionistaReviewTest#manualAndWindowSizes"
    expected="OK (6 tests)"
    output=first
elif [[ ${1:-} == second ]]; then
    classes="$h.IlusionistaReviewTest#magic,$h.SignatureReviewTest,$h.RoomObjectReviewTest,$emotion#flyersConsumeInBothHosts,$emotion#flyersReverseHandoffContinuesIntoFlight"
    expected="OK (5 tests)"
    output=second
fi
result="$output.log"
# Mantener la instrumentación en el teléfono si se reinicia el servidor ADB local.
log=$(adb shell mktemp /data/local/tmp/ilusion5.XXXXXXXX | tr -d '\r')
[[ $log =~ ^/data/local/tmp/ilusion5\.[a-zA-Z0-9]+$ ]]
adb shell "nohup am instrument -w -e class '$classes' -e disposablePackage '$p' -e reviewPets BLOOP '$runner' > '$log' 2>&1 </dev/null &"
for attempt in {1..50}; do
    sleep 3
    if adb shell cat "$log" > "$result" && grep -qE 'OK \(|FAILURES!!!|INSTRUMENTATION_FAILED|Process crashed' "$result"; then break; fi
done
cat "$result"
grep -qE "OK \([0-9]+ tests?\)|FAILURES!!!" "$result" || { echo "Instrumentación interrumpida"; exit 1; }
mapfile -t captures < <(adb shell run-as "$p" ls cache | tr -d '\r' | grep -E '^((object|unique)-BLOOP-[A-Za-z0-9-]+\.png|hosts|integration|illusion|care|magic|signature.csv|objects.csv|flight-(emotions|reverse).png)$')
[[ ${#captures[@]} -gt 0 ]]
out=$(mktemp -d "$PWD/run-XXXXXXXX")
fetch() {
    local group=$1
    shift
    for attempt in 1 2 3; do
        if adb exec-out run-as "$p" tar -cf - -C cache "$@" > "$group.tar" &&
            tar -tf "$group.tar" >/dev/null && tar -xf "$group.tar" -C "$out"; then return 0; fi
        sleep 2
    done
    return 1
}
other=()
for item in "${captures[@]}"; do
    case "$item" in
        integration|illusion|care|magic) fetch "$item" "$item" ;;
        *) other+=("$item") ;;
    esac
done
if [[ ${#other[@]} -gt 0 ]]; then fetch scene "${other[@]}"; fi
echo "$out"
grep -Fq "$expected" "$result"
ln -sfn "$out" "$output"
if [[ $output == captures ]]; then cp "$result" tests.log; fi
