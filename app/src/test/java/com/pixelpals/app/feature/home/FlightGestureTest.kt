package com.pixelpals.app.feature.home

import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.FlightGesture
import com.pixelpals.app.core.motion.InstinctChapter
import com.pixelpals.app.core.motion.InstinctClock
import com.pixelpals.app.core.motion.SeededPetRandom
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.database.HomeDecorationEntity
import org.junit.Assert.*
import org.junit.Test

class FlightGestureTest {
    private val flyers: List<PetType> = listOf(PetType.BLOOP, PetType.ANGEL, PetType.DIABLILLO)
    private val lamp: HomeDecorationEntity = HomeDecorationEntity("angel", "star_lamp", 4, 1)

    private fun sample(pet: PetType, stage: PetStage, gentle: Boolean = false): List<Int> {
        val action: FlightGesture = FlightGesture(pet, stage, gentle)
        val frames: MutableList<Int> = mutableListOf()
        do {
            frames.add(action.frame)
            assertTrue(action.alpha in .23f..1f)
            assertTrue(action.x in -0.09f..0.09f && action.lift in -0.05f..0.09f)
            assertTrue(frames.size < 240)
        } while (action.advance(.02f))
        assertEquals(0, action.frame)
        assertEquals(1f, action.alpha, .001f)
        assertEquals(0f, action.lift, .001f)
        assertEquals(0f, action.x, .001f)
        return frames
    }

    @Test fun everyStoryHasFourRecognizableVariationsAndRecoversItsHover() {
        for (pet in flyers) for (stage in PetStage.entries) {
            val sequences = InstinctChapter.entries.map { chapter ->
                val gesture = FlightGesture.spontaneous(pet, stage, 80, true, false, chapter)
                val poses = mutableListOf<Pair<Int, Int>>()
                do {
                    val pose = gesture.frame to gesture.accents
                    if (poses.lastOrNull() != pose) poses.add(pose)
                    assertTrue(gesture.x in -.09f.. .09f && gesture.lift in -.05f.. .09f)
                } while (gesture.advance(.02f))
                assertEquals(0, gesture.frame)
                assertEquals(1f, gesture.alpha, .001f)
                assertEquals(0f, gesture.x, .001f)
                assertEquals(0f, gesture.lift, .001f)
                if (chapter == InstinctChapter.DISCOVERY) {
                    assertTrue(gesture.gentle)
                    val frames = poses.map { it.first }
                    when (pet) {
                        PetType.BLOOP -> assertFalse(6 in frames || 2 in frames)
                        PetType.ANGEL -> assertFalse(9 in frames)
                        else -> assertFalse(8 in frames)
                    }
                }
                poses
            }
            assertEquals("$pet $stage", 4, sequences.distinct().size)
        }
    }

    @Test fun babyAndAdultUseDistinctPosesAndTiming(): Unit {
        val baby: PetStage = PetStage.BABY
        val adult: PetStage = PetStage.ADULT
        assertEquals(listOf(0, 1, 4, 6, 3, 5), sample(PetType.BLOOP, baby).distinct())
        assertEquals(listOf(0, 1, 6, 2, 3), sample(PetType.BLOOP, adult).distinct())
        assertEquals(listOf(0, 1, 2, 10, 8, 12, 3), sample(PetType.ANGEL, baby).distinct())
        assertEquals(listOf(0, 1, 10, 8, 9, 15), sample(PetType.ANGEL, adult).distinct())
        assertEquals(listOf(0, 1, 0, 15), (0..3).map { FlightGesture.angelHoverFrame(adult, it) })
        assertEquals(listOf(0, 1, 2, 3), (0..3).map { FlightGesture.angelHoverFrame(baby, it) })
        val practice: List<Int> = sample(PetType.DIABLILLO, baby)
        val confident: List<Int> = sample(PetType.DIABLILLO, adult)
        assertTrue(practice.indexOf(9) < practice.indexOf(8))
        assertTrue(confident.indexOf(9) > confident.indexOf(8))
        assertTrue(practice.count { it == 8 } * 1.8 < confident.count { it == 8 })
    }

    private fun create(pet: PetType, stage: PetStage, motion: CompanionMotion): HomeInstinct =
        HomeInstinct(pet, stage, motion, requireNotNull(InstinctClock.create(pet, SeededPetRandom(6))))

    @Test fun alternatingOutingsYieldToCareAndDoNotWriteStories(): Unit {
        for (pet in flyers) for (stage in PetStage.entries) {
            val motion: CompanionMotion = CompanionMotion().apply { finishExcursion(true) }
            val action: HomeInstinct = create(pet, stage, motion)
            val x: Float = motion.x
            val y: Float = motion.y
            val sequence: MutableList<Boolean> = mutableListOf()
            for (tick in 1..1600) {
                val wasActive: Boolean = action.active
                action.advance(.1f, true, emptyList(), 1f)
                if (!wasActive && action.active) sequence.add(requireNotNull(action.flight).gentle)
                if (sequence.size == 3) break
            }
            assertEquals(listOf(false, true, false), sequence)
            assertFalse(action.advance(.1f, false, emptyList(), 1f))
            assertFalse(action.active)
            assertNull(action.chapter)
            assertNull(action.ritual)
            assertNull(action.frame)
            assertEquals(x, motion.x, 0f)
            assertEquals(y, motion.y, 0f)
            assertTrue(motion.isFacingLeft)
            repeat(50) { assertFalse(action.advance(.1f, true, emptyList(), 1f)) }
        }
    }

    @Test fun pointingAndLowEnergyChooseGentleGesturesWithoutFireOrScares(): Unit {
        for (pet in flyers) for (stage in PetStage.entries) {
            val item: HomeDecorationEntity = lamp.copy(petId = pet.name.lowercase())
            val motion: CompanionMotion = CompanionMotion().apply { finishExcursion(false) }
            val action: HomeInstinct = create(pet, stage, motion)
            for (tick in 1..150) {
                action.advance(.1f, true, emptyList(), 1f, energy = 48)
                if (action.active) break
            }
            assertTrue(requireNotNull(action.flight).gentle)
            action.inspect(item, listOf(item))
            assertFalse(action.advance(.1f, true, emptyList(), 1f))
            assertFalse(action.active)
            action.inspect(item, listOf(item))
            for (tick in 1..400) {
                action.advance(.1f, true, listOf(item), 1f)
                if (action.flight != null) break
            }
            assertTrue(requireNotNull(action.flight).gentle)
            val frames: List<Int> = sample(pet, stage, true)
            when (pet) {
                PetType.BLOOP -> assertTrue(5 in frames && 2 !in frames && 6 !in frames)
                PetType.ANGEL -> assertTrue(12 in frames && 9 !in frames)
                else -> assertTrue(9 in frames && 8 !in frames)
            }
        }
    }
}
