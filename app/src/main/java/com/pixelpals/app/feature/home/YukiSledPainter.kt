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
import com.pixelpals.app.feature.home.YukiSledPlay.Companion.FLAT
import com.pixelpals.app.feature.home.YukiSledPlay.Companion.LIP
import com.pixelpals.app.feature.home.YukiSledPlay.Companion.track
import kotlin.math.sin

/** The snow course and runners use the same local coordinates on either side of the cabin. */
internal class YukiSledPainter {
    private val ink = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val cell = RectF(0f, 0f, 192f, 192f)
    private val path = Path()
    private val snow = LinearGradient(0f, 401f, 0f, 667f, intArrayOf(0xffe6f7ff.toInt(),
        0xffc6e6fa.toInt(), 0xff92bfdf.toInt(), 0xffd9effd.toInt()), null, Shader.TileMode.CLAMP)
    private val powder = LinearGradient(0f, 577f, 0f, 692f, intArrayOf(0xffcbe6fa.toInt(),
        0xfffaffff.toInt(), 0xffd1ebfa.toInt(), 0xffa4c6e0.toInt()), null, Shader.TileMode.CLAMP)
    private val shade = RadialGradient(0f, 0f, 1f, 0xff26365c.toInt(), 0x0026365c, Shader.TileMode.CLAMP)
    private val halo = RadialGradient(0f, 0f, 72f, 0xff90f9ff.toInt(), 0x0065cfff, Shader.TileMode.CLAMP)
    // The source is lit for the floor. Keep the two curved runners but drop their baked floor shadow.
    private val silhouette = Path().apply {
        moveTo(0f, 35f)
        lineTo(186f, 35f)
        lineTo(186f, 126f)
        lineTo(175f, 133f)
        lineTo(79f, 170f)
        quadTo(52f, 176f, 45f, 146f)
        lineTo(31f, 146f)
        quadTo(7f, 144f, 7f, 109f)
        close()
    }
    // A real curl in front of the passenger's boots makes the depth of the seat legible.
    private val curl = Path().apply {
        moveTo(42f, 128f)
        quadTo(49f, 111f, 67f, 113f)
        quadTo(79f, 116f, 77f, 129f)
        lineTo(72f, 134f)
        quadTo(62f, 127f, 60f, 148f)
        lineTo(43f, 149f)
        close()
    }
    private val flake = Path().apply {
        moveTo(0f, 0f)
        lineTo(0f, -32f)
        moveTo(-10f, -24f)
        lineTo(0f, -16f)
        lineTo(10f, -24f)
    }

    fun draw(c: Canvas, bitmap: Bitmap, spot: SignatureSpot, play: YukiSledPlay?, front: Boolean, light: ColorFilter?) {
        val run = play?.takeIf { it.playing }
        if (front && run == null) return
        ink.colorFilter = light
        c.save()
        if (spot.direction < 0f) c.scale(-1f, 1f, 500f, 0f)
        val x = run?.railX ?: if (spot.direction < 0f) 1000f - spot.x else spot.x
        val w = run?.width ?: spot.width
        val y = run?.railY ?: spot.floor - .20f * w
        if (!front) {
            if (run != null) {
                if (run.snow > .001f) course(c, run)
                if (run.flight > 0f && run.flight < 1f) trail(c, run)
                if (!run.passenger) {
                    val foot = if (spot.direction > 0f) run.actorX else 1000f - run.actorX
                    val floor = if (run.seconds > 5f) FLAT else spot.floor.coerceAtMost(680f) - 8f
                    shadow(c, foot, floor, if (run.baby) 79f else 104f, .29f)
                }
            }
            val ground = run?.groundY ?: y
            val fade = (1f - (ground - y) / 315f).coerceIn(.24f, 1f)
            c.save()
            c.rotate(if (ground == y) run?.pitch ?: 0f else 0f, x, ground)
            shadow(c, x + .08f * w, ground + 4f, w * .56f * fade, .62f * fade)
            c.restore()
        }
        if (!front || run?.passenger == true) {
            c.save()
            c.translate(x, y)
            c.rotate(run?.pitch ?: 0f)
            // Level the three-quarter perspective before applying the track tangent.
            c.skew(0f, -.27f)
            c.scale(-w / 192f, w / 192f)
            c.translate(-110f, -151f)
            c.clipPath(if (front) curl else silhouette)
            color(0xffffffff.toInt())
            c.drawBitmap(bitmap, null, cell, ink)
            if (!front && run?.passenger == true) shadow(c, 110f, 76f, 51f, .57f)
            c.restore()
        }
        if (front && run != null) {
            ink.colorFilter = null
            if (run.offering || run.flash in 0f..1f) invitation(c, run)
            spray(c, run)
        }
        ink.colorFilter = null
        c.restore()
    }

    private fun course(c: Canvas, p: YukiSledPlay) {
        val depth = p.snow
        path.rewind()
        path.moveTo(-14f, 610f)
        path.cubicTo(134f, 585f, 214f, 620f, 317f, 601f)
        path.cubicTo(444f, 578f, 536f, 617f, 694f, 598f)
        path.cubicTo(840f, 574f, 935f, 618f, 903f, 651f)
        path.cubicTo(866f, 688f, 697f, 668f, 631f, 677f)
        path.cubicTo(512f, 693f, 398f, 660f, 216f, 684f)
        path.quadTo(95f, 697f, -14f, 668f)
        path.close()
        color(0xff88aacc.toInt(), 7f, depth * .45f)
        c.drawPath(path, ink)
        fill(c, path, powder, depth)
        color(0xffffffff.toInt(), 3f, depth)
        c.drawPath(path, ink)
        if (p.hill > .001f) {
            c.save()
            // The crest builds from the floor as Yuki jumps aboard and subsides after take-off.
            c.scale(1f, p.hill, 0f, FLAT)
            path.rewind()
            path.moveTo(-10f, 435f)
            path.cubicTo(28f, 385f, 72f, 400f, 142f, 404f)
            for (i in 0..32) {
                val x = 158f + (LIP - 158f) * i / 32
                path.lineTo(x, track(x) - 18f)
            }
            path.cubicTo(446f, 531f, 415f, 601f, 478f, 632f)
            path.quadTo(451f, 647f, 339f, 647f)
            path.cubicTo(229f, 641f, 92f, 671f, -10f, 639f)
            path.close()
            fill(c, path, snow, p.hill)
            color(0xfff5fdff.toInt(), 3f, p.hill)
            c.drawPath(path, ink)
            // Packed top, grooves and overhanging lip.
            for (band in 0..4) {
                path.rewind()
                val dy = when (band) {
                    0 -> 26f
                    1 -> 2f
                    2 -> -11f
                    3 -> 12f
                    else -> 24f
                }
                path.moveTo(-10f, 423f + dy)
                path.quadTo(72f, 411f + dy, 158f, track(158f) + dy)
                for (i in 1..36) {
                    val x = 158f + (LIP - 158f) * i / 36
                    path.lineTo(x, track(x) + dy)
                }
                when (band) {
                    0 -> color(0xff82b6dc.toInt(), 17f, p.hill * .44f)
                    1 -> color(0xfff5fcff.toInt(), 45f, p.hill)
                    4 -> color(0xffffffff.toInt(), 5f, p.hill)
                    else -> color(0xffb7dbf1.toInt(), 3f, p.hill)
                }
                c.drawPath(path, ink)
            }
            for (i in 0..65) {
                val x = 15f + (i * 43 % 290)
                val floor = track(x) + 35f
                val y = floor + (615f - floor) * (i * 19 % 31) / 31f
                if (i % 5 == 0) sparkle(c, x, y, 3f + i % 7, p.hill * .76f)
                else {
                    color(0xffffffff.toInt(), alpha = p.hill * .61f)
                    c.drawCircle(x, y, .8f + i % 3, ink)
                }
            }
            c.restore()
        }
        if (p.landingAge > 0f) {
            val end = p.landingX + (p.railX - p.landingX).coerceAtLeast(0f) + 32f
            color(0xffa6cfe7.toInt(), 4f, depth * .76f)
            c.drawLine(p.landingX - 18f, FLAT, end, FLAT, ink)
            c.drawLine(p.landingX - 31f, FLAT + 12f, end - 14f, FLAT + 12f, ink)
        }
    }

    private fun trail(c: Canvas, p: YukiSledPlay) {
        val u = p.flight
        val visible = 4f * u * (1f - u)
        val dx = p.railX - LIP
        for (i in 0..2) {
            val x = p.railX - 54f
            val y = p.railY - 38f + i * 18f
            val length = (dx * .78f).coerceAtMost(144f) - 13f * i
            if (length <= 0f) continue
            path.rewind()
            path.moveTo(x, y)
            path.quadTo(x - length * .5f, y + (1f - 2f * u) * 63f, x - length, y + (1f - u) * 101f)
            color(if (i == 1 && p.aviator) 0xffffce64.toInt() else 0xfffaffff.toInt(), 6f - i, visible * .91f)
            c.drawPath(path, ink)
        }
        for (i in 1..11) {
            sparkle(c, p.railX - 66f - i * 14f, p.railY - 14f + 36f * sin(i * 5f + u * 7f),
                4f + i % 5, visible * (1f - i / 13f))
        }
    }

    private fun invitation(c: Canvas, p: YukiSledPlay) {
        val wave = (p.seconds * 1.25f) % 1f
        val fade = if (p.boosted) 1f - p.flash else 1f
        c.save()
        c.translate(YukiSledPlay.FLAKE_X, p.flakeY)
        color(0xffffffff.toInt(), alpha = fade)
        ink.shader = halo
        c.drawCircle(0f, 0f, 72f, ink)
        ink.shader = null
        color(0xffffffff.toInt(), 3f, (1f - wave) * fade)
        c.drawCircle(0f, 0f, 47f + 22f * wave, ink)
        color(0xff3775a3.toInt(), alpha = .84f * fade)
        c.drawCircle(0f, 0f, 43f, ink)
        color(if (p.aviator) 0xffffdd85.toInt() else 0xffc7fbff.toInt(), 3.5f, fade)
        c.drawCircle(0f, 0f, 43f, ink)
        c.rotate(p.seconds * 24f)
        repeat(6) {
            color(0xfff6ffff.toInt(), 5f, fade)
            c.drawPath(flake, ink)
            if (p.boosted) sparkle(c, 0f, -39f - 85f * p.flash, 10f, fade)
            c.rotate(60f)
        }
        c.restore()
    }

    private fun spray(c: Canvas, p: YukiSledPlay) {
        val t = p.seconds
        if (t in 2.26f..YukiSledPlay.LAUNCH || p.slide in 0.08f..0.60f) {
            val dir = if (p.slide > 0f) 1f else -1f
            for (i in 0..11) {
                val u = (t * 2.9f + i * .29f) % 1f
                val x = p.railX + dir * (53f + 89f * u)
                val y = p.railY - 15f - u * (20f + i % 5 * 16f)
                color(0xfffaffff.toInt(), alpha = 1f - u)
                c.drawCircle(x, y, 3f + i % 6, ink)
            }
        }
        if (p.landingAge !in 0f..1.02f) return
        for (i in 0..36) {
            val age = (p.landingAge - .011f * (i % 19)) / (.49f + .055f * (i % 6))
            if (age !in 0f..1f) continue
            val dir = if (i % 3 == 0) -1f else 1f
            val x = p.landingX + 52f + dir * (35f + (112f + i % 5 * 29f) * age)
            val y = FLAT + 9f - 4f * age * (1f - age) * (31f + i % 9 * 12f)
            color(if (i % 2 == 0) 0xffffffff.toInt() else 0xffc6e8fe.toInt(), alpha = 1f - age * age)
            c.drawCircle(x, y, 3f + i % 9, ink)
        }
    }

    private fun sparkle(c: Canvas, x: Float, y: Float, radius: Float, alpha: Float) {
        color(0xffffffff.toInt(), alpha = alpha)
        path.rewind()
        path.moveTo(x, y - radius)
        path.quadTo(x, y, x + radius, y)
        path.quadTo(x, y, x, y + radius)
        path.quadTo(x, y, x - radius, y)
        path.quadTo(x, y, x, y - radius)
        c.drawPath(path, ink)
    }

    private fun fill(c: Canvas, shape: Path, gradient: Shader, opacity: Float) {
        color(0xffffffff.toInt(), alpha = opacity)
        ink.shader = gradient
        c.drawPath(shape, ink)
        ink.shader = null
    }

    private fun shadow(c: Canvas, x: Float, y: Float, radius: Float, opacity: Float) {
        c.save()
        c.translate(x, y)
        c.scale(radius, radius * .21f)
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
