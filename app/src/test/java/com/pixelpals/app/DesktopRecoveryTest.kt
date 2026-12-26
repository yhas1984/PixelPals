package com.pixelpals.app

import android.app.ApplicationExitInfo
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DesktopRecoveryTest {
    private val loss = DesktopRecovery.Exit(42, ApplicationExitInfo.REASON_LOW_MEMORY, 900L)

    private fun accepts(exit: DesktopRecovery.Exit? = loss, pid: Int? = 42, enabled: Long? = 800L) =
        DesktopRecovery.canResume(exit, pid, enabled, currentPid = 43, now = 1000L, uptime = 500L)

    @Test fun onlyConfirmedLowMemoryIsRecoverable() {
        assertTrue(accepts())
        assertFalse(accepts(null))
        for (reason in listOf(ApplicationExitInfo.REASON_USER_REQUESTED, ApplicationExitInfo.REASON_USER_STOPPED,
            ApplicationExitInfo.REASON_CRASH, ApplicationExitInfo.REASON_ANR, ApplicationExitInfo.REASON_OTHER,
            ApplicationExitInfo.REASON_SIGNALED, ApplicationExitInfo.REASON_UNKNOWN)) {
            assertFalse(accepts(loss.copy(reason = reason)))
        }
    }

    @Test fun noRecoveryAfterHideOrFromAnotherSession() {
        assertFalse(accepts(pid = null))
        assertFalse(accepts(pid = 41))
        assertFalse(accepts(loss.copy(pid = 43), pid = 43))
        assertFalse(accepts(enabled = null))
        assertFalse(accepts(enabled = 950L))
        assertFalse(accepts(loss.copy(timestamp = 499L), enabled = 300L))
        assertFalse(accepts(loss.copy(timestamp = 1001L)))
    }
}
