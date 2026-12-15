package com.pixelpals.app.core.economy

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EconomyTransparencyTest {
    @Test
    fun `daily care rate matches repository rewards`() {
        assertEquals(58, EconomyTransparency.DAILY_CARE_COINS)
    }

    @Test
    fun `next goal is cheapest locked pet with missing and days`() {
        val goal = EconomyTransparency.nextPetGoal(0, listOf("Lumi" to 600, "Diablillo" to 350))
        assertEquals("Diablillo", goal?.petName)
        assertEquals(350, goal?.missing)
        assertEquals(7, goal?.daysAtDailyCareRate) // ceil(350 / 58)
    }

    @Test
    fun `affordable goal needs zero days and no locked pets means no goal`() {
        assertEquals(0, EconomyTransparency.nextPetGoal(400, listOf("Diablillo" to 350))?.missing)
        assertEquals(0, EconomyTransparency.nextPetGoal(400, listOf("Diablillo" to 350))?.daysAtDailyCareRate)
        assertNull(EconomyTransparency.nextPetGoal(0, emptyList()))
    }
}
