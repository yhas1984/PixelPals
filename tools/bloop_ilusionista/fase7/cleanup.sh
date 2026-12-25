#!/usr/bin/env bash
set -euo pipefail
export PATH="$HOME/Android/Sdk/platform-tools:$PATH" ANDROID_SERIAL=dd68c88b
p=com.pixelpals.app.backupqailusion7
[[ $(adb get-state) = device ]]
for id in "$p.test" "$p"; do
    packages=$(adb shell pm list packages "$id" | tr -d '\r')
    if grep -Fxq "package:$id" <<< "$packages"; then
        adb uninstall "$id" | grep -x Success
    fi
done
packages=$(adb shell pm list packages "$p" | tr -d '\r')
[[ -z $packages ]]
echo "Copia temporal e instrumentación retiradas."
