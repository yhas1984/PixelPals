package com.pixelpals.app.core.motion

import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.InstinctChapter.*
import kotlin.math.PI
import kotlin.math.sin

/** One normalized timeline drives the native atlas poses and the object they follow. */
internal class PauseScene(val pet: PetType, val baby: Boolean, val chapter: InstinctChapter) {
    val poses: IntArray = when (pet) {
        PetType.YUKI -> when (chapter) {
            DISCOVERY -> if (baby) intArrayOf(0, 1, 2, 1, 3, 1, 0) else intArrayOf(0, 2, 2, 9, 10, 0)
            PRACTICE -> if (baby) intArrayOf(0, 1, 11, 8, 3, 2, 1, 0) else intArrayOf(0, 2, 9, 9, 10, 3, 0)
            SHARED_PRACTICE -> if (baby) intArrayOf(0, 2, 11, 8, 8, 11, 8, 3, 0) else intArrayOf(0, 1, 9, 8, 9, 9, 10, 0)
            CONFIDENCE -> if (baby) intArrayOf(0, 1, 11, 8, 11, 8, 8, 8, 3, 0) else intArrayOf(0, 2, 9, 8, 8, 8, 9, 10, 0)
        }
        PetType.MENTA -> when (chapter) {
            DISCOVERY -> if (baby) intArrayOf(0, 1, 3, 1, 2, 1, 0) else intArrayOf(0, 2, 1, 1, 0)
            PRACTICE -> if (baby) intArrayOf(0, 2, 1, 3, 2, 1, 2, 0) else intArrayOf(0, 1, 2, 1, 3, 0)
            SHARED_PRACTICE -> if (baby) intArrayOf(0, 1, 2, 1, 2, 3, 1, 2, 0) else intArrayOf(0, 2, 1, 2, 1, 2, 3, 0)
            CONFIDENCE -> if (baby) intArrayOf(0, 2, 1, 2, 3, 1, 1, 3, 0) else intArrayOf(0, 1, 2, 3, 2, 2, 1, 0)
        }
        PetType.TELA -> when (chapter) {
            DISCOVERY -> if (baby) intArrayOf(0, 1, 2, 33, 1, 0) else intArrayOf(0, 2, 1, 3, 0)
            PRACTICE -> if (baby) intArrayOf(0, 1, 33, 2, 1, 33, 2, 0) else intArrayOf(0, 2, 3, 2, 33, 1, 0)
            SHARED_PRACTICE -> if (baby) intArrayOf(0, 2, 33, 1, 2, 1, 33, 2, 0) else intArrayOf(0, 1, 2, 3, 33, 2, 1, 0)
            CONFIDENCE -> if (baby) intArrayOf(0, 1, 33, 2, 33, 1, 2, 33, 1, 0) else intArrayOf(0, 2, 1, 2, 3, 2, 33, 1, 0)
        }
        else -> error("No pause scene for $pet")
    }
    val duration: Float = when (chapter) {
        DISCOVERY -> 2.45f
        PRACTICE -> 2.95f
        SHARED_PRACTICE -> 3.35f
        CONFIDENCE -> 3.85f
    } + (if (baby) .32f else 0f) + (if (pet == PetType.TELA) .35f else 0f)

    // Yuki first watches, misses a toss, then holds a pair and finally a fan of snowflakes.
    val flakes: Int = when (chapter) {
        DISCOVERY, PRACTICE -> 1
        SHARED_PRACTICE -> 2
        CONFIDENCE -> 3
    }
    fun snowHeight(t: Float): Float {
        val catch = GroundGait.progress(t, if (baby) .48f else .38f)
        val lift = GroundGait.progress(t - .46f, .22f)
        return when (chapter) {
            DISCOVERY -> -.42f + .41f * catch + .20f * GroundGait.progress(t - .58f, .33f)
            PRACTICE -> -.42f + .32f * catch - .13f * lift + .52f * GroundGait.progress(t - .65f, .31f)
            SHARED_PRACTICE -> -.42f + .32f * catch - .14f * lift
            CONFIDENCE -> -.42f + .32f * catch - .23f * lift
        }
    }

    // Menta lags the leaf at first. The coils stay planted as the head learns its rhythm.
    fun wave(t: Float): Float {
        val cycles = when (chapter) {
            DISCOVERY -> 1f
            PRACTICE -> if (baby) 2.5f else 2f
            SHARED_PRACTICE -> if (baby) 2f else 1.5f
            CONFIDENCE -> if (baby) 1.5f else 1f
        }
        return sin(t * PI.toFloat() * 2f * cycles)
    }

    fun lean(t: Float): Float {
        val delay = when (chapter) {
            DISCOVERY -> .16f
            PRACTICE -> .10f
            SHARED_PRACTICE -> .04f
            CONFIDENCE -> 0f
        }
        val settle = if (chapter == CONFIDENCE) 1f - GroundGait.progress(t - .34f, .30f) else 1f
        val reach = if (baby) 7f else 4.5f
        return reach * wave((t - delay).coerceAtLeast(0f)) * sin(t * PI.toFloat()) * settle
    }

    // The top of the coil atlas is at y=41 in the baby bank and y=22–25 in the adult bank.
    // Lift before moving inward so the leaf never sweeps across the eyes.
    fun leafY(t: Float): Float = when (chapter) {
        DISCOVERY -> -.40f + .22f * t
        PRACTICE -> -.39f + .63f * t
        SHARED_PRACTICE -> -.38f + .38f * t
        CONFIDENCE -> {
            val crown: Float = if (baby) -.38f else -.45f
            -.21f - .25f * GroundGait.progress(t - .21f, .22f) +
                (.46f + crown) * GroundGait.progress(t - .53f, .17f)
        }
    }

    val strands: Int = when (chapter) {
        DISCOVERY -> 1
        PRACTICE -> 2
        SHARED_PRACTICE -> 3
        CONFIDENCE -> if (baby) 4 else 5
    }
}
