#!/usr/bin/env bash
set -euo pipefail
export PATH="$HOME/Android/Sdk/platform-tools:$PATH"
export ANDROID_SERIAL=dd68c88b
cd "$(dirname "$0")/../../../build/bloop-ilusionista/fase7/android"
p=com.pixelpals.app.backupqailusion7
[[ $(adb get-state) = device ]]
main=app/build/outputs/apk/debug/app-debug.apk
testapk=app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
aapt="$HOME/Android/Sdk/build-tools/36.0.0/aapt2"
[[ $("$aapt" dump packagename "$main") == "$p" && $("$aapt" dump packagename "$testapk") == "$p.test" ]]
adb shell pm path "$p" | grep -q '^package:'
adb shell input keyevent KEYCODE_HOME
sleep 1
adb shell dumpsys activity activities | grep 'topResumedActivity=.*com.android.launcher/' |head -1
adb install -r -t --no-incremental "$testapk" |grep -x Success
runner="$p.test/androidx.test.runner.AndroidJUnitRunner"
mkdir -p captures
out=captures
log=$(adb shell mktemp /data/local/tmp/ilusion7.XXXXXXXX | tr -d '\r')
[[ $log =~ ^/data/local/tmp/ilusion7\.[a-zA-Z0-9]+$ ]]
run_case() {
    local method=$1 result="$out/${2:-$1}.log"
    echo "$method"
    adb shell ": > '$log'; nohup am instrument -w -e class 'com.pixelpals.app.feature.$method' '$runner' > '$log' 2>&1 </dev/null &"
    for attempt in {1..225}; do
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
cleanup() {
    adb shell rm -f "$log" || true
}
trap cleanup EXIT
case "${1:?shop, reopen, repeat, memory, handoff, desktop, awake}" in
shop)
    for method in SailorWardrobeTest#previewBounds BloopWardrobeTest#previewBounds BloopWardrobeTest#reducedMotionKeepsChosenPose BloopWardrobeTest#rollbackAndConcurrentAdultPurchase BloopWardrobeTest#buyAndGrow BloopWardrobeTest#reopenAdultWardrobe; do
        run_case "store.$method" || { fetch wardrobe || true; exit 1; }
    done ;;
repeat)
    for pass in 1 2 3; do
        run_case "store.BloopWardrobeTest#reopenAdultWardrobe" "reopen-$pass" || { fetch wardrobe || true; exit 1; }
    done ;;
reopen) run_case "store.BloopWardrobeTest#reopenAdultWardrobe" || { fetch wardrobe || true; exit 1; } ;;
memory) run_case 'store.BloopWardrobeTest#fittingMemory' || { fetch wardrobe || true; exit 1; } ;;
awake)
    mkdir -p "$out/rest"
    cp "$out"/wardrobe/handoff* "$out/rest/"
    run_case "store.BloopWardrobeTest#wardrobeToLauncher" "awake" || { fetch wardrobe || true; exit 1; } ;;
handoff) run_case 'store.BloopWardrobeTest#wardrobeToLauncher' || { fetch wardrobe || true; exit 1; } ;;
desktop) run_case home.BloopLauncherTest || { fetch wardrobe || true; exit 1; } ;;
*) exit 2 ;;
esac
fetch wardrobe
