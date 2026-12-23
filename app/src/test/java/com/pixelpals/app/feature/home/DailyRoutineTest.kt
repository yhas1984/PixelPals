package com.pixelpals.app.feature.home

import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.*
import com.pixelpals.app.core.stage.PetStage
import org.junit.Assert.*
import org.junit.Test

class DailyRoutineTest {
    private val pets = listOf(PetType.CORGI, PetType.GINGER, PetType.LUMI)
    private val base = LearnedPersonality.initial
    private fun DailyRoutine.waitUntilReady(energy: Int = 75, profile: LearnedPersonality = base) {
        repeat(900) {
            advance(.1f, true, energy, profile)
            if (ready) return
        }
        fail("No routine after 90 visible seconds")
    }
    private fun DailyRoutine.outing(energy: Int = 75, profile: LearnedPersonality = base): List<RoutineStep> {
        waitUntilReady(energy, profile)
        return List(3) { requireNotNull(next(.5f, null)) }.also {
            assertFalse(busy)
            assertNull(next(.5f, null))
        }
    }

    @Test fun automaticOutingsAvoidAlternatingLoopsAndConsecutiveGames() {
        val settings = listOf(8 to 13, 14 to 54, 22 to 86)
        for (pet in pets) for (stage in PetStage.entries) for ((hour, seed) in settings) {
            val daily = DailyRoutine(pet, stage, SeededPetRandom(seed), { hour }, { BondMoment.PLAY })
            daily.hasSurroundings = true
            val trips = List(100) { daily.outing() }
            val case = "$pet $stage hour=$hour seed=$seed"
            assertTrue(case, trips.windowed(3).all { it.distinct().size == 3 })
            assertTrue(case, trips.zipWithNext().none { (first, second) ->
                RoutineStep.PLAY in first && RoutineStep.PLAY in second
            })
            assertTrue(case, trips.any { RoutineStep.PLAY in it })
        }
    }

    @Test fun lumiWalksInwardAfterAStationarySpellAndKeepsTheOriginalSchedule(): Unit {
        for (stage in PetStage.entries) for (x in listOf(.02f, .98f)) {
            val daily: DailyRoutine = DailyRoutine(PetType.LUMI, stage, SeededPetRandom(42))
            daily.outing()
            repeat(210) {
                daily.trackPosition(.1f, x, resting = false)
                daily.advance(.1f, true, 75, base)
            }
            assertTrue(daily.ready)
            assertEquals(RoutineStep.WALK, daily.next(x, null))
            val distance: Float = kotlin.math.abs(x - daily.destination)
            assertTrue(daily.destination in .1f.. .9f)
            assertTrue(if (stage == PetStage.BABY) distance in .15f.. .24f else distance in .23f.. .32f)
            assertEquals(RoutineStep.CONNECT, daily.next(daily.destination, null))
            assertFalse(daily.busy)
            assertFalse(daily.ready)
        }
    }

    @Test fun lumiLeavesTwoRegularPlansBetweenExtraWalks() {
        for (stage in PetStage.entries) {
            val daily = DailyRoutine(PetType.LUMI, stage, SeededPetRandom(42), { 14 })
            fun standStill() = repeat(210) {
                daily.trackPosition(.1f, .5f, resting = false)
                daily.advance(.1f, true, 75, base)
            }
            daily.outing()
            standStill()
            assertEquals(RoutineStep.WALK, daily.next(.5f, null))
            assertEquals(RoutineStep.CONNECT, daily.next(.5f, null))
            daily.outing()
            standStill()
            assertFalse(daily.ready)
            daily.outing()
            standStill()
            assertTrue(daily.ready)
        }
    }

    @Test fun movementSleepQuietHabitsAndOtherSpeciesDoNotTriggerExtraWalks(): Unit {
        for (pet in pets) for (reason in listOf("travel", "sleep", "quiet", "tired")) {
            val daily: DailyRoutine = DailyRoutine(pet, PetStage.ADULT, SeededPetRandom(42))
            daily.outing()
            if (reason == "quiet") daily.sharedHabit = {
                SharedHabit(com.pixelpals.app.core.care.scene.CareSceneAction.REST, 22, 4, 5)
            }
            repeat(210) { tick ->
                daily.trackPosition(.1f, if (reason == "travel") tick / 250f else .5f, reason == "sleep")
                daily.advance(.1f, true, if (reason == "tired") 45 else 75, base)
            }
            assertNull("$pet $reason", daily.next(.5f, null))
        }
    }

    @Test fun lumiStopsAnExtraWalkIfEnergyDrops(): Unit {
        val daily: DailyRoutine = DailyRoutine(PetType.LUMI, PetStage.ADULT, SeededPetRandom(42))
        daily.outing()
        repeat(210) {
            daily.trackPosition(.1f, .5f, false)
            daily.advance(.1f, true, 75, base)
        }
        assertEquals(RoutineStep.WALK, daily.next(.5f, null))
        daily.advance(.05f, true, 49, base)
        assertNull(daily.current)
        assertFalse(daily.busy)
    }

    @Test fun finalPoseProtectsOnlyAmbientGesturesAndYieldsToInputAndCare() {
        for (pet in pets) for (stage in PetStage.entries) {
            val daily = DailyRoutine(pet, stage, SeededPetRandom(12))
            assertEquals(RoutineStep.SETTLE, daily.outing(42).last())
            assertTrue(daily.blocksAmbient)
            daily.advance(3600f, true, 42, base)
            repeat(31) { daily.advance(.1f, true, 42, base) }
            assertTrue(daily.blocksAmbient)
            repeat(5) { daily.advance(.1f, true, 42, base) }
            assertFalse(daily.blocksAmbient)
            assertNull(daily.current)
            daily.outing()
            daily.requestDiscovery()
            assertEquals(RoutineStep.WALK, daily.next(.5f, null))
            assertEquals(RoutineStep.INSPECT, daily.next(.5f, null))
            assertEquals(RoutineStep.CONNECT, daily.next(.5f, null))
            assertTrue(daily.blocksAmbient)
            daily.advance(.05f, false, 75, base)
            assertFalse(daily.blocksAmbient)
            assertNull(daily.current)
        }
    }

    @Test fun changingHostsOrDroppingEnergyCancelsTheSequenceWithoutAnImmediateRestart() {
        val daily = DailyRoutine(PetType.CORGI, PetStage.ADULT, SeededPetRandom(8))
        daily.advance(3600f, true, 80, base)
        assertFalse(daily.ready)
        for (blocked in listOf(false, true)) {
            daily.waitUntilReady()
            assertNotNull(daily.next(.5f, null))
            assertTrue(daily.busy)
            daily.advance(.1f, !blocked, if (blocked) 90 else 22, base)
            assertNull(daily.current)
            assertNull(daily.next(.5f, null))
            repeat(50) { daily.advance(.1f, true, 80, base) }
            assertFalse(daily.ready)
        }
        daily.waitUntilReady()
        daily.next(.5f, null)
        repeat(330) { daily.advance(.1f, true, 80, base) }
        assertFalse(daily.busy)
        assertNull(daily.current)
    }

    @Test fun noGamesIfTiredAndNoSupportForOtherPets() {
        for (pet in pets) for (stage in PetStage.entries) {
            val daily = DailyRoutine(pet, stage, SeededPetRandom(42), { 21 }, { BondMoment.PLAY })
            repeat(20) { assertFalse(RoutineStep.PLAY in daily.outing(49)) }
        }
        val other = DailyRoutine(PetType.MOKI, PetStage.ADULT)
        repeat(500) { other.advance(.1f, true, 99, base) }
        assertNull(other.next(.1f, null))
    }

    @Test fun speciesAndTimeInfluenceActivitiesAndNoPlanRepeatsImmediately() {
        for (pet in pets) for (stage in PetStage.entries) {
            val daily = DailyRoutine(pet, stage, SeededPetRandom(57), { 22 })
            val trips = List(80) { daily.outing() }
            assertTrue(trips.zipWithNext().none { it.first == it.second })
            val lights = listOf(RoutineStep.WALK, RoutineStep.PLAY, RoutineStep.INSPECT)
            assertEquals(pet == PetType.LUMI, lights in trips)
            val morning = DailyRoutine(pet, stage, SeededPetRandom(57), { 8 })
            assertFalse(lights in List(80) { morning.outing() })
        }
    }

    @Test fun personalityAndRitualAffectGameFrequency() {
        fun games(profile: LearnedPersonality, ritual: BondMoment?): Int {
            val daily = DailyRoutine(PetType.GINGER, PetStage.ADULT, SeededPetRandom(901), { 9 }, { ritual })
            return List(300) { daily.outing(85, profile) }.count { RoutineStep.PLAY in it }
        }
        val playful = LearnedPersonality(Temperament.PLAYFUL, 8, 1f, 0f, 0f)
        assertTrue(games(playful, null) > games(base, null))
        assertTrue(games(playful, BondMoment.PET) < games(playful, BondMoment.PLAY))
    }

    @Test fun quietVisitUsesLearnedSpotAndStopsWithinTheRoomAtBothStages() {
        for (stage in PetStage.entries) {
            val daily = DailyRoutine(PetType.GINGER, stage)
            daily.waitUntilReady(42)
            assertEquals(RoutineStep.WALK, daily.next(.5f, .18f))
            assertEquals(.18f, daily.destination, .001f)
            val motion = CompanionMotion(gingerPostures = true)
            motion.visitSpot(daily.destination)
            for (frame in 0..400) {
                motion.advance(.05f, 0f, 0f, 1f, 35)
                if (motion.activity == CompanionActivity.OBSERVE) break
            }
            assertEquals(CompanionActivity.OBSERVE, motion.activity)
            assertEquals(140f + .18f * 720f, motion.x, .5f)
        }
    }

    @Test fun gingerLandsBesideTheRoomToyBeforeGrooming() {
        for (slot in listOf(137.5f, 312.5f, 487.5f, 662.5f, 837.5f)) {
            for (seed in 0..50) {
                val stage = if (seed % 2 == 0) PetStage.BABY else PetStage.ADULT
                val play = GingerYarnPlay(GingerYarnPlay.standX(slot, stage), 610f, slot, kotlin.random.Random(seed),
                    roomStage = stage)
                repeat(400) { play.advance(.05f) }
                assertEquals(GingerYarnPlay.Phase.DONE, play.phase)
                assertEquals(slot, play.ballX, .01f)
                assertTrue("$slot $seed ${play.x}", kotlin.math.abs(play.x - slot) >= 169f)
                assertTrue(play.x in 140f..860f)
            }
        }
    }

    @Test fun lumiTurnsBeforeFollowingTheLightAndAUserTapWins() {
        val controller = LumiMotionController(SeededPetRandom(8))
        val clips = listOf("walk", "turn", "idle", "front_social", "magic")
        controller.setSpec(LumiMotionSpec(clips.associateWith { LumiMotionClip(it, listOf(0, 1), false, .1f) }))
        controller.updateViewport(1000, 1800, 200f, 0, 0)
        controller.setPosition(600f, 1300f)
        controller.visitSpot(.2f)
        assertEquals(LumiMode.TURN, controller.mode)
        for (step in 0..200) if (controller.update(.05f, false).mode == LumiMode.IDLE) break
        assertEquals(260f, controller.getPose().x, .1f)
        controller.visitSpot(.8f)
        assertEquals("front_social", controller.startInteraction())
        repeat(6) { controller.update(.05f, false) }
        assertEquals(LumiMode.IDLE, controller.mode)
        assertEquals(260f, controller.getPose().x, .1f)
    }
}
