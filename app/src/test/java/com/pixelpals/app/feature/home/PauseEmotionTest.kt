package com.pixelpals.app.feature.home

import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.InstinctClock
import com.pixelpals.app.core.motion.PauseAccent
import com.pixelpals.app.core.motion.PauseGesture
import com.pixelpals.app.core.motion.PauseRoutine
import com.pixelpals.app.core.motion.SeededPetRandom
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.database.HomeDecorationEntity
import org.junit.Assert.*
import org.junit.Test

class PauseEmotionTest {
    private val pets = listOf(PetType.YUKI, PetType.MENTA, PetType.TELA)
    private fun clock(pet: PetType) = requireNotNull(InstinctClock.create(pet, SeededPetRandom(19)))

    @Test fun distinctPosesForEveryAgeUseOnlyPlantedFrames() {
        for (pet in pets) {
            val paths = mutableSetOf<List<Int>>()
            for (stage in PetStage.entries) for (emotion in CompanionEmotion.entries) {
                val accent = EmotionalEffect(emotion, .8f).pauseAccent()
                val action = PauseGesture(pet, stage, true, accent)
                val frames = mutableListOf<Int>()
                while (action.responding) {
                    val frame = action.frame
                    assertTrue(frame in 0..3 || pet == PetType.TELA && frame == 33 ||
                        pet == PetType.YUKI && frame in 8..11)
                    if (frames.lastOrNull() != frame) frames.add(frame)
                    action.advance(.016f)
                }
                assertEquals(emotion == CompanionEmotion.EXCITED, action.plays)
                assertTrue("$pet $stage $emotion $frames", paths.add(frames))
            }
        }
    }

    @Test fun aClaimRequiresAnUnblockedStopAndWeakPlayBecomesCalm() {
        for (pet in pets) for (stage in PetStage.entries) for (strength in listOf(.39f, .4f)) {
            for (energy in listOf(45, 59, 60, 85)) {
                var claims = 0
                val routine = PauseRoutine(pet, stage, clock(pet)) {
                    claims++
                    EmotionalEffect(CompanionEmotion.EXCITED, strength).pauseAccent()
                }
                repeat(160) { routine.advance(.1f, false, true, 85) }
                repeat(160) { routine.advance(.1f, true, true, 44) }
                repeat(160) { routine.advance(.1f, true, false, energy) }
                assertEquals(0, claims)
                assertTrue(routine.advance(.1f, true, true, energy))
                val gesture = requireNotNull(routine.gesture)
                assertEquals(strength >= .4f, gesture.plays)
                assertEquals(energy < 60 || strength < .4f, gesture.gentle)
                repeat(60) { routine.advance(.1f, true, true, energy) }
                assertEquals(1, claims)
                assertNull(routine.gesture)
            }
        }
    }

    @Test fun cancellingAnInspectionForBedtimePreservesWebRest() {
        val motion = CompanionMotion()
        val actor = HomeInstinct(PetType.TELA, PetStage.ADULT, motion, clock(PetType.TELA))
        val plant = HomeDecorationEntity("tela", "fern", 0, 2)
        actor.inspect(plant, listOf(plant))
        assertTrue(motion.advanceScheduledRest(true, .032f))
        assertFalse(actor.advanceOnWeb(.032f, false, TelaHomeWeb(), listOf(plant), 80))
        assertNull(actor.webDestination)
        assertEquals(CompanionActivity.REST, motion.activity)
    }

    @Test fun onlyArrivalCreatesCuriosityAndNoAutomaticGestureRewritesIt() {
        for (pet in pets) for (stage in PetStage.entries) {
            val motion = CompanionMotion().apply { finishExcursion(false) }
            var discoveries = 0
            val actor = HomeInstinct(pet, stage, motion, clock(pet), onReached = { discoveries++ })
            val web = TelaHomeWeb()
            val target = HomeDecorationEntity(pet.name.lowercase(), "fern", 0, 2)
            val items = listOf(target)
            fun tick(objects: List<HomeDecorationEntity>) {
                if (pet == PetType.TELA) {
                    val stopped = actor.advanceOnWeb(.032f, true, web, objects, 85)
                    assertFalse(web.advance(.032f, resting = stopped, inspectNode = actor.webDestination))
                } else actor.advance(.032f, true, objects, 1f)
            }
            actor.inspect(target, items)
            tick(emptyList())
            assertFalse(actor.active)
            assertEquals(0, discoveries)
            actor.inspect(target, items)
            for (i in 1..1600) {
                tick(items)
                if (actor.gesture != null) break
            }
            assertEquals("$pet $stage", PauseAccent.Kind.INSPECT, actor.gesture?.accent?.kind)
            assertEquals(1, discoveries)
            repeat(2400) { tick(items) }
            assertEquals(1, discoveries)
        }
    }
}
