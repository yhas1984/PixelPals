package com.pixelpals.app.core.visuals

import com.pixelpals.app.R
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import org.junit.Assert.assertEquals
import org.junit.Test

class PetStageVisualsTest {
    @Test
    fun adultStageKeepsEveryExistingPath() {
        assertEquals("pets/corgi", PetStageVisuals.assetFolder(PetType.CORGI, PetStage.ADULT))
        assertEquals("pets/corgi/care_v1.json", PetStageVisuals.careSpecPath(PetType.CORGI, PetStage.ADULT))
        assertEquals("pets/corgi/corgi_motion_v2.json", PetStageVisuals.stageAssetPath(PetType.CORGI, PetStage.ADULT, "pets/corgi/corgi_motion_v2.json"))
        assertEquals("pets/patito/care_v1.png", PetStageVisuals.stageAssetPath(PetType.PATITO, PetStage.ADULT, "pets/patito/care_v1.png"))
    }

    @Test
    fun babyStageUsesAPetScopedBabyFolder() {
        assertEquals("pets/corgi/baby", PetStageVisuals.assetFolder(PetType.CORGI, PetStage.BABY))
        assertEquals("pets/patito/baby", PetStageVisuals.assetFolder(PetType.PATITO, PetStage.BABY))
        assertEquals("pets/corgi/baby/care_v1.json", PetStageVisuals.careSpecPath(PetType.CORGI, PetStage.BABY))
        assertEquals("pets/corgi/baby/corgi_motion_v2.json", PetStageVisuals.stageAssetPath(PetType.CORGI, PetStage.BABY, "pets/corgi/corgi_motion_v2.json"))
        assertEquals("pets/corgi/baby/care_v1.png", PetStageVisuals.stageAssetPath(PetType.CORGI, PetStage.BABY, "pets/corgi/care_v1.png"))
    }

    @Test
    fun stagePathsAreIdempotentAndLeaveSharedAssetsAlone() {
        val babyPath: String = "pets/corgi/baby/corgi_motion_v2.json"
        assertEquals(babyPath, PetStageVisuals.stageAssetPath(PetType.CORGI, PetStage.BABY, babyPath))
        assertEquals("pets/ginger/ginger_sheet_v2.json", PetStageVisuals.stageAssetPath(PetType.CORGI, PetStage.BABY, "pets/ginger/ginger_sheet_v2.json"))
        assertEquals("shared/evolution_baby.png", PetStageVisuals.stageAssetPath(PetType.CORGI, PetStage.BABY, "shared/evolution_baby.png"))
    }

    @Test
    fun adultIconsKeepTheirResourcesAndBabyIconsAreRegistered() {
        assertEquals(PetType.CORGI.spriteResId, PetStageVisuals.iconRes(PetType.CORGI, PetStage.ADULT))
        assertEquals(R.drawable.pet_corgi_baby, PetStageVisuals.iconRes(PetType.CORGI, PetStage.BABY))
        assertEquals(R.drawable.pet_bloop_baby, PetStageVisuals.iconRes(PetType.BLOOP, PetStage.BABY))
        assertEquals(PetType.BLOOP.spriteResId, PetStageVisuals.iconRes(PetType.BLOOP, PetStage.ADULT))
        assertEquals(R.drawable.pet_patito_baby, PetStageVisuals.iconRes(PetType.PATITO, PetStage.BABY))
        assertEquals(PetType.PATITO.spriteResId, PetStageVisuals.iconRes(PetType.PATITO, PetStage.ADULT))
    }
}
