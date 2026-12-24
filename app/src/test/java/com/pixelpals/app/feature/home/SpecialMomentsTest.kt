package com.pixelpals.app.feature.home

import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.SpecialKind
import com.pixelpals.app.core.stage.PetStage
import org.junit.Assert.*
import org.junit.Test

class SpecialMomentsTest {
    private val known = MomentHistory(1000, 960, null, null, setOf(991, 996))
    private val base = LearnedPersonality.initial

    @Test fun daysTogetherWinOverOldGamesAndCannotRepeatOnTheSameDate() {
        for (days in listOf(7L, 30L, 90L, 180L, 365L, 730L)) {
            val history = known.copy(adoption = 1000L - days)
            assertEquals(SpecialMoment(SpecialKind.ANNIVERSARY, days.toInt()), history.choose(15, base, 80))
            assertNull(history.copy(previous = 1000).choose(15, base, 80))
        }
        assertNull(known.copy(adoption = 1001).choose(50, base, 80))
        assertNull(known.copy(previous = 1002).choose(50, base, 80))
    }

    @Test fun anOldGameNeedsTwoDifferentDatesAndCannotBeRequestedAgainWithoutNewPlay() {
        assertEquals(SpecialMoment(SpecialKind.REDISCOVER, gameDay = 996), known.choose(10, base, 50))
        assertNull(known.choose(10, base, 49))
        for (days in listOf(setOf(996L), setOf(990L, 999L), setOf(980L, 985L), setOf(970L, 996L),
            setOf(1001L, 996L))) assertNull(known.copy(playDays = days).choose(10, base, 70))
        assertNull(known.copy(lastGameOffered = 996).choose(10, base, 70))
        assertEquals(SpecialKind.REDISCOVER, known.copy(lastGameOffered = 990).choose(10, base, 70)?.kind)
    }

    @Test fun affectionUsesTheBondAndTemperamentWithoutARequiredStreak() {
        val history = known.copy(playDays = emptySet())
        assertNull(history.choose(0, base, 80))
        assertEquals(SpecialKind.AFFECTION, history.choose(12, base, 80)?.kind)
        val affectionate = LearnedPersonality(Temperament.AFFECTIONATE, 4, 0f, 1f, 0f)
        val calm = LearnedPersonality(Temperament.CALM, 5, 0f, 0f, 1f)
        assertNull(history.copy(previous = 999).choose(90, affectionate, 75))
        assertNotNull(history.copy(previous = 998).choose(10, affectionate, 75))
        assertNull(history.copy(previous = 997).choose(90, calm, 75))
        assertNotNull(history.copy(previous = 996).choose(90, calm, 75))
    }

    @Test fun surpriseDoesNotCountAsAnIgnoredInvitation() {
        val memory = InvitationMemory()
        assertTrue(memory.reserveGesture(PetType.CORGI, 0L))
        assertFalse(memory.reserveGesture(PetType.CORGI, 1L))
        assertTrue(memory.reserveGesture(PetType.LUMI, 1L))
        assertNull(memory.offer(PetType.CORGI, 80, 145_000, Invitation.GAME))
        assertEquals(Invitation.GAME, memory.offer(PetType.CORGI, 80, 150_000, Invitation.GAME))
        assertNotNull(memory.offer(PetType.CORGI, 80, 300_000, Invitation.GAME))
    }

    @Test fun speciesGesturesExpireAndCanBeInterruptedAtBothGrowthStages() {
        for ((pet, pose) in mapOf(PetType.CORGI to ContextPose.WAG, PetType.GINGER to ContextPose.BLINK,
            PetType.LUMI to ContextPose.GREET)) for (stage in PetStage.entries) {
            val actor = requireNotNull(ContextReactions.create(pet, stage))
            assertEquals(pose, actor.celebrate(SpecialMoment(SpecialKind.AFFECTION)))
            assertEquals(ContextCue.SPECIAL, actor.active)
            assertFalse(actor.canRespond)
            repeat(26) { actor.advance(.1f, 0L, 12, false, 75, 35, base) }
            assertNull(actor.active)
            actor.celebrate(SpecialMoment(SpecialKind.ANNIVERSARY, 7))
            actor.interrupt()
            assertTrue(actor.canRespond)
            assertFalse(actor.isWagging)
        }
    }
}
