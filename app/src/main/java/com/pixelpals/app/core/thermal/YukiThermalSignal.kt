package com.pixelpals.app.core.thermal

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager

/** Reads the battery and system-thermal signals used by Yuki. */
object YukiThermalSignal {
    fun readEffectiveCelsius(context: Context): Float? =
        YukiHeatPolicy.effectiveTemperatureCelsius(readBatteryCelsius(context), readThermalStatus(context))

    fun readBatteryCelsius(context: Context): Float? {
        return try {
            context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
                ?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
                ?.takeUnless { it == Int.MIN_VALUE }?.div(10f)
        } catch (_: SecurityException) {
            null
        } catch (_: RuntimeException) {
            null
        }
    }

    @Suppress("NewApi")
    fun readThermalStatus(context: Context): Int {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return 0
        return try {
            context.getSystemService(PowerManager::class.java)?.currentThermalStatus ?: 0
        } catch (_: RuntimeException) {
            0
        }
    }
}