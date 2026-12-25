#!/usr/bin/env bash
# Build the isolated QA package without loading user configuration.
set -euo pipefail
work=${1:-build/taro-jardinero/fase4}
art=docs/companion/taro-jardinero
out="$work/android"
assets="$out/assets"
mkdir -p "$assets"/{ref,native,pack} "$out/dex"
cp "$art"/fase4/pack/* "$assets/pack/"
cp "$art"/fase3/{cuidados,movimiento}-*.png "$assets/"
while IFS=, read -r name side rest; do
  [[ $name == name ]] && continue
  bank=384
  if [[ $side == 240 || $side == 288 ]]; then bank=$side; fi
  cp "$work/$bank/ref/$name.png" "$assets/ref/"

done < "$art/fase4/metrics.csv"
sdk=${ANDROID_HOME:-"$HOME/Android/Sdk"}
bt="$sdk/build-tools/36.0.0"
platform="$sdk/platforms/android-35/android.jar"
libs=( "$HOME"/.gradle/wrapper/dists/gradle-8.13-bin/*/gradle-8.13/lib )
stdlib="$libs/kotlin-stdlib-2.0.21.jar"
cat > "$out/AndroidManifest.xml" <<'XML'
<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="com.pixelpals.qa.tarojardinero4">
<uses-sdk android:minSdkVersion="29" android:targetSdkVersion="35"/>
<application android:allowBackup="false" android:debuggable="true" android:label="Taro Jardinero QA"/>
<instrumentation android:name=".PackReview" android:targetPackage="com.pixelpals.qa.tarojardinero4"/>
</manifest>
XML
cp "$work/native/"*.png "$assets/native/"
cp app/src/main/assets/home3d/starters/taro_toy.webp "$assets/"
src=app/src/main/java/com/pixelpals/app
home=$src/feature/home
cat > "$out/PetType.kt" <<'KT'
package com.pixelpals.app.core.domain
enum class PetType { CORGI, GINGER, LUMI, BLOOP, PATITO, MOKI, TARO, ANGEL, DIABLILLO, YUKI, MENTA, TELA }
KT
# Include the pure, time-driven parts. Leave databases and scheduling outside this test APK.
{
  echo 'package com.pixelpals.app.core.motion'
  echo 'import kotlin.math.sin'
  echo 'import com.pixelpals.app.core.stage.PetStage'
  sed -n '/^internal enum class InstinctChapter/p; /^internal object TaroPinwheel/,/^}/p' "$src/core/motion/SpeciesInstinct.kt"
  sed -n '/^internal enum class SpecialKind/p; /^internal data class PauseAccent/,/^}/p' "$src/core/motion/PauseGesture.kt"
  echo 'internal class PauseGesture(val accent:PauseAccent?,val momentProgress:Float)'
} > "$out/Wheel.kt"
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
# Keep the real decoration path used by CarePropPainter for Taro's default toy.
{
  echo 'package com.pixelpals.app.feature.home'
  echo 'import android.graphics.*'
  echo 'import com.pixelpals.app.core.care.scene.CareSceneAction'
  sed -n '/^enum class DecorationKind/,/^object DecorationCatalog {/p' "$home/HomeModels.kt" | sed 's/@param:StringRes //'
  sed -n '/Decoration("pinwheel"/p' "$home/HomeModels.kt" | sed 's/Decoration(/val wheel = Decoration(/; s/R.string.decor_pinwheel/0/; s/,$//'
  echo 'fun find(id:String):Decoration? = wheel.takeIf { it.id==id }'
  echo '}'
  sed -n '/^class HomeScenePainter {/,/private val contactShadow/p; /private fun oval(/,/^    }/p; /private fun box(/,/^    }/p; /    fun drawObject(/,/val color: Int = item.color/p' "$home/HomeScenePainter.kt"
  echo 'check(item.id=="pinwheel")'
  sed -n '/^            contactShadow.draw(canvas, 50f, 89f/p; /The rotating tips need clearance/,/oval(canvas, 0xffffe7aa/p' "$home/HomeScenePainter.kt"
  echo 'canvas.restore()'
  echo '}}'
} > "$out/Decoration.kt"
java -cp "$libs/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect \
  -cp "$platform:$stdlib" -jvm-target 1.8 -d "$out/check.jar" tools/taro_jardinero/fase4/*.kt \
  "$out"/{PetType,Wheel,Emotion,Badge,Scene,Decoration}.kt "$src"/core/{stage/PetStage,motion/GroundGait}.kt \
  "$scene"/{PetCareProfile,CareSpoonGeometry,CarePlayChoreography}.kt "$src"/feature/care/{SpeciesPropPainter,ImpWingPainter,CarePropPainter}.kt \
  "$home"/{PinwheelArtwork,ContactShadow}.kt
"$bt/d8" --min-api 29 --lib "$platform" --output "$out/dex" "$out/check.jar" "$stdlib"
"$bt/aapt2" link -I "$platform" -A "$assets" --manifest "$out/AndroidManifest.xml" -o "$out/check.apk"
zip -qj "$out/check.apk" "$out/dex/classes.dex"
"$bt/zipalign" -f 4 "$out/check.apk" "$out/aligned.apk"
if [[ ! -e "$out/test.p12" ]]; then
  keytool -genkeypair -alias local -keystore "$out/test.p12" -storepass testonly -keyalg RSA -validity 30 -dname CN=Test
fi
"$bt/apksigner" sign --ks "$out/test.p12" --ks-pass pass:testonly --out "$out/render.apk" "$out/aligned.apk"
