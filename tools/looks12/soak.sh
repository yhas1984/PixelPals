#!/usr/bin/env bash
# Run only after installing the QA app and its instrumentation, with overlay access.
set -euo pipefail
cd "$(dirname "$0")/../.."
export PATH="$HOME/Android/Sdk/platform-tools:$PATH"
: "${ANDROID_SERIAL:?Select the OnePlus first}"
p=com.pixelpals.app.backupqaall12
adb shell pm path "$p.test" | grep -q '^package:'
adb shell appops get "$p" SYSTEM_ALERT_WINDOW | grep -q 'allow'

# Keep the instrument command on the device so losing the USB client does not kill UiAutomation.
if [[ $# == 0 ]]; then
    adb shell dumpsys activity activities | grep 'topResumedActivity=' | grep 'com.android.launcher/' >/dev/null
    if adb shell pidof "$p" >/dev/null; then echo 'The QA app is running. Check for an active session.'; exit 1; fi
    out="build/looks12/soak/$(date -u +%Y%m%dT%H%M%SZ)"
    mkdir -p "$out"
    remote="/data/local/tmp/pixelpals-soak-12-$(date +%s).log"
    echo "$remote" > "$out/remote"
    echo "If disconnected, resume collecting with bash tools/looks12/soak.sh $out"
    adb shell "test ! -e $remote && { nohup am instrument -w -e class com.pixelpals.app.feature.store.LooksSoakTest -e intervalMs 1500 -e rounds 4 $p.test/androidx.test.runner.AndroidJUnitRunner >$remote 2>&1 </dev/null & }"
else
    out=$1
    remote=$(cat "$out/remote")
    [[ $remote =~ ^/data/local/tmp/pixelpals-soak-12-[0-9]+\.log$ ]]
fi

# Save only the QA runner output and the QA application's own measurements.
for ((poll=0; poll<150; poll++)); do
    adb exec-out cat "$remote" > "$out/test.log"
    if grep -Eq 'OK \(1 test\)|FAILURES!!!|INSTRUMENTATION_FAILED|Process crashed' "$out/test.log"; then
        cat "$out/test.log"
        adb exec-out run-as "$p" cat files/looks-soak.csv > "$out/measurements.csv"
        adb exec-out run-as "$p" cat files/looks-timing.csv > "$out/timing.csv"
        python3 tools/looks12/soak_report.py "$out"
        echo "Results saved. Temporary device log: $remote"
        exit 0
    fi
    sleep 30
done
echo 'No final runner result after 75 minutes. Check the QA process.'
exit 1
