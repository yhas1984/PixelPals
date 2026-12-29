# Release verification

`verify_release.py` is the portable pre-upload gate for PixelPals releases. It is
read-only: it never reads or prints signing passwords or the Play billing public key.

## Quick checks

```bash
# 1. Version metadata consistency (fast; also runs in CI on every push/PR)
python3 tools/release/verify_release.py --repo-only

# 2. Verify a signed AAB before uploading it to Play (manifest check needs bundletool)
python3 tools/release/verify_release.py \
  --aab /path/to/pixelpals-X.Y.Z-N-<sha>.aab \
  --bundletool /path/to/bundletool.jar

# 3. Verify release AAB + APK locally
python3 tools/release/verify_release.py \
  --aab app/build/outputs/bundle/release/app-release.aab \
  --apk app/build/outputs/apk/release/app-release.apk \
  --bundletool /path/to/bundletool.jar
```

`bundletool` can be any `bundletool-all` jar; alternatively set `BUNDLETOOL_JAR` or
put `bundletool` on `PATH`. Without it the AAB manifest checks are skipped and a
warning is printed (signature, DEX and R8 mapping are still verified).

## What it checks

- `app/build.gradle.kts` versionCode/versionName match the ES and EN `README.md` sections
  and a `## [versionName]` heading exists in `CHANGELOG.md`.
- AAB: ZIP integrity/no duplicate entries, exactly one JAR signature block,
  `jarsigner -verify` = `jar verified` with no unsigned entries, signer certificate
  SHA-256 matches the expected upload key, base DEX size against Play's 10 MB threshold,
  R8 mapping embedded, and (with bundletool) package/version/targetSdk/debuggable/BILLING.
- APK: `aapt2 dump badging` manifest checks, `apksigner verify --print-certs`, signer
  fingerprint, ZIP integrity and DEX size.

Expected upload certificate fingerprint (public information) is stored in
`DEFAULT_EXPECTED_CERT_SHA256` in the script (current upload key: CN=YmiyDev). If the Play
upload key changes, update it or pass `--expected-cert-sha256`. CI signs a throwaway
release build with a temporary key and passes `--allow-any-cert`; it still checks that
there is exactly one signer and that both `jarsigner` and `apksigner` verify.

## Release build prerequisites (local)

The release build fails instead of emitting an unsigned artifact. Configure the
upload key in the environment (or in `~/.gradle/gradle.properties`; never commit it):

```bash
export PIXELPALS_KEYSTORE_FILE=/path/to/pixelpals-upload.jks
export PIXELPALS_KEYSTORE_PASSWORD=***
export PIXELPALS_KEYSTORE_ALIAS=***
export PIXELPALS_KEY_PASSWORD=***
./gradlew :app:bundleRelease
```

Keep `pixelpals.play.publicKey` configured in the release Gradle user home or supply
`PIXELPALS_PLAY_PUBLIC_KEY` in the build environment. An isolated `GRADLE_USER_HOME`
can lack the public key even if the usual release build has it. Missing or malformed
keys disable purchases.

Run `./gradlew :app:checkMonetizationRelease --continue` in the same environment
used to build the bundle. This checks both the RSA public key format and the
rewarded coins placement. The checks can also run independently as
`:app:checkPlayBillingRelease` and `:app:checkCoinVideoRelease`. They do not
contact Google or verify that the key belongs to this app. Test a purchase and
restore with a Play license tester. Confirm the dedicated rewarded unit is set
to 6 `coins` in AdMob as described in [the Android guide](../../docs/monetizacion/RECOMPENSAS-ANDROID.md).

Production AdMob unit IDs are never committed. Put them in `release.local.properties`
(gitignored; see `release.local.properties.example`) or pass `pixelpals.admob.*`
Gradle properties / `PIXELPALS_ADMOB_*` environment variables. Without them, the
release build uses the Google test App ID with banner and App Open disabled
(fail-closed) and logs a warning; such an AAB is suitable for CI verification
only, not for Play production. CI signs a throwaway release build with test IDs
and `--allow-any-cert`; before uploading, build with the upload key and production
ad IDs and confirm `BANNER_ADS_ENABLED`/`APP_OPEN_ADS_ENABLED` are true in the
release BuildConfig or by inspecting the APK behavior on a test device.

## Play technical quality requirements (deadline 2027-02-15)

DEX size is checked here (our 2.6.3 DEX is ~6.7 MB, so the >10 MB R8 coverage threshold
does not apply). **Memory and bitmap memory** are not measurable from the AAB: check
Play Console > Android vitals after internal testing and profile release builds locally.
See the [announcement](https://support.google.com/googleplay/android-developer/answer/19029379),
[policy deadlines](https://support.google.com/googleplay/android-developer/table/12921780)
and [Android vitals thresholds](https://developer.android.com/google/play/vitals).

Current 2.6.4 release: versionCode 29, signed with the same upload key (`CN=YmiyDev`),
DEX ~6.7 MB, R8 mapping included, `targetSdk 36`, not debuggable.
