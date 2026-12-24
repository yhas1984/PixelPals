package com.pixelpals.app.feature.home

import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.status.CareAction
import com.pixelpals.app.status.PetMood
import com.pixelpals.app.status.PetStatusSnapshot
import org.junit.Assert.*
import org.junit.Test

class SignatureInitiativeTest {
    private val neutral = SignatureContext(LearnedPersonality.initial, null, null, false, 14)
    private val playful = LearnedPersonality(Temperament.PLAYFUL, 7, 1f, 0f, 0f)
    private val calm = LearnedPersonality(Temperament.CALM, 7, 0f, 0f, 1f)

    private fun status(pet: PetType) = PetStatusSnapshot(pet.name.lowercase(), 91, 75, 74, 80, 35,
        PetMood.HAPPY, 1, 10, CareAction.PLAY, 1)

    private fun choose(pet: PetType, context: SignatureContext, stage: PetStage = PetStage.ADULT,
                       energy: Int = 75): Pair<Int, SignatureRhythm> {
        val choice = SignatureInitiative(pet, stage)
        val snapshot = status(pet).copy(energy = energy)
        for (tick in 1..1500) {
            choice.elapse(.1f)
            if (choice.ready) choice.consider(snapshot, energy, context)?.let { return tick to it }
        }
        error("No decision for $pet $stage $context")
    }

    @Test fun stageAndLocalTimeAffectEveryCompanion() {
        for (pet in PetType.entries) {
            val baby = choose(pet, neutral, PetStage.BABY)
            val adult = choose(pet, neutral)
            assertTrue(baby.first < adult.first)
            assertEquals(SignatureRhythm.CURIOUS, adult.second)
            assertEquals(SignatureRhythm.GENTLE, choose(pet, neutral.copy(hour = 21)).second)
            assertEquals(SignatureRhythm.LIVELY, choose(pet, neutral.copy(personality = playful)).second)
            assertEquals(SignatureRhythm.GENTLE, choose(pet, neutral.copy(personality = calm)).second)
            assertTrue(choose(pet, neutral.copy(familiar = true)).first < adult.first)
        }
    }

    @Test fun aFeelingOrSharedHabitChangesTheChoiceWithoutChangingCare() {
        val excited = neutral.copy(feeling = EmotionalEffect(CompanionEmotion.EXCITED, .9f))
        val curious = neutral.copy(feeling = EmotionalEffect(CompanionEmotion.CURIOUS, .9f))
        val serene = neutral.copy(feeling = EmotionalEffect(CompanionEmotion.SERENE, .9f))
        assertTrue(choose(PetType.GINGER, excited).first < choose(PetType.GINGER, serene).first)
        assertTrue(choose(PetType.MENTA, serene).first < choose(PetType.MENTA, excited).first)
        assertTrue(choose(PetType.TARO, curious).first < choose(PetType.TARO, neutral).first)
        assertTrue(choose(PetType.CORGI, neutral.copy(habit = CareSceneAction.PLAY)).first <
            choose(PetType.CORGI, neutral.copy(habit = CareSceneAction.REST)).first)
    }

    @Test fun careAndEnergyOverrideAnEstablishedHabit() {
        for (pet in PetType.entries) for (stage in PetStage.entries) {
            val choice = SignatureInitiative(pet, stage)
            val s = status(pet)
            assertFalse(choice.eligible(null, 99))
            assertFalse(choice.eligible(s.copy(petId = "other"), 99))
            assertFalse(choice.eligible(s.copy(mood = PetMood.SLEEPY), 99))
            assertFalse(choice.eligible(s.copy(dominantSuggestion = CareAction.MEDICINE), 99))
            assertFalse(choice.eligible(s.copy(hygiene = 15), 99))
            assertFalse(choice.eligible(s.copy(energy = 40), 99))
            assertFalse(choice.eligible(s, 40))
            assertTrue(choice.eligible(s, 75))
        }
        assertFalse(SignatureInitiative(PetType.GINGER, PetStage.BABY).eligible(status(PetType.GINGER), 62))
        assertTrue(SignatureInitiative(PetType.GINGER, PetStage.ADULT).eligible(status(PetType.GINGER), 62))
        assertTrue(SignatureInitiative(PetType.MENTA, PetStage.BABY).eligible(status(PetType.MENTA), 52))
    }

    @Test fun timeAloneCannotBypassCooldownOrQueueAnImmediateRepeat() {
        val s = status(PetType.YUKI)
        val choice = SignatureInitiative(PetType.YUKI, PetStage.BABY)
        choice.elapse(300f)
        assertFalse(choice.ready)
        repeat(1000) { choice.elapse(.1f) }
        assertNull(choice.consider(s, 75, null))
        assertFalse(choice.ready)
        repeat(42) { choice.elapse(.1f) }
        assertNotNull(choice.consider(s, 75, neutral))
        choice.defer()
        assertFalse(choice.ready)
        assertNull(choice.consider(s, 75, neutral))
    }
}
