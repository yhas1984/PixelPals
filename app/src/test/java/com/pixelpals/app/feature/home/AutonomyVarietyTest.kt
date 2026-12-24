package com.pixelpals.app.feature.home

import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.IdleActivities
import com.pixelpals.app.core.motion.IdleActivity
import com.pixelpals.app.core.motion.SeededPetRandom
import com.pixelpals.app.core.stage.PetStage
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class AutonomyVarietyTest {
    private val pets = listOf(PetType.MOKI, PetType.TARO, PetType.PATITO, PetType.BLOOP,
        PetType.ANGEL, PetType.DIABLILLO, PetType.YUKI, PetType.MENTA, PetType.TELA)

    @Test fun freeTimeKeepsTheSignatureAndBreaksShortLoops() {
        for (pet in pets) for (stage in PetStage.entries) {
            val idle = IdleActivities(pet, SeededPetRandom(17))
            val choices = List(200) { idle.choose(stage, 90).also(idle::started) }
            val case = "$pet $stage"
            assertEquals(case, IdleActivity.OUTING, choices.first())
            assertTrue(case, choices.windowed(6).all { it.distinct().size == 4 })
            assertTrue(case, choices.windowed(3).all { it.distinct().size == 3 })
            assertTrue(case, choices.windowed(4).all { IdleActivity.OUTING in it })
        }
    }

    @Test fun lowEnergyPreservesGentleFlightsAndAllowsQuietGroundGestures() {
        for (pet in pets.take(6)) {
            val idle = IdleActivities(pet, SeededPetRandom(91))
            assertTrue(idle.canVary(60))
            if (pet in pets.drop(3)) {
                assertFalse(idle.canVary(59))
            } else {
                assertTrue(idle.canVary(59))
                repeat(24) {
                    assertNotEquals(IdleActivity.OUTING, idle.choose(PetStage.BABY, 42).also(idle::started))
                }
                assertEquals(IdleActivity.OUTING, idle.choose(PetStage.BABY, 60))
            }
        }
    }

    @Test fun babiesSeekMoreContactAndAdultsVentureOutMoreOften() {
        fun sample(stage: PetStage) = pets.flatMap { pet ->
            val idle = IdleActivities(pet, SeededPetRandom(57))
            List(300) { idle.choose(stage, 80).also(idle::started) }
        }
        val babies = sample(PetStage.BABY)
        val adults = sample(PetStage.ADULT)
        assertTrue(babies.count { it == IdleActivity.CONNECT } > adults.count { it == IdleActivity.CONNECT })
        assertTrue(babies.count { it == IdleActivity.OUTING } < adults.count { it == IdleActivity.OUTING })
    }

    @Test fun aLearnedPreferenceChangesTheOddsWithoutErasingTheSpeciesOrRepeating() {
        for (stage in PetStage.entries) for (choice in listOf(IdleActivity.CONNECT, IdleActivity.RELAX, IdleActivity.OUTING)) {
            fun occurrences(preference: IdleActivity?): Int = pets.sumOf { pet ->
                val idle = IdleActivities(pet, SeededPetRandom(19)).apply { learned = preference }
                val sequence = List(400) { idle.choose(stage, 85).also(idle::started) }
                assertTrue(sequence.windowed(3).all { it.distinct().size == 3 })
                assertTrue(sequence.windowed(4).all { IdleActivity.OUTING in it })
                sequence.count { it == choice }
            }
            assertTrue("$stage $choice", occurrences(choice) > occurrences(null))
        }
    }

    @Test fun optionalIntentsVaryButHealthAlwaysWins() {
        val selector = CompanionIntentSelector(Random(45))
        val context = CompanionIntentContext(playPreference = 1f)
        for (energy in listOf(90, 42)) {
            val choices = List(500) { selector.choose(context.copy(energy = energy)) }
            assertTrue(choices.zipWithNext().none { (first, second) -> first == second })
            assertEquals(energy == 90, CompanionIntent.PLAY in choices)
        }
        repeat(5) {
            assertEquals(CompanionIntent.REST, selector.choose(context.copy(isUnwell = true)))
            assertEquals(CompanionIntent.REST, selector.choose(context.copy(energy = 25)))
        }
    }
}
