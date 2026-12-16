package com.pixelpals.app.data.repository

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Límites de nivel del progreso global de cuidado ([PetProgress.levelForXp]) y
 * tarifas de XP documentadas. Prueba JVM pura (sin Android).
 */
class PetProgressLevelTest {

    @Test
    fun levelOneCoversZeroToNinetyNineXp() {
        assertEquals(1, PetProgress.levelForXp(-5))
        assertEquals(1, PetProgress.levelForXp(0))
        assertEquals(1, PetProgress.levelForXp(99))
    }

    @Test
    fun levelTwoCoversOneHundredToFourHundredNinetyNineXp() {
        assertEquals(2, PetProgress.levelForXp(100))
        assertEquals(2, PetProgress.levelForXp(499))
    }

    @Test
    fun levelThreeCoversFiveHundredToNineteenNinetyNineXp() {
        assertEquals(3, PetProgress.levelForXp(500))
        assertEquals(3, PetProgress.levelForXp(1999))
    }

    @Test
    fun levelFourStartsAtTwoThousandXpAndIsTheMaximum() {
        assertEquals(4, PetProgress.levelForXp(2000))
        assertEquals(4, PetProgress.levelForXp(100_000))
        assertEquals(PetProgress.MAX_LEVEL, PetProgress.levelForXp(Int.MAX_VALUE))
    }

    @Test
    fun documentedXpRatesAndThresholdsStayStable() {
        assertEquals(1, PetProgress.XP_PER_ACTIVE_MINUTE)
        assertEquals(5, PetProgress.XP_PER_INTERACTION)
        assertEquals(3, PetProgress.XP_PER_RARE_EVENT)
        assertEquals(100, PetProgress.XP_FOR_LEVEL_2)
        assertEquals(500, PetProgress.XP_FOR_LEVEL_3)
        assertEquals(2000, PetProgress.XP_FOR_LEVEL_4)
    }
}
