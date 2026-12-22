package com.pixelpals.app.feature.home

/** A tap adds a short vertical impulse without changing the chase or its landing point. */
internal class ToyBounce(private val height: Float) {
    private var elapsed: Float = DURATION
    val lift: Float get() = height * fractionAt(elapsed)

    fun tap(): Unit {
        if (elapsed >= DURATION) elapsed = 0f
    }

    fun advance(seconds: Float): Unit {
        elapsed = (elapsed + seconds.coerceIn(0f, .1f)).coerceAtMost(DURATION)
    }

    companion object {
        const val DURATION: Float = .34f
        fun fractionAt(seconds: Float): Float {
            val t = (seconds / DURATION).coerceIn(0f, 1f)
            return 4f * t * (1f - t)
        }
    }
}
