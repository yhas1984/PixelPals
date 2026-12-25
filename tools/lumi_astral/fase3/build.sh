#!/usr/bin/env bash
# From the project root. Private Android instrumentation only, with a disposable test identity.
set -euo pipefail
out=build/lumi-astral-review/fase3/android
art=docs/companion/lumi-guardian-astral/fase3
sdk=${ANDROID_HOME:-"$HOME/Android/Sdk"}
bt="$sdk/build-tools/36.0.0"
platform="$sdk/platforms/android-35/android.jar"
libs=( "$HOME"/.gradle/wrapper/dists/gradle-8.13-bin/*/gradle-8.13/lib )
stdlib="$libs/kotlin-stdlib-2.0.21.jar"
src=app/src/main/java/com/pixelpals/app
home=$src/feature/home
assets=$out/assets
mkdir -p "$assets" "$out/dex"
cat > "$out/PetType.kt" <<'KT'
package com.pixelpals.app.core.domain
enum class PetType { CORGI, GINGER, LUMI, BLOOP, PATITO, MOKI, TARO, ANGEL, DIABLILLO, YUKI, MENTA, TELA }
KT
# Run SignatureVisit with an explicit spot and neutral furniture memory, without a database or R.
{
  sed -n '1p; /^import com.pixelpals.app.core/p; /^import kotlin.math/p; /^internal data class SignatureSpot/,/^    companion object/{ /^    companion object/!p; }' "$home/SignatureVisit.kt"
  echo '}'
  sed -n '/^internal enum class SignatureRhythm/,/^}/p' "$home/SignatureInitiative.kt"
  echo 'internal class FurnitureMemory(val intensity:Float=0f,val tempo:Float=1f,val favorite:Boolean=false)'
  echo 'internal data class RoomDiscovery(val standX:Float,val floorY:Float,val facesLeft:Boolean)'
  sed -n '/^internal class SignatureVisit/,$p' "$home/SignatureVisit.kt"
} > "$out/Visit.kt"
cat > "$out/AndroidManifest.xml" <<'XML'
<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="com.pixelpals.qa.lumiastral3">
<uses-sdk android:minSdkVersion="26" android:targetSdkVersion="35"/>
<application android:allowBackup="false" android:debuggable="true" android:label="Lumi Astral QA"/>
<instrumentation android:name=".Review" android:targetPackage="com.pixelpals.qa.lumiastral3"/>
</manifest>
XML
java -cp "$libs/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect \
  -cp "$platform:$stdlib" -jvm-target 1.8 -d "$out/check.jar" "$out"/{PetType,Visit}.kt tools/lumi_astral/fase3/*.kt \
  "$src"/core/motion/{PetArtworkScale,PetRandom,GroundGait,GingerPostureMotion,LumiMotionController,BodyMotion}.kt \
  "$src"/core/stage/PetStage.kt "$src"/core/visuals/LumiMagicPainter.kt \
  "$home"/{HabitatEncounter,CompanionIntent,CompanionMotion,TelaHomeWeb,SignaturePainter}.kt
"$bt/d8" --min-api 26 --lib "$platform" --output "$out/dex" "$out/check.jar" "$stdlib"
cp "$art"/{movimiento,cuidados}-{bebe,adulto}.png "$assets/"
cp app/src/main/assets/home3d/{backdrops/lumi_cozy,starters/lumi_signature}.webp "$assets/"
for age in bebe adulto; do
  m=app/src/main/assets/pets/lumi
  c=app/src/carePreview/assets/pets/lumi
  if [[ $age == bebe ]]; then m=$m/baby; c=$m; fi
  for ext in png json; do
    cp "$m/lumi_motion_v2.$ext" "$assets/M-$age.$ext"
    cp "$c/care_v1.$ext" "$assets/C-$age.$ext"
  done
done
"$bt/aapt2" link -I "$platform" -A "$assets" --manifest "$out/AndroidManifest.xml" -o "$out/check.apk"
zip -qj "$out/check.apk" "$out/dex/classes.dex"
"$bt/zipalign" -f 4 "$out/check.apk" "$out/aligned.apk"
if [[ ! -e "$out/test.p12" ]]; then
  keytool -genkeypair -alias local -keystore "$out/test.p12" -storepass testonly -keyalg RSA -validity 30 -dname CN=Test
fi
"$bt/apksigner" sign --ks "$out/test.p12" --ks-pass pass:testonly --out "$out/render.apk" "$out/aligned.apk"
