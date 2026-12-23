package com.pixelpals.app.feature.home

import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.DuckHop
import com.pixelpals.app.core.motion.InstinctClock
import com.pixelpals.app.core.motion.SeededPetRandom
import com.pixelpals.app.database.HomeDecorationEntity
import com.pixelpals.app.core.motion.MokiHunt
import com.pixelpals.app.core.motion.TaroPinwheel
import com.pixelpals.app.core.rest.PetRestSchedule
import com.pixelpals.app.core.stage.PetStage
import org.junit.Assert.*
import org.junit.Test

class InstinctRitualTest {
    @Test fun taroWavesClearOfAForegroundWheelOnEitherEdge() {
        for (stage in PetStage.entries) for (column in listOf(0, 4)) {
            val wheel = HomeDecorationEntity("taro", "pinwheel", column, 2)
            val center = HomeGrid.centerX(column)
            val motion = CompanionMotion()
            motion.finishExcursion(false, center.coerceIn(140f, 860f), 650f)
            val clock = requireNotNull(InstinctClock.create(PetType.TARO, SeededPetRandom(4)))
            val scene = HomeInstinct(PetType.TARO, stage, motion, clock, claimRitual = { CompanionRitual.PINWHEEL })
            var watched = false
            for (step in 1..900) {
                scene.advance(.08f, true, listOf(wheel), .7f)
                watched = watched || scene.watching
                if (scene.expression != null) break
            }
            assertTrue(watched)
            assertEquals(CompanionEmotion.CLOSE, scene.expression?.effect?.emotion)
            assertTrue(motion.x in 140f..860f)
            assertTrue(kotlin.math.abs(center - motion.x) >= 165f)
        }
    }

    @Test fun onlyPlayDuringWakingHoursMatchesTheSpecies() {
        val games = SharedHabit(CareSceneAction.PLAY, 22, 3, 39)
        val schedule = PetRestSchedule()
        for ((pet, expected) in mapOf(PetType.MOKI to CompanionRitual.LOOKOUT,
            PetType.TARO to CompanionRitual.PINWHEEL, PetType.PATITO to CompanionRitual.ROUND_TRIP)) {
            assertEquals(expected, CompanionRitual.match(pet, games, 660, schedule))
            assertNull(CompanionRitual.match(pet, games, 75, schedule))
            for (action in CareSceneAction.entries.filterNot { it == CareSceneAction.PLAY }) {
                assertNull(CompanionRitual.match(pet, games.copy(action = action), 660, schedule))
            }
        }
    }

    @Test fun mokiWaitsForTheInsectToComeBackAndOnlyStrikesOnce() {
        val durations = PetStage.entries.associateWith { stage ->
            val hunt = MokiHunt(stage, ritual = true)
            var retreats = 0
            var strikes = 0
            var watching = false
            var frames = 0
            while (hunt.advance(.01f)) {
                if (hunt.approach > .7f) watching = true
                if (watching && hunt.approach < .01f) {
                    retreats++
                    watching = false
                    assertTrue(hunt.insectVisible)
                }
                if (hunt.frame == 14) {
                    assertFalse(hunt.insectVisible)
                    strikes++
                }
                assertTrue(++frames < 500)
            }
            assertEquals(1, retreats)
            assertTrue(strikes in 14..16)
            frames
        }
        assertTrue(durations.getValue(PetStage.BABY) > durations.getValue(PetStage.ADULT))
    }

    @Test fun twoGustsHaveARealPauseAndLessRotationForABaby() {
        for (stage in PetStage.entries) {
            fun angle(t: Float) = TaroPinwheel.angle(t * TaroPinwheel.WATCH, null, stage)
            val arc = if (stage == PetStage.BABY) 90f else 135f
            assertEquals(0f, angle(0f), .001f)
            assertEquals(arc, angle(.38f), .001f)
            assertEquals(arc, angle(.50f), .001f)
            assertEquals(arc * 2.5f, angle(1f), .001f)
        }
    }

    @Test fun duckLandsBeforeTurningAndReturnsToTheExactSameFootprint() {
        for (stage in PetStage.entries) for (start in listOf(140f, 500f, 860f)) {
            val duck = DuckHop(start, 140f, 860f, 200f, stage, true, 44f, roundTrip = true)
            var airborne = false
            var flights = 0
            var turns = 0
            var left = duck.leftward
            var frames = 0
            while (duck.advance(.032f)) {
                assertTrue(++frames < 150)
                assertTrue(duck.x in 140f..860f)
                assertTrue(duck.lift in 0f..44f)
                if (duck.leftward != left) {
                    turns++
                    assertEquals(0f, duck.lift, .001f)
                    assertEquals(8, duck.frame)
                    assertNotEquals(start, duck.x)
                    left = duck.leftward
                }
                if (!airborne && duck.lift > 0f) flights++
                airborne = duck.lift > 0f
            }
            assertEquals(1, turns)
            assertEquals(2, flights)
            assertEquals(start, duck.x, .001f)
            assertEquals(0f, duck.lift, .001f)
        }
    }
}
