#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../../build/coleccion-02/android"
app=com.pixelpals.app.backupqacollection2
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
bloop)
  [[ -f installed.qa ]]
  launcher
  run=$(mktemp -d "$PWD/bloop-XXXXXX")
  echo "$run"
  device shell am instrument -w -e disposablePackage "$app" -e class \
    com.pixelpals.app.feature.home.BloopLanternRenderingTest,com.pixelpals.app.feature.home.BloopIllusionistIntegrationTest \
    "$app.test/androidx.test.runner.AndroidJUnitRunner" | tee "$run/results.log"
  grep -E '^OK \(4 tests\)' "$run/results.log"
  mapfile -t caps < <(device shell run-as "$app" ls cache | tr -d '\r' | grep -E '^bloop-(ADULT|BABY)-LOOK-[0126]-([0-9]|1[0-5])\.jpg$')
  [[ ${#caps[@]} == 128 ]]
  caps+=(integration)
  device exec-out run-as "$app" tar -cf - -C cache "${caps[@]}" > "$run/samples.tar"
  tar -xf "$run/samples.tar" -C "$run"
  ;;
diablillo)
  [[ -f installed.qa ]]
  launcher
  run=$(mktemp -d "$PWD/diablillo-XXXXXX")
  echo "$run"
  device shell am instrument -w -e disposablePackage "$app" -e class \
    com.pixelpals.app.feature.home.ImpBoxRenderingTest \
    "$app.test/androidx.test.runner.AndroidJUnitRunner" | tee "$run/results.log"
  grep -E '^OK \(1 test\)' "$run/results.log"
  mapfile -t caps < <(device shell run-as "$app" ls cache | tr -d '\r' | grep -E '^diablillo-(ADULT|BABY)-LOOK-[0126]-([0-9]|1[0-5])\.jpg$')
  [[ ${#caps[@]} == 128 ]]
  for stage in ADULT BABY; do for i in 0 1 2 3; do caps+=("rest-imp-$stage-$i.jpg"); done; done
  device exec-out run-as "$app" tar -cf - -C cache "${caps[@]}" > "$run/samples.tar"
  tar -xf "$run/samples.tar" -C "$run"
  ;;
yuki)
  [[ -f installed.qa ]]
  launcher
  run=$(mktemp -d "$PWD/yuki-XXXXXX")
  echo "$run"
  device shell am instrument -w -e disposablePackage "$app" -e class \
    com.pixelpals.app.feature.home.YukiSledRenderingTest \
    "$app.test/androidx.test.runner.AndroidJUnitRunner" | tee "$run/results.log"
  grep -E '^OK \(2 tests\)' "$run/results.log"
  mapfile -t caps < <(device shell run-as "$app" ls cache | tr -d '\r' | grep -E '^yuki-(ADULT|BABY)-LOOK-[0126]-([0-9]|1[0-5])\.jpg$')
  [[ ${#caps[@]} == 128 ]]
  for stage in ADULT BABY; do caps+=("thermal-$stage-hot.jpg" "thermal-$stage-cool.jpg"); done
  device exec-out run-as "$app" tar -cf - -C cache "${caps[@]}" > "$run/samples.tar"
  tar -xf "$run/samples.tar" -C "$run"
  ;;
menta)
  [[ -f installed.qa ]]
  launcher
  run=$(mktemp -d "$PWD/menta-XXXXXX")
  echo "$run"
  device shell am instrument -w -e disposablePackage "$app" -e class \
    com.pixelpals.app.feature.home.MentaStoneRenderingTest \
    "$app.test/androidx.test.runner.AndroidJUnitRunner" | tee "$run/results.log"
  grep -E '^OK \(1 test\)' "$run/results.log"
  mapfile -t caps < <(device shell run-as "$app" ls cache | tr -d '\r' | grep -E '^menta-(ADULT|BABY)-LOOK-[0126]-([0-9]|1[0-5])\.jpg$')
  [[ ${#caps[@]} == 128 ]]
  device exec-out run-as "$app" tar -cf - -C cache "${caps[@]}" > "$run/samples.tar"
  tar -xf "$run/samples.tar" -C "$run"
  ;;
tela)
  [[ -f installed.qa ]]
  launcher
  run=$(mktemp -d "$PWD/tela-XXXXXX")
  echo "$run"
  device shell am instrument -w -e disposablePackage "$app" -e class \
    com.pixelpals.app.feature.home.TelaLoomRenderingTest,com.pixelpals.app.TelaSleepContinuityTest \
    "$app.test/androidx.test.runner.AndroidJUnitRunner" | tee "$run/results.log"
  grep -E '^OK \(6 tests\)' "$run/results.log"
  mapfile -t caps < <(device shell run-as "$app" ls cache | tr -d '\r' | grep -E '^tela-(ADULT|BABY)-LOOK-[0126]-([0-9]|1[0-5])\.jpg$')
  [[ ${#caps[@]} == 128 ]]
  caps+=(tela-rest-review.png)
  device exec-out run-as "$app" tar -cf - -C cache "${caps[@]}" > "$run/samples.tar"
  tar -xf "$run/samples.tar" -C "$run"
  ;;
angel)
  [[ -f installed.qa ]]
  launcher
  run=$(mktemp -d "$PWD/angel-XXXXXX")
  echo "$run"
  device shell am instrument -w -e disposablePackage "$app" -e class \
    com.pixelpals.app.feature.home.AngelHarpRenderingTest \
    "$app.test/androidx.test.runner.AndroidJUnitRunner" | tee "$run/results.log"
  grep -E '^OK \(1 test\)' "$run/results.log"
  mapfile -t caps < <(device shell run-as "$app" ls cache | tr -d '\r' | grep -E '^angel-(ADULT|BABY)-LOOK-[0126]-([0-9]|1[0-5])\.jpg$')
  [[ ${#caps[@]} == 128 ]]
  device exec-out run-as "$app" tar -cf - -C cache "${caps[@]}" > "$run/samples.tar"
  tar -xf "$run/samples.tar" -C "$run"
  ;;
patito)
  [[ -f installed.qa ]]
  launcher
  run=$(mktemp -d "$PWD/patito-XXXXXX")
  echo "$run"
  device shell am instrument -w -e disposablePackage "$app" -e class \
    com.pixelpals.app.feature.home.PatitoPondRenderingTest \
    "$app.test/androidx.test.runner.AndroidJUnitRunner" | tee "$run/results.log"
  grep -E '^OK \(1 test\)' "$run/results.log"
  mapfile -t caps < <(device shell run-as "$app" ls cache | tr -d '\r' | grep -E '^patito-(ADULT|BABY)-LOOK-[0126]-([0-9]|1[0-5])\.jpg$')
  [[ ${#caps[@]} == 128 ]]
  device exec-out run-as "$app" tar -cf - -C cache "${caps[@]}" > "$run/samples.tar"
  tar -xf "$run/samples.tar" -C "$run"
  ;;
taro)
  [[ -f installed.qa ]]
  launcher
  run=$(mktemp -d "$PWD/taro-XXXXXX")
  echo "$run"
  device shell am instrument -w -e disposablePackage "$app" -e class \
    com.pixelpals.app.feature.home.TaroPinwheelRenderingTest \
    "$app.test/androidx.test.runner.AndroidJUnitRunner" | tee "$run/results.log"
  grep -E '^OK \(1 test\)' "$run/results.log"
  mapfile -t caps < <(device shell run-as "$app" ls cache | tr -d '\r' | grep -E '^taro-(ADULT|BABY)-LOOK-[024]-([0-9]|1[0-3])\.jpg$')
  [[ ${#caps[@]} == 84 ]]
  device exec-out run-as "$app" tar -cf - -C cache "${caps[@]}" > "$run/samples.tar"
  tar -xf "$run/samples.tar" -C "$run"
  ;;
moki)
  [[ -f installed.qa ]]
  launcher
  run=$(mktemp -d "$PWD/moki-XXXXXX")
  echo "$run"
  device shell am instrument -w -e disposablePackage "$app" -e class \
    com.pixelpals.app.feature.home.MokiTerrariumRenderingTest \
    "$app.test/androidx.test.runner.AndroidJUnitRunner" | tee "$run/results.log"
  grep -E '^OK \(1 test\)' "$run/results.log"
  mapfile -t caps < <(device shell run-as "$app" ls cache | tr -d '\r' | grep -E '^moki-(ADULT|BABY)-[126]-true-([0-9]|1[0-3])\.jpg$')
  [[ ${#caps[@]} == 84 ]]
  device exec-out run-as "$app" tar -cf - -C cache "${caps[@]}" > "$run/samples.tar"
  tar -xf "$run/samples.tar" -C "$run"
  ;;
lumi)
  [[ -f installed.qa ]]
  launcher
  run=$(mktemp -d "$PWD/lumi-XXXXXX")
  echo "$run"
  device shell am instrument -w -e disposablePackage "$app" -e class \
    com.pixelpals.app.feature.home.LumiTreeRenderingTest,com.pixelpals.app.feature.overlay.behavior.LumiDesktopStarTest \
    "$app.test/androidx.test.runner.AndroidJUnitRunner" | tee "$run/results.log"
  grep -E '^OK \(2 tests\)' "$run/results.log"
  mapfile -t caps < <(device shell run-as "$app" ls cache | tr -d '\r' | grep -E '^lumi-(ADULT|BABY)-[126]-true-[0-7]\.png$')
  [[ ${#caps[@]} == 48 ]]
  caps+=(lumi-desktop-star-baby.png lumi-desktop-star.png)
  device exec-out run-as "$app" tar -cf - -C cache "${caps[@]}" > "$run/samples.tar"
  tar -xf "$run/samples.tar" -C "$run"
  ;;
ginger)
  [[ -f installed.qa ]]
  launcher
  run=$(mktemp -d "$PWD/ginger-XXXXXX")
  echo "$run"
  suite=com.pixelpals.app.feature.home
  device shell am instrument -w -e disposablePackage "$app" -e class \
    "$suite.GingerClimbReviewTest,$suite.GingerYarnPlayRenderingTest" \
    "$app.test/androidx.test.runner.AndroidJUnitRunner" | tee "$run/results.log"
  grep -E '^OK \(2 tests\)' "$run/results.log"
  mapfile -t caps < <(device shell run-as "$app" ls cache | tr -d '\r' | grep -E '^tree-(ADULT|BABY)-[A-Z_]+\.png$')
  [[ ${#caps[@]} -ge 2 ]]
  device exec-out run-as "$app" tar -cf - -C cache "${caps[@]}" > "$run/samples.tar"
  tar -xf "$run/samples.tar" -C "$run"
  for stage in baby adult; do
    name="ginger-yarn-play-$stage.png"
    device pull "/sdcard/Android/data/$app/files/$name" "$run/$name"
  done
  ;;
wardrobe)
  [[ -f installed.qa ]]
  launcher
  run=$(mktemp -d "$PWD/wardrobe-XXXXXX")
  echo "$run"
  # First run on a new disposable install, then reopen the same database in another PID.
  for phase in buy reopen; do
    launcher
    device shell am instrument -w -e disposablePackage "$app" -e class \
      com.pixelpals.app.feature.store.WardrobeStabilityTest -e wardrobePhase "$phase" \
      "$app.test/androidx.test.runner.AndroidJUnitRunner" | tee "$run/$phase.log"
    grep -E '^OK \(1 test\)' "$run/$phase.log"
    device exec-out run-as "$app" cat "files/catalogue-$phase.csv" > "$run/$phase.csv"
    [[ $(wc -l < "$run/$phase.csv") == 25 ]]
  done
  ;;
all-start|long-start)
  # Run on-device so an interrupted adb transport cannot orphan the UiAutomation binder.
  [[ -f installed.qa ]]
  launcher
  device shell cmd appops get "$app" SYSTEM_ALERT_WINDOW | grep -E 'SYSTEM_ALERT_WINDOW: allow'
  run=$(mktemp -d "$PWD/${1%-start}-XXXXXX")
  echo "$run"
  limit=1100
  options="-e rounds 2 -e intervalMs 500 -e capture yes"
  if [[ $1 == long-start ]]; then
    [[ $(device shell getprop ro.build.version.sdk | tr -d '\r') -ge 36 ]]
    limit=5100
    options="-e rounds 4 -e intervalMs 2250 -e order abba -e windowMetrics yes -e pauseOnFocusLoss yes"
    device shell dumpsys batterystats --power-profile |
      grep -E '^ *cpu\.(core_(speeds|power)\.cluster[0-9]+|clusters\.cores)=' > "$run/profile.txt"
    device shell date > "$run/start-device.txt"
  fi
  remote=$(device shell mktemp /data/local/tmp/pixelpals-24-XXXXXX | tr -d '\r')
  [[ $remote =~ ^/data/local/tmp/pixelpals-24-[[:alnum:]]{6}$ ]]
  echo "$remote" > "$run/remote"
  device shell "nohup setsid timeout $limit am instrument -w -e disposablePackage $app -e class com.pixelpals.app.feature.store.LooksSoakTest#cycle $options $app.test/androidx.test.runner.AndroidJUnitRunner >$remote 2>&1 </dev/null &"
  ;;
all-pull|long-pull)
  [[ -f installed.qa && $2 =~ ^(all|long)-[[:alnum:]]{6}$ && ${2%-*} == "${1%-pull}" ]]
  run="$PWD/$2"
  remote=$(cat "$run/remote")
  [[ $remote =~ ^/data/local/tmp/pixelpals-24-[[:alnum:]]{6}$ ]]
  device exec-out cat "$remote" > "$run/results.log"
  cat "$run/results.log"
  grep -E '^OK \(1 test\)|FAILURES!!!|^INSTRUMENTATION_FAILED:' "$run/results.log"
  data=(looks-proof)
  if [[ $1 == long-pull ]]; then
    data=(looks-power.csv looks-khz.txt looks-display.csv looks-pauses.csv)
  fi
  device exec-out run-as "$app" tar -cf - -C files looks-soak.csv looks-timing.csv "${data[@]}" > "$run/samples.tar"
  tar -xf "$run/samples.tar" -C "$run"
  device shell rm "$remote"
  grep -E '^OK \(1 test\)' "$run/results.log"
  ;;
shop|soak)
  [[ -f installed.qa ]]
  launcher
  device shell cmd appops get "$app" SYSTEM_ALERT_WINDOW | grep -E 'SYSTEM_ALERT_WINDOW: allow'
  run=$(mktemp -d "$PWD/$1-XXXXXX")
  echo "$run"
  suite=com.pixelpals.app.feature.store
  pet=${2:?pet required}
  product=${3:?product required}
  [[ $pet =~ ^[A-Z]+$ && $product =~ ^look_[a-z_]+$ ]]
  args=(-e disposablePackage "$app")
  if [[ $1 == shop ]]; then
    args+=(-e class "$suite.AllLooksTest#compare" -e product "$product" -e pet "$pet")
  else
    args+=(-e class "$suite.LooksSoakTest#cycle" -e focus product -e product "$product" -e rounds "${4:-3}" -e intervalMs "${5:-1500}" -e capture yes)
  fi
  device shell am instrument -w "${args[@]}" "$app.test/androidx.test.runner.AndroidJUnitRunner" | tee "$run/results.log"
  if [[ $1 == shop ]]; then
    device exec-out run-as "$app" tar -cf - -C cache/all-looks "$pet" > "$run/samples.tar"
  else
    device exec-out run-as "$app" tar -cf - -C files looks-soak.csv looks-timing.csv looks-proof > "$run/samples.tar"
  fi
  tar -xf "$run/samples.tar" -C "$run"
  grep -E '^OK \(1 test\)' "$run/results.log"
  ;;
*) exit 2 ;;
esac
