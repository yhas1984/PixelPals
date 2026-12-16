package com.pixelpals.app.core.ads

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppOpenColdStartGateTest {
    @Test
    fun opensWindowOnlyOnTheFirstForeground() {
        val gate: AppOpenColdStartGate = AppOpenColdStartGate()
        assertTrue(gate.shouldOpenWindow())
        assertFalse(gate.shouldOpenWindow())
        assertFalse(gate.shouldOpenWindow())
    }
}
