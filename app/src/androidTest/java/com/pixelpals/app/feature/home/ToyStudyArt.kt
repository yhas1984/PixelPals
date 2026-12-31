package com.pixelpals.app.feature.home

import android.graphics.*

/** Rendered in the test APK only. The static theatre icon does not implement a room interaction. */
abstract class ToyStudyArt {
    protected val ink = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val outline = 0xff61361f.toInt()
    protected fun fill(rgb: Long) = ink.apply {
        shader = null
        color = rgb.toInt()
        style = Paint.Style.FILL
    }
    protected fun edge(width: Float = 2.5f) = ink.apply {
        shader = null
        color = outline
        strokeWidth = width
        style = Paint.Style.STROKE
    }
    private val artist by lazy { BalanceToyPainter() }
    protected fun Canvas.nut() = artist.render(this, BalanceToy.ACORN)
    protected fun Canvas.top(spin: Float) = artist.render(this, BalanceToy.TOP, spin)
    fun thumbnail(id: String): Bitmap = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888).also {
        with(Canvas(it)) {
            translate(128f, 245f)
            if (id == "toy_roly") {
                scale(1.95f, 1.95f)
                nut()
            } else {
                check(id == "toy_stage")
                scale(1.8f, 1.8f)
                theatre()
            }
        }
    }

    private fun Canvas.theatre() {
        val rim = 0xff4a2450L
        val gold = 0xffffc363L
        drawRoundRect(-63f, -106f, 63f, 0f, 9f, 9f, fill(rim))
        drawRect(-55f, -91f, 55f, -15f, fill(gold).apply {
            shader = RadialGradient(0f, -48f, 55f, 0xfffffadc.toInt(), 0xffed9542.toInt(), Shader.TileMode.CLAMP)
        })
        // A paw cut out in the light, framed by the two curtains.
        drawOval(-14f, -46f, 14f, -24f, fill(rim))
        for (x in listOf(-17f, -6f, 6f, 17f)) drawCircle(x, if (kotlin.math.abs(x) < 10) -55f else -48f, 4.7f, fill(rim))
        for (sign in listOf(-1f, 1f)) {
            save()
            scale(sign, 1f)
            val fold = Path().apply {
                moveTo(2f, -92f)
                quadTo(14f, -57f, 43f, -42f)
                lineTo(31f, -15f)
                lineTo(57f, -15f)
                lineTo(57f, -92f)
                close()
            }
            drawPath(fold, fill(0xffc5395e))
            drawPath(fold, edge(2f).apply { color = rim.toInt() })
            drawArc(3f, -149f, 125f, -62f, 105f, 59f, false, edge(3f).apply { color = 0xffff8482.toInt() })
            drawRoundRect(39f, -45f, 60f, -38f, 3f, 3f, fill(gold))
            drawCircle(54f, -106f, 7f, fill(gold))
            restore()
        }
        drawRoundRect(-66f, -107f, 66f, -92f, 5f, 5f, fill(0xff842946))
        drawRoundRect(-65f, -96f, 65f, -90f, 3f, 3f, fill(gold))
        drawRoundRect(-66f, -17f, 66f, -5f, 5f, 5f, fill(gold))
        drawCircle(0f, -102f, 16f, fill(rim))
        drawCircle(0f, -102f, 12f, fill(gold))
        drawCircle(5f, -107f, 10f, fill(rim))
    }
}
