package com.pixelpals.app.core.ads

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppOpenLoadPolicyTest {
    private fun canLoad(
        adsEnabled: Boolean = true,
        canLoadAds: Boolean = true,
        eligible: Boolean = true,
        windowOpen: Boolean = true,
        shown: Boolean = false,
        showing: Boolean = false,
    ): Boolean = AppOpenLoadPolicy.canLoad(
        adsEnabled = adsEnabled,
        canLoadAds = canLoadAds,
        isLaunchEligible = eligible,
        launchWindowOpen = windowOpen,
        hasShown = shown,
        isShowing = showing,
    )

    @Test
    fun doesNotRequestAdsOnIneligibleLaunchesOrWarmReturns() {
        val launchGate = AppOpenLaunchGate()
        val first = launchGate.register(0)
        val second = launchGate.register(1)
        val third = launchGate.register(2)
        assertFalse(canLoad(eligible = first.isEligible))
        assertFalse(canLoad(eligible = second.isEligible))
        assertTrue(canLoad(eligible = third.isEligible))
        // Vuelta desde background: el cold-start gate no reabre la ventana.
        assertFalse(canLoad(windowOpen = false))
    }

    @Test
    fun requestsAdsOnlyWithConsentEligibleWindowAndNotShown() {
        assertTrue(canLoad())
        assertFalse(canLoad(adsEnabled = false))
        assertFalse(canLoad(canLoadAds = false))
        assertFalse(canLoad(shown = true))
        assertFalse(canLoad(showing = true))
    }

    @Test
    fun discardsLoadedAdWhenWindowClosesConsentIsRevokedOrAdAlreadyShown() {
        fun canUse(
            canLoadAds: Boolean = true,
            eligible: Boolean = true,
            windowOpen: Boolean = true,
            shown: Boolean = false,
            showing: Boolean = false,
        ): Boolean = AppOpenLoadPolicy.canUseLoadedAd(
            canLoadAds = canLoadAds,
            isLaunchEligible = eligible,
            launchWindowOpen = windowOpen,
            hasShown = shown,
            isShowing = showing,
        )

        assertTrue(canUse())
        assertFalse(canUse(windowOpen = false))
        assertFalse(canUse(canLoadAds = false))
        assertFalse(canUse(shown = true))
        assertFalse(canUse(showing = true))
        assertFalse(canUse(eligible = false))
    }
}
