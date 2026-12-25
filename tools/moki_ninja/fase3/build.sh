#!/usr/bin/env bash
# From the project root. Private Android instrumentation only, with a disposable test identity.
set -euo pipefail
out=build/moki-ninja-bambu/fase3/android
art=docs/companion/moki-ninja-bambu/fase3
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
# Include the pure, time-driven parts. Leave databases and scheduling outside this test APK.
{
  echo 'package com.pixelpals.app.core.motion'
  echo 'import com.pixelpals.app.core.stage.PetStage'
  sed -n '/^internal enum class InstinctChapter/p; /^internal class MokiHunt/,/^}/p; /^internal fun mokiStrikeFrame/,/^}/p' "$src/core/motion/SpeciesInstinct.kt"
  sed -n '/^internal enum class SpecialKind/p; /^internal data class PauseAccent/,/^}/p' "$src/core/motion/PauseGesture.kt"
  echo 'internal class PauseGesture(val accent:PauseAccent?,val momentProgress:Float)'
} > "$out/Hunt.kt"
{
  echo 'package com.pixelpals.app.feature.home'
  echo 'import com.pixelpals.app.core.domain.PetType'
  echo 'import com.pixelpals.app.core.stage.PetStage'
  echo 'import com.pixelpals.app.core.motion.*'
  sed -n '/^enum class CompanionEmotion/,+1p' "$home/CompanionEmotions.kt"
  echo '}'
  sed -n '/^internal data class EmotionalEffect/,/^}/p' "$home/CompanionEmotions.kt"
  sed -n '/^internal class InstinctExpression(/,/^    companion object {/ { /val facesLeft:/d; /companion object/!p; }' "$home/InstinctExpression.kt"
  echo '}'
} > "$out/Emotion.kt"
sed '/import .*ContextReactions/d; /^    fun draw(canvas:.*reaction:/,/^    }/d' "$src/core/visuals/SpecialMomentPainter.kt" > "$out/Badge.kt"
# Standard props only. Exclude the optional catalog of purchased decorations.
scene=$src/core/care/scene
{
  echo 'package com.pixelpals.app.core.care.scene'
  grep '^data class CarePoint(' "$scene/CareSceneController.kt"
  echo 'enum class CareSceneAction { FEED, PLAY, PET, CLEAN, REST, MEDICINE }'
} > "$out/Scene.kt"
sed '/private val homePainter/d; /val toyId: String?/,/if (pet != lastPet)/{ /if (pet != lastPet)/!d; }' "$src/feature/care/CarePropPainter.kt" > "$out/Props.kt"
cp "$art/anclajes.csv" "$assets/"
cat > "$out/AndroidManifest.xml" <<'XML'
<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="com.pixelpals.qa.mokininja3">
<uses-sdk android:minSdkVersion="26" android:targetSdkVersion="35"/>
<application android:allowBackup="false" android:debuggable="true" android:label="Moki Ninja QA"/>
<instrumentation android:name=".Review" android:targetPackage="com.pixelpals.qa.mokininja3"/>
</manifest>
XML
java -cp "$libs/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect \
  -cp "$platform:$stdlib" -jvm-target 1.8 -d "$out/check.jar" "$out"/{PetType,Visit,Hunt,Emotion,Badge,Scene,Props}.kt tools/moki_ninja/fase3/*.kt \
  "$src"/core/motion/{PetArtworkScale,PetRandom,GroundGait,GingerPostureMotion,MokiMotionController}.kt \
  "$scene"/{PetCareProfile,CareSpoonGeometry,CarePlayChoreography}.kt "$src"/feature/care/{SpeciesPropPainter,ImpWingPainter}.kt \
  "$src"/core/stage/PetStage.kt "$src"/core/visuals/{MokiInsect,MokiMatte}.kt \
  "$home"/{HabitatEncounter,CompanionIntent,CompanionMotion,TelaHomeWeb,SignaturePainter,HabitatDetails,ContactShadow}.kt
"$bt/d8" --min-api 26 --lib "$platform" --output "$out/dex" "$out/check.jar" "$stdlib"
cp "$art"/{movimiento,cuidados}-{bebe,adulto}.png "$assets/"
cp app/src/main/assets/home3d/{backdrops/moki_cozy,starters/moki_signature}.webp "$assets/"
for age in bebe adulto; do
  m=app/src/main/assets/pets/moki
  c=app/src/carePreview/assets/pets/moki
  if [[ $age == bebe ]]; then m=$m/baby; c=$m; fi
  for ext in png json; do
    cp "$m/moki_sheet_v1.$ext" "$assets/M-$age.$ext"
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
