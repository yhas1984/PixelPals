#!/usr/bin/env bash
# Only install and remove a fresh QA package.
set -euo pipefail
out=build/taro-jardinero/fase4
pkg=com.pixelpals.qa.tarojardinero4
export ANDROID_SERIAL=${1:?Indica el destino ADB}
adb get-state | grep -qx device
packages=$(adb shell pm list packages "$pkg")
if [[ -n "$packages" ]]; then echo "Se conserva la copia preexistente" >&2; exit 1; fi
adb install --no-incremental -t "$out/android/render.apk" | grep -x Success
trap 'adb uninstall "$pkg"' EXIT
run() {
    adb shell am instrument -w -e mode "$1" -e stage "$2" "$pkg/.PackReview" | tee "$out/$1-$2.log"
    grep -q 'result=PASS' "$out/$1-$2.log"
}
run review bebe
run film bebe
for stage in bebe adulto; do
    for mode in sheets hardware software; do
        run "$mode" "$stage"
    done
done
adb exec-out run-as "$pkg" tar -cf - files > "$out/frames.tar"
tar -xf "$out/frames.tar" -C "$out"
