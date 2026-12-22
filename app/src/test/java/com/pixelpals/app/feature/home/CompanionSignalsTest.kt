package com.pixelpals.app.feature.home

import com.pixelpals.app.core.care.PetCondition
import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.status.CareAction
import com.pixelpals.app.status.PetMood
import com.pixelpals.app.status.PetStatusSnapshot
import org.junit.Assert.*
import org.junit.Test

class CompanionSignalsTest {
    private val hungry = PetStatusSnapshot("corgi", 90, 75, 23, 80, 35, PetMood.HUNGRY, 1, 10, CareAction.FEED, 1)
    private var now = 0L
    private fun actor(pet: PetType = PetType.CORGI, stage: PetStage = PetStage.ADULT,
                      history: SignalHistory = SignalHistory()) = CompanionSignals(pet, stage, history) { now }

    @Test fun onlyMatchingAwakePetsCanSignalTheirActualRecommendation() {
        val subject = actor()
        assertNull(subject.need(null))
        assertNull(subject.need(hungry.copy(petId = "ginger")))
        assertNull(subject.need(hungry.copy(energy = 25)))
        assertNull(actor(PetType.TARO).need(hungry.copy(petId = "taro")))
        for (condition in listOf(PetCondition.SICK, PetCondition.RECOVERING, PetCondition.HIBERNATING))
            assertNull(subject.need(hungry.copy(condition = condition)))
        for (action in listOf(CareAction.MEDICINE, CareAction.CHECK_IN, CareAction.PLAY))
            assertNull(subject.need(hungry.copy(dominantSuggestion = action)))
        assertEquals(CareSceneAction.FEED, subject.need(hungry.copy(condition = PetCondition.AT_RISK)))
    }

    @Test fun onlyStableNeedsClaimTheSharedIntervalAndOnlyWhenPlanted() {
        val history = SignalHistory()
        val home = actor(history = history)
        repeat(18) { assertFalse(home.advance(.9f, hungry, true, null)) }
        val dirty = hungry.copy(hunger = 88, hygiene = 22, mood = PetMood.DIRTY, dominantSuggestion = CareAction.CLEAN)
        repeat(18) { assertFalse(home.advance(.1f, dirty, true, null)) }
        repeat(50) { assertFalse(home.advance(.1f, dirty, false, null)) }
        assertTrue(home.advance(.1f, dirty, true, null))
        assertEquals(CareSceneAction.CLEAN, home.currentNeed(dirty))
        val desktop = actor(history = history)
        repeat(150) { assertFalse(desktop.advance(.1f, dirty, true, null)) }
        now = 120_001L
        repeat(32) { desktop.advance(.1f, dirty, true, null) }
        assertEquals(CareSceneAction.CLEAN, desktop.currentNeed(dirty))
    }

    @Test fun tapsCannotAnswerExpiredOrSupersededSignals() {
        val subject = actor()
        repeat(32) { subject.advance(.1f, hungry, true, null) }
        assertEquals(CareSceneAction.FEED, subject.currentNeed(hungry))
        assertNull(subject.currentNeed(hungry.copy(dominantSuggestion = CareAction.CLEAN)))
        assertNull(subject.currentNeed(hungry.copy(energy = 20)))
        now = 4_600L
        assertNull(subject.currentNeed(hungry))
        subject.advance(.01f, hungry, true, null)
        assertNull(subject.action)
    }

    @Test fun existingInvitationsOwnTheirOwnActionsAndTimeOutIndependently() {
        val subject = actor()
        val healthy = hungry.copy(hunger = 85, mood = PetMood.HAPPY, dominantSuggestion = CareAction.CHECK_IN)
        for (offer in Invitation.entries) {
            subject.invite(offer)
            assertFalse(subject.isNeed)
            assertNull(subject.currentNeed(healthy))
            assertEquals(offer.action, subject.action)
            subject.advance(.05f, healthy, true, null)
            assertNull(subject.action)
            subject.invite(offer)
            repeat(30) { subject.advance(.1f, healthy, true, offer) }
            assertNull(subject.action)
        }
    }

    @Test fun posesReturnToNeutralAndStayInsideBothAtlasBanks() {
        val limits = mapOf(PetType.CORGI to 23, PetType.GINGER to 19, PetType.LUMI to 40)
        for ((pet, count) in limits) for (stage in PetStage.entries) {
            val sequences = mutableSetOf<List<Int>>()
            for (action in listOf(CareAction.FEED, CareAction.CLEAN, CareAction.REST)) {
                val status = hungry.copy(petId = pet.name.lowercase(), dominantSuggestion = action)
                val subject = actor(pet, stage)
                assertTrue((1..30).any { subject.advance(.1f, status, true, null) })
                assertEquals(action, subject.action?.careAction)
                val frames = mutableListOf<Int>()
                while (subject.isNeed) {
                    assertTrue(subject.frame in 0 until count)
                    assertTrue(subject.light in .2f..1.55f)
                    frames += subject.frame
                    subject.advance(1f / 60f, status, true, null)
                    assertTrue(frames.size < 300)
                }
                assertEquals(0, frames.first())
                assertEquals(0, frames.last())
                sequences.add(frames)
            }
            assertEquals("$pet $stage", 3, sequences.size)
        }
    }
}
