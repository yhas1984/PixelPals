#!/usr/bin/env bash
# Optional short batches when ADB drops during large transfers.
set -euo pipefail
cd "$(dirname "$0")/../../../build/bloop-ilusionista/fase5/android"
grep -q 'OK (6 tests)' first.log
grep -q 'OK (5 tests)' second.log
out=$(mktemp -d "$PWD/batches-XXXXXXXX")
cp -a first/. second/. "$out/"
ln -sfn "$out" captures
cat first.log second.log > tests.log
