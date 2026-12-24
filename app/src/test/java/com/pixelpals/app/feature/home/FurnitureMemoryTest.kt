package com.pixelpals.app.feature.home

import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.status.CareAction
import com.pixelpals.app.status.PetMood
import com.pixelpals.app.status.PetStatusSnapshot
import org.junit.Assert.*
import org.junit.Test

class FurnitureMemoryTest {
    private val warm: CompanionEmotion = CompanionEmotion.CLOSE
    private val joy: CompanionEmotion = CompanionEmotion.EXCITED

    @Test fun daysVoteOnceAndTheLatestDateBreaksTies(): Unit {
        val today = FurnitureHistory(setOf("bad", "15:UNKNOWN", "24:SERENE"), 18)
        repeat(5) { today.record(PetStage.BABY, warm) }
        val saved = today.record(PetStage.BABY, joy)
        assertEquals(FurnitureMemory(1, warm), today.snapshot())
        val tomorrow = FurnitureHistory(saved, 19)
        tomorrow.record(PetStage.BABY, joy)
        assertEquals(FurnitureMemory(2, joy), tomorrow.snapshot())
        assertFalse(tomorrow.snapshot().favorite)
    }

    @Test fun adultCanDevelopANewPreferenceWithoutLosingItsFirstMemory(): Unit {
        var data = emptySet<String>()
        for (day in 1L..3L) data = FurnitureHistory(data, day).record(PetStage.BABY, joy)
        val baby = FurnitureHistory(data, 3).snapshot()
        assertTrue(baby.favorite)
        assertFalse(baby.recallsChildhood(PetStage.BABY))
        for (day in 4L..7L) data = FurnitureHistory(data, day).record(PetStage.ADULT, warm)
        val adult = FurnitureHistory(data, 7).snapshot()
        assertEquals(FurnitureMemory(7, warm, joy), adult)
        assertTrue(adult.recallsChildhood(PetStage.ADULT))
        assertTrue(baby.tempo > adult.tempo)
        assertEquals(FurnitureMemory(0, joy, joy), FurnitureHistory(data, 21).snapshot())
    }

    @Test fun onlyBabyDatesCreateChildhoodAndStorageIsBounded(): Unit {
        var data = emptySet<String>()
        for (day in 1L..100L) data = FurnitureHistory(data, day).record(PetStage.ADULT, warm)
        assertEquals(14, data.size)
        data = FurnitureHistory(data, 101).record(PetStage.BABY, joy)
        assertNull(FurnitureHistory(data, 101).snapshot().childhood)
        assertEquals(FurnitureMemory(), FurnitureHistory(data, 115).snapshot())
    }

    @Test fun currentFeelingWinsOverTimeAndMood(): Unit {
        assertEquals(joy, FurnitureMemory.associate(PetMood.HAPPY, joy, true))
        assertEquals(CompanionEmotion.SERENE, FurnitureMemory.associate(PetMood.EXCITED, null, true))
        assertEquals(warm, FurnitureMemory.associate(PetMood.HAPPY, null, false))
    }

    @Test fun memoryAffectsNeutralDecisionsButRespectsRestAndRecentEmotion(): Unit {
        val base = SignatureContext(LearnedPersonality.initial, null, null, false, 14)
        val playful = base.copy(memory = FurnitureMemory(3, joy))
        for (pet in PetType.entries) for (stage in PetStage.entries) {
            val status = PetStatusSnapshot(pet.name.lowercase(), 91, 75, 74, 80, 35,
                PetMood.HAPPY, 1, 10, CareAction.PLAY, 1)
            fun decide(context: SignatureContext): SignatureRhythm? {
                val choice = SignatureInitiative(pet, stage)
                repeat(1300) { choice.elapse(.1f) }
                assertNull(choice.consider(status.copy(mood = PetMood.HUNGRY), 75, context))
                return choice.consider(status, 75, context)
            }
            assertEquals(SignatureRhythm.CURIOUS, decide(base))
            assertEquals(SignatureRhythm.LIVELY, decide(playful))
            assertEquals(SignatureRhythm.GENTLE, decide(playful.copy(hour = 22)))
            assertEquals(SignatureRhythm.GENTLE, decide(playful.copy(feeling = EmotionalEffect(CompanionEmotion.SERENE, .9f))))
        }
    }
}
