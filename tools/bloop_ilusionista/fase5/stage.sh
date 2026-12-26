#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../../.."
w=build/bloop-ilusionista/fase5/android
d=docs/companion/bloop-ilusionista
f=tools/bloop_ilusionista/fase4
tests=app/src/androidTest/java/com/pixelpals/app/feature/home
grep -q 'applicationIdSuffix = ".backupqailusion5"' "$w/app/build.gradle.kts"
[[ ! "$w/app/build.gradle.kts" -ef app/build.gradle.kts ]]
rsync -ac --exclude=keys.env --exclude=gradle.properties app/src/main/ "$w/app/src/main/"
cp "$tests"/{BloopIllusionistIntegration,SignatureReview,RoomObjectReview,InstinctEmotionRendering}Test.kt "$w/$tests/"
cp "$f/"*Test.kt "$w/$tests/"
cp tools/bloop_ilusionista/fase5/BloopHostTest.kt "$w/$tests/"
mkdir -p "$w/$tests/../store"
cp "$tests/../store/SailorMemoryReport.kt" "$w/$tests/../store/"
sed -i 's/listOf(PetType.BLOOP, PetType.ANGEL, PetType.DIABLILLO)/listOf(PetType.BLOOP)/;s/1250, 1840/1250, 640/' "$w/$tests/InstinctEmotionRenderingTest.kt"
sed -i 's/capture(scenario, pet, stage, report)/for (toy in listOf("pinwheel", "star_toy")) capture(scenario, pet, stage, report, toy)/;s/stage: PetStage, report: File)/stage: PetStage, report: File, toy: String)/;s/else -> "pinwheel"/else -> toy/;s/val key = "$pet-$stage"/val key = "$pet-$stage" + if (toy == "star_toy") "-star" else ""/' "$w/$tests/RoomObjectReviewTest.kt"
for name in IllusionMemoryTest IlusionistaReviewTest InstinctEmotionRenderingTest SignatureReviewTest RoomObjectReviewTest; do
    sed -i -e 's/backupqailusion4/backupqailusion5/g' \
        -e 's/val folder = PetStageVisuals.assetFolder(pet, stage)/val folder = com.pixelpals.app.core.visuals.BloopIllusionist.folder(stage)/' \
        -e "/^class $name {/a\    @org.junit.Before fun selectLook() { com.pixelpals.app.core.visuals.BloopIllusionist.preview(true) }\n    @org.junit.After fun restoreLook() { com.pixelpals.app.core.visuals.BloopIllusionist.preview(false) }" "$w/$tests/$name.kt"
done
# Only instrumented tests receive the uncompressed references.
src="$w/app/src/androidTest/assets/source"
mkdir -p "$src"
for age in bebe adulto; do
    cp "$d/fase2/atlas-$age.png" "$src/movimiento-$age.png"
    cp "$d/fase3/cuidados-$age.png" "$src/"
    for i in {0..7}; do
        magick "$d/fase2/atlas-$age.png" -crop "384x384+$((384*(i%4)))+$((384*(i/4)))" +repage -resize 768x768 "$src/legacy$i-$age.png"
    done
done
