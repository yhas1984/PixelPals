#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../../.."
w=build/corgi-bombero/fase6/android
[[ -e "$w" ]] || bash tools/corgi_bombero/fase3/prepare.sh --fase6
grep -q 'applicationIdSuffix = ".backupqabombero6"' "$w/app/build.gradle.kts"
rsync -rt --exclude=keys.env --exclude=gradle.properties app/src/{main,debug,carePreview,test,androidTest} "$w/app/src/"
sed -i 's/>PixelPals Pruebas</>PixelPals Pruebas · Bombero 6</' "$w/app/src/debug/res/values-es/strings.xml"
sed -i 's/>PixelPals Test</>PixelPals Test · Bombero 6</' "$w/app/src/debug/res/values/strings.xml"
bash tools/corgi_bombero/fase3/build.sh --fase6
