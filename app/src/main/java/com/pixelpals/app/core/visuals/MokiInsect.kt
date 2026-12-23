package com.pixelpals.app.core.visuals

import android.graphics.Canvas
import android.graphics.Paint
import com.pixelpals.app.core.motion.MokiHunt
import com.pixelpals.app.core.stage.PetStage
import kotlin.math.sin

/** Follow the local strike direction using the tongue tip in cell 14 as a reference. */
internal class MokiInsect(stage: PetStage) {
    val tipU = if (stage == PetStage.BABY) .947f else .875f
    val tipV = if (stage == PetStage.BABY) .628f else .694f
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    fun draw(canvas: Canvas, hunt: MokiHunt, x: Float, y: Float, cell: Float, clearanceX: Float) {
        if (!hunt.insectVisible) return
        val t = hunt.approach
        val r = cell * .032f
        canvas.save()
        // Frame 13 reaches farther right than the tongue in 14. Stay outside the
        // aiming silhouette until contact, even when the adult's eye moves forward.
        val hover = maxOf(clearanceX, x + (1f - t) * cell * .02f)
        canvas.translate(hover, y - (1f - t) * cell * (.27f + .06f * sin(t * 12f)))
        paint.color = 0xff514456.toInt()
        val alpha: Int = (255f * hunt.opacity).toInt()
        paint.alpha = alpha
        canvas.drawCircle(0f, 0f, r, paint)
        paint.color = 0xffffce59.toInt()
        paint.alpha = alpha
        canvas.drawCircle(0f, 0f, r * .68f, paint)
        paint.color = 0xffc7f7ff.toInt()
        paint.alpha = alpha
        val wing = r * (1.55f + .36f * sin(t * 42f))
        canvas.drawOval(-1.3f * r, -wing, 0f, -.4f * r, paint)
        canvas.drawOval(0f, -wing, 1.3f * r, -.4f * r, paint)
        canvas.restore()
    }
}
