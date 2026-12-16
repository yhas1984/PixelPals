package com.pixelpals.app.core.ads

/**
 * App Open ads get one presentation window per process launch.
 * A warm foreground return must never re-open it: the person is already
 * using the app and an interstitial-style ad would interrupt them.
 */
class AppOpenColdStartGate {
    private var isForegroundHandled: Boolean = false

    /** Returns true only for the first foreground after this gate is created. */
    fun shouldOpenWindow(): Boolean {
        if (isForegroundHandled) return false
        isForegroundHandled = true
        return true
    }
}
