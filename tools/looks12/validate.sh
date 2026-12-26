#!/usr/bin/env bash
# Run only against the dedicated QA package, with overlay permission already granted.
set -euo pipefail
cd "$(dirname "$0")/../.."
export PATH="$HOME/Android/Sdk/platform-tools:$PATH"
: "${ANDROID_SERIAL:?Select the test phone}"
b=build/looks12
p=com.pixelpals.app.backupqaall12
adb shell pm path "$p" |grep -q '^package:'
adb shell pm path "$p.test" |grep -q '^package:'
adb shell appops get "$p" SYSTEM_ALERT_WINDOW |grep -q 'allow'
pets=(CORGI GINGER LUMI MOKI TARO PATITO BLOOP ANGEL DIABLILLO YUKI MENTA TELA)
if (($#)); then pets=("$@"); fi
for pet in "${pets[@]}"; do
    [[ "$pet" =~ ^[A-Z]+$ ]]
    log="$b/$pet.log"
    echo "$pet"
    adb shell am instrument -w -e pet "$pet" -e class com.pixelpals.app.feature.store.AllLooksTest \
        "$p.test/androidx.test.runner.AndroidJUnitRunner" >"$log"
    grep -F 'OK (1 test)' "$log" || { head -12 "$log"; exit 1; }
    adb exec-out run-as "$p" tar -cf - -C cache "all-looks/$pet" |tar -xf - -C "$b"
    test "$(wc -l < "$b/all-looks/$pet/memory.csv")" = 5
done
