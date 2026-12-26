# PixelPals motion audit

This directory contains a device test and offline reporting tools. The QA packages end in `backupqamotion0` (baseline), `backupqamotion1` (gestures), `backupqabone2` (Corgi's toy) and `backupqalumiarbol` (Lumi's tree). The app installed by the user, its preferences, inventory and tokens are outside the scope of this test. Never run against another package.

## Tela's loom and web

The loom review uses the isolated package `com.pixelpals.app.backupqatelaloom`. Build with `PIXELPALS_AUDIT=loom bash tools/animation_audit/build.sh`, setting `GRADLE_USER_HOME` to the prepared offline cache if needed. Install the two APKs from `build/loom-audit/app/build/outputs/apk`. These tests draw detached views without opening an activity or an overlay.

```bash
pkg=com.pixelpals.app.backupqatelaloom
runner="$pkg.test/androidx.test.runner.AndroidJUnitRunner"
home=com.pixelpals.app.feature.home
out=artifacts/tela-telar
mkdir -p "$out/raw" "$out/samples"
adb shell am instrument -w -e class "$home.TelaLoomRenderingTest,$home.MentaStoneRenderingTest,$home.YukiSledRenderingTest,$home.SignatureReviewTest,$home.HomeGripTest" -e disposablePackage "$pkg" -e reviewPets TELA "$runner" > "$out/corners.log"
adb shell am instrument -w -e class "$home.ImpBoxRenderingTest,$home.AngelHarpRenderingTest,$home.BloopLanternRenderingTest,$home.PatitoPondRenderingTest,$home.TaroPinwheelRenderingTest,$home.MokiTerrariumRenderingTest,$home.LumiTreeRenderingTest" "$runner" > "$out/more.log"
adb exec-out "run-as $pkg sh -c 'cd cache && tar cf - tela-*.jpg unique-TELA-*.png'" | tar -xf - -C "$out/samples"
adb exec-out "run-as $pkg cat cache/signature.csv" > "$out/geometry.csv"
adb shell am instrument -w -e class "$home.TelaLoomRenderingTest#spinASilkHeartAndSpringFromTheWebOnce" -e renderLoom true "$runner" > "$out/sequence.log"
adb exec-out "run-as $pkg sh -c 'cd files/loom && tar cf - BABY-* ADULT-*'" | tar -xf - -C "$out/raw"
python3 tools/animation_audit/loom_review.py
adb uninstall "$pkg.test"
adb uninstall "$pkg"
```

Inspect `tela-telar.mp4`, `seda.jpg`, `corazon.jpg` and `salto.jpg`. The comparison aligns the descent to the shuttle. Individual clips include the return. The 50 ms steps measure the simulated interaction and exclude display timing.

## Menta's stone

The stone review uses the isolated package `com.pixelpals.app.backupqamentastone`. Build with `PIXELPALS_AUDIT=stone bash tools/animation_audit/build.sh`, setting `GRADLE_USER_HOME` to the prepared offline cache if needed. Install the two APKs from `build/stone-audit/app/build/outputs/apk`. These tests draw detached views without opening an activity or an overlay.

```bash
pkg=com.pixelpals.app.backupqamentastone
runner="$pkg.test/androidx.test.runner.AndroidJUnitRunner"
home=com.pixelpals.app.feature.home
out=artifacts/menta-piedra
mkdir -p "$out/raw" "$out/samples"
adb shell am instrument -w -e class "$home.MentaStoneRenderingTest,$home.YukiSledRenderingTest,$home.ImpBoxRenderingTest,$home.AngelHarpRenderingTest,$home.BloopLanternRenderingTest,$home.PatitoPondRenderingTest,$home.TaroPinwheelRenderingTest,$home.MokiTerrariumRenderingTest,$home.LumiTreeRenderingTest,$home.SignatureReviewTest,$home.HomeGripTest" -e disposablePackage "$pkg" -e reviewPets MENTA "$runner" > "$out/corners.log"
adb exec-out "run-as $pkg sh -c 'cd cache && tar cf - menta-*.jpg unique-MENTA-*.png'" | tar -xf - -C "$out/samples"
adb exec-out "run-as $pkg cat cache/signature.csv" > "$out/geometry.csv"
adb shell am instrument -w -e class "$home.MentaStoneRenderingTest" -e renderStone true "$runner" > "$out/sequence.log"
adb exec-out "run-as $pkg sh -c 'cd files/stone && tar cf - BABY-* ADULT-*'" | tar -xf - -C "$out/raw"
python3 tools/animation_audit/stone_review.py
adb uninstall "$pkg.test"
adb uninstall "$pkg"
```

Inspect `menta-piedra.mp4`, `piedra.jpg`, `visita.jpg` and `nariz.jpg`. The comparison aligns the approach to the stone. Individual clips include the return. The 50 ms steps measure the simulated interaction and exclude display timing.

## Yuki's sled

The sled review uses the isolated package `com.pixelpals.app.backupqayukisled`. Build with `PIXELPALS_AUDIT=sled bash tools/animation_audit/build.sh`, setting `GRADLE_USER_HOME` to the prepared offline cache if needed. Install the two APKs from `build/sled-audit/app/build/outputs/apk`. These tests draw detached views without opening an activity or an overlay.

```bash
pkg=com.pixelpals.app.backupqayukisled
runner="$pkg.test/androidx.test.runner.AndroidJUnitRunner"
home=com.pixelpals.app.feature.home
out=artifacts/yuki-trineo
mkdir -p "$out/raw" "$out/samples"
adb shell am instrument -w -e class "$home.YukiSledRenderingTest,$home.ImpBoxRenderingTest,$home.AngelHarpRenderingTest,$home.BloopLanternRenderingTest,$home.PatitoPondRenderingTest,$home.TaroPinwheelRenderingTest,$home.MokiTerrariumRenderingTest,$home.LumiTreeRenderingTest,$home.SignatureReviewTest,$home.HomeGripTest" -e disposablePackage "$pkg" -e reviewPets YUKI "$runner" > "$out/corners.log"
adb exec-out "run-as $pkg sh -c 'cd cache && tar cf - yuki-*.jpg unique-YUKI-*.png'" | tar -xf - -C "$out/samples"
adb exec-out "run-as $pkg cat cache/signature.csv" > "$out/geometry.csv"
adb shell am instrument -w -e class "$home.YukiSledRenderingTest#launchFromBothSidesWithAndWithoutTheSnowflake" -e renderSled true "$runner" > "$out/sequence.log"
adb exec-out "run-as $pkg sh -c 'cd files/sled && tar cf - BABY-* ADULT-*'" | tar -xf - -C "$out/raw"
python3 tools/animation_audit/sled_review.py
adb uninstall "$pkg.test"
adb uninstall "$pkg"
```

Inspect `yuki-trineo.mp4`, `cima.jpg`, `salto.jpg` and `frenada.jpg`. The comparison aligns the approach to the sled. Individual clips include the return. The 50 ms steps measure the simulated interaction and exclude display timing.

## Diablillo's jack-in-the-box

The wind-up box review uses the isolated package `com.pixelpals.app.backupqaimpcaja`. Build with `PIXELPALS_AUDIT=box bash tools/animation_audit/build.sh`, setting `GRADLE_USER_HOME` to the prepared offline cache if needed. Install the two APKs from `build/box-audit/app/build/outputs/apk`. These tests draw detached views without opening an activity or an overlay.

```bash
pkg=com.pixelpals.app.backupqaimpcaja
runner="$pkg.test/androidx.test.runner.AndroidJUnitRunner"
home=com.pixelpals.app.feature.home
out=artifacts/diablillo-caja
mkdir -p "$out/raw" "$out/samples"
adb shell am instrument -w -e class "$home.ImpBoxRenderingTest,$home.AngelHarpRenderingTest,$home.BloopLanternRenderingTest,$home.PatitoPondRenderingTest,$home.TaroPinwheelRenderingTest,$home.MokiTerrariumRenderingTest,$home.LumiTreeRenderingTest,$home.SignatureReviewTest,$home.HomeGripTest" -e disposablePackage "$pkg" -e reviewPets DIABLILLO "$runner" > "$out/corners.log"
adb exec-out "run-as $pkg sh -c 'cd cache && tar cf - diablillo-*.jpg unique-DIABLILLO-*.png'" | tar -xf - -C "$out/samples"
adb exec-out "run-as $pkg cat cache/signature.csv" > "$out/geometry.csv"
adb shell am instrument -w -e class "$home.ImpBoxRenderingTest" -e renderBox true "$runner" > "$out/sequence.log"
adb exec-out "run-as $pkg sh -c 'cd files/box && tar cf - BABY-* ADULT-*'" | tar -xf - -C "$out/raw"
python3 tools/animation_audit/box_review.py
adb uninstall "$pkg.test"
adb uninstall "$pkg"
```

Inspect `diablillo-caja.mp4`, `manivela.jpg`, `sorpresa.jpg` and `rebote.jpg`. The comparison aligns the approach to the box. Individual clips include the return. The 50 ms steps measure the simulated interaction and exclude display timing.

## Angel's harp

The harp review uses the isolated package `com.pixelpals.app.backupqaangelarpa`. Build with `PIXELPALS_AUDIT=harp bash tools/animation_audit/build.sh`, setting `GRADLE_USER_HOME` to the prepared offline cache if needed. Install the two APKs from `build/harp-audit/app/build/outputs/apk`. These tests draw detached views without opening an activity or an overlay.

```bash
pkg=com.pixelpals.app.backupqaangelarpa
runner="$pkg.test/androidx.test.runner.AndroidJUnitRunner"
home=com.pixelpals.app.feature.home
out=artifacts/angel-arpa
mkdir -p "$out/raw" "$out/samples"
adb shell am instrument -w -e class "$home.AngelHarpRenderingTest,$home.BloopLanternRenderingTest,$home.PatitoPondRenderingTest,$home.TaroPinwheelRenderingTest,$home.MokiTerrariumRenderingTest,$home.LumiTreeRenderingTest,$home.SignatureReviewTest,$home.HomeGripTest" -e disposablePackage "$pkg" -e reviewPets ANGEL "$runner" > "$out/corners.log"
adb exec-out "run-as $pkg sh -c 'cd cache && tar cf - angel-*.jpg unique-ANGEL-*.png'" | tar -xf - -C "$out/samples"
adb exec-out "run-as $pkg cat cache/signature.csv" > "$out/geometry.csv"
adb shell am instrument -w -e class "$home.AngelHarpRenderingTest" -e renderHarp true "$runner" > "$out/sequence.log"
adb exec-out "run-as $pkg sh -c 'cd files/harp && tar cf - BABY-* ADULT-*'" | tar -xf - -C "$out/raw"
python3 tools/animation_audit/harp_review.py
adb uninstall "$pkg.test"
adb uninstall "$pkg"
```

Inspect `angel-arpa.mp4`, `cuerdas.jpg`, `duo.jpg` and `saludo.jpg`. The comparison aligns the approach to the harp. Individual clips include the return. The 50 ms steps measure the simulated interaction and exclude display timing.

## Bloop's lantern

The lantern review uses the isolated package `com.pixelpals.app.backupqabloopleft`. Build with `PIXELPALS_AUDIT=lantern bash tools/animation_audit/build.sh`, setting `GRADLE_USER_HOME` to the prepared offline cache if needed. Install the two APKs from `build/lantern-audit/app/build/outputs/apk`. These tests draw detached views without opening an activity or an overlay.

```bash
pkg=com.pixelpals.app.backupqabloopleft
runner="$pkg.test/androidx.test.runner.AndroidJUnitRunner"
home=com.pixelpals.app.feature.home
out=artifacts/bloop-farol
mkdir -p "$out/raw" "$out/samples"
adb shell am instrument -w -e class "$home.BloopLanternRenderingTest,$home.PatitoPondRenderingTest,$home.TaroPinwheelRenderingTest,$home.MokiTerrariumRenderingTest,$home.LumiTreeRenderingTest,$home.SignatureReviewTest,$home.HomeGripTest" -e disposablePackage "$pkg" -e reviewPets BLOOP "$runner" > "$out/corners.log"
adb exec-out "run-as $pkg sh -c 'cd cache && tar cf - bloop-*.jpg unique-BLOOP-*.png'" | tar -xf - -C "$out/samples"
adb exec-out "run-as $pkg cat cache/signature.csv" > "$out/geometry.csv"
adb shell am instrument -w -e class "$home.BloopLanternRenderingTest" -e renderLantern true "$runner" > "$out/sequence.log"
adb exec-out "run-as $pkg sh -c 'cd files/lantern && tar cf - BABY-* ADULT-*'" | tar -xf - -C "$out/raw"
python3 tools/animation_audit/lantern_review.py
adb uninstall "$pkg.test"
adb uninstall "$pkg"
```

Inspect `bloop-farol.mp4`, `destello.jpg`, `escondite.jpg` and `regreso.jpg`. The 50 ms simulation steps test the actual drawing code independently of display timing and input latency.

## Patito's pond

The pond review uses the isolated package `com.pixelpals.app.backupqapatitoagua`. Build with `PIXELPALS_AUDIT=pond bash tools/animation_audit/build.sh`, setting `GRADLE_USER_HOME` to the prepared offline cache if needed. Install the two APKs from `build/pond-audit/app/build/outputs/apk`. These tests draw detached views without opening an activity or an overlay.

```bash
pkg=com.pixelpals.app.backupqapatitoagua
runner="$pkg.test/androidx.test.runner.AndroidJUnitRunner"
home=com.pixelpals.app.feature.home
out=artifacts/patito-estanque
mkdir -p "$out/raw" "$out/samples"
adb shell am instrument -w -e class "$home.PatitoPondRenderingTest,$home.TaroPinwheelRenderingTest,$home.MokiTerrariumRenderingTest,$home.LumiTreeRenderingTest,$home.SignatureReviewTest,$home.HomeGripTest" -e disposablePackage "$pkg" -e reviewPets PATITO "$runner" > "$out/corners.log"
adb exec-out "run-as $pkg sh -c 'cd cache && tar cf - patito-*.jpg unique-PATITO-*.png'" | tar -xf - -C "$out/samples"
adb exec-out "run-as $pkg cat cache/signature.csv" > "$out/geometry.csv"
adb shell am instrument -w -e class "$home.PatitoPondRenderingTest" -e renderPond true "$runner" > "$out/sequence.log"
adb exec-out "run-as $pkg sh -c 'cd files/pond && tar cf - BABY-* ADULT-*'" | tar -xf - -C "$out/raw"
python3 tools/animation_audit/pond_review.py
adb uninstall "$pkg.test"
adb uninstall "$pkg"
```

Inspect `patito-estanque.mp4`, `nado.jpg`, `burbuja.jpg` and `salto.jpg`. The movie plays 50 ms simulation steps at 20 frames per second. It cannot measure display timing or real input latency.

## Taro's pinwheel

The pinwheel review uses the isolated package `com.pixelpals.app.backupqataromolino`. Build with `PIXELPALS_AUDIT=pinwheel bash tools/animation_audit/build.sh`, setting `GRADLE_USER_HOME` to the prepared offline cache if needed. Install the two APKs from `build/pinwheel-audit/app/build/outputs/apk`. These tests draw detached views without opening an activity or an overlay.

```bash
pkg=com.pixelpals.app.backupqataromolino
runner="$pkg.test/androidx.test.runner.AndroidJUnitRunner"
home=com.pixelpals.app.feature.home
out=artifacts/taro-molinillo
mkdir -p "$out/raw" "$out/samples"
adb shell am instrument -w -e class "$home.TaroPinwheelRenderingTest,$home.MokiTerrariumRenderingTest,$home.LumiTreeRenderingTest,$home.SignatureReviewTest,$home.HomeGripTest" -e disposablePackage "$pkg" -e reviewPets TARO "$runner" > "$out/corners.log"
adb exec-out "run-as $pkg sh -c 'cd cache && tar cf - taro-*.jpg unique-TARO-*.png'" | tar -xf - -C "$out/samples"
adb exec-out "run-as $pkg cat cache/signature.csv" > "$out/geometry.csv"
adb shell am instrument -w -e class "$home.TaroPinwheelRenderingTest" -e renderPinwheel true "$runner" > "$out/sequence.log"
adb exec-out "run-as $pkg sh -c 'cd files/pinwheel && tar cf - BABY-* ADULT-*'" | tar -xf - -C "$out/raw"
python3 tools/animation_audit/pinwheel_review.py
adb uninstall "$pkg.test"
adb uninstall "$pkg"
```

Inspect `taro-molinillo.mp4`, `soplo.jpg`, `invitacion.jpg` and `respuesta.jpg`. The movie plays 50 ms simulation steps at 20 frames per second. It cannot measure display timing or real input latency.

## Moki's terrarium

The terrarium review uses the isolated package `com.pixelpals.app.backupqamokitierra`. Build with `PIXELPALS_AUDIT=terrarium bash tools/animation_audit/build.sh`, setting `GRADLE_USER_HOME` to the prepared offline cache if needed. Install the two APKs from `build/terrarium-audit/app/build/outputs/apk`. These tests draw detached views without opening an activity or an overlay.

```bash
pkg=com.pixelpals.app.backupqamokitierra
runner="$pkg.test/androidx.test.runner.AndroidJUnitRunner"
home=com.pixelpals.app.feature.home
out=artifacts/moki-terrario
mkdir -p "$out/raw" "$out/samples"
adb shell am instrument -w -e class "$home.MokiTerrariumRenderingTest,$home.LumiTreeRenderingTest,$home.SignatureReviewTest,$home.HomeGripTest" -e disposablePackage "$pkg" -e reviewPets MOKI "$runner" > "$out/corners.log"
adb exec-out "run-as $pkg sh -c 'cd cache && tar cf - moki-*.jpg unique-MOKI-*.png'" | tar -xf - -C "$out/samples"
adb shell am instrument -w -e class "$home.MokiTerrariumRenderingTest" -e renderTerrarium true "$runner" > "$out/sequence.log"
adb exec-out "run-as $pkg sh -c 'cd files/terrarium && tar cf - BABY-* ADULT-*'" | tar -xf - -C "$out/raw"
python3 tools/animation_audit/terrarium_review.py
```

Inspect `moki-terrario.mp4`, `trepa.jpg` and `captura.jpg` and remove the temporary pair. The movie plays 50 ms simulation steps at 20 frames per second. It cannot measure display timing or real input latency.

## Lumi's golden tree

Run `PIXELPALS_AUDIT=tree bash tools/animation_audit/build.sh` and install the isolated pair from `build/tree-audit/app/build/outputs/apk` on a device with the launcher visible. This Home test requires no overlay permission.

```bash
pkg=com.pixelpals.app.backupqalumiarbol
runner="$pkg.test/androidx.test.runner.AndroidJUnitRunner"
home=com.pixelpals.app.feature.home
adb shell am instrument -w -e class "$home.LumiTreeRenderingTest,$home.SignatureReviewTest,$home.HomeGripTest" -e disposablePackage "$pkg" -e reviewPets LUMI "$runner"
adb shell am instrument -w -e class "$home.MotionAudit#audit" -e mode home -e indices 8,9,10,11 "$runner"
adb shell am instrument -w -e class "$home.AutonomousSignatureTest,$home.FurnitureMemoryRenderingTest" -e disposablePackage "$pkg" -e reviewPets LUMI "$runner"
mkdir -p artifacts/lumi-arbol/raw
adb exec-out "run-as $pkg sh -c 'cd files/lumi-tree && tar cf - .'" | tar -xf - -C artifacts/lumi-arbol/raw
python3 tools/animation_audit/tree_review.py
```

Inspect the four views and the contact and invitation timestamps in `artifacts/lumi-arbol`. The app's cache holds the additional corner samples under `lumi-*.png`. Remove the isolated test package and its app after collecting the recordings.

## Corgi's toy

Use `PIXELPALS_AUDIT=bone bash tools/animation_audit/build.sh` and install the isolated pair from `build/bone-audit/app/build/outputs/apk`. Use a free launcher. This Home test does not need overlay permission. The live test taps the toy and then the moving handle while the dog faces the player. The fixed-step baseline lets the dog put it down without a reply.

```bash
pkg=com.pixelpals.app.backupqabone2
runner="$pkg.test/androidx.test.runner.AndroidJUnitRunner"
home=com.pixelpals.app.feature.home
adb shell am instrument -w -e class "$home.MotionAudit#audit" -e mode home -e indices 0,1,2,3 "$runner"
adb shell am instrument -w -e class "$home.CorgiBoneRenderingTest,$home.SignatureReviewTest,$home.HomeGripTest" -e disposablePackage "$pkg" -e reviewPets CORGI "$runner"
adb shell am instrument -w -e class "$home.AutonomousSignatureTest,$home.FurnitureMemoryRenderingTest" -e disposablePackage "$pkg" -e reviewPets CORGI "$runner"
mkdir -p artifacts/hueso-fase2/raw
adb exec-out "run-as $pkg sh -c 'cd files/bone2 && tar cf - .'" | tar -xf - -C artifacts/hueso-fase2/raw
python3 tools/animation_audit/bone_review.py
```

The report uses FFmpeg, Lato Bold and the measured frame times. Inspect `hueso-corgi.mp4` and the four uncropped clips. The corner samples are in the test package's cache under `bone-*.png`. Uninstall the test APK and the temporary application after collecting evidence.

## Gesture pass

Export `PIXELPALS_AUDIT=gestures` **before** running the build script and the Python reports. This selects `build/gestures-audit`, the temporary package `com.pixelpals.app.backupqamotion1` and `artifacts/gestos-fase1`. Use the same install, permission and cleanup procedure below, substituting the phase 1 package. Do not mix the two output directories.

- Use `#audit -e mode gestures` to capture all 48 desktop variants and 12 home variants for Corgi, Moki and Tela. Extract the QA directory `files/motion1` to `raw`. A full set contains 60 recordings.
- Use `#baseline -e mode recovery -e indices 0,1,2,3,12,13,14,15,44,45,46,47` for the separate 20 and 60 Hz trials. These are simulated time steps on the device.
- Use `#audit -e mode confirm -e indices 3,1,2,0,44,45,46,47,16,17,18,19,36,37,38,39` to check Corgi startup in reverse order, Tela overlapping a shelf and the separate web layer, and complete desktop gestures for Taro and Yuki. The last two include a longer pause for Taro. Extract `files/motion1-confirm` separately. The web samples show only the two application windows on a plain background.
- Use `#audit -e mode confirm -e indices 40,41,42,43` to repeat Menta. For Tela, `#silkGeometry` uses detached views and a stand-in window manager. It verifies inset settings, the endpoint, cleanup and four renderings in `files/motion1/silkGeometry`. To repeat the connected test with permission on a free launcher use `#audit -e mode confirm -e repeatSilk true -e indices 44,45,46,47`. Its separate directory is `files/motion1-silk`.
- Reports cache completed cases. Keep earlier captures separately and move the corresponding cached JSON, video and sheet out of the report before reprocessing a repeated case. The combined visual player enables Home only for species with recorded Home cases. The desktop report checks all 48 variants independently of Home.

## Device procedure

1. Build with `bash tools/animation_audit/build.sh` from the repository. This uses a separate build directory, the local SDK, Gradle 8.13 and the local dependency cache. Both APK tasks are requested together so the QA target uses its instrumentation settings for ads and consent. The product sources are copied unchanged. Only the test package ID and label, and the isolated build's offline dependency settings, are customized.
2. On the chosen QA device, install the two APKs from `build/audit0/app/build/outputs/apk`. Use a fresh temporary package for a new run. Enable overlay access for this copy only. Return to the launcher. The launcher check in the test is specific to the OnePlus.
3. Set `ANDROID_SERIAL` to the chosen device. Use the runner below for live recordings. For a short run use `-e indices 0,1`. Index order follows `PetLook.entries`, baby original, baby equipped, adult original, adult equipped. The test resumes by skipping completed windows. The launcher is checked between screens.
4. Save the private test output using the last command below. Keep previous runs separate. After verifying the files, uninstall the instrumentation package and the temporary app.

```bash
pkg=com.pixelpals.app.backupqamotion0
runner="$pkg.test/androidx.test.runner.AndroidJUnitRunner"
suite=com.pixelpals.app.feature.home.MotionAudit
adb shell am instrument -w -e class "$suite#audit" "$runner"
adb shell am instrument -w -e class "$suite#audit" -e mode timing "$runner"
adb shell am instrument -w -e class "$suite#baseline" -e mode recovery "$runner"
mkdir -p artifacts/animaciones-fase0/raw
adb exec-out "run-as $pkg sh -c 'cd files/motion0 && tar cf - .'" | tar -xf - -C artifacts/animaciones-fase0/raw
```

- `audit` launches the actual home screen and an attached application overlay. It sends MotionEvents to the app views, checks the selected artwork and records only the app's own layers. It does not record wallpaper, notifications or other applications. The two surfaces have different interactions. The home care panel is captured separately. The desktop cloud is checked by its attached view. Follow-up touch inputs are sent after the cloud closes.
- `audit -e mode timing` is an optional additional live run. It records app draw callbacks without reading or encoding pixels. Only run it when the device is available for that extra time. The frame intervals measure app callbacks, not display presentation or GPU latency.
- `baseline -e mode recovery` checks the clip banks, a direct stroke, an empty area tap and separate releases at 20 and 60 simulated steps per second. It runs on detached views and never opens a launcher window. A first return to IDLE is not proof of a grounded or visually settled pose. The two modes of movement may continue their own animations in IDLE.
- `baseline` without a mode can also render fixed-step trials. Those files use the `replay_` prefix and are excluded from the live player and coverage count. `mode home` and `mode desktop` select just one surface.

## Local analysis

Python 3, Pillow, NumPy, FFmpeg with H.264, ffprobe and ImageMagick montage are used. Run in this order.

```bash
python3 tools/animation_audit/measure.py
python3 tools/animation_audit/plates.py live
python3 tools/animation_audit/controls.py
python3 tools/animation_audit/verify.py
python3 tools/animation_audit/edge.py
python3 tools/animation_audit/gallery.py
```

Open `artifacts/animaciones-fase0/index.html`. The player uses local files. The marker buttons seek each video independently. A frame index may have additional motion or effects. Conversely, different JPEG images may simply show a fading icon. The coverage report checks that the gesture actually occurred. Review visual quality separately.

## Furniture on a real display

Use an unlocked, idle test phone with Android 12+ and normal animations. `FurnitureScreen` is compiled only into the isolated test project. The test checks the package ID, the visible Home fragment, the stage, the equipped locomotion art, hardware acceleration and focus. It dispatches touches through the activity, answers the in-room invitations and checks that the scene resumes. Only the test package has its bedtime disabled. The two middle variants of each species use evening lighting.

```bash
export ANDROID_SERIAL="replace-with-device-id"
export GRADLE_USER_HOME="$PWD/.gradle-local"
PIXELPALS_AUDIT=furniture bash tools/animation_audit/build.sh
apk=build/furniture-audit/app/build/outputs/apk
adb install -r -t "$apk/debug/app-debug.apk"
adb install -r -t "$apk/androidTest/debug/app-debug-androidTest.apk"
WINDOW_SECONDS=2600 bash tools/animation_audit/furniture_device.sh
python3 tools/animation_audit/furniture_report.py --encode
python3 tools/animation_audit/furniture_reel.py
adb uninstall com.pixelpals.app.backupqafurniture.test
adb uninstall com.pixelpals.app.backupqafurniture
```

Replace the device ID before running. `INDICES` accepts comma-separated zero-based indices in PetLook order, four per species (baby, baby in costume, adult, adult in costume). Taro includes the pinwheel and watering can. The window limits how long the host may start retries. The active Android test can outlive that window or an ADB disconnect. Check the last entry in the app-private `files/furniture/events.txt` before restarting. Each completed variant and pass gets its own `done.txt`. Preserve these only within a single build. Reinstalling with -r preserves checkpoints, so use fresh series names or reinstall the disposable package cleanly after code changes.

The default `live` series times whole visits without copying frames, then uses PixelCopy on the room at intervals of at least 75 ms on a second visit. On a shared test phone, `SERIES=contact` skips the approach and return with 32 ms simulation steps. The actual interaction uses the real frame clock and includes captures at intervals of at least 105 ms. `SERIES=clean PASSES=timing` adds independent full-trip metrics to those clips. `SERIES=garden INDICES=16,17,18,19` repeats both passes for Taro. Only a complete visual run and its corresponding metrics can enter the gallery. Open `artifacts/muebles-pantalla/index.html` locally.

FrameMetrics durations are in ns in the raw files and ms in the CSV summary. For repeated reports of one intended VSYNC use the earliest deadline. A missed callback is distinct from a frame past its deadline. Draw intervals are from the window's OnDrawListener, excluding the idle margins. Neither these callbacks nor the timestamped, resampled MP4s measure the physical panel's presentation time. Compare the results on the same device under similar conditions.
