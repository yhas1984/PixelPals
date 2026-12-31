package com.pixelpals.app.core.ads

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ConsentUpdateTest {
    private val update: ConsentUpdate = ConsentUpdate()
    private fun access(allowed: Boolean, options: Boolean = false): ConsentAccess =
        update.access(canLoadAds = allowed, showingOptions = false, optionsRequired = options)

    @Test fun previousDecisionIsUsableAfterAnErrorOnlyWhenTheSdkStillAllowsAds(): Unit {
        assertFalse(update.started)
        assertEquals(ConsentAccess.CHECKING, access(true))
        update.begin()
        assertEquals(ConsentAccess.CHECKING, access(true))
        update.finish(success = false, now = 100L)
        assertTrue(update.started)
        assertFalse(update.completed)
        assertFalse(update.gathering)
        assertEquals(ConsentAccess.READY, access(true))
        assertFalse(update.claimRetry(access(true), 90_000L, true))
        assertEquals(ConsentAccess.RETRY, access(false))
    }

    @Test fun periodicChecksRetryOnceAfterTheDelayAndNeverDuringARequest(): Unit {
        update.begin()
        update.finish(success = false, now = 100L)
        assertFalse(update.claimRetry(access(false), 15_099L, false))
        assertTrue(update.claimRetry(access(false), 15_100L, false))
        update.begin()
        assertFalse(update.claimRetry(access(false), 15_200L, true))
        update.finish(success = false, now = 15_300L)
        assertFalse(update.claimRetry(access(false), 90_000L, true))
        assertEquals(ConsentAccess.RETRY, access(false))
        update.begin()
        update.finish(success = true, now = 91_000L)
        assertEquals(ConsentAccess.READY, access(true))
    }

    @Test fun reconnectionCanRecoverAnUnresolvedErrorWithoutWaitingForTheTimer(): Unit {
        update.begin()
        update.finish(success = false, now = 100L)
        assertTrue(update.claimRetry(access(false), 105L, true))
        assertFalse(update.claimRetry(access(false), 106L, true))
    }

    @Test fun successfulPrivacyCheckDoesNotMeanPermissionOrAnInvitationToRetry(): Unit {
        update.begin()
        update.finish(success = true, now = 1L)
        assertEquals(ConsentAccess.RESTRICTED, access(false))
        assertEquals(ConsentAccess.OPTIONS, access(false, options = true))
        assertFalse(update.claimRetry(access(false, options = true), 80_000L, true))
        assertEquals(ConsentAccess.CHECKING, update.access(true, showingOptions = true, optionsRequired = true))
        assertEquals(ConsentAccess.READY, access(true, options = true))
    }
}
