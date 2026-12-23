package com.pixelpals.app.feature.overlay.behavior

import android.graphics.Canvas
import com.pixelpals.app.core.visuals.LumiMagicPainter
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

/** Uses PetView's local coordinates and animation clock, including for hit testing. */
internal class LumiDesktopStar(private val density: Float) {
    private var seconds = 0f
    var active = false
        private set
    private var side = 1f
    private var caughtAt: Float? = null
    private var singleCatch = false
    private var radius = 0f
    var x = 0f
        private set
    var y = 0f
        private set
    val visible: Boolean get() = active && caughtAt == null && radius > 0f

    fun reset() {
        singleCatch = false
        active = false
        side = 1f
        seconds = 0f
        radius = 0f
        caughtAt = null
    }

    fun advance(delta: Float, playing: Boolean) {
        if (!playing && !singleCatch) {
            if (active) reset()
            return
        }
        active = true
        seconds += delta.coerceIn(0f, .1f)
        val caught = caughtAt ?: return
        if (seconds - caught >= HEART_SECONDS) {
            if (singleCatch) return reset()
            caughtAt = null
            side = -side
            radius = 0f
        }
    }

    fun hits(localX: Float, localY: Float): Boolean = visible && hypot(localX - x, localY - y) <= radius

    fun catchStar(once: Boolean = false): Boolean {
        if (!visible) return false
        singleCatch = once
        caughtAt = seconds
        return true
    }

    fun draw(canvas: Canvas, opacity: Float = 1f, orbOnLeft: Boolean? = null) {
        if (!active) return
        val size = min(canvas.width, canvas.height).toFloat()
        if (size <= 0f) return
        val caught = caughtAt
        if (caught != null) {
            LumiMagicPainter.drawAffection(canvas, x, y, size * .72f, (seconds - caught) / HEART_SECONDS)
            return
        }
        // Keep the center free for Lumi's face. Switch sides only between catches.
        val direction = when (orbOnLeft) {
            true -> -1f
            false -> 1f
            null -> side
        }
        x = canvas.width * .5f + direction * size * (.305f + .045f * sin(seconds * 3f))
        y = size * (.18f + .03f * cos(seconds * 4f))
        radius = (24f * density).coerceIn(size * .14f, size * .20f)
        if (opacity < 1f) canvas.saveLayerAlpha(null, (opacity * 255f).toInt().coerceIn(0, 255))
        else canvas.save()
        canvas.translate(x, y)
        val scale = size / 460f
        canvas.scale(scale, scale)
        LumiMagicPainter.drawPlayStar(canvas, 0f, 0f, seconds)
        canvas.restore()
    }

    private companion object {
        const val HEART_SECONDS = .85f
    }
}
