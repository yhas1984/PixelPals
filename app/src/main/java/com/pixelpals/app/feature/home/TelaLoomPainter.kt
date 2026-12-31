package com.pixelpals.app.feature.home

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import kotlin.math.PI
import kotlin.math.sin

/** Woven on the actual room web, behind Tela's legs and in front of the wooden shuttle. */
internal class TelaLoomPainter {
    private val ink: Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val thread: Path = Path()
    private val bead: Path = Path().apply {
        moveTo(0f, 27f)
        cubicTo(-6f, 20f, -32f, 7f, -32f, -9f)
        cubicTo(-32f, -29f, -9f, -32f, 0f, -16f)
        cubicTo(9f, -32f, 32f, -29f, 32f, -9f)
        cubicTo(32f, 7f, 6f, 20f, 0f, 27f)
        close()
    }
    private val glint: Path = Path().apply {
        moveTo(0f, -13f)
        quadTo(1f, -1f, 10f, 0f)
        quadTo(1f, 1f, 0f, 13f)
        quadTo(-1f, 1f, -10f, 0f)
        quadTo(-1f, -1f, 0f, -13f)
        close()
    }
    private val glow: RadialGradient = RadialGradient(0f, 0f, 1f, 0xffffe39d.toInt(), 0x00ffca72, Shader.TileMode.CLAMP)
    private val amethyst: RadialGradient = jewel(0xffffb3de.toInt(), 0xffc446ae.toInt(), 0xff69337f.toInt())
    private val amber: RadialGradient = jewel(0xfffff1b3.toInt(), 0xffffb22f.toInt(), 0xff914214.toInt())
    private val jade: RadialGradient = jewel(0xffa4fff3.toInt(), 0xff1ab9b1.toInt(), 0xff095577.toInt())
    private fun jewel(top: Int, middle: Int, base: Int): RadialGradient = RadialGradient(
        -10f, -12f, 42f, intArrayOf(top, middle, base), null, Shader.TileMode.CLAMP)
    private var accent: Int = 0
    private var edge: Int = 0

    fun draw(canvas: Canvas, play: TelaLoomPlay) {
        accent = if (play.clockmaker) 0xffffd168.toInt() else if (play.seamstress) 0xff53f5e7.toInt() else 0xffff93dd.toInt()
        edge = if (play.clockmaker) 0xff743910.toInt() else if (play.seamstress) 0xff0a5462.toInt() else 0xff6a2467.toInt()
        if (play.rope > 0f) drawLifeline(canvas, play)
        if (play.silk > 0f) drawShuttle(canvas, play)
        if (play.stitch > 0f) drawStitches(canvas, play)
        if (play.stitch == 1f) drawJewel(canvas, play)
        if (play.answered && play.active) drawRipple(canvas, play)
    }

    private fun drawLifeline(c: Canvas, p: TelaLoomPlay) {
        val anchor: WebPoint = TelaHomeWeb.NODES[p.anchor]
        thread.rewind()
        thread.moveTo(anchor.x, anchor.y)
        thread.lineTo(p.x, p.feet - if (p.baby) 32f else 50f)
        stroke(c, edge, 6f, .52f * p.rope)
        stroke(c, CREAM, 3f, p.rope)
        pearl(c, anchor.x, anchor.y, p.rope)
    }

    private fun drawShuttle(c: Canvas, p: TelaLoomPlay) {
        val x: Float = p.shuttleX
        val y: Float = p.shuttleY
        val sag: Float = 12f + sin(PI.toFloat() * p.feed) * 55f
        thread.rewind()
        thread.moveTo(x, y)
        thread.quadTo((x + p.x) / 2f, (y + p.feet) / 2f + sag,
            if (p.stitch > 0f) 500f else p.x, if (p.stitch > 0f) p.heart.y(0f) else p.feet)
        stroke(c, edge, 8f, p.silk)
        stroke(c, accent, 5f, p.silk)
        stroke(c, CREAM, 1.8f, p.silk)
        halo(c, x, y, 34f, p.silk)
        pearl(c, x, y, p.silk)
    }

    private fun drawStitches(c: Canvas, p: TelaLoomPlay) {
        thread.rewind()
        val end: Float = p.stitch
        val length: Int = (end * 96f).toInt()
        for (i: Int in 0..length + 1) {
            val t: Float = minOf(end, i / 96f)
            val x: Float = p.heart.x(t)
            val y: Float = p.heart.y(t)
            val height: Float = y + p.deflection(x, y)
            if (i == 0) thread.moveTo(x, height) else thread.lineTo(x, height)
        }
        val alpha: Float = p.shine
        stroke(c, edge, 16f, alpha * .66f)
        stroke(c, GOLD, 12f, alpha)
        stroke(c, edge, 8f, alpha)
        stroke(c, accent, 6f, alpha)
        stroke(c, CREAM, 2.2f, alpha)
        for (i: Int in 0..length step 4) {
            val t: Float = i / 96f
            val x: Float = p.heart.x(t)
            val y: Float = p.heart.y(t)
            pearl(c, x, y + p.deflection(x, y), alpha)
        }
        if (end < 1f) {
            halo(c, p.x, p.feet, 34f, .92f)
            sparkle(c, p.x, p.feet, 1.1f, 1f)
        }
    }

    private fun drawJewel(c: Canvas, p: TelaLoomPlay) {
        val pulse: Float = (p.seconds * 1.22f) % 1f
        val opacity: Float = p.shine
        halo(c, 500f, p.jewelY, 80f, opacity * .91f)
        if (p.offering) {
            color(edge, .58f * (1f - pulse), 6f)
            c.drawCircle(500f, p.jewelY, 40f + pulse * 26f, ink)
            color(CREAM, 1f - pulse, 3f)
            c.drawCircle(500f, p.jewelY, 40f + pulse * 26f, ink)
        }
        c.save()
        c.translate(500f, p.jewelY)
        val scale: Float = if (p.offering) 1f + .10f * sin(pulse * 6.28f) else .83f
        c.scale(scale, scale)
        color(edge, opacity, 11f)
        c.drawPath(bead, ink)
        color(GOLD, opacity, 7f)
        c.drawPath(bead, ink)
        color(CREAM, opacity)
        ink.shader = if (p.clockmaker) amber else if (p.seamstress) jade else amethyst
        c.drawPath(bead, ink)
        ink.shader = null
        sparkle(c, -14f, -12f, .65f, opacity)
        c.restore()
    }

    private fun drawRipple(c: Canvas, p: TelaLoomPlay) {
        for (release: Float in (if (p.baby) BABY_HITS else ADULT_HITS)) {
            val t: Float = (p.reply - release) / .86f
            if (t <= 0f || t >= 1f) continue
            val fade: Float = 4f * t * (1f - t)
            for (end: WebPoint in TelaHomeWeb.BOUNDARY) {
                val x: Float = 500f + (end.x - 500f) * t
                val y: Float = 380f + (end.y - 380f) * t
                val dy: Float = p.deflection(x, y)
                color(accent, fade, 4f)
                c.drawLine(x - (end.x - 500f) * .12f, y - (end.y - 380f) * .12f + dy, x, y + dy, ink)
                halo(c, x, y + dy, 26f, fade)
                sparkle(c, x, y + dy, 1.3f * fade, fade)
            }
        }
    }

    private fun pearl(c: Canvas, x: Float, y: Float, alpha: Float) {
        color(edge, alpha)
        c.drawCircle(x, y, 7f, ink)
        color(GOLD, alpha)
        c.drawCircle(x, y, 5.3f, ink)
        color(CREAM, alpha)
        c.drawCircle(x - 1f, y - 1.6f, 2.8f, ink)
    }

    private fun sparkle(c: Canvas, x: Float, y: Float, scale: Float, alpha: Float) {
        c.save()
        c.translate(x, y)
        c.scale(scale, scale)
        color(CREAM, alpha)
        c.drawPath(glint, ink)
        c.restore()
    }

    private fun halo(c: Canvas, x: Float, y: Float, radius: Float, alpha: Float) {
        c.save()
        c.translate(x, y)
        c.scale(radius, radius)
        color(CREAM, alpha)
        ink.shader = glow
        c.drawCircle(0f, 0f, 1f, ink)
        ink.shader = null
        c.restore()
    }

    private fun stroke(c: Canvas, tint: Int, width: Float, alpha: Float) {
        color(tint, alpha, width)
        c.drawPath(thread, ink)
    }

    private fun color(tint: Int, alpha: Float, width: Float = 0f) {
        ink.color = tint
        ink.alpha = (alpha * 255f).toInt().coerceIn(0, 255)
        ink.style = if (width > 0f) Paint.Style.STROKE else Paint.Style.FILL
        ink.strokeWidth = width
    }

    companion object {
        private val CREAM: Int = 0xfffff9e3.toInt()
        private val GOLD: Int = 0xffffca65.toInt()
        private val BABY_HITS: FloatArray = floatArrayOf(.36f, 1.06f, 1.78f)
        private val ADULT_HITS: FloatArray = floatArrayOf(.36f, 1.54f)
    }
}
