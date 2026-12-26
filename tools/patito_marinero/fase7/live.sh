#!/usr/bin/env bash
set -euo pipefail
export ANDROID_SERIAL=dd68c88b
cd build/patito-marinero/fase7/android
p=com.pixelpals.app.backupqamarino7
case "${1:?shop, desktop or handoff}" in
shop) test=com.pixelpals.app.feature.store.SailorWardrobeTest#fittingMemory ;;
handoff) test=com.pixelpals.app.feature.store.SailorWardrobeTest#wardrobeToLauncher ;;
desktop) test=com.pixelpals.app.feature.home.SailorLauncherTest ;;
*) exit 2 ;;
esac
test -s captures/buyAndGrow.log
adb shell pm path "$p" | grep -q '^package:'
adb install -r -t --no-incremental app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk | grep -x Success
adb shell input keyevent KEYCODE_HOME
sleep 1
adb shell dumpsys activity activities |grep 'topResumedActivity=.*com.android.launcher/' |head -1
adb shell am instrument -w -e class "$test" "$p.test/androidx.test.runner.AndroidJUnitRunner" |tee "captures/$1.log"
adb exec-out run-as "$p" tar -cf - -C cache wardrobe > "captures/$1.tar"
tar -xf "captures/$1.tar" -C captures
grep -q 'OK (1 test)' "captures/$1.log"
