#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../../../build/corgi-bombero/fase7/android"
app=com.pixelpals.app.backupqabombero7
device() { "$HOME"/Android/Sdk/platform-tools/adb -P "${ADB_SERVER_PORT:-5037}" -s "${ANDROID_SERIAL:-dd68c88b}" "$@"; }
[[ $(device get-state) == device && $(device shell getprop ro.product.model | tr -d '\r') == NE2213 ]]
launcher() {
  device shell dumpsys window | awk '/mCurrentFocus=/{if ($0 ~ /com.android.launcher\//) ok=1} END{exit !ok}' || { echo "Lanzador ocupado"; exit 3; }
}
apk=app/build/outputs/apk
verify() {
  "$HOME"/Android/Sdk/build-tools/36.0.0/aapt dump badging "$1" | sed -n '1p' | grep -F "package: name='$2'"
}
case "$1" in
install|update)
  opts=(-t --no-incremental)
  if [[ $1 == install ]]; then
    [[ -z $(device shell pm list packages "$app") ]]
  else
    [[ -f installed.qa ]]
    opts+=(-r)
  fi
  verify "$apk/debug/app-debug.apk" "$app"
  verify "$apk/androidTest/debug/app-debug-androidTest.apk" "$app.test"
  device install "${opts[@]}" "$apk/debug/app-debug.apk" | grep -x Success
  touch installed.qa
  device install "${opts[@]}" "$apk/androidTest/debug/app-debug-androidTest.apk" | grep -x Success
  ;;
remove)
  [[ -f installed.qa ]]
  device uninstall "$app.test" || true
  device uninstall "$app"
  [[ -z $(device shell pm list packages "$app") ]]
  mv installed.qa removed.qa
  ;;
shop|soak)
  [[ -f installed.qa ]]
  launcher
  device shell cmd appops get "$app" SYSTEM_ALERT_WINDOW | grep -E 'SYSTEM_ALERT_WINDOW: allow'
  run=$(mktemp -d "$PWD/$1-XXXXXX")
  echo "$run"
  suite=com.pixelpals.app.feature.store
  args=(-e disposablePackage "$app")
  if [[ $1 == shop ]]; then
    args+=(-e class "$suite.AllLooksTest#compare" -e product look_corgi_bombero -e pet CORGI)
  else
    args+=(-e class "$suite.LooksSoakTest#cycle" -e focus bombero -e rounds "${2:-5}" -e intervalMs "${3:-2000}" -e capture yes)
  fi
  device shell am instrument -w "${args[@]}" "$app.test/androidx.test.runner.AndroidJUnitRunner" | tee "$run/results.log"
  if [[ $1 == shop ]]; then
    device exec-out run-as "$app" tar -cf - -C cache/all-looks CORGI > "$run/samples.tar"
  else
    device exec-out run-as "$app" tar -cf - -C files looks-soak.csv looks-timing.csv looks-proof > "$run/samples.tar"
  fi
  tar -xf "$run/samples.tar" -C "$run"
  grep -E '^OK \(1 test\)' "$run/results.log"
  ;;
*) exit 2 ;;
esac
