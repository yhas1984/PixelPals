package com.pixelpals.app.core.motion

import com.pixelpals.app.core.stage.PetStage

/** A single clock for the paws, flight and window position. Time in seconds. */
internal class CorgiLeap(stage: PetStage) {
    private val puppy = stage == PetStage.BABY
    val flight: Float = if (puppy) .495f else .610f
    val duration: Float = .86f + flight
    val reach: Float = if (puppy) 1.09f else 1.26f
    private val height: Float = if (puppy) .26f else .345f
    fun travel(t: Float): Float = ((t - .55f) / flight).coerceIn(0f, 1f)
    fun lift(t: Float): Float {
        val u = travel(t)
        return height * 4f * u * (1f - u)
    }
    fun frame(t: Float): Int = when {
        t < .18f -> 6
        t < .475f -> 0
        t < .55f -> 1
        travel(t) < .24f -> 2
        travel(t) < .66f -> 3
        travel(t) < 1f -> 4
        t < .69f + flight -> 5
        t < duration -> 0
        else -> 6
    }
}
