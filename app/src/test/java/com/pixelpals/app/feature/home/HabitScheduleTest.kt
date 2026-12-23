package com.pixelpals.app.feature.home

import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.care.scene.CareSceneAction.*
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.SeededPetRandom
import com.pixelpals.app.core.stage.PetStage
import java.time.LocalDateTime
import org.junit.Assert.*
import org.junit.Test

class HabitScheduleTest {
    private val today: Long = 21_000L
    private fun sample(ago: Int, slot: Int = 18, action: CareSceneAction = PLAY): HabitSample =
        HabitSample(today - ago, slot, action)

    @Test fun oneVotePerDayWithToleranceForChangingMinutes(): Unit {
        val repeated: List<HabitSample> = List(80) { sample(it % 2, 17 + it % 3) }
        assertNull(HabitSchedule(repeated, today).current(18))
        val schedule: HabitSchedule = HabitSchedule(repeated + sample(3), today)
        assertEquals(3, schedule.current(18)?.days)
        assertEquals(Invitation.GAME, schedule.current(18)?.invitation)
        assertNull(schedule.current(20))
        assertEquals(18, schedule.highlights().single().slot)
    }

    @Test fun midnightDoesNotSplitOneEncounterIntoTwoDays(): Unit {
        val samples: List<HabitSample> = listOf(sample(2, 47), sample(1, 0), sample(1, 47), sample(0, 0))
        assertNull(HabitSchedule(samples, today).current(0))
        val schedule: HabitSchedule = HabitSchedule(samples + sample(3, 47), today)
        assertEquals(3, schedule.current(0)?.days)
        assertEquals(3, schedule.current(47)?.days)
        assertNull(schedule.current(2))
    }

    @Test fun conflictingEvidenceAbstainsAndRecentDaysCanReplaceOldPreferences(): Unit {
        val recent: List<HabitSample> = (1..3).map { sample(it, action = PET) }
        val tied: List<HabitSample> = recent + (1..3).map { sample(it) }
        assertNull(HabitSchedule(tied, today).current(18))
        val old: List<HabitSample> = (7..10).map { sample(it) } + sample(6)
        assertEquals(PLAY, HabitSchedule(old, today).current(18)?.action)
        assertEquals(PET, HabitSchedule(old + recent, today).current(18)?.action)
        assertNull(HabitSchedule(old, today + 1).current(18))
    }

    @Test fun staleFutureAndInvalidSamplesAreDiscarded(): Unit {
        val kept: HabitSample = sample(13)
        val schedule: HabitSchedule = HabitSchedule(listOf(kept, sample(14), sample(-1)), today)
        assertEquals(setOf(kept.encode(), sample(0).encode()), schedule.record(sample(0)))
        assertEquals(kept, HabitSample.decode(kept.encode()))
        for (invalid: String in listOf("", "1:48:PET", "0:1:CLEAN", "1:0:MEDICINE", "x:y:z"))
            assertNull(HabitSample.decode(invalid))
        val time: LocalDateTime = LocalDateTime.of(2026, 12, 31, 23, 59)
        assertEquals(47, HabitSample.at(time, REST)?.slot)
        assertNull(HabitSample.at(time, MEDICINE))
        assertNull(HabitSample.at(time, CLEAN))
    }

    @Test fun learnsIndependentActivitiesAtDifferentTimesOfDay(): Unit {
        val samples: List<HabitSample> = (1..3).flatMap {
            listOf(sample(it, 39, REST), sample(it, 17, FEED), sample(it, 26, PET), sample(it, 32, PLAY))
        }
        val schedule: HabitSchedule = HabitSchedule(samples, today)
        assertEquals(listOf(FEED, PET, PLAY, REST), schedule.highlights().map { it.action })
        assertNull(schedule.current(39)?.invitation)
        assertNull(schedule.current(17)?.invitation)
        assertEquals(Invitation.CUDDLE, schedule.current(26)?.invitation)
        assertNull(schedule.current(12))
    }

    @Test fun learnedActivitiesShapeBothStagesWithoutOverridingEnergyOrDeliberateExploration(): Unit {
        for (pet: PetType in listOf(PetType.CORGI, PetType.GINGER, PetType.LUMI)) for (stage: PetStage in PetStage.entries) {
            fun trip(action: CareSceneAction, energy: Int = 85, point: Boolean = false): List<RoutineStep> {
                val daily: DailyRoutine = DailyRoutine(pet, stage, SeededPetRandom(12))
                daily.hasSurroundings = true
                daily.sharedHabit = { SharedHabit(action, 16, 3, 15) }
                if (point) daily.requestDiscovery()
                repeat(150) { daily.advance(.1f, true, energy, LearnedPersonality.initial) }
                return List(3) { requireNotNull(daily.next(.5f, null)) }
            }
            assertTrue(RoutineStep.PLAY in trip(PLAY))
            assertFalse(RoutineStep.PLAY in trip(PLAY, energy = 49))
            assertEquals(RoutineStep.CONNECT, trip(PET)[1])
            for (action: CareSceneAction in listOf(REST, FEED)) {
                assertFalse(RoutineStep.PLAY in trip(action))
                assertEquals(RoutineStep.SETTLE, trip(action).last())
                assertEquals(RoutineStep.CONNECT, trip(action, point = true).last())
            }
        }
    }
}
