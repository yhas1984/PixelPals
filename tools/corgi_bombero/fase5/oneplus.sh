#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../../../build/corgi-bombero/fase5/android"
app=com.pixelpals.app.backupqabombero5
serial=${ANDROID_SERIAL:-dd68c88b}
device() { "$HOME"/Android/Sdk/platform-tools/adb -P "${ADB_SERVER_PORT:-5037}" -s "$serial" "$@"; }
[[ $(device get-state) = device && $(device shell getprop ro.product.model | tr -d '\r') = NE2213 ]]
present=$(device shell pm list packages "$app")
[[ -z $present ]]
apk=app/build/outputs/apk
for f in "$apk/debug/app-debug.apk" "$apk/androidTest/debug/app-debug-androidTest.apk"; do
  "$HOME"/Android/Sdk/build-tools/36.0.0/aapt dump badging "$f" | sed -n '1p' | grep -E "package: name='$app(\.test)?'"
done
cleanup() {
  device uninstall "$app.test" || true
  device uninstall "$app"
  [[ -z $(device shell pm list packages "$app") ]]
}
device install -t --no-incremental "$apk/debug/app-debug.apk" | grep -x Success
trap cleanup EXIT
device install -t --no-incremental "$apk/androidTest/debug/app-debug-androidTest.apk" | grep -x Success
h=com.pixelpals.app.feature.home
suite="$h.BondReactionTest#careAndLearnedReturnsUseTheCurrentPetAndKeepSleepQuiet,$h.BondReactionTest#desktopReactsToCareUsingSpeciesArtworkWithoutASecondInteraction,$h.ContextRenderingTest#strokesNeverOpenCareAndNormalTapsStillDoAtBothStages,$h.CorgiBoneRenderingTest"
suite="$suite,$h.BomberoReviewTest"
if [[ ${1:-all} == memory ]]; then suite="$h.BomberoMemoryTest"; elif [[ ${1:-all} == integration ]]; then suite="$h.BomberoIntegrationTest"; elif [[ ${1:-all} == all ]]; then suite="$suite,$h.BomberoMemoryTest,$h.BomberoIntegrationTest"; fi
run=$(mktemp -d "$PWD/run-XXXXXX")
echo "Ensayo en $run"
device shell am instrument -w -e class "$suite" "$app.test/androidx.test.runner.AndroidJUnitRunner" | tee "$run/tests.log"
mapfile -t picks < <(device shell run-as "$app" ls cache | tr -d "\r" | grep -E "^(bond-|bone-)[A-Za-z0-9._-]+\.png$|^bombero$|^perfil$")
(( ${#picks[@]} > 0 ))
device exec-out run-as "$app" tar -cf - -C cache "${picks[@]}" > "$run/samples.tar"
mkdir -p "$run/screens"
tar -xf "$run/samples.tar" -C "$run/screens"
grep -Eq 'OK \([0-9]+ tests\)' "$run/tests.log"
