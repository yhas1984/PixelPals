#!/usr/bin/env bash
# Run after an isolated QA install with ANDROID_SERIAL set.
set -euo pipefail
out=build/lumi-astral-review/fase4
pkg=com.pixelpals.qa.lumiastral4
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
