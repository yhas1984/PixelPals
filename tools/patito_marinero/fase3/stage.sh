#!/usr/bin/env bash
set -euo pipefail
tool=tools/patito_marinero/fase3
project=build/patito-marinero/fase3/android
java -Djava.awt.headless=true "$tool/CareAtlas.java"
node "$tool/stage.mjs"
patch --batch --forward --fuzz=0 -p1 -d "$project" -i "$PWD/$tool/preview.patch"
