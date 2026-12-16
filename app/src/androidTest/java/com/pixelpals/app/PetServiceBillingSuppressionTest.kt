package com.pixelpals.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.pixelpals.app.feature.overlay.behavior.OverlayVisibilityPolicy
import com.pixelpals.app.feature.overlay.behavior.OverlayVisibilityState
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * M4: la bandera de checkout de Google Play (que activa y libera
 * GooglePlayBillingRepository en todos los caminos) suprime el overlay y la nube
 * de cuidados sin tocar el resto de causas de ocultación.
 */
@RunWith(AndroidJUnit4::class)
class PetServiceBillingSuppressionTest {
    private lateinit var context: Context
    private var previousActive: Boolean = false

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        previousActive = PetService.isBillingFlowActive
        PetService.setBillingFlowActive(context, false)
    }

    @After
    fun tearDown() {
        PetService.setBillingFlowActive(context, previousActive)
    }

    @Test
    fun billingFlowFlagRoundTripsAndIsIdempotent() {
        assertFalse(PetService.isBillingFlowActive)
        PetService.setBillingFlowActive(context, true)
        assertTrue(PetService.isBillingFlowActive)
        PetService.setBillingFlowActive(context, true)
        assertTrue("Activar dos veces debe mantener la supresión", PetService.isBillingFlowActive)
        PetService.setBillingFlowActive(context, false)
        assertFalse(PetService.isBillingFlowActive)
        PetService.setBillingFlowActive(context, false)
        assertFalse("Liberar dos veces no debe reactivar la supresión", PetService.isBillingFlowActive)
    }

    @Test
    fun activeBillingFlowHidesOverlayAndCareCloudWhenTheRestOfPolicyAllowsVisibility() {
        val visibleState: OverlayVisibilityState = OverlayVisibilityState(
            onExpedition = false,
            manuallyHidden = false,
            screenOn = true,
            keyguardLocked = false,
            careRoomVisible = false,
            ownAppForeground = false,
            billingFlowActive = false,
            hasUsageAccess = false,
            launcherForeground = null,
        )
        assertTrue("Sin checkout la política permite mostrar la mascota", OverlayVisibilityPolicy.shouldShow(visibleState))

        PetService.setBillingFlowActive(context, true)
        val billingState: OverlayVisibilityState = visibleState.copy(
            billingFlowActive = PetService.isBillingFlowActive,
        )
        assertFalse(
            "Con checkout activo shouldShowPetForPolicy debe ser false",
            OverlayVisibilityPolicy.shouldShow(billingState),
        )
        assertFalse(
            "Con checkout activo también se oculta la nube de cuidados (effectiveVisible)",
            OverlayVisibilityPolicy.effectiveVisible(billingState, visible = true),
        )

        PetService.setBillingFlowActive(context, false)
        assertTrue(
            "Al volver de Play se reevalúa y la política vuelve a permitir el overlay",
            OverlayVisibilityPolicy.shouldShow(visibleState.copy(billingFlowActive = PetService.isBillingFlowActive)),
        )
    }

    @Test
    fun activeBillingFlowHidesEvenWithUsageAccessOnTheLauncher() {
        val launcherState: OverlayVisibilityState = OverlayVisibilityState(
            hasUsageAccess = true,
            launcherForeground = true,
        )
        assertTrue(OverlayVisibilityPolicy.shouldShow(launcherState))
        PetService.setBillingFlowActive(context, true)
        assertFalse(
            "El checkout de Play se suprime independientemente del acceso de uso",
            OverlayVisibilityPolicy.shouldShow(launcherState.copy(billingFlowActive = PetService.isBillingFlowActive)),
        )
    }
}
