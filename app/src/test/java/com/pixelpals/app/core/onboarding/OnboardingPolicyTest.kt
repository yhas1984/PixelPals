package com.pixelpals.app.core.onboarding

import com.pixelpals.app.core.domain.PetType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OnboardingPolicyTest {
    @Test
    fun `seven base pets and no premium in onboarding`() {
        assertEquals(7, OnboardingPolicy.basePets.size)
        assertEquals(OnboardingPolicy.basePets.size, OnboardingPolicy.basePets.distinct().size)
        assertTrue(OnboardingPolicy.isBasePet(PetType.CORGI))
        assertFalse(OnboardingPolicy.isBasePet(PetType.DIABLILLO))
        assertFalse(OnboardingPolicy.isBasePet(PetType.LUMI))
    }
}
