package com.pixelpals.app.core.stage

import com.pixelpals.app.core.domain.PetType
import org.junit.Assert.assertEquals
import org.junit.Test

class PetStageTest {
    @Test
    fun stageIdsRoundTripAndUnknownIdsFallBackToAdult() {
        assertEquals(PetStage.BABY, PetStage.fromId("baby"))
        assertEquals(PetStage.ADULT, PetStage.fromId("adult"))
        assertEquals(PetStage.ADULT, PetStage.fromId("unknown"))
        assertEquals(PetStage.ADULT, PetStage.fromId(null))
    }

    @Test
    fun registryDefaultsToAdultAndAcceptsASourceOverride() {
        assertEquals(PetStage.ADULT, PetStageRegistry.stageOf(PetType.CORGI))
        try {
            PetStageRegistry.source = PetStageSource { pet ->
                if (pet == PetType.CORGI) PetStage.BABY else PetStage.ADULT
            }
            assertEquals(PetStage.BABY, PetStageRegistry.stageOf(PetType.CORGI))
            assertEquals(PetStage.ADULT, PetStageRegistry.stageOf(PetType.BLOOP))
        } finally {
            PetStageRegistry.source = AdultPetStageSource
        }
    }
}
