#!/usr/bin/env bash
# Instrumentación temporal aislada. El destino se indica explícitamente.
set -euo pipefail
serial=${1:?Indica el destino ADB}
pkg=com.pixelpals.qa.tarojardinero3
dir=build/taro-jardinero/fase3
phone() { adb -s "$serial" "$@"; }
phone get-state | grep -qx device
packages=$(phone shell pm list packages "$pkg")
if [[ -n "$packages" ]]; then echo "El paquete de prueba ya existe. Se conserva." >&2; exit 1; fi
phone install --no-incremental -t "$dir/android/render.apk" | grep -x Success
trap 'phone uninstall "$pkg"' EXIT
phone shell am instrument -w "$pkg/.Review" | tee "$dir/instrument.log"
grep -q 'PASS model=' "$dir/instrument.log"
phone exec-out run-as "$pkg" tar -cf - files > "$dir/capturas.tar"
tar -xf "$dir/capturas.tar" -C "$dir"
