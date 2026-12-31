package com.pixelpals.app.core.motion

/** Wall time controls animation speed. The interval only limits how often we draw. */
internal object FrameCadence {
    const val ACTIVE = 16L
    const val AMBIENT = 33L
    private const val NS_PER_MS = 1_000_000L

    fun due(intervalMs: Long, last: Long, frame: Long): Boolean =
        last == 0L || intervalMs <= 0L || frame - last >= (intervalMs - 1) * NS_PER_MS

    // Keep a 30 Hz phase if Android delivered a frame up to one 120 Hz pulse late.
    // Always advance the simulation by the real elapsed time. After a stall or a cadence
    // change, rebase instead of trying to draw several missed frames in quick succession.
    fun ambientAnchor(previous: Long, frame: Long): Long {
        val target = previous + 1_000_000_000L / 30
        return if (previous != 0L && frame - target in -NS_PER_MS..8_500_000L) minOf(frame, target) else frame
    }

    fun delayMs(intervalMs: Long, last: Long, now: Long): Long {
        if (intervalMs <= ACTIVE || last == 0L) return 0L
        return (intervalMs - 9 - (now - last).coerceAtLeast(0L) / NS_PER_MS).coerceAtLeast(0L)
    }

    // CompanionMotion cruises at 85 * tempo. A fixed 60 threshold would miss the
    // messenger's normal glide (85 * 0.7), even at full speed.
    fun calmTravel(speed: Float, tempo: Float, detailedTravel: Boolean): Boolean =
        speed <= if (detailedTravel) 60f * tempo else 160f

    fun homeInterval(quietDelay: Long, interacting: Boolean, calm: Boolean,
                     restingOnWeb: Boolean = false, animateWebPause: Boolean = false): Long = when {
        interacting -> ACTIVE
        quietDelay >= 80L -> 83L
        // A brief pause on the silk keeps moving wings at 15 Hz. Sleep stays at 12 Hz.
        restingOnWeb && animateWebPause -> 66L
        restingOnWeb -> 83L
        quietDelay > 0L || calm -> AMBIENT
        else -> ACTIVE
    }
}
