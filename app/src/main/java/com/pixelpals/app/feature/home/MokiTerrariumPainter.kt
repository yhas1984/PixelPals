package com.pixelpals.app.feature.home

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import kotlin.math.sin

/** The vine bends under Moki. The insect stays in front of the glass until the tongue curls. */
internal class MokiTerrariumPainter {
    private val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
    private val halo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = RadialGradient(0f, 0f, 1f, 0xffffe881.toInt(), 0x00fff7a4, Shader.TileMode.CLAMP)
    }
    private val stem = Path()
    private val leaf = Path().apply {
        moveTo(-3f, 3f)
        cubicTo(14f, -12f, 54f, -14f, 92f, -5f)
        cubicTo(73f, 12f, 20f, 24f, -3f, 3f)
    }
    private val rib = Path().apply { moveTo(0f, 4f); quadTo(48f, -2f, 86f, -4f) }

    fun drawPerch(c: Canvas, play: MokiTerrariumPlay) {
        val growth = play.branch
        if (growth <= 0f) return
        val s = play.spot
        val w = s.width
        val roof = play.perchY - s.floor
        val dx = (play.perchX - s.x) * s.direction
        c.save()
        c.translate(s.x, s.floor)
        c.scale(s.direction, 1f)
        val foot = -.21f * w
        c.translate(0f, foot)
        c.scale(1f, growth)
        c.translate(0f, -foot)
        stem.rewind()
        stem.moveTo(w * .34f, foot)
        stem.cubicTo(w * .44f, -.61f * w, w * .28f, roof + 10f, dx, roof + 7f)
        ink.style = Paint.Style.STROKE
        ink.color = 0xff694220.toInt()
        ink.strokeWidth = 9f
        c.drawPath(stem, ink)
        ink.color = 0xffa59a42.toInt()
        ink.strokeWidth = 5f
        c.drawPath(stem, ink)
        c.translate(dx, roof + 5f)
        c.scale(growth, 1f)
        val span = play.size * .0043f
        drawLeaf(c, -span * .81f)
        drawLeaf(c, span)
        if (play.perched) {
            ink.color = 0x60412911
            c.drawOval(-play.size * .23f, -9f, play.size * .23f, -1f, ink)
        }
        c.restore()
    }

    private fun drawLeaf(c: Canvas, scale: Float) {
        c.save()
        c.scale(scale, 1f)
        ink.style = Paint.Style.FILL
        ink.color = 0xff527b30.toInt()
        c.drawPath(leaf, ink)
        c.scale(1f, .72f)
        ink.color = 0xff95be44.toInt()
        c.drawPath(leaf, ink)
        ink.style = Paint.Style.STROKE
        ink.strokeWidth = 2.5f
        ink.color = 0xffd5e88f.toInt()
        c.drawPath(rib, ink)
        ink.style = Paint.Style.FILL
        c.restore()
    }

    fun drawInsect(c: Canvas, play: MokiTerrariumPlay) {
        val alpha = play.bugAlpha
        if (alpha <= 0f) return
        val t = play.seconds
        val radius = if (play.striking) 8f else if (play.baby) 12f else 14f
        c.save()
        c.translate(play.insectX, play.insectY)
        val scale = radius * alpha
        c.scale(scale * play.spot.direction, scale)
        if (!play.striking) {
            c.save()
            val glow = 3.2f + .46f * sin(t * 7f)
            c.scale(glow, glow)
            c.drawCircle(0f, 0f, 1f, halo)
            c.restore()
        }
        c.rotate(10f * sin(7f * t))
        val flap = 1.65f + .6f * sin(34f * t)
        ink.color = 0xff518f90.toInt()
        c.drawOval(-1.42f, -flap, -.04f, .04f, ink)
        c.drawOval(-.1f, -flap, 1.56f, .06f, ink)
        ink.color = 0xffd5ffff.toInt()
        c.drawOval(-1.3f, -flap + .12f, -.1f, 0f, ink)
        c.drawOval(.02f, -flap + .12f, 1.43f, 0f, ink)
        ink.color = 0xff593f38.toInt()
        c.drawOval(-1.18f, -.72f, 1.18f, .79f, ink)
        ink.color = 0xffffb432.toInt()
        c.drawOval(-.37f, -.58f, 1f, .62f, ink)
        ink.color = 0xfffff8ad.toInt()
        c.drawCircle(.49f, -.07f, .41f, ink)
        ink.color = 0xffffffff.toInt()
        c.drawCircle(-.78f, -.19f, .21f, ink)
        c.restore()
    }
}
