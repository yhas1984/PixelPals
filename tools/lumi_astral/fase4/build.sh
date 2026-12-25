#!/usr/bin/env bash
# Build the isolated QA package without loading user configuration.
set -euo pipefail
work=${1:-build/lumi-astral-review/fase4}
art=docs/companion/lumi-guardian-astral
out="$work/android"
assets="$out/assets"
mkdir -p "$assets"/{ref,native,pack} "$out/dex"
cp "$art"/fase4/pack/* "$assets/pack/"
cp "$art"/fase3/{cuidados,movimiento}-*.png "$assets/"
while IFS=, read -r name side rest; do
  [[ $name == name ]] && continue
  bank=288
  if [[ $side == 240 ]]; then bank=240; fi
  cp "$work/$bank/ref/$name.png" "$assets/ref/"
  cp "$work/native/$name.png" "$assets/native/"
done < "$art/fase4/metrics.csv"
cp "$work"/native/*-M{15,35}.png "$assets/native/"
sdk=${ANDROID_HOME:-"$HOME/Android/Sdk"}
bt="$sdk/build-tools/36.0.0"
platform="$sdk/platforms/android-35/android.jar"
libs=( "$HOME"/.gradle/wrapper/dists/gradle-8.13-bin/*/gradle-8.13/lib )
stdlib="$libs/kotlin-stdlib-2.0.21.jar"
cat > "$out/AndroidManifest.xml" <<'XML'
<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="com.pixelpals.qa.lumiastral4">
<uses-sdk android:minSdkVersion="29" android:targetSdkVersion="35"/>
<application android:allowBackup="false" android:debuggable="true" android:label="Lumi Astral QA"/>
<instrumentation android:name=".PackReview" android:targetPackage="com.pixelpals.qa.lumiastral4"/>
</manifest>
XML
java -cp "$libs/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect \
  -cp "$platform:$stdlib" -jvm-target 1.8 -d "$out/check.jar" tools/lumi_astral/fase4/*.kt
"$bt/d8" --min-api 29 --lib "$platform" --output "$out/dex" "$out/check.jar" "$stdlib"
"$bt/aapt2" link -I "$platform" -A "$assets" --manifest "$out/AndroidManifest.xml" -o "$out/check.apk"
zip -qj "$out/check.apk" "$out/dex/classes.dex"
"$bt/zipalign" -f 4 "$out/check.apk" "$out/aligned.apk"
if [[ ! -e "$out/test.p12" ]]; then
  keytool -genkeypair -alias local -keystore "$out/test.p12" -storepass testonly -keyalg RSA -validity 30 -dname CN=Test
fi
"$bt/apksigner" sign --ks "$out/test.p12" --ks-pass pass:testonly --out "$out/render.apk" "$out/aligned.apk"
