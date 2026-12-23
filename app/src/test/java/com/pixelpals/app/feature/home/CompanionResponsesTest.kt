package com.pixelpals.app.feature.home

import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.care.scene.CareSceneOrigin
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.BondMoment
import com.pixelpals.app.core.stage.PetStage
import org.junit.Assert.*
import org.junit.Test

class CompanionResponsesTest {
    private val room = CareSceneOrigin.ROOM
    private val desktop = CareSceneOrigin.OVERLAY
    private val encounter = SharedFeeling(CareSceneAction.PLAY, room, true, 1000L)

    @Test fun answeredRequestGetsOneThankYouAndOneQuieterHandoff() {
        for (origin in CareSceneOrigin.entries) {
            val other = if (origin == room) desktop else room
            val start = encounter.copy(origin = origin)
            assertEquals(ContextCue.GRATITUDE, start.cue(origin, 1001L))
            val shown = start.copy(seen = start.markSeen(origin))
            assertNull(shown.cue(origin, 2000L))
            assertEquals(ContextCue.REMEMBER, shown.cue(other, 50_000L))
            val done = shown.copy(seen = shown.markSeen(other))
            assertNull(done.cue(origin, 80_000L))
            assertNull(done.cue(other, 80_000L))
        }
    }

    @Test fun unansweredCareOnlyTravelsAndLateHandoffsNeverRestartThanks() {
        val ordinary = encounter.copy(answered = false)
        assertNull(ordinary.cue(room, 2000L))
        assertEquals(ContextCue.REMEMBER, ordinary.cue(desktop, 2000L))
        assertEquals(ContextCue.GRATITUDE, encounter.cue(desktop, 2000L))
        val moved = encounter.copy(seen = encounter.markSeen(desktop))
        assertEquals(ContextCue.REMEMBER, moved.cue(room, 2500L))
        assertEquals(ContextCue.REMEMBER, encounter.cue(desktop, 46_000L))
        assertNull(encounter.cue(desktop, 999L))
        assertNull(encounter.cue(room, 181_000L))
    }

    @Test fun paceReturnsToBaselineAndNeverAmplifiesWithElapsedTime() {
        val calm = encounter.copy(action = CareSceneAction.PET)
        assertTrue(calm.tempo(1000L) < calm.tempo(91_000L))
        assertTrue(encounter.tempo(1000L) > encounter.tempo(91_000L))
        assertEquals(1f, calm.tempo(181_000L), 0f)
        assertEquals(1f, encounter.tempo(900L), 0f)
    }

    @Test fun socialPreferenceRequiresRepeatedEvidenceAndCanChange() {
        var score = ResponsePreference.update(0, CareSceneAction.PLAY)
        assertNull(ResponsePreference.preferred(score))
        repeat(30) { score = ResponsePreference.update(score, CareSceneAction.PLAY) }
        assertEquals(BondMoment.PLAY, ResponsePreference.preferred(score))
        assertEquals(score, ResponsePreference.update(score, CareSceneAction.FEED))
        repeat(5) { score = ResponsePreference.update(score, CareSceneAction.PET) }
        assertEquals(BondMoment.PET, ResponsePreference.preferred(score))
    }

    @Test fun responsesHaveSpeciesPosesAndYieldToInterruption() {
        for (stage in PetStage.entries) {
            for ((i, pet) in listOf(PetType.CORGI, PetType.GINGER, PetType.LUMI).withIndex()) {
                val actor = requireNotNull(ContextReactions.create(pet, stage))
                assertEquals(listOf(ContextPose.WAG, ContextPose.GROOM, ContextPose.GREET)[i],
                    actor.respond(ContextCue.GRATITUDE, CareSceneAction.FEED))
                assertFalse(actor.canRespond)
                actor.interrupt()
                assertNull(actor.response)
                assertFalse(actor.isWagging)
                assertTrue(actor.canRespond)
                actor.advance(.05f, 0, 23, false, 90, 50, LearnedPersonality.initial)
                assertEquals(listOf(ContextPose.REST, ContextPose.BLINK, ContextPose.GLOW)[i],
                    actor.respond(ContextCue.REMEMBER, CareSceneAction.PLAY))
                repeat(26) { actor.advance(.1f, 0, 23, false, 90, 50, LearnedPersonality.initial) }
                assertNull(actor.active)
                assertNull(actor.response)
            }
        }
    }
}
