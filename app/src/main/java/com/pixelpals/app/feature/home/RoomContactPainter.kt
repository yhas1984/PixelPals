package com.pixelpals.app.feature.home

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import com.pixelpals.app.core.domain.PetType
import kotlin.math.sin

/** A short link from the pose to its actual target, in room coordinates. */
internal class RoomContactPainter {
    private val stroke: Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val curve: Path = Path()
    private val leaf = Paint(Paint.ANTI_ALIAS_FLAG)

    fun drawPuff(canvas: Canvas, mouthX: Float, mouthY: Float, hubX: Float, wheel: TaroPinwheelPlay) {
        val p = wheel.puff
        val reach = (p * 5.4f).coerceAtMost(1f)
        val x = mouthX + 3f
        val y = mouthY - 2f
        val tipX = x + (hubX - wheel.radius * .46f - x) * reach
        val tipY = y + (wheel.hubY - wheel.radius * .56f - y) * reach
        val alpha = (230f * sin(p * Math.PI).toFloat()).toInt()
        for (i in -1..1) {
            val bend = i * 7f + 4f * sin(p * 8f + i)
            curve.rewind()
            curve.moveTo(x + 2f, y + i * 3f)
            curve.cubicTo(x + (tipX - x) * .38f, y + bend,
                tipX - 18f, tipY - 5f + bend, tipX, tipY + 10f * i)
            stroke.color = 0xff368b89.toInt()
            stroke.alpha = alpha / 2
            stroke.strokeWidth = 5f
            canvas.drawPath(curve, stroke)
            stroke.color = 0xfffffbe0.toInt()
            stroke.alpha = alpha
            stroke.strokeWidth = 2.8f
            canvas.drawPath(curve, stroke)
        }
    }

    private fun drawBreeze(canvas: Canvas, wheel: TaroPinwheelPlay) {
        val x = wheel.hubX
        val y = wheel.hubY
        if (wheel.offering) {
            val pulse = ((wheel.seconds - 2.4f) * 1.8f) % 1f
            val radius = wheel.radius + 3f + 16f * pulse
            stroke.color = 0xff477d67.toInt()
            stroke.alpha = (135 * (1f - pulse)).toInt()
            stroke.strokeWidth = 7f
            canvas.drawCircle(x, y, radius, stroke)
            stroke.color = 0xffffee99.toInt()
            stroke.alpha = (250 * (1f - pulse)).toInt()
            stroke.strokeWidth = 4f
            canvas.drawCircle(x, y, radius, stroke)
        }
        // Return over the head as the hatchling ducks and the adult looks up.
        if (wheel.breeze <= 0f || wheel.breeze >= 1f) return
        for (i in 0..2) {
            val t = (wheel.breeze * 1.32f - i * .15f).coerceIn(0f, 1f)
            if (t <= 0f || t >= 1f) continue
            val arc = sin(t * Math.PI).toFloat()
            val dx = wheel.leafTravel * (t * .84f + .065f * sin(t * 7f + i))
            val dy = -wheel.radius * .75f - (wheel.leafRise + i * 18f) * arc + 15f * t
            canvas.save()
            canvas.translate(x + dx, y + dy)
            canvas.rotate(wheel.side * (t * 270f + 40f * i))
            leaf.color = if (i == 1) 0xffffc349.toInt() else 0xff689736.toInt()
            leaf.alpha = (255f * arc).toInt()
            curve.rewind()
            curve.moveTo(-14f, 0f)
            curve.quadTo(1f, -14f, 14f, -2f)
            curve.quadTo(3f, 12f, -14f, 0f)
            canvas.drawPath(curve, leaf)
            stroke.color = 0xfffff0aa.toInt()
            stroke.alpha = leaf.alpha
            stroke.strokeWidth = 2f
            canvas.drawLine(-10f, 0f, 6f, 0f, stroke)
            canvas.restore()
        }
    }

    fun draw(canvas: Canvas, pet: PetType, play: RoomObjectPlay): Unit {
        play.pinwheel?.let { drawBreeze(canvas, it); return }
        val pose: HabitatEncounter = play.pose
        val x: Float = play.center + play.dx
        val y: Float = play.ground - 88f + play.dy
        if (pet == PetType.TELA) {
            stroke.color = 0xfffff2cd.toInt()
            stroke.alpha = (215f * pose.attention).toInt()
            stroke.strokeWidth = 3.2f
            curve.rewind()
            curve.moveTo(pose.x, pose.y)
            curve.quadTo((pose.x + x) * .5f + 28f * (1f - pose.beat), (pose.y + y) * .5f, x, y)
            canvas.drawPath(curve, stroke)
        } else if (play.spinning || pet == PetType.MOKI && play.item.decorationId == "ball") {
            val reach: Float = pose.x + play.lean + pose.side * pose.size * .19f
            val height: Float = pose.y - pose.size * .48f - pose.lift
            stroke.color = 0xfffffbdc.toInt()
            stroke.strokeWidth = 3f
            stroke.alpha = (215f * pose.beat).toInt()
            for (i in 0..1) {
                val dy: Float = i * 10f
                curve.rewind()
                curve.moveTo(reach, height + dy)
                curve.quadTo((reach + x) * .5f, height - 19f + dy, x - pose.side * 25f, y + dy)
                canvas.drawPath(curve, stroke)
            }
        }
    }
}
