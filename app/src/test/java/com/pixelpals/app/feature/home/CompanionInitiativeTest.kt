package com.pixelpals.app.feature.home

import com.pixelpals.app.core.care.PetCondition
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.SeededPetRandom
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

    @Test fun ignoredOffersVaryAcrossHostsWithoutSubstitutingRituals(): Unit {
        val pets: List<PetType> = listOf(PetType.CORGI, PetType.GINGER, PetType.LUMI)
        for (pet in pets) {
            val sequences: Set<List<Invitation>> = (1..12).map { seed ->
                val memory: InvitationMemory = InvitationMemory(SeededPetRandom(seed))
                val sequence: List<Invitation> = List(12) { index ->
                    val time: Long = index * 400_000L
                    val offered: Invitation = requireNotNull(memory.offer(pet, 35, time, Invitation.GAME))
                    assertNull(memory.offer(pet, 35, time + 1, Invitation.CUDDLE))
                    offered
                }
                assertEquals(Invitation.GAME, sequence.first())
                assertTrue(sequence.windowed(3).none { it.distinct().size == 1 })
                memory.acknowledge(pet, 4_500_000L)
                assertEquals(Invitation.CUDDLE, memory.offer(pet, 35, 5_000_000L, Invitation.CUDDLE))
                repeat(4) { index ->
                    assertEquals(Invitation.GAME, memory.offer(pet, 35, 6_000_000L + index * 400_000L,
                        Invitation.GAME, fixed = true))
                }
                sequence
            }.toSet()
            assertTrue("$pet uses the same loop", sequences.size > 1)
        }
    }

    @Test fun changingHostsPreservesSpeciesAndLowEnergyOverridesVariation(): Unit {
        for (pet in listOf(PetType.CORGI, PetType.GINGER, PetType.LUMI)) {
            val memory: InvitationMemory = InvitationMemory(SeededPetRandom(19))
            val snapshot: PetStatusSnapshot = status.copy(petId = pet.name.lowercase())
            now = 0L
            assertEquals(Invitation.GAME, waitForOffer(controller(pet, 17, memory), snapshot))
            now += 180_000L
            val second: Invitation? = waitForOffer(controller(pet, 17, memory), snapshot)
            if (pet == PetType.GINGER) assertEquals(Invitation.CUDDLE, second)
            if (pet == PetType.CORGI) assertEquals(Invitation.GAME, second)
            repeat(5) {
                now += 360_000L
                assertEquals(Invitation.CUDDLE, waitForOffer(controller(pet, 17, memory), snapshot.copy(energy = 45)))
            }
        }
    }
}
