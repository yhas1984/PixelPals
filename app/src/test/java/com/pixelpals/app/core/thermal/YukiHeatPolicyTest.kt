package com.pixelpals.app.core.thermal

import com.pixelpals.app.core.runtime.pets.YukiRuntimeDefinition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class YukiHeatPolicyTest {
    @Test fun batteryEntryAndExitThresholdsAreLower() {
        assertEquals(37f, YukiRuntimeDefinition.MELT_ENTER_CELSIUS, 0.0001f)
        assertEquals(35f, YukiRuntimeDefinition.MELT_EXIT_CELSIUS, 0.0001f)
        assertEquals(36.9f, YukiHeatPolicy.effectiveTemperatureCelsius(36.9f, 0)!!, 0.0001f)
        assertEquals(37f, YukiHeatPolicy.effectiveTemperatureCelsius(37f, 0)!!, 0.0001f)
    }

    @Test fun systemThermalAlertCountsAsHotEvenWithCoolBattery() {
        assertFalse(YukiHeatPolicy.isSystemHot(0))
        assertTrue(YukiHeatPolicy.isSystemHot(1))
        assertTrue(YukiHeatPolicy.isSystemHot(2))
        val effective = YukiHeatPolicy.effectiveTemperatureCelsius(28f, 1)
        assertNotNull(effective)
        assertTrue(effective!! >= YukiRuntimeDefinition.MELT_ENTER_CELSIUS)
    }

    @Test fun systemThermalNoneKeepsTheBatterySignal() {
        assertEquals(28f, YukiHeatPolicy.effectiveTemperatureCelsius(28f, 0)!!, 0.0001f)
        assertEquals(39f, YukiHeatPolicy.effectiveTemperatureCelsius(39f, 0)!!, 0.0001f)
        assertNull(YukiHeatPolicy.effectiveTemperatureCelsius(null, 0))
        assertTrue(YukiHeatPolicy.effectiveTemperatureCelsius(Float.NaN, 0) == null)
    }

    @Test fun systemThermalAlertWithoutBatterySensorStillMelts() {
        val effective = YukiHeatPolicy.effectiveTemperatureCelsius(null, 1)
        assertNotNull(effective)
        assertTrue(effective!! >= YukiRuntimeDefinition.MELT_ENTER_CELSIUS)
    }
}