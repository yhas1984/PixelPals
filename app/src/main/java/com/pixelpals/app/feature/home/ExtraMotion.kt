package com.pixelpals.app.feature.home

import com.pixelpals.app.data.catalog.CosmeticEffect
import com.pixelpals.app.data.catalog.CosmeticEquipment
import kotlin.math.abs
import kotlin.math.hypot

/** Bounded history in room or screen coordinates, sampled only after actual displacement. */
internal class ExtraMotion {
    var touch: CosmeticEffect.Touch? = null
        private set
    var trail: CosmeticEffect.Trail? = null
        private set
    var side: Float = 1f
        private set
    var direction: Float = 1f
        private set
    val xs = FloatArray(3)
    val ys = FloatArray(3)
    val timestamps = LongArray(3)
    var count: Int = 0
        private set
    var step: Int = 0
        private set
    private var start: Long = -1
    private var anchorX: Float = Float.NaN
    private var anchorY: Float = Float.NaN
    private var lastTime: Long = -1
    private var previousSize: Float = 0f

    fun configure(equipment: CosmeticEquipment) {
        touch = (equipment.touch?.effect as? CosmeticEffect.TouchEffect)?.style
        trail = (equipment.trail?.effect as? CosmeticEffect.TrailEffect)?.style
        reset()
    }

    fun reset() {
        start = -1
        clearTrail()
    }

    fun clearTrail() {
        count = 0
        step = 0
        anchorX = Float.NaN
        lastTime = -1
    }

    fun trigger(event: CosmeticEffect.Trigger, onLeft: Boolean, now: Long): Boolean {
        if (touch?.trigger != event) return false
        side = if (onLeft) -1f else 1f
        start = now
        return true
    }

    // Drawing time is the timestamp of this traversal, not the instant the CPU
    // happened to reach a particular layer. Input can arrive just after its vsync.
    fun frameTime(drawingMs: Long): Long = maxOf(drawingMs, start, lastTime)

    fun progress(now: Long): Float {
        val style = touch ?: return 1f
        if (start < 0 || now < start) return 1f
        return ((now - start).toFloat() / style.durationMs).coerceAtMost(1f)
    }

    fun active(now: Long): Boolean = progress(now) < 1f ||
        (count > 0 && now - timestamps[0] < (trail?.durationMs ?: 0))

    fun sample(x: Float, y: Float, size: Float, now: Long) {
        val style = trail ?: return
        // Preserve the last anchor and expire real marks, but never transform a stationary empty trail.
        if (count == 0 && x == anchorX && y == anchorY && size == previousSize) {
            if (now < lastTime || now - lastTime > 250L) step = 0
            lastTime = now
            return
        }
        val dx = x - anchorX
        val distance = hypot(dx, y - anchorY)
        val reversed = count > 0 && dx * direction < -size * .035f
        if (lastTime < 0 || now < lastTime || now - lastTime > 250L || abs(size - previousSize) > .01f ||
            distance > size * .65f || reversed) {
            clearTrail()
            anchorX = x
            anchorY = y
            previousSize = size
        } else if (distance >= size * (if (style == CosmeticEffect.Trail.COMET) .055f else .09f)) {
            if (abs(dx) > size * .01f) direction = if (dx > 0f) 1f else -1f
            count = minOf(count + 1, xs.size)
            for (i in count - 1 downTo 1) {
                xs[i] = xs[i - 1]
                ys[i] = ys[i - 1]
                timestamps[i] = timestamps[i - 1]
            }
            xs[0] = anchorX
            ys[0] = anchorY
            timestamps[0] = now
            step++
            anchorX = x
            anchorY = y
        }
        lastTime = now
        while (count > 0 && now - timestamps[count - 1] >= style.durationMs) count--
    }
}
