package com.pixelpals.app.feature.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.pixelpals.app.core.motion.GroundGait
import kotlin.math.cos
import kotlin.math.sin

/** The strings live behind the fingers. Only the small release flash crosses the hand. */
internal class AngelHarpPainter {
    private val ink = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val art = RectF(0f, 0f, 192f, 192f)
    private val openings = Path().apply {
        for (i in 0..6) {
            val x = AngelHarpPlay.pinX(i)
            addRect(x - 3.1f, AngelHarpPlay.top(i), x + 3.1f, AngelHarpPlay.bottom(i), Path.Direction.CW)
        }
    }
    private val wire = Path()
    private val light = RadialGradient(0f, 0f, 1f, 0xfffff9c2.toInt(), 0x00ffca68, Shader.TileMode.CLAMP)
    private val spark = Path().apply {
        moveTo(0f, -1.2f)
        quadTo(.16f, -.13f, 1f, 0f)
        quadTo(.16f, .13f, 0f, 1.2f)
        quadTo(-.16f, .13f, -1f, 0f)
        quadTo(-.16f, -.13f, 0f, -1.2f)
        close()
    }
    private val note = Path().apply {
        moveTo(0f, 5f)
        lineTo(0f, -16f)
        cubicTo(2f, -18f, 15f, -12f, 11f, -2f)
        quadTo(9f, -7f, 4f, -8f)
        lineTo(4f, 6f)
        cubicTo(5f, 16f, -13f, 18f, -12f, 10f)
        quadTo(-11f, 3f, 0f, 5f)
        close()
    }

    fun draw(c: Canvas, bitmap: Bitmap, p: AngelHarpPlay, front: Boolean) {
        if (!front) {
            val scale = p.harpWidth / 192f
            c.save()
            c.translate(p.harpX, p.floor)
            c.scale(scale * p.spot.direction, scale)
            c.translate(-96f, -192f)
            c.save()
            if (p.active) c.clipOutPath(openings)
            ink.alpha = 255
            c.drawBitmap(bitmap, null, art, ink)
            c.restore()
            if (p.active) for (i in 0..6) string(c, p, i)
            c.restore()
        }
        if (!p.active) return
        if (p.answered) release(c, p, p.choice, p.reply, true, front)
        for (i in 0 until p.count) release(c, p, p.stringAt(i), p.age(i), false, front)
        if (front && p.invitation > 0f) {
            val wave = ((p.seconds - 2.68f) / .95f) % 1f
            val x = p.stringX(3)
            val y = p.stringY(3)
            color(0xfffff2b5.toInt(), p.invitation * (1f - wave), 3.2f)
            c.drawCircle(x, y, 34f + 36f * wave, ink)
            glint(c, x, y, 12f + sin(wave * 6.28f) * 3f, p.invitation)
        }
    }

    private fun string(c: Canvas, p: AngelHarpPlay, i: Int) {
        val x = AngelHarpPlay.pinX(i)
        val top = AngelHarpPlay.top(i)
        val y = AngelHarpPlay.pluckY(i)
        val bottom = AngelHarpPlay.bottom(i)
        val dx = p.deflection(i)
        val bend = x + dx
        wire.rewind()
        wire.moveTo(x, top)
        wire.quadTo(bend, (top + y) * .5f, bend, y)
        wire.quadTo(bend, (y + bottom) * .5f, x, bottom)
        val wave = .5f + .5f * cos(8f * p.seconds - i * .89f)
        var energy = p.invitation * (.29f + .71f * wave)
        if (p.choice == i) energy = maxOf(energy, 1f - ease(p.reply, .62f))
        for (j in 0 until p.count) {
            if (p.stringAt(j) != i) continue
            val t = p.age(j)
            energy = maxOf(energy, ease(t + .15f, .14f) * (1f - ease(t, .56f)))
        }
        if (energy > 0f) {
            color(0xffffd875.toInt(), .43f * energy, 7f)
            c.drawPath(wire, ink)
        }
        color(0xffac6524.toInt(), .88f, 2.65f)
        c.drawPath(wire, ink)
        color(0xffffdf93.toInt(), 1f, 1.5f)
        c.drawPath(wire, ink)
        if (energy > 0f) {
            color(0xffffffed.toInt(), energy, 2.7f)
            c.drawPath(wire, ink)
        }
    }

    private fun release(c: Canvas, p: AngelHarpPlay, string: Int, age: Float, user: Boolean, front: Boolean) {
        if (age < 0f || age > 1.15f) return
        val x = p.stringX(string)
        val y = p.stringY(string)
        if (front) {
            if (age < .24f) glint(c, x, y, 5f + 5f * sin(age * 13f), 1f - ease(age, .24f))
            return
        }
        // Keep the notes upright in both corners, drifting outwards past the halo.
        val t = age / 1.15f
        val alpha = ease(age, .16f) * (1f - ease(age - .68f, .47f))
        val nx = x - p.spot.direction * (87f * t + sin(t * 7f + string) * 15f)
        val ny = y - 178f * t - 22f
        val size = (.68f + .36f * ease(age, .21f)) * if (user) 1.34f else 1f
        glow(c, nx, ny, 32f * size, alpha * .79f)
        c.save()
        c.translate(nx, ny)
        c.rotate(12f + 15f * sin(age * 6f + string))
        c.scale(size, size)
        color(0xff724778.toInt(), alpha, 3.5f)
        c.drawPath(note, ink)
        color(if (user) 0xff95ffff.toInt() else if (p.messenger) 0xffffca59.toInt() else 0xfffff1a4.toInt(), alpha)
        c.drawPath(note, ink)
        c.restore()
    }

    private fun glint(c: Canvas, x: Float, y: Float, r: Float, alpha: Float) {
        glow(c, x, y, 2.5f * r, alpha)
        c.save()
        c.translate(x, y)
        c.scale(r, r)
        color(0xffffae30.toInt(), alpha, .27f)
        c.drawPath(spark, ink)
        color(0xffffffed.toInt(), alpha)
        c.drawPath(spark, ink)
        c.restore()
    }

    private fun glow(c: Canvas, x: Float, y: Float, radius: Float, alpha: Float) {
        c.save()
        c.translate(x, y)
        c.scale(radius, radius)
        color(0xffffffff.toInt(), alpha)
        ink.shader = light
        c.drawCircle(0f, 0f, 1f, ink)
        ink.shader = null
        c.restore()
    }

    private fun color(value: Int, alpha: Float, stroke: Float = 0f) {
        ink.color = value
        ink.alpha = (alpha * 255f).toInt().coerceIn(0, 255)
        ink.style = if (stroke > 0f) Paint.Style.STROKE else Paint.Style.FILL
        ink.strokeWidth = stroke
    }

    private fun ease(time: Float, duration: Float) = GroundGait.progress(time, duration)
}
