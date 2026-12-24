#!/usr/bin/env bash
# Standalone offline rendering test. Run from the repository root with a private output directory.
set -euo pipefail
out=${1:?pass a fresh build directory}
sdk=${ANDROID_HOME:-"$HOME/Android/Sdk"}
bt="$sdk/build-tools/36.0.0"
platform="$sdk/platforms/android-35/android.jar"
gradle=( "${GRADLE_USER_HOME:-$HOME/.gradle}"/wrapper/dists/gradle-8.13-bin/*/gradle-8.13/lib )
lib=${gradle[0]}
stdlib="$lib/kotlin-stdlib-2.0.21.jar"
source=app/src/main/java/com/pixelpals/app
test=tools/corgi_explorer
assets="$out/assets"
mkdir -p "$assets" "$out/dex"
if [[ ${2:-} != pack ]]; then
  cp docs/companion/corgi-explorador/fase2/look-*.png "$assets/"
fi
if [[ ${2:-} == full ]]; then
  cp docs/companion/corgi-explorador/fase3/look-*.png "$assets/"
fi
for age in bebe adulto; do
  dir=app/src/main/assets/pets/corgi/baby
  if [[ $age == adulto ]]; then dir=app/src/carePreview/assets/pets/corgi; fi
  for sheet in corgi_motion_v2 care_v1; do
    for ext in png json; do cp "$dir/$sheet.$ext" "$assets/$age-$sheet.$ext"; done
  done
done
# Only type tokens, no app resources, database, network or service dependencies.
cat > "$out/PetType.kt" <<'KOTLIN'
package com.pixelpals.app.core.domain
enum class PetType { CORGI, GINGER, LUMI, BLOOP, PATITO, MOKI, TARO, ANGEL, DIABLILLO, YUKI, MENTA, TELA }
KOTLIN
cat > "$out/CareSceneAction.kt" <<'KOTLIN'
package com.pixelpals.app.core.care.scene
enum class CareSceneAction { REST, PET, MEDICINE, CLEAN, FEED, PLAY }
KOTLIN
cat > "$out/AndroidManifest.xml" <<'XML'
<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="com.pixelpals.qa.explorerphase2">
<uses-sdk android:minSdkVersion="26" android:targetSdkVersion="35"/>
<application android:allowBackup="false" android:debuggable="true" android:label="PixelPals QA Explorer"/>
<instrumentation android:name=".Review" android:targetPackage="com.pixelpals.qa.explorerphase2"/>
</manifest>
XML
if [[ ${2:-} == pack ]]; then
  sed -i 's/explorerphase2/explorerphase4/g;s/android:name=".Review"/android:name=".PackReview"/' "$out/AndroidManifest.xml"
  java -cp "$lib/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect \
    -cp "$platform:$stdlib" -jvm-target 1.8 -d "$out/check.jar" "$test"/pack/*.kt
else
if [[ ${2:-} == full ]]; then
  sed -i 's/explorerphase2/explorerphase3/g;s/android:name=".Review"/android:name="com.pixelpals.qa.explorerphase2.AtlasReview"/' "$out/AndroidManifest.xml"
fi
java -cp "$lib/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect \
  -cp "$platform:$stdlib" -jvm-target 1.8 -d "$out/check.jar" "$out"/*.kt "$test"/*.kt \
  "$source"/core/motion/{BodyMotion,BodyRig,CorgiGait,GroundGait,CorgiPostureMotion,CorgiTurnMotion,CorgiArtworkScale,PetArtworkScale}.kt \
  "$source"/core/visuals/{BodyLanguage,CorgiIdle}.kt "$source"/core/stage/PetStage.kt \
  "$source"/feature/overlay/behavior/PetAtlasSpec.kt
fi
"$bt/d8" --min-api 26 --lib "$platform" --output "$out/dex" "$out/check.jar" "$stdlib"
"$bt/aapt2" link -I "$platform" -A "$assets" --manifest "$out/AndroidManifest.xml" -o "$out/check.apk"
zip -qj "$out/check.apk" "$out/dex/classes.dex"
"$bt/zipalign" -f 4 "$out/check.apk" "$out/aligned.apk"
if [[ ! -e "$out/test.p12" ]]; then
  keytool -genkeypair -alias local -keystore "$out/test.p12" -storepass testonly -keyalg RSA -validity 3 -dname CN=Test
fi
"$bt/apksigner" sign --ks "$out/test.p12" --ks-pass pass:testonly --out "$out/render.apk" "$out/aligned.apk"
