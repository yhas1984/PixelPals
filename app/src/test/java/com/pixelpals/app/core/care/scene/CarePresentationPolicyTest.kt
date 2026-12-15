package com.pixelpals.app.core.care.scene

import org.junit.Assert.assertEquals
import org.junit.Test

class CarePresentationPolicyTest {
    @Test fun availableAssetsUseAnimatedScene(): Unit {
        assertEquals(CarePresentation.SCENE,
            CarePresentationPolicy.decide(assetsAvailable = true, loadFailed = false))
    }

    @Test fun missingAssetsUseFunctionalFallback(): Unit {
        assertEquals(CarePresentation.FALLBACK,
            CarePresentationPolicy.decide(assetsAvailable = false, loadFailed = false))
    }

    @Test fun overlayWithScenesAndAssetsUsesAnimatedScene(): Unit {
        assertEquals(CarePresentation.SCENE,
            OverlayCarePolicy.decide(scenesEnabled = true, assetsAvailable = true))
    }

    @Test fun overlayOrdinaryReleaseUsesFunctionalFallback(): Unit {
        // 2.6.0 regression: ordinary release has no scenes flag and no care
        // assets, but the cloud must still appear with functional care.
        assertEquals(CarePresentation.FALLBACK,
            OverlayCarePolicy.decide(scenesEnabled = false, assetsAvailable = false))
        assertEquals(CarePresentation.FALLBACK,
            OverlayCarePolicy.decide(scenesEnabled = false, assetsAvailable = true))
        assertEquals(CarePresentation.FALLBACK,
            OverlayCarePolicy.decide(scenesEnabled = true, assetsAvailable = false))
    }

    @Test fun failedLoadUsesFunctionalFallback(): Unit {
        assertEquals(CarePresentation.FALLBACK,
            CarePresentationPolicy.decide(assetsAvailable = true, loadFailed = true))
        assertEquals(CarePresentation.FALLBACK,
            CarePresentationPolicy.decide(assetsAvailable = false, loadFailed = true))
    }
}
