#!/usr/bin/env bash
set -euo pipefail
export PATH="$HOME/Android/Sdk/platform-tools:$PATH"
export ANDROID_SERIAL=dd68c88b
cd "$(dirname "$0")/../../../build/bloop-ilusionista/fase6/android"
p=com.pixelpals.app.backupqailusion6
[[ $(adb get-state) = device ]]
packages=$(adb shell pm list packages "$p")
[[ -z $packages ]]
main=app/build/outputs/apk/debug/app-debug.apk
testapk=app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
aapt="$HOME/Android/Sdk/build-tools/36.0.0/aapt2"
[[ $("$aapt" dump packagename "$main") == "$p" && $("$aapt" dump packagename "$testapk") == "$p.test" ]]
adb install -t --no-incremental "$main" | grep -x Success
cleanup() {
    if [[ ${log:-} =~ ^/data/local/tmp/ilusion6\.[a-zA-Z0-9]+$ ]]; then adb shell rm -f "$log" || true; fi
    adb uninstall "$p.test" || true
    adb uninstall "$p"
    adb shell pm list packages "$p"
}
trap cleanup EXIT
adb install -t --no-incremental "$testapk" | grep -x Success
runner="$p.test/androidx.test.runner.AndroidJUnitRunner"
out=$(mktemp -d review.XXXXXXXX)
echo "$out"
ln -sfn "$out" latest
log=$(adb shell mktemp /data/local/tmp/ilusion6.XXXXXXXX | tr -d '\r')
[[ $log =~ ^/data/local/tmp/ilusion6\.[a-zA-Z0-9]+$ ]]
run_case() {
    local method=$1 result="$out/$1.log"
    echo "$method"
    adb shell ": > '$log'; nohup am instrument -w -e class 'com.pixelpals.app.feature.$method' '$runner' > '$log' 2>&1 </dev/null &"
    for attempt in {1..70}; do
        sleep 1
        if adb shell cat "$log" > "$result" && grep -qE 'OK \(|FAILURES!!!|INSTRUMENTATION_FAILED|Process crashed' "$result"; then break; fi
    done
    cat "$result"
    grep -Fq 'OK (1 test)' "$result"
}
fetch() {
    for attempt in {1..4}; do
        if adb exec-out run-as "$p" tar -cf - -C cache "$@" > "$out/wardrobe.tar" &&
            tar -tf "$out/wardrobe.tar" >/dev/null && tar -xf "$out/wardrobe.tar" -C "$out"; then return 0; fi
        sleep 2
    done
    return 1
}
for method in SailorWardrobeTest#previewBounds BloopWardrobeTest#previewBounds BloopWardrobeTest#reducedMotionKeepsChosenPose BloopWardrobeTest#rollbackAndConcurrentAdultPurchase BloopWardrobeTest#buyAndGrow BloopWardrobeTest#reopenAdultWardrobe BloopWardrobeTest#fittingMemory; do
    run_case "store.$method" || { fetch wardrobe || true; exit 1; }
    if [[ $method == *reopenAdultWardrobe ]]; then fetch wardrobe; fi
done
fetch wardrobe
run_case home.BloopHostTest
fetch wardrobe hosts
