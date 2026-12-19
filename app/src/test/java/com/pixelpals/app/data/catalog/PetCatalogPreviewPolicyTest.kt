package com.pixelpals.app.data.catalog

import com.pixelpals.app.core.stage.PetStage
import org.junit.Assert.assertEquals
import org.junit.Test

class PetCatalogPreviewPolicyTest {
    private fun stage(
        currentStage: PetStage = PetStage.ADULT,
        hasRecord: Boolean = false,
        isAdopted: Boolean = false,
        growthEnabled: Boolean = true,
        packComplete: Boolean = true,
    ): PetStage = PetCatalogPreviewPolicy.stageFor(
        currentStage, hasRecord, isAdopted, growthEnabled, packComplete,
    )

    @Test fun unownedFreshPetWithCompletePackPreviewsBaby() {
        assertEquals(PetStage.BABY, stage())
    }

    @Test fun recordedBabyStaysBabyAndRecordedAdultStaysAdult() {
        assertEquals(PetStage.BABY, stage(currentStage = PetStage.BABY, hasRecord = true))
        assertEquals(PetStage.ADULT, stage(currentStage = PetStage.ADULT, hasRecord = true))
    }

    @Test fun adoptedLegacyPetWithoutRecordPreviewsAdult() {
        assertEquals(PetStage.ADULT, stage(isAdopted = true))
    }

    @Test fun disabledGrowthOrIncompletePackFallsBackToAdult() {
        assertEquals(PetStage.ADULT, stage(growthEnabled = false))
        assertEquals(PetStage.ADULT, stage(packComplete = false))
    }
}
