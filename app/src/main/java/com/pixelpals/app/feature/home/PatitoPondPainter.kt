package com.pixelpals.app.feature.home

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Effects use the same room coordinates as the pond, its visitor and the bubble's touch target. */
internal class PatitoPondPainter {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
    private val water = Path()
    private val glass = RadialGradient(-7f, -9f, 42f,
        intArrayOf(0x88ffffff.toInt(), 0x5d56efff, 0xcb38aed8.toInt(), 0xffc7fff5.toInt()),
        floatArrayOf(0f, .52f, .87f, 1f), Shader.TileMode.CLAMP)
    private val shine = Path().apply {
        moveTo(0f, -11f)
        quadTo(2f, -1f, 9f, 0f)
        quadTo(2f, 1f, 0f, 11f)
        quadTo(-2f, 1f, -9f, 0f)
        quadTo(-2f, -1f, 0f, -11f)
        close()
    }

    /** Keep the painted legs and wake inside the bowl, with the back and head above the rim. */
    fun clipWater(c: Canvas, play: PatitoPondPlay) {
        if (!play.overWater) return
        val x = play.spot.x
        val y = play.surface
        val w = PatitoPondPlay.widthFor(play.spot) * .39f
        val h = play.spot.width * .077f
        water.rewind()
        water.moveTo(0f, 0f)
        water.lineTo(1000f, 0f)
        water.lineTo(1000f, y - 11f)
        water.lineTo(x + w, y - 11f)
        water.quadTo(x + w, y + h, x, y + h)
        water.quadTo(x - w, y + h, x - w, y - 11f)
        water.lineTo(0f, y - 11f)
        water.close()
        c.clipPath(water)
    }

    fun draw(c: Canvas, play: PatitoPondPlay) {
        if (!play.playing) return
        if (!play.swimming) {
            if (play.leaving) splash(c, play, play.exitTime - .10f, .72f)
            return
        }
        val t = play.seconds
        val x = play.x
        val y = play.surface
        // Front half of the wake. Always below the beak, even as the duck dives.
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2.4f
        for (i in 0..1) {
            val p = (t * 1.15f + i * .5f) % 1f
            val radius = 27f + 36f * p
            paint.color = 0xffdcffff.toInt()
            paint.alpha = (224f * (1f - p)).toInt()
            val depth = play.spot.width * (.036f + .036f * p)
            c.drawArc(x - radius, y - depth, x + radius, y + depth, 12f, 156f, false, paint)
        }
        paint.style = Paint.Style.FILL
        splash(c, play, t, 1f)
        splash(c, play, t - 1.78f, .82f)
        splash(c, play, t - 2.37f, .57f)
        if (play.answered) {
            val r = play.reply
            splash(c, play, r - .17f, .62f)
            splash(c, play, r - if (play.baby) .83f else 1.41f, 1.08f)
            if (play.baby) splash(c, play, r - 1.70f, .88f)
            burst(c, play)
        } else if (play.bubbleScale > 0f) {
            bubble(c, play)
        }
    }

    private fun splash(c: Canvas, play: PatitoPondPlay, elapsed: Float, force: Float) {
        if (elapsed < 0f || elapsed > .68f) return
        val x = if (play.leaving) play.spot.x else play.x
        val energy = force * play.strength * if (play.baby) .82f else 1f
        for (i in 0..9) {
            val side = if (i % 2 == 0) 1f else -1f
            val p = (elapsed - .021f * (i % 4)) / (.47f + .041f * (i % 4))
            if (p <= 0f || p >= 1f) continue
            val arc = 4f * p * (1f - p)
            val spread = 26f + (i % 5) * 7f + 27f * p
            val px = x + side * spread
            val py = play.surface - arc * (26f + (i % 5) * 15f) * energy
            val radius = (3.6f + i % 3) * arc
            paint.color = 0xff48bcd4.toInt()
            c.drawOval(px - radius, py - radius * 1.35f, px + radius, py + radius * 1.35f, paint)
            paint.color = 0xffd5ffff.toInt()
            c.drawCircle(px - radius * .18f, py - radius * .32f, radius * .71f, paint)
        }
    }

    private fun bubble(c: Canvas, play: PatitoPondPlay) {
        c.save()
        c.translate(play.bubbleX, play.bubbleY)
        c.scale(play.bubbleScale, play.bubbleScale)
        paint.shader = glass
        paint.alpha = 255
        c.drawCircle(0f, 0f, 30f, paint)
        paint.shader = null
        paint.style = Paint.Style.STROKE
        paint.color = 0xbd207e9a.toInt()
        paint.strokeWidth = 5f
        c.drawCircle(0f, 0f, 30f, paint)
        paint.color = 0xfff0ffff.toInt()
        paint.strokeWidth = 3f
        c.drawCircle(0f, 0f, 29f, paint)
        paint.strokeWidth = 4.5f
        c.drawArc(-21f, -21f, 21f, 21f, 207f, 48f, false, paint)
        paint.color = 0xffffe8ae.toInt()
        c.drawArc(-24f, -24f, 24f, 24f, 24f, 54f, false, paint)
        if (play.offering) {
            val p = ((play.seconds - 3.18f) * 1.46f) % 1f
            paint.alpha = (245f * (1f - p)).toInt()
            paint.strokeWidth = 3.5f
            c.drawCircle(0f, 0f, 33f + 16f * p, paint)
        }
        paint.style = Paint.Style.FILL
        paint.color = 0xffffffff.toInt()
        c.drawCircle(-5f, -20f, 2f, paint)
        c.translate(21f, -19f)
        c.drawPath(shine, paint)
        c.restore()
    }

    private fun burst(c: Canvas, play: PatitoPondPlay) {
        val p = play.reply / .47f
        if (p !in 0f..1f) return
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 4f
        paint.color = 0xfff4ffff.toInt()
        paint.alpha = (255f * (1f - p)).toInt()
        c.drawCircle(play.popX, play.popY, 29f + 26f * p, paint)
        paint.style = Paint.Style.FILL
        for (i in 0..8) {
            val angle = (2 * PI * i / 9).toFloat()
            val r = 30f + (26f + (i % 3) * 9f) * p
            paint.color = if (i % 2 == 0) 0xff65e9ff.toInt() else 0xffffec9a.toInt()
            c.drawCircle(play.popX + cos(angle) * r, play.popY + sin(angle) * r + 30f * p * p,
                6f * (1f - p), paint)
        }
    }
}
