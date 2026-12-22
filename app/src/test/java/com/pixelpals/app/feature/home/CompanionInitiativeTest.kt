package com.pixelpals.app.feature.home

import com.pixelpals.app.core.care.PetCondition
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.database.CompanionHomeEntity
import com.pixelpals.app.status.CareAction
import com.pixelpals.app.status.PetMood
import com.pixelpals.app.status.PetStatusSnapshot
import org.junit.Assert.*
import org.junit.Test

class CompanionInitiativeTest {
    private val status = PetStatusSnapshot("corgi", 90, 75, 70, 80, 35, PetMood.HAPPY, 1, 10, CareAction.PLAY, 1)
    private var now = 0L
    private fun controller(pet: PetType = PetType.CORGI, hour: Int = 12, memory: InvitationMemory = InvitationMemory()) =
        CompanionInitiative(pet, memory, { now }, { hour })

    private fun waitForOffer(controller: CompanionInitiative, snapshot: PetStatusSnapshot = status,
                             home: CompanionHomeEntity? = null): Invitation? {
        repeat(210) { controller.advance(.1f, snapshot, home, true) }
        return controller.active
    }

    @Test fun onlyVisibleTimeCountsAndOnlyAnIdlePoseMayStart() {
        val subject = controller()
        repeat(195) { subject.advance(8f, status, null, true) }
        assertNull(subject.active)
        repeat(20) { subject.advance(.1f, status, null, false) }
        assertNull(subject.active)
        subject.advance(.1f, status, null, true)
        assertEquals(Invitation.GAME, subject.active)
        now += CompanionInitiative.RESPONSE_MS
        assertNull(subject.current(status))
        subject.advance(.1f, status, null, true)
        assertNull(subject.active)
    }

    @Test fun onlyHealthyMatchingPetsInviteAndNeedsInterruptImmediately() {
        val blocked = listOf(status.copy(energy = 34), status.copy(hunger = 34), status.copy(hygiene = 39),
            status.copy(petId = "ginger"), status.copy(mood = PetMood.SLEEPY)) + PetCondition.entries.filterNot { it == PetCondition.HEALTHY }
            .map { status.copy(condition = it) }
        for (snapshot in blocked) {
            val subject = controller()
            assertNull(waitForOffer(subject, snapshot))
            assertNotNull(waitForOffer(subject))
            subject.advance(.1f, snapshot, null, true)
            assertNull(subject.active)
        }
        assertNull(waitForOffer(controller(PetType.TARO), status.copy(petId = "taro")))
        assertEquals(Invitation.CUDDLE, waitForOffer(controller(), status.copy(energy = 49)))
    }

    @Test fun routineUsesLocalHourAndClearHabitsOfThisPetOnly() {
        for ((pet, hour) in listOf(PetType.CORGI to 12, PetType.GINGER to 8, PetType.LUMI to 21)) {
            val snapshot = status.copy(petId = pet.name.lowercase())
            val home = CompanionHomeEntity(snapshot.petId, touchCount = 7)
            assertEquals(Invitation.GAME, waitForOffer(controller(pet, hour), snapshot))
            assertEquals(Invitation.CUDDLE, waitForOffer(controller(pet, hour), snapshot, home))
            assertEquals(Invitation.GAME, waitForOffer(controller(pet, hour), snapshot, home.copy(petId = "other")))
            assertEquals(Invitation.CUDDLE, waitForOffer(controller(pet, 5), snapshot))
            assertEquals(Invitation.GAME, waitForOffer(controller(pet, 5), snapshot, home.copy(playCount = 10)))
        }
    }

    @Test fun sharedClockPreventsImmediateRepeatsAcrossSurfacesAndSpacesUnansweredOffers() {
        val history = InvitationMemory()
        assertEquals(Invitation.GAME, waitForOffer(controller(memory = history)))
        now = 179_999L
        assertNull(waitForOffer(controller(memory = history)))
        assertNotNull(waitForOffer(controller(PetType.LUMI, memory = history), status.copy(petId = "lumi")))
        now++
        assertEquals(Invitation.GAME, waitForOffer(controller(memory = history)))
        now += 359_999L
        assertNull(waitForOffer(controller(memory = history)))
        now++
        assertEquals(Invitation.CUDDLE, waitForOffer(controller(memory = history)))
    }

    @Test fun answeringClearsTheOfferAndRespectsTheBondInterval() {
        for ((bond, interval) in listOf(0 to 300_000L, 12 to 240_000L, 35 to 180_000L, 70 to 150_000L)) {
            val subject = controller()
            val snapshot = status.copy(bond = bond)
            assertNotNull(waitForOffer(subject, snapshot))
            subject.acknowledge()
            assertNull(subject.active)
            now += interval - 1
            assertNull(waitForOffer(subject, snapshot))
            now++
            assertNotNull(waitForOffer(subject, snapshot))
        }
    }
}
