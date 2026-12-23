package com.pixelpals.app.feature.home

import com.pixelpals.app.core.care.PetCondition
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.InstinctClock
import com.pixelpals.app.core.motion.SeededPetRandom
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.database.HomeDecorationEntity
import com.pixelpals.app.status.CareAction
import com.pixelpals.app.status.PetMood
import com.pixelpals.app.status.PetStatusSnapshot
import org.junit.Assert.*
import org.junit.Test

class InstinctExpressionTest {
    private val group = listOf(PetType.MOKI, PetType.TARO, PetType.PATITO)

    private val flyers = listOf(PetType.BLOOP, PetType.ANGEL, PetType.DIABLILLO)

    @Test fun onlyNinePetsRetainEmotionAndTheOriginalSocialGateStaysSeparate() {
        for (pet in PetType.entries) {
            assertEquals(pet in group + flyers || pet in listOf(PetType.CORGI, PetType.GINGER, PetType.LUMI),
                CompanionEmotion.supports(pet))
            if (pet in group + flyers) assertFalse(CompanionBond.supports(pet))
        }
    }

    private fun sample(pet: PetType, stage: PetStage, mood: CompanionEmotion, strength: Float): List<Int> {
        val pose = InstinctExpression(pet, stage, EmotionalEffect(mood, strength))
        val frames = mutableListOf<Int>()
        do {
            frames.add(pose.frame)
            assertTrue(frames.size < 350)
        } while (pose.advance(.01f))
        return frames
    }

    @Test fun eachSpeciesHasFourDistinctSequencesAndFadedPlaySettlesDown() {
        for (pet in group) for (stage in PetStage.entries) {
            val sequences = CompanionEmotion.entries.map { sample(pet, stage, it, .8f).distinct() }
            assertEquals(4, sequences.distinct().size)
            assertEquals(sample(pet, stage, CompanionEmotion.SERENE, .39f),
                sample(pet, stage, CompanionEmotion.EXCITED, .39f))
            val excited = EmotionalEffect(CompanionEmotion.EXCITED, .4f)
            assertTrue(InstinctExpression(pet, stage, excited).continuesToPlay)
            assertFalse(InstinctExpression(pet, stage, excited.copy(strength = .39f)).continuesToPlay)
            assertTrue(sample(pet, PetStage.BABY, CompanionEmotion.CLOSE, .8f).size >
                sample(pet, PetStage.ADULT, CompanionEmotion.CLOSE, .8f).size)
        }
    }

    @Test fun anUrgentNeedOrAnotherPetsStatusBlocksTheClaim() {
        val well = PetStatusSnapshot("taro", 90, 75, 80, 90, 30, PetMood.HAPPY, 1, 0, CareAction.CHECK_IN, 0)
        assertTrue(InstinctExpression.eligible(PetType.TARO, well))
        for (status in listOf(well.copy(petId = "moki"), well.copy(energy = 44), well.copy(mood = PetMood.HUNGRY),
            well.copy(hygiene = 15), well.copy(condition = PetCondition.RECOVERING),
            well.copy(dominantSuggestion = CareAction.REST))) {
            assertFalse(InstinctExpression.eligible(PetType.TARO, status))
        }
    }

    @Test fun claimOnceWhenPlantedAndContinueOnlyAnIntenseGame() {
        for (pet in group + flyers) for (emotion in CompanionEmotion.entries) {
            val motion = CompanionMotion()
            var calls = 0
            val clock = requireNotNull(InstinctClock.create(pet, SeededPetRandom(6)))
            val outing = HomeInstinct(pet, PetStage.BABY, motion, clock, claimEmotion = {
                calls++
                EmotionalEffect(emotion, .8f)
            })
            repeat(160) { outing.advance(.1f, true, emptyList(), 1f) }
            motion.finishExcursion(false)
            repeat(50) { outing.advance(.1f, false, emptyList(), 1f) }
            assertEquals(0, calls)
            for (tick in 1..160) {
                outing.advance(.05f, true, emptyList(), 1f)
                if (outing.expression != null) break
            }
            assertEquals(emotion, outing.expression?.effect?.emotion)
            repeat(70) { if (outing.expression != null) outing.advance(.05f, true, emptyList(), 1f) }
            assertEquals(emotion == CompanionEmotion.EXCITED, outing.active)
            assertEquals(1, calls)
        }
    }

    @Test fun anInterruptedDiscoveryLeavesNoTraceAndDoesNotClaimThePriorEmotion() {
        var reached = 0
        val plant = HomeDecorationEntity("moki", "fern", 0, 0)
        val actor = HomeInstinct(PetType.MOKI, PetStage.ADULT, CompanionMotion(),
            requireNotNull(InstinctClock.create(PetType.MOKI, SeededPetRandom(1))),
            claimEmotion = { error("Explicit exploration must not claim") }, onReached = { reached++ })
        actor.inspect(plant, listOf(plant))
        actor.advance(.1f, true, emptyList(), .8f)
        assertEquals(0, reached)
        actor.inspect(plant, listOf(plant))
        for (tick in 1..300) {
            actor.advance(.1f, true, listOf(plant), .8f)
            if (!actor.active) break
        }
        assertEquals(1, reached)
        assertFalse(actor.active)
    }
}
