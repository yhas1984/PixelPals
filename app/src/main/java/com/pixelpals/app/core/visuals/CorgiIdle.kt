package com.pixelpals.app.core.visuals

import android.graphics.Canvas
import android.graphics.RectF
import com.pixelpals.app.core.stage.PetStage
import kotlin.math.PI
import kotlin.math.sin

/** Rigid joints in the original standing cell. Keep a small overlap under the stationary fur. */
internal class CorgiIdle(stage: PetStage) {
    private val puppy = stage == PetStage.BABY
    private val tail = if (puppy) RectF(38f, 148f, 91f, 179f) else RectF(30f, 112f, 72f, 161f)
    private val ear = if (puppy) RectF(143f, 55f, 206f, 101f) else RectF(168f, 53f, 215f, 101f)
    private val tailPivot = if (puppy) 73f else 61f

    inline fun draw(canvas: Canvas, target: RectF, seconds: Float, drawCell: () -> Unit): Unit {
        val t = seconds % (if (puppy) 2.4f else 3.2f)
        val wag = burst(t, if (puppy) .88f else 1.12f, 2) * (if (puppy) 14f else 11f)
        val twitch = burst(t - 1.24f, .43f, 1) * 7f
        if (wag == 0f && twitch == 0f) {
            drawCell()
            return
        }
        canvas.save()
        val scale = target.width() / 256f
        val joint = if (wag != 0f) tail else ear
        val left = target.left + scale * joint.left
        val right = target.left + scale * joint.right
        val top = target.top + scale * joint.top
        val bottom = target.top + scale * joint.bottom
        val pivot = target.left + scale * (if (wag != 0f) tailPivot else ear.centerX())
        canvas.save()
        canvas.rotate(if (wag != 0f) wag else twitch, pivot, bottom)
        canvas.clipRect(left, top, right, bottom + 5f * scale)
        drawCell()
        canvas.restore()
        canvas.clipOutRect(left, top, right, bottom)
        drawCell()
        canvas.restore()
    }

    private fun burst(t: Float, duration: Float, cycles: Int): Float {
        if (t <= 0f || t >= duration) return 0f
        val angle = PI.toFloat() * t / duration
        return sin(angle) * sin(angle * 2f * cycles)
    }
}
