package com.pixelpals.app.feature.home

import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.InstinctClock
import com.pixelpals.app.core.motion.SeededPetRandom
import com.pixelpals.app.core.stage.PetStage
import org.junit.Assert.*
import org.junit.Test

class InteractionReplyTest {
    @Test fun onlyTheLatestResponseCanUseTheNextSafeStop() {
        val reply = InteractionReply()
        assertTrue(reply.offer(CareSceneAction.PET, 0))
        assertNull(reply.take(100, false))
        assertTrue(reply.offer(CareSceneAction.FEED, 110))
        assertEquals(CompanionEmotion.SERENE, reply.take(120, true)?.emotion)
        assertNull(reply.take(130, true))
        for (quiet in listOf(CareSceneAction.REST, CareSceneAction.MEDICINE)) {
            reply.offer(CareSceneAction.PLAY, 200)
            assertFalse(reply.offer(quiet, 201))
            assertNull(reply.take(210, true))
        }
    }

    @Test fun strokesAreDebouncedAndOldOrInterruptedResponsesAreDiscarded() {
        val reply = InteractionReply()
        assertTrue(reply.offer(CareSceneAction.PET, 100, direct = true))
        assertFalse(reply.offer(CareSceneAction.PET, 200, direct = true))
        assertEquals(CompanionEmotion.CLOSE, reply.take(250, true)?.emotion)
        assertTrue(reply.offer(CareSceneAction.PET, 1300, direct = true))
        assertNull(reply.take(7300, true))
        reply.offer(CareSceneAction.PLAY, 9000)
        assertNull(reply.take(8999, true))
        reply.offer(CareSceneAction.PLAY, 9200)
        reply.clear()
        assertFalse(reply.pending)
    }

    @Test fun directPlayDoesNotTriggerAnotherOutingOrSpendStoredEmotion() {
        for (pet in PetType.entries.filter(InstinctClock::supportsContinuity)) for (stage in PetStage.entries) {
            val motion = CompanionMotion().apply { finishExcursion(false) }
            val clock = requireNotNull(InstinctClock.create(pet, SeededPetRandom(12)))
            val actor = HomeInstinct(pet, stage, motion, clock, claimEmotion = { error("Spent a memory") },
                claimRitual = { error("Booked a ritual") })
            actor.reply.offer(CareSceneAction.PLAY, 0)
            actor.answerIfReady(50, true, true)
            assertTrue("$pet $stage", actor.active)
            assertFalse(actor.expression?.continuesToPlay == true)
            repeat(80) {
                actor.advance(.05f, true, emptyList(), 1f)
                assertFalse(actor.flight != null || actor.hop != null || actor.hunt != null || actor.wheel != null)
            }
            assertFalse(actor.active)
            assertEquals(CompanionActivity.OBSERVE, motion.activity)
            actor.reply.offer(CareSceneAction.PET, 5000)
            actor.answerIfReady(5050, false, true)
            assertFalse(actor.reply.pending)
            assertFalse(actor.active)
        }
    }
}
