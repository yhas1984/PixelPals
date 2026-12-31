package com.pixelpals.app.core.motion

import android.view.Choreographer

/** One main-thread callback per visible host, aligned to display frames even after slow draws. */
internal class DisplayFrameClock(private val advance: (Long) -> Unit) : Choreographer.FrameCallback {
    private val frames by lazy { Choreographer.getInstance() }
    var queued = false
        private set
    private var last = 0L
    private var anchor = 0L
    private var aligned = false
    private var interval = 0L

    fun schedule(intervalMs: Long = 0L, alignAmbient: Boolean = false) {
        if (queued) return
        val sync = alignAmbient && intervalMs == FrameCadence.AMBIENT
        if (sync != aligned) anchor = last
        aligned = sync
        interval = intervalMs
        queued = true
        post()
    }

    private fun post() {
        // For continuous motion, follow display pulses instead of arming a timer
        // close to the next pulse. Only the due frame advances physics or redraws.
        // Quiet poses, sleep and reduced motion continue to use delayed callbacks.
        val delay = if (aligned) 0L else FrameCadence.delayMs(interval, anchor, System.nanoTime())
        if (delay == 0L) frames.postFrameCallback(this) else frames.postFrameCallbackDelayed(this, delay)
    }

    override fun doFrame(frameTimeNanos: Long) {
        if (!queued) return
        if (!FrameCadence.due(interval, anchor, frameTimeNanos)) {
            post()
            return
        }
        queued = false
        anchor = if (aligned) FrameCadence.ambientAnchor(anchor, frameTimeNanos) else frameTimeNanos
        last = frameTimeNanos
        advance(frameTimeNanos)
    }

    /** Wake a quiet animation for input without losing elapsed simulation time. */
    fun expedite() {
        if (!queued || interval <= FrameCadence.ACTIVE) return
        frames.removeFrameCallback(this)
        aligned = false
        interval = 0L
        post()
    }

    fun cancel() {
        if (queued) frames.removeFrameCallback(this)
        queued = false
        last = 0L
        anchor = 0L
        aligned = false
    }
}
