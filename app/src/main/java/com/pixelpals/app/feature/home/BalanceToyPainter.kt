package com.pixelpals.app.feature.home

import android.graphics.*
import kotlin.math.*

/** Rendered at the floor pivot. Reuse the paths and shaders across frames. */
internal class BalanceToyPainter {
    private val ink = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private var opacity = 255
    private val outline = 0xff61361f.toInt()
    private fun fill(rgb: Long) = ink.apply {
        shader = null
        color = rgb.toInt()
        if (opacity != 255) alpha = alpha * opacity / 255
        style = Paint.Style.FILL
    }
    private fun edge(width: Float = 2.5f) = ink.apply {
        shader = null
        color = outline
        alpha = opacity
        strokeWidth = width
        style = Paint.Style.STROKE
    }
    private fun grain(width: Float) = LinearGradient(-width, 0f, width, 0f, intArrayOf(
        0xffaf5626.toInt(), 0xfff8a94b.toInt(), 0xffffe39b.toInt(), 0xffd6752a.toInt(),
        0xff91421c.toInt()), null, Shader.TileMode.CLAMP)
    private val shaft = grain(8f)
    private val knob = grain(16f)
    private val shell = grain(37f)
    private val timber = grain(47f)
    private fun wood(grain: Shader) = fill(0xffffffff).apply { shader = grain }

    private val leaf = Path().apply {
        moveTo(4f, -103f)
        quadTo(14f, -122f, 37f, -114f)
        quadTo(28f, -94f, 4f, -103f)
    }
    private val cap = Path().apply {
        moveTo(-40f, -69f)
        cubicTo(-40f, -113f, 40f, -113f, 40f, -69f)
        cubicTo(40f, -58f, -40f, -58f, -40f, -69f)
    }
    private val body = Path().apply {
        moveTo(-47f, -59f)
        cubicTo(-42f, -86f, 42f, -86f, 47f, -59f)
        quadTo(37f, -33f, 6f, -14f)
        quadTo(0f, -10f, -6f, -14f)
        quadTo(-37f, -33f, -47f, -59f)
    }
    fun render(canvas: Canvas, toy: BalanceToy, spin: Float = 0f) {
        if (toy == BalanceToy.ACORN) canvas.nut() else canvas.top(spin)
    }
    fun thumbnail(toy: BalanceToy): Bitmap = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888).also {
        with(Canvas(it)) {
            translate(128f, 245f)
            scale(1.95f, 1.95f)
            render(this, toy)
        }
    }

    fun draw(canvas: Canvas, bounds: RectF, toy: BalanceToy, play: BalancePlay?) {
        val scale = min(bounds.width(), bounds.height()) / 145f
        canvas.save()
        canvas.translate(bounds.centerX(), bounds.centerY() + BalanceToy.FLOOR * scale)
        canvas.scale(scale, scale)
        canvas.drawOval(-40f, -5f, 40f, 5f, fill(0x402d2114))
        if (play != null) canvas.rotate(play.tilt)
        render(canvas, toy, play?.spin ?: 0f)
        canvas.restore()
    }

    /** Same 2.64 s clock as the visitor. Allow for the leaf at maximum tilt within the window. */
    fun visit(canvas: Canvas, bounds: RectF, toy: BalanceToy, seconds: Float, side: Float, amount: Float) {
        val scale = bounds.width() / 158f
        val progress = toy.visitProgress(seconds)
        canvas.save()
        canvas.translate(bounds.centerX(), bounds.bottom - scale * 3f)
        canvas.scale(scale, scale)
        canvas.rotate(toy.tilt(progress, side))
        opacity = (amount * 255f).toInt()
        render(canvas, toy, toy.spin(progress, side))
        opacity = 255
        canvas.restore()
    }

    /** A thought bubble keeps an occluded toy readable without drawing it over the face. */
    fun showObstructed(canvas: Canvas, actor: RectF, play: BalancePlay) {
        val scale = min(1f, min(play.time, play.toy.duration - play.time) / .16f)
        if (scale <= 0f) return
        val side = if (actor.centerX() > 500f) -1f else 1f
        val x = actor.centerX() + side * actor.width() * .43f
        val y = max(105f, actor.top - 56f)
        canvas.save()
        canvas.translate(x, y)
        canvas.scale(scale, scale)
        canvas.drawCircle(-side * 42f, 95f, 7f, fill(0xfffff6db))
        canvas.drawCircle(-side * 28f, 78f, 12f, fill(0xfffff6db))
        canvas.drawCircle(0f, 3f, 73f, fill(0x443d271b))
        canvas.drawCircle(0f, 0f, 72f, fill(0xfffff6db))
        canvas.drawCircle(0f, 0f, 66f, edge(2f).apply { color = 0xffe6bf78.toInt() })
        canvas.translate(0f, 46f)
        canvas.scale(.78f, .78f)
        canvas.rotate(play.tilt)
        render(canvas, play.toy, play.spin)
        canvas.restore()
    }

    private fun Canvas.nut() {
        drawOval(-37f, -84f, 37f, 0f, wood(shell))
        drawOval(-37f, -84f, 37f, 0f, edge())
        drawArc(-36f, -42f, 36f, -18f, 27f, 126f, false, edge(4f))
        drawLine(0f, -91f, 7f, -114f, edge(7f))
        drawPath(leaf, fill(0xff90c554))
        drawPath(leaf, edge(2f))
        drawPath(cap, fill(0xff934621))
        drawPath(cap, edge())
        for (x in -24..24 step 16) for (y in -88..-74 step 14) {
            drawArc(x - 6f, y - 4f, x + 6f, y + 5f, 0f, 180f, false, edge().apply { color = 0xfff1b772.toInt() })
        }
        for (i in -1..1 step 2) {
            val sign = i.toFloat()
            drawCircle(sign * 21f, -42f, 5f, fill(0xffe87d42))
            drawCircle(sign * 12f, -50f, 4.5f, fill(0xff42221b))
            drawCircle(sign * 12f - 1f, -51f, 1.5f, fill(0xfffff6db))
        }
        drawArc(-5f, -46f, 5f, -38f, 0f, 180f, false, edge())
    }
    private fun Canvas.top(spin: Float) {
        drawRoundRect(-8f, -114f, 8f, -60f, 8f, 8f, wood(shaft))
        drawRoundRect(-8f, -114f, 8f, -60f, 8f, 8f, edge())
        drawCircle(0f, -104f, 16f, wood(knob))
        drawCircle(0f, -104f, 16f, edge())
        drawCircle(-4f, -109f, 4f, fill(0xffffefb8))
        drawRoundRect(-4f, -22f, 4f, 0f, 4f, 4f, fill(0xffb6d2d7))
        drawRoundRect(-4f, -22f, 4f, 0f, 4f, 4f, edge())
        save()
        scale(.84f, 1f)
        drawPath(body, wood(timber))
        save()
        clipPath(body)
        drawArc(-135f, -111f, 135f, -42f, 45f, 90f, false, edge(17f).apply { color = 0xff1a7375.toInt(); alpha = opacity })
        for (i in 0..4) {
            val a = spin + i * 2f * PI.toFloat() / 5
            if (cos(a) < 0f) continue
            save()
            translate(40f * sin(a), -45f + cos(a) * 3f)
            scale(cos(a), 1f)
            rotate(45f)
            drawRect(-4f, -4f, 4f, 4f, fill(if (i == 0) 0xfff47853 else 0xffffe5a0))
            restore()
        }
        restore()
        drawPath(body, edge())
        restore()
    }

}
