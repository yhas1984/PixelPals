package com.pixelpals.app.core.motion

/** Wall time controls animation speed. The interval only limits how often we draw. */
internal object FrameCadence {
    const val ACTIVE = 16L
    const val AMBIENT = 33L
    private const val NS_PER_MS = 1_000_000L

    fun due(intervalMs: Long, last: Long, frame: Long): Boolean =
        last == 0L || intervalMs <= 0L || frame - last >= (intervalMs - 1) * NS_PER_MS

    fun delayMs(intervalMs: Long, last: Long, now: Long): Long {
        if (intervalMs <= ACTIVE || last == 0L) return 0L
        return (intervalMs - 9 - (now - last).coerceAtLeast(0L) / NS_PER_MS).coerceAtLeast(0L)
    }

    fun homeInterval(quietDelay: Long, interacting: Boolean, calm: Boolean, restingOnWeb: Boolean = false): Long = when {
        interacting -> ACTIVE
        quietDelay >= 80L || restingOnWeb -> 83L
        quietDelay > 0L || calm -> AMBIENT
        else -> ACTIVE
    }
}
