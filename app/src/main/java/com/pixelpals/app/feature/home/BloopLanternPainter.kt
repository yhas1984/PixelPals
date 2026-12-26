package com.pixelpals.app.feature.home

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import com.pixelpals.app.core.motion.GroundGait
import kotlin.math.cos
import kotlin.math.sin

/** Paint the illuminated glass behind the spirit and the reflections and firefly in front. */
internal class BloopLanternPainter {
    private val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
    private val glow = RadialGradient(0f, 0f, 1f, 0xffb6ffff.toInt(), 0x006beaff, Shader.TileMode.CLAMP)
    private val glass = RadialGradient(0f, 0f, 1f, intArrayOf(0xff3d477f.toInt(), 0xff377ab0.toInt(),
        0xff8ef3ff.toInt(), 0x0063edff), floatArrayOf(0f, .65f, .87f, 1f), Shader.TileMode.CLAMP)
    private val spark = Path().apply {
        moveTo(0f, -1.2f)
        quadTo(.15f, -.15f, 1f, 0f)
        quadTo(.15f, .15f, 0f, 1.2f)
        quadTo(-.15f, .15f, -1f, 0f)
        quadTo(-.15f, -.15f, 0f, -1.2f)
        close()
    }
    private val heart = Path().apply {
        moveTo(0f, 1f)
        cubicTo(-2.2f, -.35f, -.52f, -1.47f, 0f, -.55f)
        cubicTo(.52f, -1.47f, 2.2f, -.35f, 0f, 1f)
        close()
    }

    fun draw(c: Canvas, play: BloopLanternPlay, front: Boolean) {
        val w = play.spot.width
        val x = play.glassX
        val y = play.glassY
        val t = play.seconds
        val pulse = .5f + .5f * sin(7f * t)
        val light = ease(t, .44f) * (1f - ease(play.reply - 1.58f, .88f))
        val fill = ease(play.inside - .71f, .27f)
        if (!front) {
            disc(c, x, y, w * (.5f + .1f * pulse), glow, light * .57f)
            if (fill > 0f) disc(c, x, y, w * .245f, glass, fill)
            if (play.answered && play.reply < .56f) {
                val flash = ease(play.reply, .12f) * (1f - ease(play.reply - .12f, .44f))
                disc(c, x, y, w * .61f, glow, flash)
            }
            return
        }
        if (fill > 0f) {
            stroke(0xffebffff.toInt(), fill * .81f, w * .016f)
            val r = .187f * w
            c.drawArc(x - r, y - r, x + r, y + r, 134f, 46f, false, ink)
            c.drawArc(x - r, y - r, x + r, y + r, -32f, 24f, false, ink)
        }
        val call = ease(t - 2.15f, .28f) * (1f - ease(play.reply, .32f))
        if (call > 0f) {
            val wave = ((t - 2.15f) / .86f) % 1f
            stroke(0xffffefb8.toInt(), call * (1f - wave), 4f)
            c.drawCircle(x, y, w * .235f + minOf(36f, w * .22f) * wave, ink)
            mark(c, x + play.spot.direction * w * .235f, y - w * .21f, 13f + pulse * 7f, call, true)
        }
        if (t <= 1.89f) guide(c, play)
        if (play.answered && play.reply in 0f..2.33f) reveal(c, play)
    }

    // Leave the wick, pause just short of Bloop's eyes, then dive back into the glass.
    private fun guide(c: Canvas, p: BloopLanternPlay) {
        for (i in 4 downTo 0) {
            val t = p.seconds - i * .055f
            val travel = ease(t, .73f) * (1f - ease(t - .76f, .86f))
            val alpha = ease(t, .29f) * (1f - ease(t - 1.39f, .27f))
            if (alpha <= 0f) continue
            val d = p.standDistance - if (p.baby) 96f else 105f
            val x = p.glassX + p.spot.direction * d * travel
            val y = p.glassY - travel * p.guideRise - 48f * sin(t * 4.1f) * travel * (1f - travel)
            mark(c, x, y, if (i == 0) 14f else 8f - i, alpha * (1f - .16f * i), p.illusionist)
        }
    }

    private fun reveal(c: Canvas, p: BloopLanternPlay) {
        val t = p.reply
        val spread = ease(t - .26f, .97f)
        val alpha = ease(t - .25f, .37f) * (1f - ease(t - 1.49f, .83f))
        if (alpha <= 0f) return
        // Small hearts fan out for the baby. The adult joins the stars into an arch.
        val count = if (p.baby) 3 else 5
        var lastX = 0f
        var lastY = 0f
        for (i in 0 until count) {
            val angle = (i.toFloat() / (count - 1) - .5f) * 2.52f
            val x = p.x + sin(angle) * spread * (if (p.baby) 97f else 129f)
            val y = p.y - (cos(angle) * (if (p.baby) 71f else 97f) + 32f) * spread - t * 9f
            if (!p.baby && i > 0) {
                stroke(0xffc7fbff.toInt(), alpha * .84f, 2.5f)
                c.drawLine(lastX, lastY, x, y, ink)
            }
            mark(c, x, y, (12f + sin(9f * t + i) * 3f) * spread, alpha, p.illusionist || i == count / 2, p.baby)
            lastX = x
            lastY = y
        }
    }

    private fun mark(c: Canvas, x: Float, y: Float, r: Float, alpha: Float, gold: Boolean, love: Boolean = false) {
        disc(c, x, y, 2.5f * r, glow, alpha * .76f)
        c.save()
        c.translate(x, y)
        c.scale(r, r)
        val shape = if (love) heart else spark
        ink.style = Paint.Style.FILL
        ink.color = if (love) 0xfff45a93.toInt() else if (gold) 0xffffac45.toInt() else 0xff38cde9.toInt()
        ink.alpha = opacity(alpha)
        c.drawPath(shape, ink)
        c.scale(.67f, .67f)
        ink.color = if (love) 0xffffdbed.toInt() else 0xfffffde2.toInt()
        ink.alpha = opacity(alpha)
        c.drawPath(shape, ink)
        c.restore()
    }

    private fun disc(c: Canvas, x: Float, y: Float, r: Float, shade: Shader, alpha: Float) {
        c.save()
        c.translate(x, y)
        c.scale(r, r)
        ink.style = Paint.Style.FILL
        ink.shader = shade
        ink.alpha = opacity(alpha)
        c.drawCircle(0f, 0f, 1f, ink)
        ink.shader = null
        c.restore()
    }

    private fun stroke(color: Int, alpha: Float, width: Float) {
        ink.color = color
        ink.alpha = opacity(alpha)
        ink.strokeWidth = width
        ink.style = Paint.Style.STROKE
    }

    private fun opacity(value: Float) = (value * 255f).toInt().coerceIn(0, 255)
    private fun ease(time: Float, duration: Float) = GroundGait.progress(time, duration)
}
