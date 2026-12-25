#!/usr/bin/env bash
set -euo pipefail
tool=tools/patito_marinero/fase4
project=build/patito-marinero/fase4/android
node "$tool/stage.mjs"
for file in ../fase3/preview.patch memory.patch; do
    patch --batch --forward --fuzz=0 -p1 -d "$project" -i "$PWD/$tool/$file"
done
