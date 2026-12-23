package com.pixelpals.app.core.visuals

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.feature.home.ContextCue
import com.pixelpals.app.feature.home.ContextReactions
import kotlin.math.sin

/** Marks stay inside the existing actor window and never own touch or schedule frames. */
internal object ContextPainter {
    private val paint: Paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val heart: Path = Path().apply {
        moveTo(0f, .94f)
        cubicTo(-.22f, .73f, -1f, .18f, -1f, -.34f)
        cubicTo(-1f, -1f, -.26f, -1.08f, 0f, -.55f)
        cubicTo(.26f, -1.08f, 1f, -1f, 1f, -.34f)
        cubicTo(1f, .18f, .22f, .73f, 0f, .94f)
        close()
    }

    fun draw(canvas: Canvas, pet: PetType, reaction: ContextReactions, x: Float, y: Float, size: Float): Unit {
        if (reaction.dragSeconds > 0f && pet == PetType.LUMI) {
            LumiMagicPainter.drawTrail(canvas, x, y, size, reaction.trailingLeft, reaction.dragSeconds)
            return
        }
        val cue: ContextCue = reaction.active ?: return
        val time: Float = reaction.seconds
        if (cue == ContextCue.SPECIAL) {
            SpecialMomentPainter.draw(canvas, pet, x, y, size, reaction)
            return
        }
        reaction.response?.let { action ->
            val thanks: Boolean = cue == ContextCue.GRATITUDE
            val scale: Float = if (thanks) size else size * .72f
            val t: Float = time / ContextReactions.ACCENT
            val tint: Int = when (pet) {
                PetType.CORGI -> 0xffff765b.toInt()
                PetType.GINGER -> 0xfff06992.toInt()
                else -> 0xff9a73ed.toInt()
            }
            val side: Float = if (pet == PetType.LUMI) -1f else 1f
            val offset: Float = if (action == CareSceneAction.PLAY) .08f else .04f
            val dx: Float = size * side * (.38f + offset * sin(t * Math.PI.toFloat()))
            drawHeart(canvas, x + dx, y - size * .20f, scale, t, tint)
            if (thanks && action != CareSceneAction.REST) {
                if (pet != PetType.LUMI)
                    drawHeart(canvas, x + dx * .67f, y - size * .26f, scale * .64f, (t - .19f) / .77f, tint)
                if (action != CareSceneAction.PET || pet == PetType.LUMI)
                    LumiMagicPainter.drawMealGlow(canvas, x - dx * .86f, y - size * .15f, scale * .8f, t)
            }
            return
        }
        if (reaction.isCuddling || cue == ContextCue.STROKE && pet != PetType.LUMI) {
            val scale: Float = size * (.65f + .35f * reaction.strength)
            val duration: Float = reaction.affectionDuration
            LumiMagicPainter.drawAffection(canvas, x - .33f * size, y - .18f * size, scale, time / duration)
            if (reaction.isCuddling && pet != PetType.LUMI) LumiMagicPainter.drawAffection(canvas, x + .32f * size,
                y - .22f * size, scale * .82f, (time - .36f) / (duration + .2f))
        }
        if (pet == PetType.LUMI && (cue == ContextCue.ATTENTION || cue == ContextCue.WELCOME)) {
            LumiMagicPainter.drawMealGlow(canvas, x - .40f * size, y - .06f * size, size * .72f,
                time / ContextReactions.ACCENT)
        }
    }

    private fun drawHeart(canvas: Canvas, x: Float, y: Float, size: Float, t: Float, tint: Int): Unit {
        if (t <= 0f || t >= 1f) return
        val amount: Float = minOf(t * 6f, (1f - t) * 4f, 1f)
        val radius: Float = size * .069f * amount * (1f + .12f * sin(t * 15f))
        canvas.save()
        canvas.translate(x, y - size * .22f * t)
        canvas.rotate(12f * sin(t * 6f))
        canvas.scale(radius, radius)
        paint.color = 0xffad435f.toInt()
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = .29f
        paint.strokeJoin = Paint.Join.ROUND
        canvas.drawPath(heart, paint)
        paint.color = 0xffffefdc.toInt()
        paint.strokeWidth = .2f
        canvas.drawPath(heart, paint)
        paint.style = Paint.Style.FILL
        paint.color = tint
        canvas.drawPath(heart, paint)
        paint.color = 0xffffefdc.toInt()
        canvas.drawCircle(-.52f, -.46f, .16f, paint)
        canvas.restore()
    }
}
