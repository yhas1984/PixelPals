package com.pixelpals.app.core.motion

import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import kotlin.math.PI
import kotlin.math.sin

/** A learned playtime uses the same planted poses as stories, with its own rhythm and prop. */
internal class PauseRitual(val pet: PetType, stage: PetStage) {
    val baby = stage == PetStage.BABY
    val poses: IntArray = when (pet) {
        PetType.YUKI -> if (baby) intArrayOf(0, 1, 2, 11, 3, 11, 8, 11, 8, 3, 0)
            else intArrayOf(0, 2, 9, 8, 9, 8, 9, 10, 0)
        PetType.MENTA -> if (baby) intArrayOf(0, 1, 2, 3, 1, 2, 1, 3, 2, 1, 0)
            else intArrayOf(0, 2, 3, 1, 2, 2, 1, 3, 0)
        PetType.TELA -> if (baby) intArrayOf(0, 1, 33, 2, 1, 33, 1, 2, 33, 1, 0)
            else intArrayOf(0, 2, 1, 3, 2, 1, 33, 33, 0)
        else -> error("No pause ritual for $pet")
    }
    val duration = if (baby) 4.65f else 4.1f
    private val beats = if (baby) 2f else 1f
    fun wave(t: Float): Float = sin(GroundGait.progress(t - .53f, .37f) * beats * 2f * PI.toFloat())

    // Menta bows as the stem grows, then follows the blossom.
    fun lean(t: Float): Float = if (pet != PetType.MENTA) 0f else
        (if (baby) 5f else 3.5f) * (sin(PI.toFloat() * GroundGait.progress(t, .53f)) + .6f * wave(t))

    val petals = if (baby) 5 else 7
    fun bloom(t: Float): Float = GroundGait.progress(t - (if (baby) .44f else .34f), .22f)

    // The second ball bounces on landing for the younger snowman.
    fun headY(t: Float): Float {
        val bounce = if (baby) .055f * sin(PI.toFloat() * GroundGait.progress(t - .43f, .14f)) else 0f
        return -.29f + .41f * GroundGait.progress(t - .21f, .22f) - bounce
    }

    fun stitches(t: Float): Float = 5f * GroundGait.progress(t - .09f, if (baby) .54f else .44f)
}
