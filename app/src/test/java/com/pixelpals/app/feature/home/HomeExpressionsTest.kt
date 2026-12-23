package com.pixelpals.app.feature.home

import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.BondMoment
import com.pixelpals.app.core.motion.CorgiExpression
import com.pixelpals.app.core.motion.CompanionAbsence
import com.pixelpals.app.core.motion.CorgiTemperament
import com.pixelpals.app.core.motion.SeededPetRandom
import com.pixelpals.app.core.stage.PetStage
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class HomeExpressionsTest {
    @Test fun tiredLumiSkipsAmbientStarsButCanStillAnswerTheUser() {
        val motion = CompanionMotion()
        val gestures = expressions(PetType.LUMI)
        repeat(180) { assertFalse(gestures.advance(.1f, motion, 55, energy = 42)) }
        gestures.request(BondMoment.PET)
        assertTrue(gestures.advance(.1f, motion, 55, energy = 42))
        assertEquals("front_social", gestures.clip)
        repeat(180) { gestures.advance(.1f, motion, 55, energy = 75) }
        repeat(150) {
            gestures.advance(.1f, motion, 55, energy = 75)
            if (gestures.clip == "magic") return
        }
        fail("Ambient magic should resume after recovery")
    }

    @Test fun routineCanFinishAndRespondEvenWhenAmbientGesturesAreDeferred() {
        for (pet in listOf(PetType.CORGI, PetType.GINGER, PetType.LUMI)) {
            val motion = CompanionMotion(gingerPostures = pet == PetType.GINGER)
            val gestures = expressions(pet)
            repeat(60) { assertFalse(gestures.advance(.1f, motion, 35, allowAmbient = false)) }
            gestures.requestInspection()
            assertTrue(gestures.advance(.1f, motion, 35, allowAmbient = false))
            repeat(15) { gestures.advance(.1f, motion, 35, allowAmbient = false) }
            assertNull(gestures.clip)
            gestures.request(BondMoment.PET)
            assertTrue(gestures.advance(.1f, motion, 35, allowAmbient = false))
            repeat(160) { gestures.advance(.1f, motion, 35, allowAmbient = false) }
            assertNull(gestures.clip)
            assertTrue(gestures.advance(.1f, motion, 35))
        }
    }

    @Test fun gingerVariesIdleGesturesAndYawnsSoonerWhenTired() {
        fun cycle(stage: PetStage, energy: Int, missing: String? = null): List<String> {
            val motion = CompanionMotion(gingerPostures = true)
            motion.context = CompanionIntentContext(energy = energy)
            val gestures = HomeExpressions(PetType.GINGER, stage, SeededPetRandom(19)) {
                if (it == missing) 0f else 1f
            }
            val clips = mutableListOf<String>()
            repeat(1_000) {
                if (gestures.advance(.1f, motion, 0) && gestures.seconds == 0f) {
                    clips.add(requireNotNull(gestures.clip))
                }
            }
            return clips
        }
        for (stage in PetStage.entries) {
            assertEquals(listOf("curious", "tail", "groom", "ear", "yawn", "blink"), cycle(stage, 75).take(6))
            assertEquals(listOf("curious", "yawn"), cycle(stage, 40).take(2))
            assertFalse("yawn" in cycle(stage, 40, "yawn"))
        }
    }

    @Test fun gingerGesturesYieldWhenBedtimeStarts() {
        for (energy in listOf(40, 75)) {
            val motion = CompanionMotion(gingerPostures = true)
            motion.context = CompanionIntentContext(energy = energy)
            val gestures = expressions(PetType.GINGER)
            val expected: String = if (energy == 40) "yawn" else "tail"
            for (step in 1..200) {
                gestures.advance(.1f, motion, 0)
                if (gestures.clip == expected) break
            }
            assertEquals(expected, gestures.clip)
            motion.advanceScheduledRest(true, .1f)
            assertFalse(gestures.advance(.1f, motion, 0))
            assertNull(gestures.clip)
        }
    }

    @Test fun onlyLongAbsencesTriggerASingleGreeting(): Unit {
        val absence = CompanionAbsence()
        assertFalse(absence.consumeReturn(80_000))
        absence.hide(100_000)
        assertFalse(absence.consumeReturn(159_999))
        absence.hide(200_000)
        absence.hide(210_000)
        assertTrue(absence.consumeReturn(260_000))
        assertFalse(absence.consumeReturn(350_000))
        absence.hide(360_000)
        absence.clear()
        assertFalse(absence.consumeReturn(430_000))
    }

    private fun expressions(pet: PetType): HomeExpressions =
        HomeExpressions(pet, PetStage.ADULT, SeededPetRandom(19)) { 1f }

    @Test fun fiveMinutesOfCorgiChoicesVaryWithoutMovingDuringGestures(): Unit {
        for (stage in PetStage.entries) {
            val motion = CompanionMotion(CompanionIntentSelector(Random(37)))
            motion.context = CompanionIntentContext(hasBed = false, hasToy = false, shortOutings = stage == PetStage.BABY)
            val expressions = HomeExpressions(PetType.CORGI, stage, SeededPetRandom(92)) {
                CorgiExpression.valueOf(it).durationSeconds
            }
            val gestures = mutableListOf<String>()
            val activities = mutableSetOf<CompanionActivity>()
            repeat(3_000) {
                activities += motion.activity
                if (expressions.advance(.1f, motion, 32)) {
                    assertTrue(motion.activity == CompanionActivity.OBSERVE || motion.activity == CompanionActivity.GREET)
                    assertEquals(0f, motion.speed, 0f)
                    if (expressions.seconds == 0f) gestures += requireNotNull(expressions.clip)
                } else motion.advance(.1f, 500f, 500f, 1f, 32)
            }
            assertTrue(activities.containsAll(listOf(CompanionActivity.REST, CompanionActivity.WAKE, CompanionActivity.EXPLORE)))
            assertEquals(CorgiExpression.entries.map { it.name }.toSet(), gestures.toSet())
            assertTrue(gestures.zipWithNext().none { it.first == it.second })
        }
    }

    @Test fun stageAndBondInfluenceOutingsAndInvitations(): Unit {
        fun invitations(stage: PetStage, bond: Int): Int {
            val dog = CorgiTemperament(stage, SeededPetRandom(41))
            return (1..1000).count { dog.nextExpression(bond) == CorgiExpression.INVITE }
        }
        val puppy = CorgiTemperament(PetStage.BABY, SeededPetRandom(41))
        val adult = CorgiTemperament(PetStage.ADULT, SeededPetRandom(41))
        repeat(50) { assertTrue(puppy.nextWalkSeconds() < adult.nextWalkSeconds()) }
        assertTrue(invitations(PetStage.BABY, 20) > invitations(PetStage.ADULT, 20))
        assertTrue(invitations(PetStage.ADULT, 100) > invitations(PetStage.ADULT, 0))
    }

    @Test fun reactionsWaitForPlantedFeetAndExpireOnLongWalks(): Unit {
        val motion = CompanionMotion()
        motion.beginIntent(CompanionIntent.EXPLORE)
        val gestures = expressions(PetType.CORGI)
        gestures.request(BondMoment.RETURN)
        repeat(5) { assertFalse(gestures.advance(.1f, motion, 0)) }
        motion.beginIntent(CompanionIntent.OBSERVE)
        assertTrue(gestures.advance(.1f, motion, 0))
        assertEquals("INVITE", gestures.clip)
        gestures.cancel()
        assertNull(gestures.clip)
        motion.beginIntent(CompanionIntent.PLAY)
        gestures.request(BondMoment.CARE)
        repeat(61) { assertFalse(gestures.advance(.1f, motion, 0)) }
        motion.beginIntent(CompanionIntent.OBSERVE)
        assertFalse(gestures.advance(.1f, motion, 0))
    }

    @Test fun speciesReactAfterCareAndYieldImmediatelyToSleep(): Unit {
        for ((pet, clip) in mapOf(PetType.CORGI to "BLINK", PetType.GINGER to "groom", PetType.LUMI to "front_social")) {
            val motion = CompanionMotion()
            val gestures = expressions(pet)
            gestures.request(BondMoment.CARE)
            assertTrue(gestures.advance(.1f, motion, 10))
            assertEquals(clip, gestures.clip)
            motion.advanceScheduledRest(true, .1f)
            assertFalse(gestures.advance(.1f, motion, 10))
            assertNull(gestures.clip)
            motion.advanceScheduledRest(false, .1f)
            assertFalse(gestures.advance(.1f, motion, 10))
        }
    }

    @Test fun missingArtworkNeverHoldsTheScene(): Unit {
        val gestures = HomeExpressions(PetType.CORGI, PetStage.ADULT, SeededPetRandom(77)) { 0f }
        gestures.request(BondMoment.RETURN)
        assertFalse(gestures.advance(.1f, CompanionMotion(), 0))
        assertNull(gestures.clip)
    }

    @Test fun everyGestureStartsAndEndsStandingAtDifferentFrameRates(): Unit {
        for (gesture in CorgiExpression.entries) for (fps in listOf(30, 60, 120)) {
            val frames = (0..(gesture.durationSeconds * fps).toInt()).map { gesture.frameAt(it.toFloat() / fps) }
            assertEquals(0, frames.first())
            assertEquals(0, frames.last())
            assertEquals(gesture.frames.toSet(), frames.toSet())
        }
    }
}
