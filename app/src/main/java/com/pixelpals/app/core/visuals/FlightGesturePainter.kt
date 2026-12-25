package com.pixelpals.app.core.visuals

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.FlightGesture
import com.pixelpals.app.core.motion.InstinctChapter
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Tiny accents in the native pose's coordinates, shared by both Android canvases. */
internal object FlightGesturePainter {
    private val ink: Paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glow: Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = RadialGradient(0f, 0f, 1f, 0xffffe495.toInt(), 0x00ffbb42, Shader.TileMode.CLAMP)
    }
    private val star: Path = Path().apply {
        moveTo(0f, -1f)
        quadTo(.13f, -.13f, .8f, 0f)
        quadTo(.13f, .13f, 0f, 1f)
        quadTo(-.13f, .13f, -.8f, 0f)
        quadTo(-.13f, -.13f, 0f, -1f)
    }

    private val heart = Path().apply {
        moveTo(0f, .9f)
        cubicTo(-.26f, .62f, -1f, .14f, -1f, -.34f)
        cubicTo(-1f, -.95f, -.36f, -1.05f, 0f, -.53f)
        cubicTo(.36f, -1.05f, 1f, -.95f, 1f, -.34f)
        cubicTo(1f, .14f, .26f, .62f, 0f, .9f)
    }

    fun draw(canvas: Canvas, action: FlightGesture, size: Float, illusionist: Boolean = false): Unit {
        canvas.save()
        canvas.scale(size, size)
        if (action.ritual) {
            val progress = action.ritualProgress
            when (action.pet) {
                PetType.BLOOP -> heartBubble(canvas, progress, action.baby, illusionist)
                PetType.ANGEL -> starArch(canvas, progress, action.baby)
                PetType.DIABLILLO -> firework(canvas, progress, action.baby)
                else -> Unit
            }
            canvas.restore()
            return
        }
        val t: Float = action.phase
        val pulse: Float = sin(PI.toFloat() * t).coerceAtLeast(0f)
        when (action.pet) {
            PetType.BLOOP -> if (action.accents > 0 || action.frame == 6 || action.frame == 5) {
                drawBloopAccents(canvas, t, action.baby, illusionist && action.frame == 6,
                    action.accents.takeIf { it > 0 } ?: 3)
            }
            PetType.ANGEL -> if (action.accents > 0 || action.frame == 9 || action.frame == 12) {
                if (action.chapter == InstinctChapter.DISCOVERY) {
                    canvas.translate(.22f, -.19f - .12f * t)
                    drawLight(canvas, pulse * .058f)
                    canvas.restore()
                    return
                }
                val count: Int = action.accents.takeIf { it > 0 } ?: if (action.baby || action.gentle) 1 else 3
                repeat(count) { index: Int ->
                    val sign: Float = if (index == 1) -1f else 1f
                    val travel: Float = if (index == 2) .24f else .38f
                    canvas.save()
                    canvas.translate(sign * (.08f + travel * t), .08f - (.32f + index * .07f) * t)
                    drawLight(canvas, pulse * if (index == 0) .062f else .04f)
                    canvas.restore()
                }
            }
            PetType.DIABLILLO -> if (action.frame == 9) {
                repeat(action.accents.coerceAtLeast(1)) { index ->
                    canvas.save()
                    canvas.translate(-.31f - (.17f - .036f * index) * t, -.06f - (.13f + .105f * index) * t)
                    drawLight(canvas, pulse * (.031f - .004f * index))
                    canvas.restore()
                }
            }
            else -> Unit
        }
        canvas.restore()
    }

    private fun progress(t: Float, start: Float, end: Float): Float {
        val x = ((t - start) / (end - start)).coerceIn(0f, 1f)
        return x * x * (3f - 2f * x)
    }

    private fun bubble(canvas: Canvas, x: Float, y: Float, radius: Float) {
        if (radius <= .001f) return
        ink.color = 0x9ca5cfff.toInt()
        canvas.drawCircle(x, y, radius, ink)
        ink.style = Paint.Style.STROKE
        ink.strokeWidth = radius * .095f
        ink.color = 0xffe6f8ff.toInt()
        canvas.drawCircle(x, y, radius, ink)
        ink.style = Paint.Style.FILL
        ink.color = 0xffffffff.toInt()
        canvas.drawCircle(x - .42f * radius, y - .54f * radius, .145f * radius, ink)
    }

    private fun heartBubble(canvas: Canvas, t: Float, baby: Boolean, illusionist: Boolean) {
        val join = progress(t, .26f, .55f)
        val reveal = progress(t, .49f, .61f)
        val fade = 1f - progress(t, .79f, .92f)
        val center = if (baby) .35f else .30f
        val y = -.19f - .11f * progress(t, .54f, .91f)
        val radius = .061f * progress(t, .07f, .20f) * (1f - reveal)
        // The farther bubble goes below the face on its way around.
        bubble(canvas, -.34f + (center + .34f) * join, .10f - .29f * join + .17f * sin(PI.toFloat() * join), radius)
        bubble(canvas, center, .13f - .32f * progress(t, .19f, .52f), radius * .82f)
        val size = (if (baby) .108f else .099f) * reveal * fade
        if (size <= .001f) return
        bubble(canvas, center, y, size)
        if (illusionist) repeat(2) { index ->
            val theta: Float = PI.toFloat() * (index + (t - .5f) * 2f)
            canvas.save()
            canvas.translate(center + size * 1.36f * cos(theta), y + size * 1.30f * sin(theta))
            drawLight(canvas, size * .29f, outlined = true)
            canvas.restore()
        }
        canvas.save()
        canvas.translate(center, y)
        val beat = size * (.63f + .085f * sin(42f * t))
        canvas.scale(beat, beat)
        ink.color = 0xffeb427c.toInt()
        canvas.drawPath(heart, ink)
        canvas.restore()
    }

    private fun starArch(canvas: Canvas, t: Float, baby: Boolean) {
        val count = if (baby) 3 else 5
        val offer = progress(t, .62f, .83f)
        val fade = 1f - progress(t, .79f, .92f)
        for (i in 0 until count) {
            val u = i.toFloat() / (count - 1)
            val rise = progress(t, .13f + u * .23f, .33f + u * .23f)
            val side = 2f * u - 1f
            val hand = if (i == 0) offer else 0f
            val x = .39f * side * rise + .22f * hand
            // Keep the arch above the wings. Frame 12 holds the adult palm higher.
            val y = -.10f - (.435f - .13f * side * side) * rise + (if (baby) .48f else .36f) * hand
            val size = (.067f + .021f * hand) * rise * fade * if (i == 0) 1f else 1f - offer
            canvas.save()
            canvas.translate(x, y)
            drawLight(canvas, size, outlined = true)
            canvas.restore()
        }
    }

    private fun firework(canvas: Canvas, t: Float, baby: Boolean) {
        val launch = progress(t, .45f, .63f)
        val burst = progress(t, .60f, .84f)
        val fade = 1f - progress(t, .74f, .88f)
        if (launch == 0f || fade == 0f) return
        // Launch past the horns before the sparks spread back towards the face.
        val x = -.29f - .20f * launch
        val y = -.055f - .265f * launch
        canvas.save()
        canvas.translate(x, y)
        drawLight(canvas, (.044f + .034f * burst) * launch * fade)
        canvas.restore()
        if (burst == 0f) return
        val count = if (baby) 5 else 8
        val distance = (if (baby) .144f else .158f) * burst
        ink.strokeCap = Paint.Cap.ROUND
        ink.strokeWidth = .018f * fade
        for (i in 0 until count) {
            val angle = (2f * i / count - .5f) * PI.toFloat()
            val dx = cos(angle) * distance
            val dy = sin(angle) * distance
            val drop = .055f * burst * burst
            ink.color = if (i % 2 == 0) 0xffff8854.toInt() else 0xffffdd64.toInt()
            canvas.drawLine(x + dx * .58f, y + dy * .58f + drop, x + dx, y + dy + drop, ink)
            ink.color = 0xfffff5c2.toInt()
            canvas.drawCircle(x + dx, y + dy + drop, .017f * fade, ink)
        }
    }

    private fun drawLight(canvas: Canvas, radius: Float, outlined: Boolean = false): Unit {
        if (radius < .001f) return
        canvas.scale(radius, radius)
        canvas.drawCircle(0f, 0f, 2f, glow)
        if (outlined) {
            ink.style = Paint.Style.STROKE
            ink.strokeJoin = Paint.Join.ROUND
            ink.strokeWidth = .30f
            ink.color = 0xffb66118.toInt()
            canvas.drawPath(star, ink)
            ink.style = Paint.Style.FILL
        }
        ink.color = 0xffffae30.toInt()
        canvas.drawPath(star, ink)
        canvas.scale(.72f, .72f)
        ink.color = 0xfffff9da.toInt()
        canvas.drawPath(star, ink)
    }

    /** Canvas is centered on Bloop and scaled to one untrimmed cell. */
    fun drawBloopAccents(canvas: Canvas, t: Float, baby: Boolean, hat: Boolean, count: Int = 3): Unit {
        val pulse: Float = sin(PI.toFloat() * t).coerceAtLeast(0f)
        if (!hat) return drawWisps(canvas, t, pulse, count)
        canvas.save()
        canvas.translate(if (baby) -.23f else -.15f, -.23f - .11f * t)
        drawLight(canvas, pulse * .045f, outlined = true)
        canvas.restore()
    }

    private fun drawWisps(canvas: Canvas, t: Float, pulse: Float, count: Int): Unit {
        repeat(count) { index: Int ->
            val x: Float = (if (index == 1) -.32f else .29f) + .043f * sin(t * 5f + index)
            val y: Float = .18f - .4f * t - .09f * index
            val radius: Float = pulse * (.042f - index * .007f)
            ink.color = 0x989bcff9.toInt()
            canvas.drawCircle(x, y, radius, ink)
            ink.color = 0xe9ffffff.toInt()
            canvas.drawCircle(x - .32f * radius, y - .32f * radius, .36f * radius, ink)
        }
    }
}
