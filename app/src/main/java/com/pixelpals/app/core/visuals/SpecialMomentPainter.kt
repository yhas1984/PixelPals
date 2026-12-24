package com.pixelpals.app.core.visuals

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.PauseGesture
import com.pixelpals.app.core.motion.SpecialKind
import com.pixelpals.app.feature.home.InstinctExpression
import com.pixelpals.app.feature.home.ContextReactions
import kotlin.math.cos
import kotlin.math.sin

/** A keepsake drawn beside the face, entirely inside the existing sprite window. */
internal object SpecialMomentPainter {
    private val paint: Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val heart: Path = Path().apply {
        moveTo(0f, .88f)
        cubicTo(-2.04f, -.55f, -.6f, -1.42f, 0f, -.61f)
        cubicTo(.6f, -1.42f, 2.04f, -.55f, 0f, .88f)
        close()
    }
    private val line: Path = Path()
    private val measure: PathMeasure = PathMeasure(heart, false)
    private val point: FloatArray = FloatArray(2)
    private val glow: Path = Path().apply {
        moveTo(0f, -1f)
        quadTo(.08f, -.08f, .82f, 0f)
        quadTo(.08f, .08f, 0f, 1f)
        quadTo(-.08f, .08f, -.82f, 0f)
        quadTo(-.08f, -.08f, 0f, -1f)
    }

    fun draw(canvas: Canvas, pet: PetType, x: Float, y: Float, size: Float, reaction: ContextReactions): Unit {
        val t: Float = reaction.seconds / ContextReactions.ACCENT
        val scale: Float = minOf(t * 7f, (1f - t) * 5f, 1f)
        if (scale <= 0f || size <= 0f) return
        val side: Float = if (pet == PetType.LUMI) -1f else 1f
        val isFox: Boolean = pet == PetType.LUMI
        val unit: Float = size * (if (isFox) .101f else .118f) * scale * (1f + .06f * sin(t * 17f))
        val dx: Float = if (isFox) -.456f else .408f
        val elevation: Float = if (isFox) .07f else .19f
        canvas.save()
        canvas.translate(x + dx * size, y - size * (elevation + .07f * sin(t * 3.14f)))
        canvas.scale(unit, unit)
        canvas.rotate(side * (10f + 5f * sin(t * 8f)))
        val progress: Float = (t * 1.94f).coerceIn(0f, 1f)
        when (pet) {
            PetType.CORGI -> drawPaw(canvas, progress)
            PetType.GINGER -> drawYarn(canvas, progress)
            PetType.LUMI -> drawStars(canvas, progress, t)
            else -> Unit
        }
        canvas.restore()
        if (reaction.isAnniversary) drawConfetti(canvas, x, y, size, t, scale)
    }

    /** Remain upright when the body follows a wall or a web. Time belongs to the current pose. */
    fun drawInstinct(canvas: Canvas, pet: PetType, x: Float, y: Float, size: Float,
                     expression: InstinctExpression?, pause: PauseGesture?, desktop: Boolean = false) {
        val special = expression?.effect?.special ?: pause?.accent?.special ?: return
        val t = expression?.progress ?: pause?.momentProgress ?: return
        val scale = minOf(t * 6f, (1f - t) * 5f, 1f)
        if (scale <= 0f || size <= 0f) return
        // Moki rests high against the wall. Keep the badge below the tail, clear of the face.
        val below = desktop && pet == PetType.MOKI
        val web = pet == PetType.TELA
        val sign = if (pet == PetType.MOKI || web) -1f else 1f
        val rise = sin(t * 3.14159f)
        val unit = size * (if (web) .15f else .118f) * scale * (1f + .06f * sin(t * 16f))
        val offsetY = if (below) .39f - rise * .05f else (if (web) -.34f else -.27f) - rise * .085f
        canvas.save()
        canvas.translate(x + sign * .38f * size, y + size * offsetY)
        canvas.scale(unit, unit)
        canvas.rotate(sign * (9f + 6f * sin(t * 6f)))
        paint.style = Paint.Style.FILL
        paint.color = 0xff613352.toInt()
        canvas.drawPath(heart, paint)
        canvas.scale(.89f, .89f)
        paint.color = when (special) {
            SpecialKind.ANNIVERSARY -> 0xffffce58.toInt()
            SpecialKind.AFFECTION -> 0xffff7897.toInt()
            SpecialKind.REDISCOVER -> 0xff67e4d8.toInt()
        }
        canvas.drawPath(heart, paint)
        canvas.scale(.87f, .87f)
        paint.color = 0xff623248.toInt()
        canvas.drawPath(heart, paint)
        canvas.translate(0f, -.10f)
        drawEmblem(canvas, pet, t)
        canvas.restore()
        if (special == SpecialKind.ANNIVERSARY) drawConfetti(canvas, x, y, size, t, scale)
    }

    private fun drawEmblem(canvas: Canvas, pet: PetType, t: Float) {
        paint.color = 0xfffff4d0.toInt()
        paint.strokeWidth = .105f
        when (pet) {
            PetType.MOKI -> {
                val wing = .27f + .08f * sin(t * 26f)
                canvas.drawOval(-.56f, -wing, -.06f, .03f, paint)
                canvas.drawOval(.06f, -wing, .56f, .03f, paint)
                canvas.drawOval(-.13f, -.17f, .13f, .35f, paint)
            }
            PetType.TARO -> {
                canvas.rotate(t * 175f)
                repeat(4) {
                    canvas.drawOval(-.05f, -.53f, .22f, 0f, paint)
                    canvas.rotate(90f)
                }
                canvas.drawCircle(0f, 0f, .1f, paint)
            }
            PetType.PATITO -> {
                canvas.drawOval(-.5f, -.03f, .41f, .32f, paint)
                canvas.drawCircle(.19f, -.16f, .22f, paint)
                canvas.drawOval(.31f, -.19f, .58f, -.08f, paint)
                paint.color = 0xff623248.toInt()
                canvas.drawCircle(.24f, -.21f, .054f, paint)
            }
            PetType.BLOOP -> {
                paint.style = Paint.Style.STROKE
                canvas.drawCircle(-.18f, .04f, .27f, paint)
                canvas.drawCircle(.27f, -.24f, .16f, paint)
                canvas.drawCircle(.29f, .19f, .078f, paint)
            }
            PetType.ANGEL -> {
                paint.style = Paint.Style.STROKE
                canvas.drawOval(-.5f, -.25f, .5f, .14f, paint)
            }
            PetType.DIABLILLO -> {
                canvas.scale(.66f, .66f)
                canvas.drawPath(glow, paint)
                canvas.rotate(45f)
                canvas.scale(.7f, .7f)
                canvas.drawPath(glow, paint)
            }
            PetType.YUKI, PetType.TELA -> {
                if (pet == PetType.TELA) {
                    paint.style = Paint.Style.STROKE
                    canvas.drawCircle(0f, 0f, .32f, paint)
                }
                repeat(if (pet == PetType.TELA) 8 else 6) {
                    canvas.drawLine(0f, 0f, 0f, -.49f, paint)
                    if (pet == PetType.YUKI) {
                        canvas.drawLine(0f, -.32f, .13f, -.39f, paint)
                        canvas.drawLine(0f, -.32f, -.13f, -.39f, paint)
                    }
                    canvas.rotate(if (pet == PetType.TELA) 45f else 60f)
                }
            }
            PetType.MENTA -> {
                canvas.rotate(-32f)
                canvas.drawOval(-.49f, -.26f, .51f, .26f, paint)
                paint.color = 0xff623248.toInt()
                canvas.drawLine(-.48f, 0f, .18f, 0f, paint)
            }
            else -> Unit
        }
        paint.style = Paint.Style.FILL
    }

    private fun drawPaw(canvas: Canvas, progress: Float): Unit {
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = .21f
        paint.color = 0xff9a4438.toInt()
        canvas.drawPath(heart, paint)
        paint.strokeWidth = .14f
        paint.color = 0xfffff2cd.toInt()
        canvas.drawPath(heart, paint)
        paint.style = Paint.Style.FILL
        paint.color = 0xfff56d53.toInt()
        canvas.drawPath(heart, paint)
        paint.color = 0xfffff4d5.toInt()
        canvas.scale(progress, progress)
        canvas.drawOval(-.35f, -.11f, .35f, .33f, paint)
        for (i: Int in 0..3) {
            val high: Boolean = i == 1 || i == 2
            val cx: Float = (i - 1.5f) * .28f
            val cy: Float = if (high) -.34f else -.17f
            canvas.drawOval(cx - .105f, cy - .14f, cx + .105f, cy + .14f, paint)
        }
    }

    private fun traceHeart(canvas: Canvas, progress: Float, color: Int): Unit {
        line.rewind()
        measure.getSegment(0f, progress * measure.length, line, true)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = .17f
        paint.color = 0xff733350.toInt()
        canvas.drawPath(line, paint)
        paint.strokeWidth = .105f
        paint.color = color
        canvas.drawPath(line, paint)
        paint.style = Paint.Style.FILL
    }

    private fun drawYarn(canvas: Canvas, progress: Float): Unit {
        traceHeart(canvas, progress, 0xffff92bd.toInt())
        measure.getPosTan(progress * measure.length, point, null)
        canvas.translate(point[0], point[1])
        canvas.rotate(progress * 540f)
        paint.color = 0xff883552.toInt()
        canvas.drawCircle(0f, 0f, .37f, paint)
        paint.color = 0xfffa74ad.toInt()
        canvas.drawCircle(0f, 0f, .32f, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = .052f
        paint.color = 0xffffd4cb.toInt()
        for (i: Int in 0..2) {
            canvas.drawArc(-.28f, -.22f, .28f, .32f, 205f, 140f, false, paint)
            canvas.rotate(58f)
        }
        paint.style = Paint.Style.FILL
    }

    private fun drawStars(canvas: Canvas, progress: Float, t: Float): Unit {
        traceHeart(canvas, progress, 0xffffca59.toInt())
        for (i: Int in 0..9) {
            val fraction: Float = i / 10f
            if (fraction > progress) break
            measure.getPosTan(measure.length * fraction, point, null)
            val radius: Float = .26f + .08f * sin(i + t * 19f)
            canvas.save()
            canvas.translate(point[0], point[1])
            canvas.scale(radius, radius)
            paint.color = 0x55ffb92a
            canvas.drawCircle(0f, 0f, 1.3f, paint)
            paint.color = 0xffffffe5.toInt()
            canvas.drawPath(glow, paint)
            canvas.restore()
        }
    }

    private fun drawConfetti(canvas: Canvas, x: Float, y: Float, size: Float, t: Float, scale: Float): Unit {
        for (i: Int in 0..9) {
            val side: Float = if (i % 2 == 0) 1f else -1f
            val dx: Float = .34f + .042f * (i / 2) + .03f * cos(10f * t + i)
            val dy: Float = .26f - .54f * sin(t * 3.14f) - .03f * (i % 4) + .08f * cos(i * 3.4f)
            val radius: Float = size * scale * (.024f + .01f * sin(t * 22f + i))
            canvas.save()
            canvas.translate(x + side * size * dx, y + size * dy)
            canvas.rotate(t * 155f + i * 36f)
            canvas.scale(radius, radius)
            paint.color = if (i % 3 == 0) 0xffff8b85.toInt() else 0xffffd969.toInt()
            canvas.drawPath(glow, paint)
            canvas.restore()
        }
    }
}
