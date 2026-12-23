package com.pixelpals.app.core.motion

import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.InstinctChapter.*
import com.pixelpals.app.core.stage.PetStage
import org.junit.Assert.*
import org.junit.Test

class PauseStoryTest {
    private val pets = listOf(PetType.YUKI, PetType.MENTA, PetType.TELA)

    @Test fun allChaptersUseDistinctPlantedSequencesAndReturnToRest() {
        for (pet in pets) {
            val sequences = mutableSetOf<List<Int>>()
            for (stage in PetStage.entries) for (chapter in InstinctChapter.entries) {
                val gesture = PauseGesture(pet, stage, false, chapter = chapter)
                val scene = requireNotNull(gesture.scene)
                assertTrue("$pet $stage $chapter", sequences.add(scene.poses.toList()))
                assertEquals(0, gesture.frame)
                do {
                    val frame = gesture.frame
                    assertTrue(frame in 0..3 || pet == PetType.TELA && frame == 33 ||
                        pet == PetType.YUKI && frame in 8..11)
                    assertTrue(gesture.tilt in -7f..7f)
                } while (gesture.advance(.016f))
                assertEquals(0, gesture.frame)
                assertEquals(0f, gesture.tilt, .001f)
            }
        }
    }

    @Test fun masteryHoldsTheSnowLearnsTheLeafAndAddsWebSpokes() {
        for (baby in listOf(true, false)) {
            val snow = InstinctChapter.entries.map { PauseScene(PetType.YUKI, baby, it) }
            assertEquals(listOf(1, 1, 2, 3), snow.map { it.flakes })
            assertTrue(snow[1].snowHeight(.9f) > 0f)
            assertTrue(snow.last().snowHeight(.9f) < -.3f)
            val menta = InstinctChapter.entries.map { PauseScene(PetType.MENTA, baby, it) }
            assertEquals(0f, menta.first().lean(.12f), .001f)
            assertTrue(menta.last().lean(.12f) > 0f)
            assertEquals(0f, menta.last().lean(.74f), .001f)
            val crown = (if (baby) 41f else 23f) / 256f - .5f
            assertTrue(menta.last().leafY(.5f) < crown)
            assertEquals(crown, menta.last().leafY(.8f) + .04f, .01f)
            val web = InstinctChapter.entries.map { PauseScene(PetType.TELA, baby, it).strands }
            assertEquals(listOf(1, 2, 3, if (baby) 4 else 5), web)
        }
    }

    private class Chapters : PauseChapters {
        var attempts = 0
        var committed = 0
        var cancelled = 0
        override fun begin(afterPlay: Boolean, energy: Int): InstinctChapter {
            attempts++
            return if (afterPlay) SHARED_PRACTICE else PRACTICE
        }
        override fun finishPause(): PauseAccent {
            committed++
            return PauseAccent(PauseAccent.Kind.NESTLE, .85f)
        }
        override fun cancel() { cancelled++ }
    }

    @Test fun onlyACompleteEligibleGestureAdvancesAndTheGreetingCannotStartAnotherChapter() {
        for (pet in pets) for (stage in PetStage.entries) {
            val story = Chapters()
            var live = false
            var accent: PauseAccent? = null
            val routine = PauseRoutine(pet, stage, requireNotNull(InstinctClock.create(pet, SeededPetRandom(19))),
                story, { live }) { accent }
            fun next(energy: Int) {
                repeat(570) { routine.advance(.1f, true, false, energy) }
                assertTrue(routine.advance(.1f, true, true, energy))
            }
            next(80)
            assertNull(routine.gesture?.chapter)
            live = true
            next(59)
            assertTrue(requireNotNull(routine.gesture).gentle)
            assertNull(routine.gesture?.chapter)
            for (kind in listOf(PauseAccent.Kind.SETTLE, PauseAccent.Kind.NESTLE, PauseAccent.Kind.INSPECT)) {
                accent = PauseAccent(kind, .75f)
                next(80)
                assertNull(routine.gesture?.chapter)
            }
            assertEquals(0, story.attempts)
            accent = null
            next(80)
            assertEquals(PRACTICE, routine.gesture?.chapter)
            assertFalse(routine.advance(.1f, true, true, 59))
            next(80)
            live = false
            assertFalse(routine.advance(.1f, true, true, 80))
            live = true
            next(80)
            routine.cancel()
            assertEquals(3, story.cancelled)
            assertEquals(0, story.committed)
            accent = PauseAccent(PauseAccent.Kind.PLAY, .7f)
            next(60)
            assertEquals(SHARED_PRACTICE, routine.gesture?.chapter)
            assertTrue(requireNotNull(routine.gesture).responding)
            for (i in 1..70) {
                if (routine.gesture?.chapter == null) break
                routine.advance(.1f, true, true, 60)
            }
            assertEquals(PauseAccent.Kind.NESTLE, routine.gesture?.accent?.kind)
            repeat(40) { routine.advance(.1f, true, true, 60) }
            assertNull(routine.gesture)
            assertEquals(4, story.attempts)
            assertEquals(1, story.committed)
        }
    }
}
