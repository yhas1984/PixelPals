package com.pixelpals.app.feature.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.cos
import kotlin.math.sin

/** The original 192 px room art contains a single open box. Reuse its wood,
 * corner plates and star, putting the moving parts on their own depth planes. */
internal class ImpBoxPainter {
    private val ink = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }
    private val art = RectF(0f, 0f, 192f, 192f)
    private val body = Path().apply {
        moveTo(20f, 93f)
        lineTo(36f, 93f)
        lineTo(94f, 101f)
        lineTo(122f, 89f)
        lineTo(136f, 89f)
        lineTo(136f, 119f)
        lineTo(118f, 119f)
        lineTo(118f, 142f)
        lineTo(136f, 142f)
        lineTo(136f, 149f)
        lineTo(180f, 156f)
        lineTo(180f, 192f)
        lineTo(1f, 192f)
        lineTo(1f, 116f)
        close()
    }
    private val star = Path().apply {
        moveTo(72f, 14f)
        quadTo(76f, 8f, 81f, 15f)
        lineTo(90f, 30f)
        lineTo(106f, 34f)
        quadTo(115f, 37f, 108f, 44f)
        lineTo(97f, 55f)
        lineTo(99f, 70f)
        quadTo(98f, 78f, 91f, 74f)
        lineTo(77f, 67f)
        lineTo(59f, 74f)
        quadTo(49f, 78f, 51f, 67f)
        lineTo(54f, 53f)
        lineTo(43f, 42f)
        quadTo(39f, 35f, 48f, 33f)
        lineTo(62f, 30f)
        close()
    }
    private val opening = Path().apply {
        moveTo(0f, -250f)
        lineTo(192f, -250f)
        lineTo(192f, 90f)
        lineTo(120f, 90f)
        lineTo(94f, 102f)
        lineTo(30f, 94f)
        lineTo(0f, 94f)
        close()
    }
    private val gold = LinearGradient(0f, -6f, 0f, 6f, intArrayOf(0xff9a481d.toInt(), 0xffffce62.toInt(),
        0xffc67421.toInt(), 0xff793716.toInt()), null, Shader.TileMode.CLAMP)
    private val handle = RadialGradient(-4f, -4f, 15f, intArrayOf(0xffff9f78.toInt(),
        0xffc83c2e.toInt(), 0xff731c24.toInt()), null, Shader.TileMode.CLAMP)
    private val red = LinearGradient(46f, 10f, 107f, 96f, 0xff591524.toInt(), 0xffb33537.toInt(), Shader.TileMode.CLAMP)
    private val glow = RadialGradient(0f, 0f, 1f, 0xffffed88.toInt(), 0x00ff9419, Shader.TileMode.CLAMP)
    private val path = Path()

    fun draw(c: Canvas, bitmap: Bitmap, spot: SignatureSpot, play: ImpBoxPlay?, front: Boolean) {
        if (front && play?.active != true) return
        val scale = (play?.width ?: spot.width) / 192f
        val lid = play?.lid ?: 0f
        val aboveRim = play != null && play.flying && play.starY < play.floor - 140f * scale
        c.save()
        c.translate(play?.boxX ?: spot.x, play?.floor ?: spot.floor)
        c.scale(scale * spot.direction, scale)
        c.translate(-96f, -192f)
        if (!front) {
            if (lid > .32f) drawLid(c, lid, 0f)
            casing(c, bitmap)
            if (play != null && play.spring > .01f) {
                c.save()
                c.clipPath(opening)
                coil(c, play.spring)
                if (!aboveRim) drawStar(c, bitmap, play)
                c.restore()
                // The fist passes in front of the star. The flame meets it from behind.
                if (aboveRim && play.baby) drawStar(c, bitmap, play)
            }
            if (lid <= .32f) drawLid(c, lid, play?.press ?: 0f)
            crank(c, play?.crankX ?: 157f, play?.crankY ?: 132f)
        } else if (play != null) {
            if (aboveRim && !play.baby) drawStar(c, bitmap, play)
            if (play.answered) burst(c, play)
        }
        c.restore()
    }

    private fun casing(c: Canvas, bitmap: Bitmap) {
        // Recess behind the spring and the small patch behind the original painted crank.
        path.rewind()
        path.moveTo(26f, 95f)
        path.lineTo(66f, 80f)
        path.lineTo(132f, 89f)
        path.lineTo(95f, 105f)
        path.close()
        color(0xff411022.toInt())
        c.drawPath(path, ink)
        color(0xff9b3430.toInt(), 4f)
        c.drawPath(path, ink)
        color(0xff461e36.toInt())
        c.drawRect(111f, 115f, 134f, 147f, ink)
        c.save()
        c.clipPath(body)
        color(0xffffffff.toInt())
        c.drawBitmap(bitmap, null, art, ink)
        c.restore()
    }

    private fun drawLid(c: Canvas, open: Float, press: Float) {
        // The rear gold hinge stays fixed. The free edge travels up and away
        // in perspective, exposing the recessed red underside.
        val a = 1.99f * open
        val x = 62f - 38f * cos(a) + 17f * sin(a)
        val y = 81f + 14f * cos(a) - 69f * sin(a) + 5f * press
        val h = 9f - 4f * open
        path.rewind()
        path.moveTo(62f, 81f)
        path.lineTo(133f, 90f)
        path.lineTo(x + 73f, y + 9f)
        path.lineTo(x, y)
        path.close()
        color(0xff64202b.toInt(), 5f)
        c.drawPath(path, ink)
        color(0xff9c3030.toInt())
        ink.shader = red
        c.drawPath(path, ink)
        ink.shader = null
        color(0xffe2704a.toInt(), 2.8f)
        c.drawPath(path, ink)
        if (open > .32f) {
            c.save()
            c.translate((62f + x) * .5f + 36f, (81f + y) * .5f + 4.5f)
            c.rotate(7f)
            c.skew(-.19f, 0f)
            c.scale(1f, (open - .32f) / .68f)
            color(0xff70202a.toInt(), 3f)
            c.drawRoundRect(-30f, -29f, 30f, 29f, 4f, 4f, ink)
            color(0xffe69450.toInt(), 1.4f)
            c.drawRoundRect(-29f, -28f, 29f, 28f, 4f, 4f, ink)
            for (i in 0..3) {
                val px = if (i % 2 == 0) -23f else 23f
                val py = if (i < 2) -22f else 22f
                color(0xff792931.toInt())
                c.drawCircle(px, py + .8f, 2.7f, ink)
                color(0xffffc86f.toInt())
                c.drawCircle(px, py, 1.8f, ink)
            }
            c.restore()
        }
        color(0xff752029.toInt(), h)
        c.drawLine(x, y - h * .38f, x + 73f, y + 9f - h * .38f, ink)
        color(0xffdc5d47.toInt(), 3f)
        c.drawLine(x, y - h * .74f, x + 73f, y + 9f - h * .74f, ink)
        color(0xffedb45a.toInt(), 2f)
        c.drawLine(x, y - h * .98f, x + 73f, y + 9f - h * .98f, ink)
        c.save()
        c.translate(110f, 87f)
        c.rotate(7f)
        ink.shader = gold
        ink.style = Paint.Style.FILL
        c.drawRoundRect(-11f, -4f, 11f, 4f, 2f, 2f, ink)
        ink.shader = null
        c.restore()
        if (open < .32f) {
            val top = 78f + 5f * press - 20f * open
            c.save()
            c.translate(112f, 87f)
            c.scale(1f, 1f - open / .32f)
            c.translate(-112f, -87f)
            color(0xff873123.toInt())
            c.drawRect(104f, top, 120f, 89f, ink)
            color(0xffe69b39.toInt())
            c.drawRect(106f, top, 116f, 87f, ink)
            color(0xff873123.toInt())
            c.drawOval(101f, top - 4f, 123f, top + 6f, ink)
            color(0xffffc45c.toInt())
            c.drawOval(102f, top - 5f, 122f, top + 3f, ink)
            color(0xffffedb8.toInt())
            c.drawOval(105f, top - 4f, 115f, top - 1f, ink)
            c.restore()
        }
    }

    private fun crank(c: Canvas, x: Float, y: Float) {
        color(0xff873d16.toInt())
        c.drawOval(110f, 116f, 126f, 139f, ink)
        color(0xffe69b39.toInt())
        c.drawOval(112f, 118f, 124f, 136f, ink)
        color(0xff773113.toInt(), 9f)
        c.drawLine(118f, 127f, x, y, ink)
        color(0xffdf8b27.toInt(), 6f)
        c.drawLine(118f, 126f, x, y - 1f, ink)
        color(0xffffdc85.toInt(), 2f)
        c.drawLine(118f, 124f, x, y - 3f, ink)
        c.save()
        c.translate(x, y)
        c.rotate(8f)
        color(0xff78212b.toInt())
        c.drawRoundRect(-15f, -10f, 15f, 10f, 9f, 9f, ink)
        ink.shader = handle
        c.drawRoundRect(-14f, -9f, 14f, 9f, 9f, 9f, ink)
        ink.shader = null
        c.restore()
    }

    private fun coil(c: Canvas, spring: Float) {
        val step = (89f * spring - 51f).coerceAtLeast(0f) / 4f
        if (step < .1f) return
        path.rewind()
        path.moveTo(65f, 102f)
        for (i in 0..3) {
            val y = 102f - i * step
            path.cubicTo(98f, y - step * .2f, 91f, y - step, 72f, y - step * .72f)
            path.quadTo(60f, y - step * .54f, 65f, y - step)
        }
        color(0xff823d0e.toInt(), 5f)
        c.drawPath(path, ink)
        color(0xffe39021.toInt(), 3.4f)
        c.drawPath(path, ink)
        color(0xffffdf7c.toInt(), 1.3f)
        c.drawPath(path, ink)
    }

    private fun drawStar(c: Canvas, bitmap: Bitmap, p: ImpBoxPlay) {
        val x = 96f + (p.starX - p.boxX) * p.spot.direction / p.scale
        val y = 192f + (p.starY - p.floor) / p.scale
        c.save()
        c.translate(x, y)
        c.save()
        color(0xffffffff.toInt(), alpha = .62f)
        ink.shader = glow
        c.scale(59f, 59f)
        c.drawCircle(0f, 0f, 1f, ink)
        ink.shader = null
        c.restore()
        if (p.invitation > 0f) {
            val wave = ((p.seconds - 3.77f) / .86f) % 1f
            color(0xfffff6a4.toInt(), 3f, (1f - wave) * p.invitation)
            c.drawCircle(0f, 0f, 37f + 16f * wave, ink)
        }
        c.rotate(p.spin)
        c.translate(-76f, -44f)
        c.clipPath(star)
        color(0xffffffff.toInt())
        c.drawBitmap(bitmap, null, art, ink)
        c.restore()
    }

    private fun burst(c: Canvas, p: ImpBoxPlay) {
        val t = (p.reply - ImpBoxPlay.STRIKE) / .72f
        if (t !in 0f..1f) return
        val x = 96f + p.impactX / p.scale
        val y = 192f - p.impactHeight / p.scale
        for (i in 0 until 7) {
            val angle = 1.52f + i * .63f
            val radius = 30f + (2f - t) * t * (62f + i % 3 * 14f)
            val px = x + cos(angle) * radius
            val py = y + sin(angle) * radius + 51f * t * t
            val opacity = 1f - t * t
            if (p.pirate) {
                val w = 3f + 5f * kotlin.math.abs(cos(t * 11f + i))
                color(0xffa85310.toInt(), alpha = opacity)
                c.drawOval(px - w, py - 9f, px + w, py + 9f, ink)
                color(0xffffce41.toInt(), alpha = opacity)
                c.drawOval(px - w * .78f, py - 7f, px + w * .78f, py + 7f, ink)
                color(0xfffff9ab.toInt(), 2f, opacity)
                c.drawLine(px, py - 4f, px, py + 3f, ink)
            } else {
                color(if (i % 2 == 0) 0xffffdf58.toInt() else 0xffff783f.toInt(), 4f, opacity)
                c.drawLine(px, py, px + cos(angle) * 10f, py + sin(angle) * 10f, ink)
            }
        }
    }

    private fun color(value: Int, stroke: Float = 0f, alpha: Float = 1f) {
        ink.color = value
        ink.alpha = (alpha * 255f).toInt().coerceIn(0, 255)
        ink.style = if (stroke > 0f) Paint.Style.STROKE else Paint.Style.FILL
        ink.strokeWidth = stroke
    }
}
