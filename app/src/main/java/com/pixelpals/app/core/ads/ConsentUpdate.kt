package com.pixelpals.app.core.ads

/** A failed refresh still counts as a request. Only UMP can authorize a previous decision. */
internal class ConsentUpdate {
    private enum class Phase { NEW, REQUESTING, FAILED, COMPLETE }

    private var phase: Phase = Phase.NEW
    private var nextRetryAt: Long = Long.MAX_VALUE
    private var automaticRetryUsed: Boolean = false

    val started: Boolean get() = phase != Phase.NEW
    val gathering: Boolean get() = phase == Phase.REQUESTING
    val completed: Boolean get() = phase == Phase.COMPLETE

    fun begin(): Unit {
        phase = Phase.REQUESTING
    }

    fun finish(success: Boolean, now: Long): Unit {
        phase = if (success) Phase.COMPLETE else Phase.FAILED
        nextRetryAt = now + RETRY_DELAY_MS
    }

    fun access(canLoadAds: Boolean, showingOptions: Boolean, optionsRequired: Boolean): ConsentAccess = when {
        showingOptions || gathering || !started -> ConsentAccess.CHECKING
        canLoadAds -> ConsentAccess.READY
        phase == Phase.FAILED -> ConsentAccess.RETRY
        optionsRequired -> ConsentAccess.OPTIONS
        else -> ConsentAccess.RESTRICTED
    }

    /** At most one automatic retry per process. Manual retries still go through gatherConsent. */
    fun claimRetry(access: ConsentAccess, now: Long, reconnected: Boolean): Boolean {
        if (phase != Phase.FAILED || access != ConsentAccess.RETRY || automaticRetryUsed) return false
        if (!reconnected && now < nextRetryAt) return false
        automaticRetryUsed = true
        return true
    }

    private companion object {
        const val RETRY_DELAY_MS: Long = 15_000L
    }
}

internal enum class ConsentAccess { CHECKING, READY, RETRY, OPTIONS, RESTRICTED }
