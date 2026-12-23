package com.pixelpals.app.feature.home

import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.SeededPetRandom
import com.pixelpals.app.core.stage.ChildhoodActivity
import com.pixelpals.app.core.stage.GrowthRules
import com.pixelpals.app.core.stage.PetStage
import org.junit.Assert.*
import org.junit.Test

class EmotionalGrowthTest {
    private val day = GrowthRules.MILLIS_PER_DAY
    private val pets = listOf(PetType.CORGI, PetType.GINGER, PetType.LUMI)
    private fun baby(days: Int) = requireNotNull(EmotionalGrowth.derive(PetStage.BABY, day, 0L,
        null, (1L + days) * day, days))
    private fun adult(days: Int) = requireNotNull(EmotionalGrowth.derive(PetStage.ADULT, day, 8 * day,
        ChildhoodActivity.PLAY, (8L + days) * day, 7))

    @Test fun changesGraduallyAndStaysBoundedWhenEvolutionIsPostponed() {
        val stages = listOf(baby(0), baby(3), baby(7), adult(0), adult(3), adult(7))
        for ((early, later) in stages.zipWithNext()) {
            assertTrue(later.independence > early.independence)
            assertTrue(later.outingSpacing < early.outingSpacing)
            assertTrue(later.invitationSpacing > early.invitationSpacing)
        }
        assertEquals(baby(7), baby(90))
        assertEquals(adult(7), adult(60))
        assertNull(EmotionalGrowth.derive(PetStage.ADULT, 0, 0, null, day, 4))
        assertNull(EmotionalGrowth.derive(PetStage.ADULT, day, 3 * day, null, 2 * day, 5))
        assertTrue(adult(0).canReminisce(8 * day))
        assertFalse(adult(1).canReminisce(9 * day))
        assertFalse(baby(7).canReminisce(8 * day))
    }

    private fun trip(pet: PetType, profile: EmotionalGrowth, energy: Int, action: CareSceneAction): List<RoutineStep> {
        val daily = DailyRoutine(pet, profile.stage, SeededPetRandom(4))
        daily.growth = { profile }
        daily.sharedHabit = { SharedHabit(action, 16, 5, 25) }
        repeat(150) { daily.advance(.1f, true, energy, LearnedPersonality.initial) }
        return List(3) { requireNotNull(daily.next(.5f, .22f)) }
    }

    @Test fun sameRitualChangesTheOpeningGestureAndNeverOverridesTiredness() {
        for (pet in pets) {
            assertEquals(listOf(RoutineStep.CONNECT, RoutineStep.PLAY, RoutineStep.SETTLE),
                trip(pet, baby(1), 75, CareSceneAction.PLAY))
            assertEquals(listOf(RoutineStep.INSPECT, RoutineStep.PLAY, RoutineStep.SETTLE),
                trip(pet, adult(2), 75, CareSceneAction.PLAY))
            for (stage in listOf(baby(1), adult(0), adult(7))) {
                assertFalse(RoutineStep.PLAY in trip(pet, stage, 49, CareSceneAction.PLAY))
                assertFalse(RoutineStep.PLAY in trip(pet, stage, 80, CareSceneAction.REST))
                assertEquals(RoutineStep.CONNECT, trip(pet, stage, 80, CareSceneAction.PET)[1])
            }
        }
    }

    @Test fun grownPetsExploreMoreAndLeaveMoreTimeBetweenInvitations() {
        for (pet in pets) {
            fun explorations(profile: EmotionalGrowth): Int {
                val daily = DailyRoutine(pet, profile.stage, SeededPetRandom(17), { 15 })
                daily.growth = { profile }
                return (1..150).count {
                    repeat(750) { daily.advance(.1f, true, 80, LearnedPersonality.initial) }
                    val steps = List(3) { daily.next(.5f, null) }
                    steps == listOf(RoutineStep.WALK, RoutineStep.INSPECT, RoutineStep.CONNECT)
                }
            }
            assertTrue(explorations(adult(7)) > explorations(baby(0)))
            val invites = InvitationMemory()
            assertNotNull(invites.offer(pet, 35, 0, Invitation.GAME, growth = adult(7)))
            assertNull(invites.offer(pet, 35, 180_000, Invitation.GAME, growth = adult(7)))
            assertNotNull(invites.offer(pet, 35, 250_000, Invitation.GAME, growth = adult(7)))
        }
    }

    @Test fun aSecondCaressGetsALongerResponseAsTheyGrow() {
        for (pet in pets) {
            val durations = listOf(baby(0), baby(6), adult(0), adult(7)).map { profile ->
                val actor = requireNotNull(ContextReactions.create(pet, profile.stage))
                actor.growth = { profile }
                actor.stroke(100L, false)
                actor.stroke(600L, false)
                actor.advance(.1f, 601L, 10, true, 80, 35, LearnedPersonality.initial)
                assertTrue(actor.isCuddling)
                actor.affectionDuration
            }
            assertTrue(durations.zipWithNext().all { (first, second) -> first < second })
            assertTrue(durations.last() + .56f < ContextReactions.ACCENT)
        }
    }
}
