package com.pixelpals.app.feature.home

import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.DuckHop
import com.pixelpals.app.core.motion.FlightGesture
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
    private val flights = mapOf(PetType.BLOOP to CompanionRitual.HEART_BUBBLE,
        PetType.ANGEL to CompanionRitual.STAR_ARCH, PetType.DIABLILLO to CompanionRitual.FIREWORK)

    @Test fun ritualsKeepOneClockAcrossPosesAndReturnToHover() {
        for (pet in flights.keys) for (stage in PetStage.entries) {
            val gesture = FlightGesture.ritual(pet, stage)
            val poses = mutableListOf<Int>()
            var progress = 0f
            var ticks = 0
            do {
                assertTrue(gesture.ritual)
                assertNull(gesture.chapter)
                assertTrue(gesture.ritualProgress >= progress)
                progress = gesture.ritualProgress
                if (poses.lastOrNull() != gesture.frame) poses.add(gesture.frame)
                assertTrue(++ticks < 450)
            } while (gesture.advance(.01f))
            val baby = stage == PetStage.BABY
            val expected = when (pet) {
                PetType.BLOOP -> listOf(0, 1, if (baby) 4 else 6, 1, 5, 3, 0)
                PetType.ANGEL -> if (baby) listOf(0, 10, 1, 2, 1, 8, 3, 12, 0) else listOf(0, 10, 1, 8, 15, 12, 0)
                else -> if (baby) listOf(0, 1, 7, 9, 7, 8, 9, 0) else listOf(0, 1, 7, 8, 9, 0)
            }
            assertEquals(expected, poses)
            assertEquals(1f, gesture.ritualProgress, .001f)
            assertEquals(0f, gesture.x, .001f)
            assertEquals(0f, gesture.lift, .001f)
            assertEquals(1f, gesture.alpha, .001f)
        }
    }

    @Test fun roomDoesNotCelebrateAnInterruptedRitualOrSpendOneOnAPlayResponse() {
        for ((pet, ritual) in flights) for (stage in PetStage.entries) {
            val motion = CompanionMotion().apply { finishExcursion(false) }
            var claims = 0
            var play = true
            val clock = requireNotNull(InstinctClock.create(pet, SeededPetRandom(4)))
            val scene = HomeInstinct(pet, stage, motion, clock, claimEmotion = {
                if (play) EmotionalEffect(CompanionEmotion.EXCITED, .85f) else null
            }, claimRitual = { claims++; ritual })
            fun nextFlight() {
                for (i in 1..620) {
                    scene.advance(.1f, true, emptyList(), 1f)
                    if (scene.flight != null) return
                }
                fail("No flight for $pet $stage")
            }
            nextFlight()
            assertEquals(0, claims)
            assertFalse(requireNotNull(scene.flight).ritual)
            scene.cancel()
            play = false
            nextFlight()
            assertTrue(requireNotNull(scene.flight).ritual)
            assertEquals(ritual, scene.ritual)
            assertEquals(1, claims)
            scene.advance(.1f, true, emptyList(), 1f, energy = 59)
            assertNull(scene.expression)
            assertNull(scene.ritual)
            assertFalse(scene.active)
        }
    }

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
            PetType.TARO to CompanionRitual.PINWHEEL, PetType.PATITO to CompanionRitual.ROUND_TRIP,
            PetType.BLOOP to CompanionRitual.HEART_BUBBLE, PetType.ANGEL to CompanionRitual.STAR_ARCH,
            PetType.DIABLILLO to CompanionRitual.FIREWORK, PetType.YUKI to CompanionRitual.SNOW_FRIEND,
            PetType.MENTA to CompanionRitual.MINT_BLOOM, PetType.TELA to CompanionRitual.SILK_STAR)) {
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
