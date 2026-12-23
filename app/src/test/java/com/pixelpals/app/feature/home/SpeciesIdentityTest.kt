package com.pixelpals.app.feature.home

import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.database.CompanionHomeEntity
import com.pixelpals.app.status.CareAction
import com.pixelpals.app.status.PetMood
import com.pixelpals.app.status.PetStatusSnapshot
import org.junit.Assert.*
import org.junit.Test

class SpeciesIdentityTest {
    private val pets = listOf(PetType.CORGI, PetType.GINGER, PetType.LUMI)
    private val initial = LearnedPersonality.initial
    private var now = 0L
    private fun snapshot(pet: PetType) = PetStatusSnapshot(pet.name.lowercase(), 91, 75, 74, 80, 55,
        PetMood.HAPPY, 1, 10, CareAction.PLAY, 1)

    private fun game(pet: PetType): CompanionInitiative {
        now = 0L
        val status = snapshot(pet)
        val home = CompanionHomeEntity(status.petId, playCount = 5)
        val controller = CompanionInitiative(pet, InvitationMemory(), { now }, { 14 })
        repeat(210) { controller.advance(.1f, status, home, true) }
        assertEquals(Invitation.GAME, controller.active)
        return controller
    }

    private fun actor(pet: PetType, stage: PetStage = PetStage.ADULT) =
        requireNotNull(ContextReactions.create(pet, stage))

    private fun ContextReactions.tick(energy: Int = 75, bond: Int = 55, free: Boolean = true): ContextPose? {
        now += 100L
        return advance(.1f, now, 14, free, energy, bond, initial)
    }

    @Test fun differentInvitationsAndBoundedFollowUps() {
        for ((i, pet) in pets.withIndex()) for (stage in PetStage.entries) {
            val invite = game(pet)
            fun pose(ready: Boolean) = invite.gamePose(stage, initial, ready)
            assertNull(pose(false))
            assertEquals(listOf(ContextPose.INVITE, ContextPose.WATCH, ContextPose.MAGIC)[i], pose(true))
            assertNull(pose(true))
            now = 1_000L
            assertEquals(pet != PetType.LUMI, invite.toyProgress != null)
            now = 3_000L
            assertNull(pose(false))
            assertEquals(listOf(ContextPose.LOOK, ContextPose.TAIL, ContextPose.GLOW)[i], pose(true))
            assertNull(pose(true))
            now = 5_001L
            assertNull(invite.toyProgress)
            assertEquals(Invitation.GAME, invite.current(snapshot(pet)))
        }
    }

    @Test fun ageAndLearnedTempoLeaveTheSameResponseWindow() {
        val calm = LearnedPersonality(Temperament.CALM, 8, .05f, .05f, .9f)
        for (pet in pets) {
            fun delay(stage: PetStage, profile: LearnedPersonality): Long {
                val controller = game(pet)
                assertNotNull(controller.gamePose(stage, profile, true))
                while (now < 5_000L) {
                    now += 20L
                    if (controller.gamePose(stage, profile, true) != null) break
                }
                val time = now
                now = 9_999L
                assertEquals(Invitation.GAME, controller.current(snapshot(pet)))
                now++
                assertNull(controller.current(snapshot(pet)))
                return time
            }
            val adult = delay(PetStage.ADULT, initial)
            assertTrue(delay(PetStage.BABY, initial) < adult)
            assertTrue(delay(PetStage.ADULT, calm) > adult)
        }
    }

    @Test fun onlyNaturalTimeoutSettlesOnce() {
        for ((i, pet) in pets.withIndex()) for (stage in PetStage.entries) {
            val status = snapshot(pet)
            val invite = game(pet)
            now = CompanionInitiative.RESPONSE_MS
            invite.advance(.1f, status, null, false)
            assertTrue(invite.gameTimedOut)
            val actor = actor(pet, stage)
            actor.unansweredGame(now)
            assertEquals(listOf(ContextPose.REST, ContextPose.GROOM, ContextPose.GLOW)[i], actor.tick())
            assertEquals(ContextCue.SETTLE, actor.active)
            invite.advance(.1f, status, null, true)
            assertFalse(invite.gameTimedOut)
            for (reason in 0..3) {
                val cancelled = game(pet)
                cancelled.gamePose(stage, initial, true)
                if (reason == 0) cancelled.acknowledge()
                if (reason == 1) cancelled.reset()
                now = CompanionInitiative.RESPONSE_MS
                val next = when (reason) {
                    2 -> status.copy(energy = 49)
                    3 -> status.copy(petId = "other")
                    else -> status
                }
                cancelled.advance(.1f, next, null, true)
                assertFalse(cancelled.gameTimedOut)
                assertNull(cancelled.toyProgress)
                assertNull(cancelled.gamePose(stage, initial, true))
            }
        }
    }

    @Test fun aBusyPetDoesNotSettleLateOrReplaceAStroke() {
        for (pet in pets) {
            val actor = actor(pet)
            actor.unansweredGame(now)
            repeat(31) { assertNull(actor.tick(free = false)) }
            assertNull(actor.tick())
            actor.stroke(now, true)
            actor.unansweredGame(now)
            actor.tick()
            assertEquals(ContextCue.STROKE, actor.active)
        }
    }

    @Test fun returningAndRepeatedTouchDependOnTrust() {
        for (stage in PetStage.entries) {
            fun sequence(pet: PetType, bond: Int, greeting: Boolean): List<ContextPose> {
                val actor = actor(pet, stage)
                if (greeting) actor.unlocked(now) else {
                    actor.stroke(now, false)
                    actor.stroke(now + 500L, false)
                    now += 500L
                }
                return List(30) { actor.tick(bond = bond) }.filterNotNull()
            }
            assertEquals(listOf(ContextPose.INVITE, ContextPose.WAG), sequence(PetType.CORGI, 55, true))
            assertEquals(listOf(ContextPose.CURIOUS, ContextPose.BLINK), sequence(PetType.GINGER, 55, true))
            assertEquals(listOf(ContextPose.GREET), sequence(PetType.LUMI, 55, true))
            assertEquals(listOf(ContextPose.WAG), sequence(PetType.CORGI, 55, false))
            assertEquals(listOf(ContextPose.BLINK), sequence(PetType.GINGER, 34, false))
            assertEquals(listOf(ContextPose.BLINK, ContextPose.GROOM), sequence(PetType.GINGER, 35, false))
            val fox = actor(PetType.LUMI, stage)
            fox.stroke(now - 500L, false)
            fox.stroke(now, false)
            assertEquals(ContextPose.GREET, fox.tick())
            repeat(12) { fox.tick() }
            assertTrue(fox.glow in 1.1f..1.62f)
            repeat(14) { fox.tick() }
            assertEquals(1f, fox.glow, .001f)
        }
    }

    @Test fun lowEnergyIsQuietOnceAndCanRearmAfterRecovery() {
        for ((i, pet) in pets.withIndex()) for (stage in PetStage.entries) {
            val actor = actor(pet, stage)
            val expected = listOf(ContextPose.REST, ContextPose.YAWN, ContextPose.GLOW)[i]
            assertEquals(listOf(expected), List(900) { actor.tick(42) }.filterNotNull())
            actor.tick(51)
            repeat(60) { assertNull(actor.tick(49)) }
            actor.tick(55)
            assertEquals(listOf(expected), List(20) { actor.tick(42) }.filterNotNull())
            assertEquals(ContextCue.TIRED, actor.active)
            assertNull(actor.tick(25))
            assertNull(actor.active)
        }
    }

    @Test fun youngerPetsStayNearerAndGingerOnlyVisitsAKnownSpotWithTrust() {
        for (pet in pets.take(2)) {
            fun distance(stage: PetStage, bond: Int, favorite: Float?): Float? {
                val actor = actor(pet, stage)
                actor.unlocked(now)
                actor.tick(bond = bond)
                return actor.destination(.3f, favorite)?.minus(.3f)
            }
            assertTrue(distance(PetStage.BABY, 55, .8f)!! < distance(PetStage.ADULT, 55, .8f)!!)
            if (pet == PetType.GINGER) {
                assertNull(distance(PetStage.ADULT, 34, .8f))
                assertNull(distance(PetStage.ADULT, 55, null))
            }
        }
    }
}
