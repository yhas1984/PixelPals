package com.pixelpals.app.feature.home

import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.care.scene.CareSceneOrigin
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.SeededPetRandom
import com.pixelpals.app.core.stage.PetStage
import org.junit.Assert.*
import org.junit.Test

class EmotionalStateTest {
    private val now = 1_800_000_000_000L
    private val pets = listOf(PetType.CORGI, PetType.GINGER, PetType.LUMI)
    private fun state(emotion: CompanionEmotion) =
        EmotionalState(PetType.CORGI, emotion, CareSceneOrigin.ROOM, .8f, now, "event")

    @Test fun onlyConfirmedCareTypesHaveAMapping() {
        assertEquals(CompanionEmotion.EXCITED, CompanionEmotion.after(CareSceneAction.PLAY))
        assertEquals(CompanionEmotion.CLOSE, CompanionEmotion.after(CareSceneAction.PET))
        for (action in listOf(CareSceneAction.CLEAN, CareSceneAction.FEED, CareSceneAction.REST))
            assertEquals(CompanionEmotion.SERENE, CompanionEmotion.after(action))
        assertNull(CompanionEmotion.after(CareSceneAction.MEDICINE))
    }

    @Test fun decayNeverExtendsLifetimeOrAmplifiesAClockChange() {
        for (emotion in CompanionEmotion.entries) {
            val state = state(emotion)
            val lifetime = emotion.minutes * 60_000L
            assertNull(state.effect(now - 1))
            assertEquals(.8f, state.effect(now)!!.strength, .0001f)
            assertEquals(.4f, state.effect(now + lifetime / 2)!!.strength, .0001f)
            assertTrue(state.effect(now + lifetime - 1)!!.strength > 0f)
            assertNull(state.effect(now + lifetime))
            assertNull(state.effect(Long.MAX_VALUE))
            assertNull(state.effect(Long.MIN_VALUE))
        }
    }

    @Test fun invalidStatesAreNeutralAcrossAllSpecies() {
        val state = state(CompanionEmotion.CLOSE)
        for (invalid in listOf(0f, -1f, 1.01f, Float.POSITIVE_INFINITY, Float.NaN))
            assertNull(state.copy(intensity = invalid).effect(now))
        for (pet in PetType.entries) assertNull(state.copy(pet = pet, startedAt = now + 1).effect(now))
        assertNull(state.copy(eventId = " ").effect(now))
        assertNull(state.copy(eventId = "a".repeat(97)).effect(now))
        assertNull(state.copy(startedAt = 0L).effect(now))
    }

    @Test fun thanksAndHandoffHavePriorityBeforeARoutine() {
        for (surface in CareSceneOrigin.entries) {
            val state = state(CompanionEmotion.CURIOUS).copy(origin = surface)
            val other = CareSceneOrigin.entries.first { it != surface }
            assertFalse(state.ready(other, now + 44_999L))
            assertTrue(state.ready(other, now + 45_000L))
            assertFalse(state.ready(surface, now + 179_999L))
            assertTrue(state.ready(surface, now + 180_000L))
        }
    }

    private fun DailyRoutine.wait(energy: Int = 75) {
        repeat(900) {
            advance(.1f, true, energy, LearnedPersonality.initial)
            if (ready) return
        }
        fail("No eligible decision")
    }

    private fun DailyRoutine.steps(): List<RoutineStep> = List(3) { requireNotNull(next(.5f, null)) }

    @Test fun freshAndFadingGamesUseSpeciesRhythmAtBothStages() {
        for ((index, pet) in pets.withIndex()) for (stage in PetStage.entries) {
            val daily = DailyRoutine(pet, stage, SeededPetRandom(6))
            var claims = 0
            daily.claimEmotion = { claims++; EmotionalEffect(CompanionEmotion.EXCITED, .85f) }
            daily.wait()
            assertEquals(0, claims)
            val steps = daily.steps()
            assertEquals(1, claims)
            assertEquals(listOf(RoutineStep.CONNECT, RoutineStep.INSPECT, RoutineStep.WALK)[index], steps.first())
            assertEquals(RoutineStep.PLAY, steps[1])
            val fading = DailyRoutine(pet, stage, SeededPetRandom(6))
            fading.claimEmotion = { EmotionalEffect(CompanionEmotion.EXCITED, .2f) }
            fading.wait()
            assertFalse(RoutineStep.PLAY in fading.steps())
        }
    }

    @Test fun aQuietOrExplicitOutingDoesNotSpendTheNextDecision() {
        for (pet in pets) {
            val daily = DailyRoutine(pet, PetStage.ADULT, SeededPetRandom(6))
            var claims = 0
            daily.claimEmotion = { claims++; EmotionalEffect(CompanionEmotion.CLOSE, 1f) }
            daily.wait(39)
            daily.steps()
            daily.requestDiscovery()
            daily.steps()
            daily.interrupt()
            assertEquals(0, claims)
            assertNull(daily.currentEmotion)
            daily.wait()
            daily.steps()
            assertEquals(1, claims)
            daily.interrupt()
            assertNull(daily.currentEmotion)
        }
    }

    @Test fun serenityShortensTheWalkAndCuriosityUsesDiscovery() {
        for (pet in pets) for (stage in PetStage.entries) {
            val calm = DailyRoutine(pet, stage, SeededPetRandom(7))
            calm.claimEmotion = { EmotionalEffect(CompanionEmotion.SERENE, 1f) }
            calm.wait()
            assertEquals(RoutineStep.WALK, calm.next(.1f, .9f))
            assertEquals(if (stage == PetStage.BABY) .217f else .307f, calm.destination, .001f)
            val curious = DailyRoutine(pet, stage, SeededPetRandom(7))
            curious.claimEmotion = { EmotionalEffect(CompanionEmotion.CURIOUS, .8f) }
            curious.wait()
            assertEquals(RoutineStep.WALK, curious.next(.5f, null))
            assertTrue(curious.discovering)
        }
    }
}
