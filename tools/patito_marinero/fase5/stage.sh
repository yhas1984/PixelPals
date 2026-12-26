#!/usr/bin/env bash
set -euo pipefail
root=build/patito-marinero/fase5/android
tests=app/src/androidTest/java/com/pixelpals/app/feature/home
grep -q 'applicationIdSuffix = ".backupqamarino5"' "$root/app/build.gradle.kts"
# Keep the entire shipping source tree unchanged. Only the test APK receives the phase 3 references.
rsync -ac --exclude=keys.env --exclude=gradle.properties app/src/ "$root/app/src/"
mkdir -p "$root/app/src/androidTest/assets/source"
cp docs/companion/patito-marinero/fase3/{movimiento,cuidados}-*.png "$root/app/src/androidTest/assets/source/"
cp tools/patito_marinero/fase4/{SailorMemoryTest,MarineroReviewTest}.kt "$root/$tests/"
sed -n '/^--- a\/app\/src\/androidTest/,$p' tools/patito_marinero/fase3/preview.patch | patch -d "$root" -p1 --batch -F0
for name in SailorMemoryTest MarineroReviewTest InstinctEmotionRenderingTest RoomObjectReviewTest SignatureReviewTest; do
    file="$root/$tests/$name.kt"
    sed -i -e 's/backupqamarino4/backupqamarino5/g' \
        -e 's/val folder = PetStageVisuals.assetFolder(pet, stage)/val folder = com.pixelpals.app.core.visuals.PatitoSailor.folder(stage)/' \
        -e "/^class $name {/a\    @org.junit.Before fun selectSailor() { com.pixelpals.app.core.visuals.PatitoSailor.preview(true) }\n    @org.junit.After fun restoreSailor() { com.pixelpals.app.core.visuals.PatitoSailor.preview(false) }" "$file"
done
