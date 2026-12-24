#!/usr/bin/env bash
set -euo pipefail
out=${1:?pass an output directory}
mkdir -p "$out"/{masters,A,B}
(cd docs/companion/corgi-explorador/fase3 && sha256sum -c atlas.sha256)
g++ -O3 -std=c++20 -Wall -Wextra tools/corgi_explorer/pack/encode.cpp -lpng -lwebp -o "$out/encode"
jobs=()
for age in bebe adulto; do
  for bank in corgi_motion_v2 care_v1; do
    "$out/encode" "$age" "$bank" "$out" &
    jobs+=("$!")
  done
done
failed=0
for pid in "${jobs[@]}"; do wait "$pid" || failed=1; done
if [[ $failed == 1 ]]; then exit 1; fi
du -sb "$out"/{A,B,masters}
