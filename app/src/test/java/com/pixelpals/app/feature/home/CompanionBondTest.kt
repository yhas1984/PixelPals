package com.pixelpals.app.feature.home

import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.BondMoment
import com.pixelpals.app.database.CompanionHomeEntity
import com.pixelpals.app.status.BondJourney
import org.junit.Assert.*
import org.junit.Test

class CompanionBondTest {
    @Test fun celebratesOnlyUpwardCrossingsWithTheSameLabelsAsTheDashboard() {
        for (threshold in listOf(12, 35, 70)) {
            for (pet in listOf(PetType.CORGI, PetType.GINGER, PetType.LUMI)) {
                assertEquals(BondJourney.stageResource(threshold), CompanionBond.newStage(pet, threshold - 1, threshold))
                assertNull(CompanionBond.newStage(pet, threshold, threshold))
                assertNull(CompanionBond.newStage(pet, threshold, threshold + 1))
                assertNull(CompanionBond.newStage(pet, threshold, threshold - 1))
            }
        }
        assertNull(CompanionBond.newStage(PetType.TARO, 34, 36))
    }

    @Test fun onlyClearEstablishedHabitsBelongingToThisPetQualify() {
        for (pet in listOf(PetType.CORGI, PetType.GINGER, PetType.LUMI)) {
            val home = CompanionHomeEntity(pet.name.lowercase(), touchCount = 3, feedCount = 1)
            assertNull(CompanionBond.habit(pet, home, 11))
            assertNull(CompanionBond.habit(pet, home.copy(petId = "other"), 100))
            assertNull(CompanionBond.habit(pet, home.copy(touchCount = 2, feedCount = 0), 70))
            assertNull(CompanionBond.habit(pet, home.copy(playCount = 2), 70))
            assertNull(CompanionBond.habit(pet, home.copy(playCount = 3), 70))
            assertEquals(BondMoment.PET, CompanionBond.habit(pet, home, 12))
            assertEquals(BondMoment.FEED, CompanionBond.habit(pet, home.copy(feedCount = 5), 35))
            assertEquals(BondMoment.PLAY, CompanionBond.habit(pet, home.copy(playCount = 5), 70))
        }
        assertNull(CompanionBond.habit(PetType.TARO, CompanionHomeEntity("taro", playCount = 5), 100))
    }

    @Test fun spontaneousReactionsWaitBetweenPausesAndResetWhenTheHabitChanges() {
        val gestures = FamiliarGesture()
        repeat(5) { assertNull(gestures.next(BondMoment.FEED, 34)) }
        repeat(2) { assertNull(gestures.next(BondMoment.FEED, 35)) }
        assertEquals(BondMoment.FEED, gestures.next(BondMoment.FEED, 35))
        assertNull(gestures.next(BondMoment.FEED, 70))
        assertNull(gestures.next(BondMoment.PLAY, 70))
        assertEquals(BondMoment.PLAY, gestures.next(BondMoment.PLAY, 70))
        assertNull(gestures.next(BondMoment.PLAY, 70))
        assertNull(gestures.next(null, 70))
        assertNull(gestures.next(BondMoment.PLAY, 70))
    }

    @Test fun restNeverQueuesAnExcitedResponse() {
        assertNull(BondMoment.afterCare(CareSceneAction.REST))
        assertEquals(BondMoment.CARE, BondMoment.afterCare(CareSceneAction.MEDICINE))
        assertEquals(BondMoment.CARE, BondMoment.afterCare(CareSceneAction.CLEAN))
        assertEquals(BondMoment.PET, BondMoment.afterCare(CareSceneAction.PET))
        assertEquals(BondMoment.PLAY, BondMoment.afterCare(CareSceneAction.PLAY))
        assertEquals(BondMoment.FEED, BondMoment.afterCare(CareSceneAction.FEED))
    }
}
