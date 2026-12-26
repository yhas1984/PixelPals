#!/usr/bin/env bash
# Build the temporary QA package only. The Android test task must be requested with assembleDebug.
set -euo pipefail
cd "$(dirname "$0")/../.."
d=build/audit0
t=app/src/androidTest/java/com/pixelpals/app/feature/home
a=artifacts/animaciones-fase0
if [[ "${PIXELPALS_AUDIT:-}" == gestures ]]; then
    d=build/gestures-audit
    a=artifacts/gestos-fase1
elif [[ "${PIXELPALS_AUDIT:-}" == bone ]]; then
    d=build/bone-audit
    a=artifacts/hueso-fase2
elif [[ "${PIXELPALS_AUDIT:-}" == tree ]]; then
    d=build/tree-audit
    a=artifacts/lumi-arbol
elif [[ "${PIXELPALS_AUDIT:-}" == terrarium ]]; then
    d=build/terrarium-audit
    a=artifacts/moki-terrario
elif [[ "${PIXELPALS_AUDIT:-}" == pinwheel ]]; then
    d=build/pinwheel-audit
    a=artifacts/taro-molinillo
elif [[ "${PIXELPALS_AUDIT:-}" == pond ]]; then
    d=build/pond-audit
    a=artifacts/patito-estanque
elif [[ "${PIXELPALS_AUDIT:-}" == lantern ]]; then
    d=build/lantern-audit
    a=artifacts/bloop-farol
elif [[ "${PIXELPALS_AUDIT:-}" == harp ]]; then
    d=build/harp-audit
    a=artifacts/angel-arpa
elif [[ "${PIXELPALS_AUDIT:-}" == box ]]; then
    d=build/box-audit
    a=artifacts/diablillo-caja
elif [[ "${PIXELPALS_AUDIT:-}" == sled ]]; then
    d=build/sled-audit
    a=artifacts/yuki-trineo
elif [[ "${PIXELPALS_AUDIT:-}" == stone ]]; then
    d=build/stone-audit
    a=artifacts/menta-piedra
elif [[ "${PIXELPALS_AUDIT:-}" == loom ]]; then
    d=build/loom-audit
    a=artifacts/tela-telar
elif [[ "${PIXELPALS_AUDIT:-}" == furniture ]]; then
    d=build/furniture-audit
    a=artifacts/muebles-pantalla
fi
mkdir -p "$d/app/src" "$d/$t" "$a"
cp settings.gradle.kts build.gradle.kts "$d/"
cp app/{build.gradle.kts,proguard-rules.pro} "$d/app/"
rsync -a --exclude=keys.env --exclude=gradle.properties app/src/main app/src/debug app/src/carePreview "$d/app/src/"
rsync -a app/schemas "$d/app/"
sed -i 's/applicationIdSuffix = ".debug"/applicationIdSuffix = ".backupqamotion0"/' "$d/app/build.gradle.kts"
grep -q 'applicationIdSuffix = ".backupqamotion0"' "$d/app/build.gradle.kts"
sed -i 's/>PixelPals Pruebas</>PixelPals Pruebas · Movimiento 0</' "$d/app/src/debug/res/values-es/strings.xml"
sed -i 's/>PixelPals Test</>PixelPals Test · Motion 0</' "$d/app/src/debug/res/values/strings.xml"
if [[ "${PIXELPALS_AUDIT:-}" == gestures ]]; then
    sed -i 's/backupqamotion0/backupqamotion1/g' "$d/app/build.gradle.kts"
    sed -i 's/Movimiento 0/Movimiento 1/g' "$d/app/src/debug/res/values-es/strings.xml"
    sed -i 's/Motion 0/Motion 1/g' "$d/app/src/debug/res/values/strings.xml"
elif [[ "${PIXELPALS_AUDIT:-}" == bone ]]; then
    sed -i 's/backupqamotion0/backupqabone2/g' "$d/app/build.gradle.kts"
    sed -i 's/Movimiento 0/Hueso 2/g' "$d/app/src/debug/res/values-es/strings.xml"
    sed -i 's/Motion 0/Bone 2/g' "$d/app/src/debug/res/values/strings.xml"
elif [[ "${PIXELPALS_AUDIT:-}" == tree ]]; then
    sed -i 's/backupqamotion0/backupqalumiarbol/g' "$d/app/build.gradle.kts"
    sed -i 's/Movimiento 0/Árbol de Lumi/g' "$d/app/src/debug/res/values-es/strings.xml"
    sed -i 's/Motion 0/Lumi tree/g' "$d/app/src/debug/res/values/strings.xml"
elif [[ "${PIXELPALS_AUDIT:-}" == terrarium ]]; then
    sed -i 's/backupqamotion0/backupqamokitierra/g' "$d/app/build.gradle.kts"
    sed -i 's/Movimiento 0/Terrario de Moki/g' "$d/app/src/debug/res/values-es/strings.xml"
    sed -i 's/Motion 0/Moki terrarium/g' "$d/app/src/debug/res/values/strings.xml"
elif [[ "${PIXELPALS_AUDIT:-}" == pinwheel ]]; then
    sed -i 's/backupqamotion0/backupqataromolino/g' "$d/app/build.gradle.kts"
    sed -i 's/Movimiento 0/Molinillo de Taro/g' "$d/app/src/debug/res/values-es/strings.xml"
    sed -i 's/Motion 0/Taro pinwheel/g' "$d/app/src/debug/res/values/strings.xml"
elif [[ "${PIXELPALS_AUDIT:-}" == pond ]]; then
    sed -i 's/backupqamotion0/backupqapatitoagua/g' "$d/app/build.gradle.kts"
    sed -i 's/Movimiento 0/Estanque de Patito/g' "$d/app/src/debug/res/values-es/strings.xml"
    sed -i 's/Motion 0/Patito pond/g' "$d/app/src/debug/res/values/strings.xml"
elif [[ "${PIXELPALS_AUDIT:-}" == lantern ]]; then
    sed -i 's/backupqamotion0/backupqabloopleft/g' "$d/app/build.gradle.kts"
    sed -i 's/Movimiento 0/Farol de Bloop/g' "$d/app/src/debug/res/values-es/strings.xml"
    sed -i 's/Motion 0/Bloop lantern/g' "$d/app/src/debug/res/values/strings.xml"
elif [[ "${PIXELPALS_AUDIT:-}" == harp ]]; then
    sed -i 's/backupqamotion0/backupqaangelarpa/g' "$d/app/build.gradle.kts"
    sed -i 's/Movimiento 0/Arpa de Ángel/g' "$d/app/src/debug/res/values-es/strings.xml"
    sed -i 's/Motion 0/Cherub harp/g' "$d/app/src/debug/res/values/strings.xml"
elif [[ "${PIXELPALS_AUDIT:-}" == box ]]; then
    sed -i 's/backupqamotion0/backupqaimpcaja/g' "$d/app/build.gradle.kts"
    sed -i 's/Movimiento 0/Caja de Diablillo/g' "$d/app/src/debug/res/values-es/strings.xml"
    sed -i 's/Motion 0/Imp box/g' "$d/app/src/debug/res/values/strings.xml"
elif [[ "${PIXELPALS_AUDIT:-}" == sled ]]; then
    sed -i 's/backupqamotion0/backupqayukisled/g' "$d/app/build.gradle.kts"
    sed -i 's/Movimiento 0/Trineo de Yuki/g' "$d/app/src/debug/res/values-es/strings.xml"
    sed -i 's/Motion 0/Yuki sled/g' "$d/app/src/debug/res/values/strings.xml"
elif [[ "${PIXELPALS_AUDIT:-}" == stone ]]; then
    sed -i 's/backupqamotion0/backupqamentastone/g' "$d/app/build.gradle.kts"
    sed -i 's/Movimiento 0/Piedra de Menta/g' "$d/app/src/debug/res/values-es/strings.xml"
    sed -i 's/Motion 0/Menta stone/g' "$d/app/src/debug/res/values/strings.xml"
elif [[ "${PIXELPALS_AUDIT:-}" == loom ]]; then
    sed -i 's/backupqamotion0/backupqatelaloom/g' "$d/app/build.gradle.kts"
    sed -i 's/Movimiento 0/Telar de Tela/g' "$d/app/src/debug/res/values-es/strings.xml"
    sed -i 's/Motion 0/Tela loom/g' "$d/app/src/debug/res/values/strings.xml"
elif [[ "${PIXELPALS_AUDIT:-}" == furniture ]]; then
    sed -i 's/backupqamotion0/backupqafurniture/g' "$d/app/build.gradle.kts"
    sed -i 's/Movimiento 0/Mobiliario/g' "$d/app/src/debug/res/values-es/strings.xml"
    sed -i 's/Motion 0/Furniture/g' "$d/app/src/debug/res/values/strings.xml"
    cp tools/animation_audit/FurnitureScreen.kt "$d/$t/"
fi
sed -i '/androidTestImplementation.*\(uiautomator\|room-testing\)/d' "$d/app/build.gradle.kts"
cache="${GRADLE_USER_HOME:-$HOME/.gradle}/caches/modules-2/files-2.1"
for module in androidx.recyclerview/recyclerview/1.4.0 androidx.viewpager2/viewpager2/1.1.0-beta02; do
    dest="$d/local-repo/${module/./\/}"
    mkdir -p "$dest"
    cp "$cache/$module"/*/* "$dest/"
done
sed -i '/repositoriesMode.set/,+2{s/google()/maven { url = uri("local-repo") }; google()/;}' "$d/settings.gradle.kts"
echo 'configurations.configureEach { resolutionStrategy.force("androidx.viewpager2:viewpager2:1.1.0-beta02") }' >> "$d/app/build.gradle.kts"
if [[ "${PIXELPALS_AUDIT:-}" =~ ^(terrarium|pinwheel|pond|lantern|harp|box|sled|stone|loom|furniture)$ && -d "$cache/androidx.annotation/annotation-experimental/1.5.0" ]]; then
    echo 'configurations.configureEach { resolutionStrategy.force("androidx.annotation:annotation-experimental:1.5.0") }' >> "$d/app/build.gradle.kts"
fi
cp tools/animation_audit/MotionAudit.kt "$t"/{DesktopReplay,IsolatedHomeContext}.kt "$d/$t/"
if [[ "${PIXELPALS_AUDIT:-}" == gestures ]]; then
    cp "$t/HomeGripTest.kt" "$d/$t/"
elif [[ "${PIXELPALS_AUDIT:-}" == bone ]]; then
    cp "$t"/{CorgiBoneRendering,HomeGrip,SignatureReview,AutonomousSignature,FurnitureMemoryRendering}Test.kt "$d/$t/"
elif [[ "${PIXELPALS_AUDIT:-}" == tree ]]; then
    cp "$t"/{LumiTreeRendering,HomeGrip,SignatureReview,AutonomousSignature,FurnitureMemoryRendering}Test.kt "$d/$t/"
elif [[ "${PIXELPALS_AUDIT:-}" == terrarium ]]; then
    cp "$t"/{MokiTerrariumRendering,LumiTreeRendering,HomeGrip,SignatureReview,AutonomousSignature,FurnitureMemoryRendering}Test.kt "$d/$t/"
elif [[ "${PIXELPALS_AUDIT:-}" == pinwheel ]]; then
    cp "$t"/{TaroPinwheelRendering,MokiTerrariumRendering,LumiTreeRendering,HomeGrip,SignatureReview}Test.kt "$d/$t/"
elif [[ "${PIXELPALS_AUDIT:-}" == pond ]]; then
    cp "$t"/{PatitoPondRendering,TaroPinwheelRendering,MokiTerrariumRendering,LumiTreeRendering,HomeGrip,SignatureReview}Test.kt "$d/$t/"
elif [[ "${PIXELPALS_AUDIT:-}" == lantern ]]; then
    cp "$t"/{BloopLanternRendering,PatitoPondRendering,TaroPinwheelRendering,MokiTerrariumRendering,LumiTreeRendering,HomeGrip,SignatureReview}Test.kt "$d/$t/"
elif [[ "${PIXELPALS_AUDIT:-}" == harp ]]; then
    cp "$t"/{AngelHarpRendering,BloopLanternRendering,PatitoPondRendering,TaroPinwheelRendering,MokiTerrariumRendering,LumiTreeRendering,HomeGrip,SignatureReview}Test.kt "$d/$t/"
elif [[ "${PIXELPALS_AUDIT:-}" == box ]]; then
    cp "$t"/{ImpBoxRendering,AngelHarpRendering,BloopLanternRendering,PatitoPondRendering,TaroPinwheelRendering,MokiTerrariumRendering,LumiTreeRendering,HomeGrip,SignatureReview}Test.kt "$d/$t/"
elif [[ "${PIXELPALS_AUDIT:-}" == sled ]]; then
    cp "$t"/{YukiSledRendering,ImpBoxRendering,AngelHarpRendering,BloopLanternRendering,PatitoPondRendering,TaroPinwheelRendering,MokiTerrariumRendering,LumiTreeRendering,HomeGrip,SignatureReview}Test.kt "$d/$t/"
elif [[ "${PIXELPALS_AUDIT:-}" == stone || "${PIXELPALS_AUDIT:-}" == loom || "${PIXELPALS_AUDIT:-}" == furniture ]]; then
    cp "$t"/{MentaStoneRendering,YukiSledRendering,ImpBoxRendering,AngelHarpRendering,BloopLanternRendering,PatitoPondRendering,TaroPinwheelRendering,MokiTerrariumRendering,LumiTreeRendering,HomeGrip,SignatureReview}Test.kt "$d/$t/"
    if [[ "${PIXELPALS_AUDIT:-}" != stone ]]; then
        cp "$t/TelaLoomRenderingTest.kt" "$d/$t/"
    fi
    if [[ "${PIXELPALS_AUDIT:-}" == furniture ]]; then
        cp "$t"/{CorgiBoneRendering,GingerTreeRendering}Test.kt "$d/$t/"
    fi
fi
export ANDROID_HOME="$HOME/Android/Sdk" ANDROID_USER_HOME="$PWD/.audit-android-home"
cd "$d"
"$HOME"/.gradle/wrapper/dists/gradle-8.13-bin/*/gradle-8.13/bin/gradle --offline --max-workers=4 -Pandroid.useAndroidX=true -Pkotlin.code.style=official -Dorg.gradle.jvmargs=-Xmx4g :app:assembleDebug :app:assembleDebugAndroidTest >tests.log 2>&1 || { grep -E '^e:|failed|Could not|What went' tests.log | head -30; tail -12 tests.log; exit 1; }; tail -3 tests.log
