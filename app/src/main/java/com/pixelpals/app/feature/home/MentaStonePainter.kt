package com.pixelpals.app.feature.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.cos
import kotlin.math.sin

/** The stone masks the approach. Its rounded crown passes beneath the coil
 * as the snake settles. The visiting butterfly always flies above the snake. */
internal class MentaStonePainter {
    private val ink = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val cell = RectF(0f, 0f, 192f, 192f)
    private val path = Path()
    private val shade = RadialGradient(0f, 0f, 1f, 0xff483628.toInt(), 0x00483628, Shader.TileMode.CLAMP)
    private val sunlight = RadialGradient(0f, 0f, 1f, 0xffffe796.toInt(), 0x00ffd467, Shader.TileMode.CLAMP)
    private val moon = RadialGradient(0f, 0f, 1f, 0xffb6fffa.toInt(), 0x007bd5ff, Shader.TileMode.CLAMP)
    private val beam = LinearGradient(0f, -360f, 0f, 36f, 0x00ffed9d, 0xffffdf7b.toInt(), Shader.TileMode.CLAMP)
    private val upper = Path().apply {
        moveTo(1f, 1f)
        cubicTo(8f, -26f, 38f, -44f, 43f, -32f)
        cubicTo(49f, -11f, 32f, 8f, 1f, 6f)
        close()
    }
    private val lower = Path().apply {
        moveTo(1f, 4f)
        cubicTo(40f, -4f, 40f, 21f, 24f, 25f)
        cubicTo(8f, 33f, 4f, 14f, 1f, 4f)
    }
    private val gold = LinearGradient(4f, 14f, 30f, -31f,
        intArrayOf(0xffffeb83.toInt(), 0xffffa241.toInt(), 0xffef5932.toInt()), null, Shader.TileMode.CLAMP)
    private val rose = LinearGradient(4f, 14f, 30f, -31f,
        intArrayOf(0xffffe3bd.toInt(), 0xffff8297.toInt(), 0xffd84288.toInt()), null, Shader.TileMode.CLAMP)

    fun draw(c: Canvas, bitmap: Bitmap, spot: SignatureSpot, play: MentaStonePlay?,
             front: Boolean, night: Boolean, light: ColorFilter?) {
        val p = play?.takeIf { it.playing }
        if (p == null && front) return
        val width = p?.width ?: spot.width
        val x = p?.stoneX ?: spot.x
        val y = p?.floor ?: spot.floor
        if (!front && p != null) {
            if (p.active) lightPool(c, p, night)
            else oval(c, shade, p.actorX, p.bottom - 8f, if (p.baby) 96f else 128f, 16f, .34f)
        }
        val cover = p != null && (!p.active || p.reveal < 1f)
        if (front == cover || (!front && p?.active == true && p.reveal > 0f)) {
            c.save()
            c.translate(x, y)
            c.scale(spot.direction * width / 192f, width / 192f)
            c.translate(-96f, -192f)
            if (front && p?.active == true && p.reveal > 0f) {
                val edge = 65f + 52f * p.reveal
                path.rewind()
                path.moveTo(0f, edge + 20f)
                path.quadTo(96f, edge - 20f, 192f, edge + 20f)
                path.lineTo(192f, 192f)
                path.lineTo(0f, 192f)
                path.close()
                c.clipPath(path)
            }
            color(0xffffffff.toInt())
            ink.colorFilter = light
            c.drawBitmap(bitmap, null, cell, ink)
            ink.colorFilter = null
            c.restore()
        }
        if (p == null || !p.active) return
        if (!front) {
            oval(c, if (night) moon else sunlight, x, p.perch, width * .41f, width * .19f, .62f * p.warmth)
            oval(c, shade, p.actorX, p.perch, if (p.baby) 78f else 103f, 19f, .76f * p.reveal)
        } else if (p.butterflyVisible) butterfly(c, p, night)
    }

    /** The head ducks behind the crown before the trailing curl disappears. */
    fun clipBehind(c: Canvas, p: MentaStonePlay) {
        val edge = p.stoneX + p.spot.direction * p.width * .19f
        val limit = p.rim + .28f * p.width
        path.rewind()
        val outside = if (p.spot.direction > 0) 1000f else 0f
        val inside = 1000f - outside
        path.moveTo(outside, 0f)
        path.lineTo(edge, 0f)
        path.lineTo(edge, limit)
        path.lineTo(inside, limit)
        path.lineTo(inside, 760f)
        path.lineTo(outside, 760f)
        path.close()
        c.clipPath(path)
    }

    private fun lightPool(c: Canvas, p: MentaStonePlay, night: Boolean) {
        val x = p.stoneX
        val y = p.perch
        val a = p.warmth
        if (a <= 0f) return
        oval(c, if (night) moon else sunlight, x, y - 64f, p.width * .87f, 212f, a * .49f)
        if (!night) {
            c.save()
            c.translate(x, y)
            c.scale(p.spot.direction, 1f)
            for (i in 0..2) {
                val base = -114f + 78f * i
                path.rewind()
                path.moveTo(base + 269f, -366f)
                path.lineTo(base + 308f, -366f)
                path.lineTo(base + 62f, 0f)
                path.lineTo(base, 0f)
                path.close()
                color(0xffffffff.toInt(), alpha = a * .33f)
                ink.shader = beam
                c.drawPath(path, ink)
                ink.shader = null
            }
            c.restore()
        }
        for (i in 0..19) {
            val t = (i * .414f + p.seconds * .25f) % 1f
            val px = x + sin(i * 4.7f + t) * 142f
            val py = y - t * 225f
            color(if (night) 0xffabffea.toInt() else 0xfffff3a5.toInt(), alpha = a * 4f * t * (1f - t))
            c.drawCircle(px, py, 1.8f + i % 3, ink)
        }
    }

    private fun butterfly(c: Canvas, p: MentaStonePlay, night: Boolean) {
        val t = p.seconds
        c.save()
        c.translate(p.butterflyX, p.butterflyY)
        c.scale(p.spot.direction, 1f)
        if (p.offering) {
            val pulse = ((t - 2.76f) * 1.22f) % 1f
            oval(c, if (night) moon else sunlight, 0f, -7f, 78f, 78f, .81f)
            color(0xff754627.toInt(), 5f, (1f - pulse) * .46f)
            c.drawCircle(0f, -7f, 49f + 17f * pulse, ink)
            color(0xfffff8ba.toInt(), 3f, 1f - pulse)
            c.drawCircle(0f, -7f, 49f + 17f * pulse, ink)
        }
        c.rotate(p.bank)
        val size = p.wingSize
        c.scale(size, size)
        c.translate(0f, -26f)
        val landed = p.onTail || p.onNose
        val open = if (landed) .58f + .2f * sin(t * 7f) else .69f + .31f * sin(t * 18f)
        val outline = if (p.princess) 0xff812754.toInt() else 0xff61302b.toInt()
        for (i in 0..1) {
            c.save()
            c.scale(if (i == 0) open else -open, 1f)
            wing(c, lower, outline, p.princess)
            wing(c, upper, outline, p.princess)
            color(outline, 1.8f, .64f)
            c.drawLine(4f, 4f, 35f, -22f, ink)
            c.drawLine(4f, 4f, 36f, -6f, ink)
            c.drawLine(4f, 4f, 22f, 20f, ink)
            color(0xfffff9c5.toInt())
            c.drawOval(29f, -27f, 38f, -18f, ink)
            c.drawCircle(37f, -12f, 2.3f, ink)
            c.drawCircle(23f, 17f, 3.6f, ink)
            c.restore()
        }
        color(outline)
        c.drawOval(-3.4f, -8f, 3.4f, 15f, ink)
        c.drawCircle(0f, -9f, 4.8f, ink)
        color(outline, 1.9f)
        c.drawLine(0f, -8f, -7f, -21f, ink)
        c.drawLine(0f, -8f, 7f, -21f, ink)
        if (landed) {
            c.drawLine(0f, 9f, -6f, 26f, ink)
            c.drawLine(0f, 9f, 6f, 26f, ink)
        }
        c.restore()
    }

    private fun wing(c: Canvas, shape: Path, outline: Int, princess: Boolean) {
        color(outline, 7f)
        c.drawPath(shape, ink)
        color(0xffffffff.toInt())
        ink.shader = if (princess) rose else gold
        c.drawPath(shape, ink)
        ink.shader = null
    }

    private fun oval(c: Canvas, shade: Shader, x: Float, y: Float, w: Float, h: Float, opacity: Float) {
        c.save()
        c.translate(x, y)
        c.scale(w, h)
        color(0xffffffff.toInt(), alpha = opacity)
        ink.shader = shade
        c.drawCircle(0f, 0f, 1f, ink)
        ink.shader = null
        c.restore()
    }

    private fun color(value: Int, stroke: Float = 0f, alpha: Float = 1f) {
        ink.color = value
        ink.alpha = (alpha * 255f).toInt().coerceIn(0, 255)
        ink.style = if (stroke > 0f) Paint.Style.STROKE else Paint.Style.FILL
        ink.strokeWidth = stroke
    }
}
