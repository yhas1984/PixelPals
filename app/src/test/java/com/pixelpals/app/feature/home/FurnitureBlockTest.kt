package com.pixelpals.app.feature.home

import com.pixelpals.app.core.care.PetCondition
import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.status.CareAction
import com.pixelpals.app.status.PetMood
import com.pixelpals.app.status.PetStatusSnapshot
import org.junit.Assert.*
import org.junit.Test

class FurnitureBlockTest {
    private val healthy = PetStatusSnapshot("ginger", 90, 75, 80, 90, 20, PetMood.HAPPY, 0, 0, CareAction.CHECK_IN, 0)

    @Test fun lowEnergyRequiresRestOnlyWhileBelowTheThreshold() {
        for (energy in listOf(0, 25, 26, 34, 35, 100)) {
            val expected = if (energy < 35) CareSceneAction.REST else null
            assertEquals(expected, FurnitureBlock.ENERGY.care(healthy.copy(energy = energy), 1))
        }
    }

    @Test fun checkMedicineAvailabilityAndAlternativeNeedsAtTheTimeOfTheTap() {
        for (reason in listOf(FurnitureBlock.SICK, FurnitureBlock.RECOVERING)) {
            val condition = if (reason == FurnitureBlock.SICK) PetCondition.SICK else PetCondition.RECOVERING
            val sick = healthy.copy(condition = condition, medicineAvailableAt = 500)
            assertEquals(CareSceneAction.MEDICINE, reason.care(sick, 500))
            assertEquals(CareSceneAction.REST, reason.care(sick, 499))
            assertEquals(CareSceneAction.FEED, reason.care(sick.copy(dominantSuggestion = CareAction.FEED), 499))
            assertEquals(CareSceneAction.CLEAN, reason.care(sick.copy(dominantSuggestion = CareAction.CLEAN), 499))
            assertEquals(CareSceneAction.REST, reason.care(sick.copy(energy = 0, dominantSuggestion = CareAction.FEED), 499))
            assertNull(reason.care(healthy, 501))
        }
    }

    @Test fun onlyHibernationOffersABasicCareToWakeUp() {
        val sleeping = healthy.copy(condition = PetCondition.HIBERNATING)
        assertEquals(CareSceneAction.REST, FurnitureBlock.HIBERNATING.care(sleeping, 42))
        assertNull(FurnitureBlock.HIBERNATING.care(healthy, 42))
        for (block in FurnitureBlock.entries) {
            assertNull(block.care(null, 42))
            if (block !in listOf(FurnitureBlock.SICK, FurnitureBlock.RECOVERING, FurnitureBlock.ENERGY, FurnitureBlock.HIBERNATING)) {
                assertNull(block.care(healthy.copy(energy = 0), 42))
            }
        }
    }
}
