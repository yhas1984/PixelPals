package com.pixelpals.app.feature.home

import android.graphics.*
import kotlin.math.sin

/** H01 prototype shared by the standalone study and the disposable store. */
internal class GlassWall : RoomWall {
    private val path = Path()
    private val ink = Paint(Paint.ANTI_ALIAS_FLAG)
    private val reflections = floatArrayOf(172f, 476f, 829f)
    private val seams = floatArrayOf(376f, 448f, 534f, 641f)
    private val sunY = floatArrayOf(122f, 214f, 122f)
    private val sky = arrayOf(0xff8fcfd5 to 0xfffff8cd, 0xffec926c to 0xffffe798,
        0xff103756 to 0xff7694ae).map { (top, bottom) ->
        LinearGradient(0f, 0f, 0f, 320f, top.toInt(), bottom.toInt(), Shader.TileMode.CLAMP)
    }
    private val glow = sunY.map {
        RadialGradient(559f, it, 102f, 0x88fff5ba.toInt(), 0x00fff5ba, Shader.TileMode.CLAMP)
    }
    private val floor = LinearGradient(0f, 324f, 0f, 760f, 0xffc7ba9d.toInt(), 0xfff3e7d0.toInt(), Shader.TileMode.CLAMP)
    override fun draw(canvas: Canvas, hour: Int, seconds: Float) = canvas.glasshouse(hour, seconds)
    private fun fill(rgb: Long) = ink.apply {
        shader = null
        color = rgb.toInt()
        style = Paint.Style.FILL
    }
    private fun line(rgb: Long, size: Float) = fill(rgb).apply {
        strokeWidth = size
        style = Paint.Style.STROKE
    }

    private fun Canvas.leaf(x: Float, y: Float, rotation: Float, length: Float, jade: Boolean) {
        save()
        translate(x, y)
        rotate(rotation)
        scale(length / 100f, length / 100f)
        path.rewind()
        path.moveTo(0f, 0f)
        path.cubicTo(-30f, -23f, -25f, -70f, 0f, -100f)
        path.cubicTo(30f, -65f, 32f, -24f, 0f, 0f)
        drawPath(path, fill(if (jade) 0xff236559 else 0xff60955a))
        path.rewind()
        path.moveTo(0f, 0f)
        path.cubicTo(-30f, -23f, -25f, -70f, 0f, -100f)
        drawPath(path, fill(if (jade) 0xff48856a else 0xff91b65f))
        drawLine(0f, 1f, 0f, -88f, line(0x99daec96, 1f))
        for (i in 1..4) {
            val top = -14f * i
            drawLine(0f, top, -14f, top - 15f, line(0x50eafaac, .8f))
            drawLine(0f, top, 14f, top - 15f, line(0x50eafaac, .8f))
        }
        restore()
    }

    private fun Canvas.glasshouse(hour: Int, phase: Float) {
        val dusk = hour in 17..19
        val night = hour >= 20 || hour < 6
        val index = if (night) 2 else if (dusk) 1 else 0
        drawRect(0f, 0f, 1000f, 328f, fill(0xffffffff).apply { shader = sky[index] })
        val orb = if (night) 0xffebffd6 else 0xfffff5cb
        val sun = sunY[index]
        drawCircle(559f, sun, 102f, fill(0xffffffff).apply { shader = glow[index] })
        drawCircle(559f, sun, if (night) 32f else 42f, fill(orb))
        if (night) repeat(52) { i ->
            drawCircle((37 + i * 271 % 921).toFloat(), (i * 67 % 197 + 16).toFloat(),
                1.1f + i % 3, fill(0xc8f4ffd8))
        }
        for (i in 0..15) {
            drawCircle(i * 73f, 318f, 65f + i * 37 % 62, fill(if (night) 0x84254853 else 0x6381ad79))
        }
        // Slow amber reflections stay on the glass above the fur and furniture.
        save()
        clipRect(0f, 0f, 1000f, 298f)
        skew(-.36f, 0f)
        val shift = if (dusk) 42f * sin(phase) else 0f
        for (start in reflections) {
            val left = start + shift
            drawRect(left, 0f, left + 47f, 310f, fill(if (dusk) 0x62fff6bf else 0x26f6fffe))
            drawRect(left + 54f, 0f, left + 63f, 310f, fill(0x39fff8da))
        }
        restore()
        for (i in 0..4) {
            val x = i * 200f
            path.reset()
            path.moveTo(x, 309f)
            path.lineTo(x, 138f)
            path.cubicTo(x, 4f, x + 200f, 4f, x + 200f, 138f)
            path.lineTo(x + 200f, 309f)
            drawPath(path, line(0xff2c5956, 18f))
            drawPath(path, line(0xff78a38b, 7f))
            drawLine(x + 100f, 40f, x + 100f, 308f, line(0xcc366d65, 5f))
            drawLine(x, 128f, x + 200f, 128f, line(0xaa366d65, 5f))
            drawCircle(x + 100f, 129f, 10f, fill(0xff396758))
            drawCircle(x + 100f, 129f, 6f, fill(0xffffd681))
        }
        for (side in 0..1) {
            save()
            if (side == 1) { translate(1000f, 0f); scale(-1f, 1f) }
            for (i in 0..10) {
                val x = 14f + i * 22f
                val length = (270f - i * 19f) * (if (i % 3 == side) .72f else 1f)
                leaf(x, 307f, -44f + (i * 29 + side * 4) % 103, length, i % 2 == 0)
            }
            for (i in 0..4) leaf(8f + i * 49f, -12f, 136f + i * 14, 147f - i * 20, true)
            restore()
        }
        drawRect(0f, 296f, 1000f, 324f, fill(0xff305f55))
        drawRect(0f, 297f, 1000f, 302f, fill(0xffedc585))
        drawRect(0f, 316f, 1000f, 324f, fill(0xff224346))
        drawRect(0f, 324f, 1000f, 760f, fill(0xffffffff).apply {
            shader = floor
        })
        for (y in seams) {
            drawLine(0f, y, 1000f, y, line(0x32857766, 3f))
            drawLine(0f, y + 3f, 1000f, y + 3f, line(0x55fffcde, 2f))
        }
        for (i in -5..5) {
            val dx = i * 136f
            drawLine(500f + dx, 324f, 500f + 1.72f * dx, 760f, line(0x32857766, 3f))
        }
        if (dusk) drawRect(0f, 324f, 1000f, 760f, fill(0x21ffad55))
    }
}
