#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../../../build/corgi-bombero/fase6/android"
app=com.pixelpals.app.backupqabombero6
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
run=$(mktemp -d "$PWD/run-XXXXXX")
echo "Ensayo en $run"
run_case() {
    device shell am instrument -w -e disposablePackage "$app" -e wardrobe true -e class "com.pixelpals.app.feature.$1" "$app.test/androidx.test.runner.AndroidJUnitRunner" | tee "$run/$2.log"
    grep -Eq 'OK \(1 test[s]?\)' "$run/$2.log"
}
collect() {
    device exec-out run-as "$app" tar -cf - -C cache tienda > "$run/samples.tar"
    mkdir -p "$run/screens"
    tar -xf "$run/samples.tar" -C "$run/screens"
}
run_case "store.BomberoStoreTest#fittingAndPurchase" compra || { collect; exit 1; }
collect
run_case "store.BomberoStoreTest#restartAndSwitch" reinicio
run_case "store.StoreScaleTest#fittingChoicesUseFullWordsInCompactDialogs" escala
run_case "store.ProductsWardrobeTest#saveAll" guardar
run_case "store.ProductsWardrobeTest#restoreAll" restaurar
run_case "store.ProductsWardrobeTest#coldStart" persistencia
run_case "rewards.RewardRenderingTest#passesReachBothRenderersWithoutPurchases" pases
device exec-out run-as "$app" cat cache/reward-matrix.png > "$run/reward-matrix.png"
