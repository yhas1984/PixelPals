package com.pixelpals.app.core.motion

/** Session-only timing. A quick switch or repeated resume must not replay a greeting. */
internal class CompanionAbsence {
    private var hiddenAt: Long? = null

    fun hide(nowMs: Long): Unit {
        if (hiddenAt == null) hiddenAt = nowMs
    }

    fun consumeReturn(nowMs: Long): Boolean {
        val since: Long = hiddenAt ?: return false
        clear()
        return nowMs - since >= RETURN_AFTER_MS
    }

    fun clear(): Unit {
        hiddenAt = null
    }

    companion object {
        const val RETURN_AFTER_MS: Long = 60_000L
    }
}
