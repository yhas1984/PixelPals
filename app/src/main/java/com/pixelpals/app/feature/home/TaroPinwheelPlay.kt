package com.pixelpals.app.feature.home

import com.pixelpals.app.R
import com.pixelpals.app.core.motion.GroundGait
import com.pixelpals.app.core.stage.PetStage
import kotlin.math.hypot

/** The wheel stays in its slot. A puff and an optional tap each impart a finite impulse. */
internal class TaroPinwheelPlay(
    stage: PetStage,
    centerX: Float,
    centerY: Float,
    starter: Boolean,
    private val pose: HabitatEncounter,
) : RoomInvitation {
    val baby = stage == PetStage.BABY
    // Same 192-unit illustration and axle as PinwheelArtwork, fitted into a 145-unit slot.
    val hubX = centerX + ((if (starter) 94f else 98f) - 96f) * 145f / 192f
    val hubY = centerY + ((if (starter) 62f else 76f) - 96f) * 145f / 192f
    val radius = if (starter) 41f else 51f
    val seconds: Float get() = pose.progress * LENGTH
    val duration = LENGTH * if (baby) 1.10f else 1f
    val side: Float get() = pose.side
    val leafTravel: Float get() = pose.x - hubX
    val leafRise: Float get() = (pose.size * .96f - (pose.y - hubY)).coerceAtLeast(92f)
    private var tappedAt = Float.NaN
    val answered: Boolean get() = !tappedAt.isNaN()
    private val response: Float get() = seconds - if (answered) tappedAt else TIMEOUT
    val offering: Boolean get() = pose.active && seconds >= 2.40f && response < 0f && !answered
    override val invitationLabel: Int? get() = if (offering) R.string.home_spin_with_taro else null
    override fun invitationContains(x: Float, y: Float) = offering && hypot(x - hubX, y - hubY) <= 68f
    override fun answerInvitation(): Boolean {
        if (!offering) return false
        tappedAt = seconds
        return true
    }

    fun advance(seconds: Float) {
        pose.advance(seconds, duration)
        if (answered && response >= 2.60f) pose.cancel()
    }

    /** Integrate a short acceleration followed by a longer coast, independent of render frequency. */
    private fun spin(elapsed: Float, length: Float): Float {
        val t = (elapsed / length).coerceIn(0f, 1f)
        return if (t < .20f) t * t / .20f else 1f - (1f - t) * (1f - t) / .80f
    }

    val rotation: Float get() {
        val first = spin(seconds - .98f, 1.80f) * if (baby) 360f else 720f
        val second = if (answered) 720f * spin(response, 2.04f) else 0f
        return side * (first + second)
    }
    val puff: Float get() = ((seconds - .88f) / .54f).coerceIn(0f, 1f)
    val breeze: Float get() = if (answered) (response / 1.95f).coerceIn(0f, 1f) else 0f
    val lean: Float get() {
        val inhale = GroundGait.progress(seconds - .18f, .52f)
        val exhale = GroundGait.progress(seconds - .70f, .36f)
        val settle = GroundGait.progress(seconds - 1.18f, .50f)
        return side * pose.size * (-.023f * inhale + .046f * exhale - .023f * settle)
    }

    // M12 and M13 bridge the side and front poses, including the Gardener hat.
    val frame: Int get() = when {
        seconds < .18f -> 0
        seconds < .41f -> 36
        seconds < .64f -> 37
        seconds < .88f -> 28
        seconds < 1.43f -> 16
        seconds < 1.67f -> 39
        seconds < 1.90f -> 36
        seconds < 2.05f -> 12
        seconds < 2.22f -> 13
        seconds < 2.40f -> 24
        response < 0f -> when {
            seconds < 2.85f -> 25
            seconds < 3.16f -> 24
            seconds < 3.56f -> 25
            else -> 24
        }
        response < .18f -> if (answered) 27 else 24
        response < .32f -> 13
        response < .46f -> 12
        !answered -> when {
            response < .78f -> 36
            response < 1.04f -> 37
            response < 1.42f -> 38
            response < 1.77f -> 37
            response < 2.07f -> 36
            response < 2.35f -> 39
            else -> 0
        }
        baby -> when {
            response < .62f -> 16
            response < .79f -> 17
            response < .95f -> 18
            response < 1.20f -> 19
            response < 1.46f -> 20
            response < 1.67f -> 21
            response < 1.86f -> 22
            response < 2.07f -> 23
            response < 2.37f -> 36
            else -> 0
        }
        response < .68f -> 36
        response < .91f -> 37
        response < 1.18f -> 38
        response < 1.43f -> 37
        response < 1.68f -> 36
        response < 1.90f -> 39
        response < 2.16f -> 29
        response < 2.40f -> 28
        else -> 0
    }

    private companion object {
        const val TIMEOUT = 4.12f
        const val LENGTH = TIMEOUT + 2.60f
    }
}
