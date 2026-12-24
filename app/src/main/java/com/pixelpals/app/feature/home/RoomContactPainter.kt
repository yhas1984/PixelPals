package com.pixelpals.app.feature.home

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import com.pixelpals.app.core.domain.PetType

/** A short link from the pose to its actual target, in room coordinates. */
internal class RoomContactPainter {
    private val stroke: Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val curve: Path = Path()

    fun draw(canvas: Canvas, pet: PetType, play: RoomObjectPlay): Unit {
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
