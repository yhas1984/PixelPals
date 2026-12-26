package com.pixelpals.app.feature.home

import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.CarryMotion
import com.pixelpals.app.core.stage.PetStage
import kotlin.math.sqrt

/** Room-space coordinates. The floor stays under the dog as the finger moves up. */
internal class CorgiPickup(stage: PetStage, private val size: Float, motion: CompanionMotion) {
    val carry: CarryMotion = CarryMotion(PetType.CORGI, stage)
    val ground: Float = motion.y
    var x: Float = motion.x
        private set
    var height: Float = 0f
        private set
    var landing: Float = 0f
        private set
    var held: Boolean = true
        private set
    private var offsetX: Float = 0f
    private var originY: Float = 0f
    private var dropHeight: Float = 0f
    private var elapsed: Float = 0f
    private var duration: Float = 0f
    private val pickupHeight: Float = size * .12f

    fun start(fingerX: Float, fingerY: Float, time: Long) {
        held = true
        elapsed = 0f
        landing = 0f
        offsetX = x - fingerX
        originY = fingerY + height
        carry.begin(fingerX, fingerY, time)
    }

    fun move(fingerX: Float, fingerY: Float, time: Long) {
        if (!held) return
        val margin: Float = size * .5f
        x = (fingerX + offsetX).coerceIn(margin, 1000f - margin)
        height = (originY - fingerY).coerceIn(0f, (ground - size - pickupHeight).coerceAtLeast(0f))
        carry.move(fingerX, fingerY, time, size)
    }

    fun elevation(): Float = if (held) height + pickupHeight * (carry.seconds / .16f).coerceAtMost(1f)
        else height

    fun release() {
        if (!held) return
        dropHeight = elevation()
        height = dropHeight
        duration = sqrt(dropHeight / 1450f).coerceAtLeast(.10f)
        held = false
    }

    /** Returns true until the forepaws have taken the weight. */
    fun advance(delta: Float): Boolean {
        if (!held) {
            elapsed += delta
            val progress: Float = (elapsed / duration).coerceAtMost(1f)
            height = dropHeight * (1f - progress * progress)
            landing = (elapsed - duration).coerceAtLeast(0f)
        }
        carry.advance(delta, if (held) 1f else height / (size * .40f))
        return landing < .32f
    }
}
