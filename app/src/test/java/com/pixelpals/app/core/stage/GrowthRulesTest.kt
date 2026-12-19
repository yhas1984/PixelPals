package com.pixelpals.app.core.stage

import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.domain.PetType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GrowthRulesTest {
    private val allBasic: Int = GrowthRules.requiredMask(PetType.CORGI)
    private val start: Long = 1_700_000_000_000L
    private val week: Long = start + GrowthRules.REQUIRED_AGE_MS

    private fun corgi(
        bond: Int,
        careMask: Int = allBasic,
        stage: PetStage = PetStage.BABY,
        startedAt: Long = start,
        now: Long = week,
    ): GrowthProgress = GrowthRules.progress(PetType.CORGI, stage, bond, careMask, startedAt, now)

    @Test fun corgiNeedsInseparableBondAndAllFiveBasicCareTypes() {
        assertEquals(35, GrowthRules.REQUIRED_BOND)
        assertEquals(31, allBasic)
        assertEquals(listOf(
            CareSceneAction.FEED,
            CareSceneAction.PLAY,
            CareSceneAction.PET,
            CareSceneAction.CLEAN,
            CareSceneAction.REST,
        ), GrowthRules.BASIC_CARE)

        val almost = corgi(34)
        assertFalse(almost.bondReached)
        assertTrue(almost.careComplete)
        assertFalse(almost.ready)
        assertFalse(almost.canEvolve)
        assertEquals(1, almost.bondRemaining)

        val ready = corgi(35)
        assertTrue(ready.bondReached)
        assertTrue(ready.careComplete)
        assertTrue(ready.ready)
        assertTrue(ready.canEvolve)
        assertFalse(ready.isAdult)
        assertEquals(0, ready.bondRemaining)
        assertEquals(5, ready.careCompletedCount)
        assertEquals(5, ready.careRequiredCount)
        assertTrue(ready.missingCare.isEmpty())

        val missingRest = corgi(35, allBasic and GrowthRules.bitFor(CareSceneAction.REST).inv())
        assertTrue(missingRest.bondReached)
        assertFalse(missingRest.careComplete)
        assertFalse(missingRest.ready)
        assertEquals(listOf(CareSceneAction.REST), missingRest.missingCare)
        assertEquals(4, missingRest.careCompletedCount)
    }

    @Test fun corgiNeedsAWeekTogetherBeforeGrowing() {
        assertEquals(7, GrowthRules.REQUIRED_AGE_DAYS)
        assertEquals(7 * GrowthRules.MILLIS_PER_DAY, GrowthRules.REQUIRED_AGE_MS)

        val dayZero = corgi(35, startedAt = start, now = start)
        assertFalse(dayZero.timeReached)
        assertEquals(0, dayZero.daysTogether)
        assertEquals(7, dayZero.requiredDays)
        assertEquals(7, dayZero.daysRemaining)
        assertTrue(dayZero.bondReached)
        assertTrue(dayZero.careComplete)
        assertTrue(dayZero.onlyTimeMissing)
        assertFalse(dayZero.ready)
        assertFalse(dayZero.canEvolve)

        val almostWeek = corgi(35, startedAt = start, now = week - 1)
        assertFalse(almostWeek.timeReached)
        assertEquals(6, almostWeek.daysTogether)
        assertEquals(1, almostWeek.daysRemaining)
        assertTrue(almostWeek.onlyTimeMissing)
        assertFalse(almostWeek.ready)

        val exactlyWeek = corgi(35, startedAt = start, now = week)
        assertTrue(exactlyWeek.timeReached)
        assertEquals(7, exactlyWeek.daysTogether)
        assertEquals(0, exactlyWeek.daysRemaining)
        assertFalse(exactlyWeek.onlyTimeMissing)
        assertTrue(exactlyWeek.ready)
        assertTrue(exactlyWeek.canEvolve)

        val afterWeek = corgi(35, startedAt = start, now = week + 12_345L)
        assertTrue(afterWeek.timeReached)
        assertEquals(7, afterWeek.daysTogether)
        assertEquals(0, afterWeek.daysRemaining)
        assertTrue(afterWeek.ready)

        // Reaching the week is required, but not enough on its own.
        val weekWithoutRest = corgi(35, allBasic and GrowthRules.bitFor(CareSceneAction.REST).inv())
        assertTrue(weekWithoutRest.timeReached)
        assertFalse(weekWithoutRest.ready)
        assertFalse(weekWithoutRest.onlyTimeMissing)
        assertEquals(listOf(CareSceneAction.REST), weekWithoutRest.missingCare)

        val weekWithLowBond = corgi(34)
        assertTrue(weekWithLowBond.timeReached)
        assertFalse(weekWithLowBond.ready)
        assertFalse(weekWithLowBond.onlyTimeMissing)
        assertEquals(1, weekWithLowBond.bondRemaining)

        // Missing or future start times cannot shorten the week.
        val missingStart = corgi(35, startedAt = 0L, now = week)
        assertFalse(missingStart.timeReached)
        assertEquals(0, missingStart.daysTogether)
        assertEquals(7, missingStart.daysRemaining)
        assertFalse(missingStart.ready)
        val clockBack = corgi(35, startedAt = start, now = start - 5_000L)
        assertFalse(clockBack.timeReached)
        assertEquals(7, clockBack.daysRemaining)
        assertFalse(clockBack.ready)
    }

    @Test fun medicineIsNeverRequiredOrCounted() {
        assertEquals(0, GrowthRules.bitFor(CareSceneAction.MEDICINE))
        assertFalse(GrowthRules.BASIC_CARE.contains(CareSceneAction.MEDICINE))
        val withoutMedicine = corgi(35)
        assertTrue(withoutMedicine.ready)
        assertEquals(5, withoutMedicine.requiredCare.size)
    }

    @Test fun adultCorgiIsReadyButCannotEvolveAgain() {
        // An existing Adult has no baby record/startedAt; it is already past the time gate.
        val adult = GrowthRules.progress(PetType.CORGI, PetStage.ADULT, 100, allBasic, 0L, 0L)
        assertTrue(adult.timeReached)
        assertTrue(adult.ready)
        assertFalse(adult.canEvolve)
        assertTrue(adult.isAdult)
        assertEquals(PetStage.ADULT, adult.stage)
        assertEquals(0, adult.daysRemaining)
    }

    @Test fun allRosterPetsShareTheGrowthRuleUntilPerPetOverridesExist() {
        for (pet in PetType.entries) {
            assertNotNull(GrowthRules.ruleFor(pet))
            assertTrue(GrowthRules.supports(pet))
            assertEquals(31, GrowthRules.requiredMask(pet))
            val ready = GrowthRules.progress(pet, PetStage.BABY, 100, allBasic, start, week)
            assertTrue(ready.supported)
            assertTrue(ready.ready)
            assertTrue(ready.canEvolve)
            assertFalse(ready.isAdult)
            assertEquals(5, ready.requiredCare.size)
            assertEquals(7, ready.requiredDays)
            assertEquals(7, ready.daysTogether)
            assertTrue(ready.timeReached)
        }
    }

    @Test fun disabledGrowthProgressIsUnsupportedAndAdult() {
        val disabled = GrowthRules.disabledProgress(PetType.CORGI)
        assertFalse(disabled.supported)
        assertFalse(disabled.ready)
        assertFalse(disabled.canEvolve)
        assertTrue(disabled.isAdult)
        assertEquals(PetStage.ADULT, disabled.stage)
        assertEquals(0, disabled.requiredDays)
        assertEquals(0, disabled.daysTogether)
    }

    @Test fun bondIsClampedToTheGameRange() {
        assertEquals(100, corgi(150).bond)
        assertEquals(0, corgi(-20).bond)
    }
}
