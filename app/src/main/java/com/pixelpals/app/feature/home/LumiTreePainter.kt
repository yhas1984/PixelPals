package com.pixelpals.app.feature.home

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import com.pixelpals.app.core.visuals.LumiMagicPainter
import kotlin.math.sin

/** The pot and trunk stay planted. Only the growing shoot reaches beyond the tree bitmap. */
internal class LumiTreePainter {
    private val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
    private val halo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = RadialGradient(0f, 0f, 1f, 0xfffff49a.toInt(), 0x00ffca42, Shader.TileMode.CLAMP)
    }
    private val shoot = Path()

    fun draw(canvas: Canvas, play: LumiTreePlay, front: Boolean) {
        if (play.reach <= 0f && play.light <= 0f) return
        val spot = play.spot
        val w = spot.width
        canvas.save()
        canvas.translate(spot.x, spot.floor)
        canvas.scale(spot.direction, 1f)
        if (!front && play.reach > 0f) {
            val x = .298f * w
            val y = -.674f * w
            val tx = x + ((play.tipX - spot.x) * spot.direction - x) * play.reach
            val ty = y + (play.tipY - spot.floor - y) * play.reach
            shoot.rewind()
            shoot.moveTo(x, y)
            // In the small corner the branch curves around the tail, behind its fur.
            val bend = ((y - ty) * .68f).coerceIn(0f, 85f)
            shoot.cubicTo(x - bend, y - 15f, tx - bend, ty, tx, ty)
            ink.style = Paint.Style.STROKE
            ink.color = 0xffb86a22.toInt()
            ink.strokeWidth = 5f * play.reach
            canvas.drawPath(shoot, ink)
            ink.color = 0xffffda69.toInt()
            ink.strokeWidth *= .5f
            canvas.drawPath(shoot, ink)
            ink.style = Paint.Style.FILL
            canvas.save()
            canvas.translate(tx, ty)
            canvas.scale(play.reach, play.reach)
            canvas.rotate(-33f)
            canvas.drawOval(-13f, -5f, 2f, 4f, ink)
            canvas.restore()
            if (bend > 26f) {
                canvas.save()
                canvas.translate((x + tx) * .5f - .75f * bend, (y + ty) * .5f - 5.625f)
                canvas.rotate(38f)
                canvas.drawOval(-19f, -6f, 2f, 6f, ink)
                canvas.restore()
            }
        }
        if (front && play.light > 0f) {
            val wave = play.seconds - LumiTreePlay.TOUCH
            fun leaf(u: Float, v: Float, delay: Float) {
                val age = wave - delay
                if (age <= 0f) return
                val pulse = 1f - (kotlin.math.abs(age - .18f) / .32f).coerceAtMost(1f)
                val intensity = play.light * (age / .12f).coerceAtMost(1f) *
                    (.48f + .12f * sin(age * 5f) + .4f * pulse)
                glow(canvas, w * (u - .5f), w * (v - 1f), w * (.18f + .07f * pulse), intensity)
            }
            leaf(.81f, .32f, 0f)
            leaf(.67f, .37f, .12f)
            leaf(.47f, .39f, .24f)
            leaf(.56f, .63f, .36f)
            leaf(.27f, .31f, .43f)
            leaf(.35f, .15f, .54f)
            leaf(.58f, .12f, .66f)
        }
        canvas.restore()
        if (!front) return
        if (play.touching) glow(canvas, play.orbX, play.orbY, play.size * .13f, play.light * .48f)
        val scale = play.starSize
        if (scale > 0f) {
            canvas.save()
            canvas.translate(play.starX, play.starY)
            canvas.scale(scale, scale)
            LumiMagicPainter.drawPlayStar(canvas, 0f, 0f, play.seconds)
            canvas.restore()
        }
        if (play.answered) {
            // The raised paw and the orb are on the same side in the greeting cells.
            val drift = .07f + .18f * play.celebration
            LumiMagicPainter.drawAffection(canvas, play.pawX + spot.direction * play.size * drift,
                play.pawY - play.size * (.085f + .11f * play.celebration), play.size * 1.1f, play.celebration)
        }
    }

    private fun glow(canvas: Canvas, x: Float, y: Float, radius: Float, intensity: Float) {
        canvas.save()
        canvas.translate(x, y)
        canvas.scale(radius, radius)
        halo.alpha = (240f * intensity).toInt()
        canvas.drawCircle(0f, 0f, 1f, halo)
        ink.color = 0xfffffff1.toInt()
        ink.alpha = halo.alpha
        canvas.drawOval(-.05f, -.26f, .05f, .26f, ink)
        canvas.drawOval(-.19f, -.045f, .19f, .045f, ink)
        canvas.restore()
    }
}
