package com.pixelpals.app.feature.home

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.pixelpals.app.core.domain.PetType
import kotlin.math.cos
import kotlin.math.sin

/** The prop stays at floor level. Its visitor moves in a small arc above it. */
internal object DiscoveryPainter {
    private val paint: Paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glow: RadialGradient = RadialGradient(0f, 0f, 1f, 0xadffdf7b.toInt(), 0x00fff2a1, Shader.TileMode.CLAMP)
    private val leaf: Path = Path().apply {
        moveTo(-1f, 0f)
        quadTo(-.25f, -1.32f, 1f, 0f)
        quadTo(.02f, .98f, -1f, 0f)
        close()
    }
    private val wing: Path = Path().apply {
        moveTo(0f, 0f)
        cubicTo(.26f, -.96f, 1.28f, -1f, .88f, -.16f)
        quadTo(.73f, .12f, .45f, .13f)
        cubicTo(1f, .32f, .34f, 1.19f, 0f, .18f)
        close()
    }
    private val star: Path = Path().apply {
        moveTo(0f, -1f)
        quadTo(.1f, -.1f, .8f, 0f)
        quadTo(.1f, .1f, 0f, 1f)
        quadTo(-.1f, .1f, -.8f, 0f)
        quadTo(-.1f, -.1f, 0f, -1f)
    }

    fun guide(canvas: Canvas, x: Float, y: Float, size: Float, time: Float): Unit {
        val width: Float = size * (.48f + .06f * sin(time * 4f))
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = size * .022f
        paint.color = 0xcaffedac.toInt()
        canvas.drawOval(x - width, y - size * .09f, x + width, y + size * .09f, paint)
        paint.style = Paint.Style.FILL
    }

    fun animateObject(canvas: Canvas, kind: DecorationKind, box: RectF, seconds: Float,
                      glowRadius: Float = box.width()): Unit {
        val amount: Float = envelope(seconds)
        if (amount <= 0f) return
        val x: Float = box.centerX()
        val y: Float = box.centerY()
        when (kind) {
            DecorationKind.PLANT -> canvas.rotate(6f * sin(seconds * 10f) * amount, x, box.bottom)
            DecorationKind.TOY -> canvas.translate(0f, -box.height() * .1f * amount * kotlin.math.abs(sin(seconds * 7f)))
            DecorationKind.LAMP -> illuminate(canvas, x, y, glowRadius * amount)
            else -> Unit
        }
    }

    private fun illuminate(canvas: Canvas, x: Float, y: Float, radius: Float): Unit {
        canvas.save()
        canvas.translate(x, y)
        canvas.scale(radius, radius)
        paint.color = -1
        paint.shader = glow
        canvas.drawCircle(0f, 0f, 1f, paint)
        paint.shader = null
        canvas.restore()
    }

    fun envelope(seconds: Float): Float = minOf(seconds * 5f, (1.32f - seconds) * 4f).coerceIn(0f, 1f)

    fun draw(canvas: Canvas, pet: PetType, x: Float, y: Float, size: Float, side: Float, time: Float): Unit {
        val amount: Float = envelope(time)
        if (amount <= 0f) return
        canvas.save()
        canvas.translate(x, y)
        canvas.scale(side * size, size)
        val arc: Float = sin(time * 2.38f)
        when (pet) {
            PetType.CORGI -> {
                canvas.translate(.06f + arc * .21f, -.40f * arc + .06f * sin(time * 7f))
                canvas.rotate(-30f + 32f * cos(time * 6f))
                canvas.scale(.16f * amount, .16f * amount)
                paint.color = 0xff537338.toInt()
                canvas.drawPath(leaf, paint)
                canvas.scale(.91f, .86f)
                paint.color = 0xffacd95a.toInt()
                canvas.drawPath(leaf, paint)
                paint.color = 0xff527b3e.toInt()
                paint.strokeWidth = .09f
                canvas.drawLine(-1.32f, .13f, .61f, -.10f, paint)
            }
            PetType.GINGER -> {
                canvas.translate(.1f + .33f * arc, -.35f * arc + .08f * sin(time * 11f))
                canvas.rotate(17f * sin(time * 6f))
                canvas.scale(.20f * amount, .20f * amount)
                for (i: Int in 0..1) {
                    canvas.save()
                    canvas.scale((if (i == 0) 1f else -1f) * (.72f + .28f * cos(time * 25f)), 1f)
                    paint.color = 0xff564279.toInt()
                    canvas.drawPath(wing, paint)
                    canvas.scale(.88f, .81f)
                    paint.color = 0xffcc98ff.toInt()
                    canvas.drawPath(wing, paint)
                    paint.color = 0xffffe7b5.toInt()
                    canvas.drawCircle(.59f, -.35f, .14f, paint)
                    canvas.restore()
                }
                paint.color = 0xff533464.toInt()
                canvas.drawOval(-.09f, -.37f, .09f, .47f, paint)
            }
            PetType.LUMI -> for (i: Int in 0..2) {
                val angle: Float = time * 5f + 2.0944f * i
                val dx: Float = .19f + .23f * cos(angle)
                val dy: Float = -.28f * arc + .19f * sin(angle)
                val radius: Float = (.095f + .023f * cos(angle)) * amount
                illuminate(canvas, dx, dy, 3f * radius)
                canvas.save()
                canvas.translate(dx, dy)
                canvas.scale(radius, radius)
                paint.color = 0xfffffece.toInt()
                canvas.drawPath(star, paint)
                canvas.restore()
            }
            else -> Unit
        }
        canvas.restore()
    }
}
