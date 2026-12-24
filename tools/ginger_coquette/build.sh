#!/usr/bin/env bash
# Run from repository root with a private build directory.
set -euo pipefail
out=${1:?pass a build directory}
sdk=${ANDROID_HOME:-"$HOME/Android/Sdk"}
bt="$sdk/build-tools/36.0.0"
platform="$sdk/platforms/android-35/android.jar"
gradle=( "$HOME"/.gradle/wrapper/dists/gradle-8.13-bin/*/gradle-8.13/lib )
lib=${gradle[0]}
stdlib="$lib/kotlin-stdlib-2.0.21.jar"
source=app/src/main/java/com/pixelpals/app
test=tools/ginger_coquette
docs=docs/companion/ginger-coquette
assets="$out/assets"
extra=()
mkdir -p "$assets" "$out/dex"
if [[ ${2:-} == pack ]]; then
  # Use a separate output directory. Only pack/ is intended for future distribution.
  mkdir -p "$assets"/{ref,pack}
  cp "$docs"/fase4/pack/* "$assets/pack/"
  cp "${3:?pass the encoder directory}"/ref/*.png "$assets/ref/"
  cp "$docs"/fase3/*-{movimiento,cuidados,giro}.png "$assets/"
  extra=("$test"/pack/*.kt)
else
  cp "$docs"/fase2/arte-*.png "$assets/"
  cp "$docs/coquette-adulta.png" "$assets/"
  for ext in png json; do
    cp "app/src/main/assets/pets/ginger/baby/ginger_motion_v2.$ext" "$assets/bebe.$ext"
    cp "app/src/carePreview/assets/pets/ginger/ginger_turn_v2.$ext" "$assets/adulta.$ext"
  done
  if [[ ${2:-} == full ]]; then
    cp "$docs"/fase3/arte-*.png "$docs/coquette-bebe.png" "$assets/"
    cp app/src/main/assets/home3d/{backdrops/ginger_cozy,objects/ginger_cat_tree,starters/ginger_toy}.webp "$assets/"
    for ext in png json; do
      cp "app/src/main/assets/pets/ginger/baby/care_v1.$ext" "$assets/bebe-care.$ext"
      cp "app/src/carePreview/assets/pets/ginger/care_v1.$ext" "$assets/adulta-care.$ext"
    done
    extra=("$test"/full/*.kt "$source"/feature/home/{GingerTreeVisit,GingerCatTree,GingerYarnPlay,ToyBounce}.kt)
  fi
fi
cat > "$out/PetType.kt" <<'KOTLIN'
package com.pixelpals.app.core.domain
enum class PetType { CORGI, GINGER, LUMI, BLOOP, PATITO, MOKI, TARO, ANGEL, DIABLILLO, YUKI, MENTA, TELA }
KOTLIN
cat > "$out/Home.kt" <<'KOTLIN'
package com.pixelpals.app.feature.home
KOTLIN
for name in CompanionRestPreview CompanionMotion; do
  echo "object $name {" >> "$out/Home.kt"
  grep -E 'const val (HOME_ACTOR_SIZE|WAKE_SECONDS):' "$source/feature/home/$name.kt" >> "$out/Home.kt"
  echo '}' >> "$out/Home.kt"
done
if [[ ${2:-} == full ]]; then
  # Manual visit with no saved memories, equivalent to defaults in FurnitureMemory.
  sed -n '/^internal enum class SignatureRhythm/,/^}/p' "$source/feature/home/SignatureInitiative.kt" >> "$out/Home.kt"
  echo 'internal class FurnitureMemory(val intensity:Float=0f,val tempo:Float=1f)' >> "$out/Home.kt"
fi
cat > "$out/AndroidManifest.xml" <<'XML'
<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="com.pixelpals.qa.gingercoquette2">
<uses-sdk android:minSdkVersion="26" android:targetSdkVersion="35"/>
<application android:allowBackup="false" android:debuggable="true" android:label="PixelPals QA Coquette"/>
<instrumentation android:name=".Review" android:targetPackage="com.pixelpals.qa.gingercoquette2"/>
</manifest>
XML
if [[ ${2:-} == full ]]; then
  sed -i 's/gingercoquette2/gingercoquette3/g;s/\.Review"/.FullReview"/' "$out/AndroidManifest.xml"
elif [[ ${2:-} == pack ]]; then
  sed -i 's/gingercoquette2/gingercoquette4/g;s/\.Review"/.PackReview"/;s/minSdkVersion="26"/minSdkVersion="29"/' "$out/AndroidManifest.xml"
fi
java -cp "$lib/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect \
  -cp "$platform:$stdlib" -jvm-target 1.8 -d "$out/check.jar" "$out"/*.kt "$test"/*.kt \
  "$source"/core/motion/{GroundGait,DuckGait,CorgiGait,GingerPostureMotion,GingerRestMotion,GingerTurnMotion,GingerArtworkScale,PetArtworkScale}.kt \
  "$source"/core/stage/PetStage.kt "$source"/feature/home/HomeGait.kt "${extra[@]}"
"$bt/d8" --min-api 26 --lib "$platform" --output "$out/dex" "$out/check.jar" "$stdlib"
"$bt/aapt2" link -I "$platform" -A "$assets" --manifest "$out/AndroidManifest.xml" -o "$out/check.apk"
zip -qj "$out/check.apk" "$out/dex/classes.dex"
"$bt/zipalign" -f 4 "$out/check.apk" "$out/aligned.apk"
if [[ ! -e "$out/test.p12" ]]; then
  keytool -genkeypair -alias local -keystore "$out/test.p12" -storepass testonly -keyalg RSA -validity 3 -dname CN=Test
fi
"$bt/apksigner" sign --ks "$out/test.p12" --ks-pass pass:testonly --out "$out/render.apk" "$out/aligned.apk"
