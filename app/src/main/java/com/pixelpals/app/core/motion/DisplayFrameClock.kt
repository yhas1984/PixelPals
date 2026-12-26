package com.pixelpals.app.core.motion

import android.view.Choreographer

/** One main-thread callback per visible host, aligned to display frames even after slow draws. */
internal class DisplayFrameClock(private val advance: (Long) -> Unit) : Choreographer.FrameCallback {
    private val frames by lazy { Choreographer.getInstance() }
    var queued = false
        private set
    private var last = 0L
    private var interval = 0L

    fun schedule(intervalMs: Long = 0L) {
        if (queued) return
        interval = intervalMs
        queued = true
        post()
    }

    private fun post() {
        // Request the vsync just before the target, accounting for work already done in this frame.
        val delay = FrameCadence.delayMs(interval, last, System.nanoTime())
        if (delay == 0L) frames.postFrameCallback(this) else frames.postFrameCallbackDelayed(this, delay)
    }

    override fun doFrame(frameTimeNanos: Long) {
        if (!queued) return
        if (!FrameCadence.due(interval, last, frameTimeNanos)) {
            post()
            return
        }
        queued = false
        last = frameTimeNanos
        advance(frameTimeNanos)
    }

    /** Wake a quiet animation for input without losing elapsed simulation time. */
    fun expedite() {
        if (!queued || interval <= FrameCadence.ACTIVE) return
        frames.removeFrameCallback(this)
        interval = 0L
        post()
    }

    fun cancel() {
        if (queued) frames.removeFrameCallback(this)
        queued = false
        last = 0L
    }
}
