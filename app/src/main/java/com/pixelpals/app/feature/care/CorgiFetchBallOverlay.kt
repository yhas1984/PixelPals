package com.pixelpals.app.feature.care

import android.content.Context
import android.graphics.Canvas
import android.view.View
import android.view.WindowManager
import com.pixelpals.app.core.care.scene.CarePoint
import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.care.scene.CorgiFetchPlan
import com.pixelpals.app.core.care.scene.CorgiFetchPose
import kotlin.math.roundToInt

data class CorgiFetchFrame(
    val pet: CarePoint,
    val ball: CarePoint,
    val regularFrame: Int?,
    val facingLeft: Boolean,
    val rotation: Float,
    val toyDecorationId: String? = null,
    val alpha: Float = 1f,
    val bounceScale: Float = 1f,
) {
    companion object {
        fun fromPose(plan: CorgiFetchPlan, pose: CorgiFetchPose, anchors: CarePoseAnchors): CorgiFetchFrame {
            val held: Boolean = pose.isCaught || plan.reducedMotion
            val mouth: CarePoint = CarePoint(
                pose.petX + plan.spriteSize * .5f + plan.direction * (anchors.mouth.x - .5f) * plan.spriteSize * com.pixelpals.app.core.motion.CorgiArtworkScale.CARE_CELL,
                pose.petY + plan.spriteSize * .96f + (anchors.mouth.y - anchors.ground.y) * plan.spriteSize * com.pixelpals.app.core.motion.CorgiArtworkScale.CARE_CELL,
            )
            // Arrive at the actual scaled mouth before changing ownership to a held prop.
            // A fixed rolling endpoint otherwise teleports when the care camera changes.
            val pickup: Float = if (held) 1f else pose.pickupProgress
            val ball: CarePoint = CarePoint(
                pose.ballX + (mouth.x - pose.ballX) * pickup,
                if (pose.releaseSeconds >= 0f) com.pixelpals.app.core.care.scene.CorgiBallRelease.height(
                    mouth.y, pose.petY + plan.spriteSize * .86f, pose.releaseSeconds)
                else pose.ballY + (mouth.y - pose.ballY) * pickup,
            )
            val bounceScale = when {
                plan.reducedMotion || pose.ballAlpha < 1f -> 0f
                !pose.isCaught -> 1f - pickup
                pose.releaseSeconds >= .2f -> 1f
                else -> 0f
            }
            return CorgiFetchFrame(CarePoint(pose.petX, pose.petY), ball, pose.regularFrame,
                plan.direction < 0f, if (plan.reducedMotion) 0f else pose.ballRotation,
                alpha = pose.ballAlpha, bounceScale = bounceScale)
        }
    }
}

class CorgiFetchBallOverlay(context: Context, windowManager: WindowManager, spriteSize: Int) {
    private val view = BallView(context).apply {
        contentDescription = context.getString(com.pixelpals.app.R.string.desktop_bounce_ball)
    }
    private val window = DesktopToyWindow(windowManager, view,
        (spriteSize * .30f).roundToInt().coerceAtLeast(1), spriteSize * .18f)

    fun render(frame: CorgiFetchFrame?): Boolean {
        if (frame == null) { close(); return true }
        view.ballRotation = frame.rotation
        view.toyDecorationId = frame.toyDecorationId
        return window.render(frame.ball.x, frame.ball.y, .8f * frame.alpha, frame.bounceScale)
    }

    fun close(): Unit = window.close()

    private class BallView(context: Context) : View(context) {
        private val painter: CarePropPainter = CarePropPainter()
        var ballRotation: Float = 0f
        var toyDecorationId: String? = null
        override fun onDraw(canvas: Canvas): Unit {
            super.onDraw(canvas)
            canvas.save()
            canvas.rotate(ballRotation, width / 2f, height / 2f)
            painter.toyDecorationId = toyDecorationId
            painter.draw(canvas, CareSceneAction.PLAY, width / 2f, height / 2f, width * .86f)
            canvas.restore()
        }
    }
}
