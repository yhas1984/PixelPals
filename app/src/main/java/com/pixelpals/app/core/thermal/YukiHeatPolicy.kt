package com.pixelpals.app.core.thermal

import com.pixelpals.app.core.runtime.pets.YukiRuntimeDefinition

/** Pure mapping from the two device signals to the shared Yuki heat input. */
object YukiHeatPolicy {
    /** Same value as android.os.PowerManager.THERMAL_STATUS_LIGHT (API 29+). */
    const val HOT_THERMAL_STATUS: Int = 1

    /**
     * Returns the temperature the hysteresis sees. A thermal alert from the
     * system counts as at least the melt entry threshold so a hot device can
     * melt Yuki even when the battery sensor is not that warm.
     */
    fun effectiveTemperatureCelsius(batteryCelsius: Float?, thermalStatus: Int): Float? {
        val battery: Float? = batteryCelsius?.takeIf(Float::isFinite)
        if (thermalStatus >= HOT_THERMAL_STATUS) {
            return maxOf(battery ?: Float.NEGATIVE_INFINITY, YukiRuntimeDefinition.MELT_ENTER_CELSIUS + .5f)
        }
        return battery
    }

    fun isSystemHot(thermalStatus: Int): Boolean = thermalStatus >= HOT_THERMAL_STATUS
}