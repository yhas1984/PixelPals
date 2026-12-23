package com.pixelpals.app.feature.home

import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.rest.PetRestSchedule
import org.junit.Assert.*
import org.junit.Test

class CompanionRitualTest {
    private val today = 20_600L
    private val rest = PetRestSchedule()
    private val cases = listOf(
        Triple(PetType.CORGI, CareSceneAction.PLAY, 34),
        Triple(PetType.GINGER, CareSceneAction.PET, 19),
        Triple(PetType.LUMI, CareSceneAction.REST, 43),
        Triple(PetType.MOKI, CareSceneAction.PLAY, 25),
        Triple(PetType.TARO, CareSceneAction.PLAY, 31),
        Triple(PetType.PATITO, CareSceneAction.PLAY, 20),
        Triple(PetType.BLOOP, CareSceneAction.PLAY, 24),
        Triple(PetType.ANGEL, CareSceneAction.PLAY, 30),
        Triple(PetType.DIABLILLO, CareSceneAction.PLAY, 36),
        Triple(PetType.YUKI, CareSceneAction.PLAY, 21),
        Triple(PetType.MENTA, CareSceneAction.PLAY, 28),
        Triple(PetType.TELA, CareSceneAction.PLAY, 38)
    )

    @Test fun oneBusyDateDoesNotQualifyAndEachSpeciesForgetsAnAbandonedRitual() {
        for ((pet, action, slot) in cases) {
            val oneDate = List(80) { HabitSample(today - 1, slot, action) }
            assertNull(HabitSchedule(oneDate, today).current(slot))
            val history = (1..3).map { HabitSample(today - it, slot, action) }
            val scores = (0..7).map { HabitSchedule(history, today + it).current(slot)?.score ?: 0 }
            assertTrue(scores.zipWithNext().all { (a, b) -> a > b || a == 0 })
            assertTrue(scores.first() >= CompanionRitual.MIN_SCORE)
            assertTrue(scores[5] < CompanionRitual.MIN_SCORE)
            assertEquals(0, scores.last())
            val habit = requireNotNull(HabitSchedule(history, today).current(slot))
            assertNotNull(CompanionRitual.match(pet, habit, slot * 30, rest))
            assertNull(CompanionRitual.match(pet, habit.copy(action = CareSceneAction.FEED), slot * 30, rest))
        }
    }

    @Test fun recentPatternsReplaceOlderActionsAndEarlierHours() {
        for ((_, action, slot) in cases) {
            val old = (4..6).map { HabitSample(today - it, slot, action) }
            val changed = (1..3).map { HabitSample(today - it, slot + 2, action) }
            val latest = HabitSchedule(old + changed, today)
            assertEquals(slot + 2, latest.highlights().single().slot)
            val conflicting = (1..3).map { HabitSample(today - it, slot, CareSceneAction.FEED) }
            assertEquals(CareSceneAction.FEED, HabitSchedule(old + conflicting, today).current(slot)?.action)
        }
    }

    @Test fun ballAndCuddlesUseDifferentTimesAndNeverInterruptSleep() {
        val play = SharedHabit(CareSceneAction.PLAY, 30, 3, 32)
        assertNull(CompanionRitual.match(PetType.CORGI, play, 839, rest))
        assertEquals(CompanionRitual.BALL, CompanionRitual.match(PetType.CORGI, play, 840, rest))
        assertNull(CompanionRitual.match(PetType.CORGI, play, 1200, rest))
        assertNull(CompanionRitual.match(PetType.GINGER, play, 1000, rest))
        val pet = play.copy(action = CareSceneAction.PET)
        assertEquals(CompanionRitual.CORNER, CompanionRitual.match(PetType.GINGER, pet, 1000, rest))
        assertNull(CompanionRitual.match(PetType.GINGER, pet, 120, rest))
    }

    @Test fun goodnightFollowsAnAfterMidnightBedtimeAndHasNoEffectDuringSleep() {
        val shifted = rest.copy(startMinute = 30)
        for (action in listOf(CareSceneAction.REST, CareSceneAction.PET)) {
            val habit = SharedHabit(action, 47, 3, 32)
            for (minute in listOf(1380, 1439, 0, 29))
                assertEquals(CompanionRitual.GOODNIGHT, CompanionRitual.match(PetType.LUMI, habit, minute, shifted))
            for (minute in listOf(1379, 30, 100, 800))
                assertNull(CompanionRitual.match(PetType.LUMI, habit, minute, shifted))
            assertNull(CompanionRitual.match(PetType.LUMI, habit, 10, shifted.copy(enabled = false)))
            assertNull(CompanionRitual.match(PetType.LUMI, habit, 10, shifted.copy(endMinute = 30)))
        }
    }

    @Test fun orbDimmingReturnsToNormal() {
        assertEquals(1f, CompanionRitual.farewellLight(null), .001f)
        assertEquals(1f, CompanionRitual.farewellLight(0f), .001f)
        assertTrue(CompanionRitual.farewellLight(.5f) < .3f)
        assertEquals(1f, CompanionRitual.farewellLight(1f), .001f)
    }
}
