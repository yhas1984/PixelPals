package com.pixelpals.app.core.visuals

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Efectos mágicos ligeros y deterministas de Lumi, compartidos por Inicio y el
 * overlay de escritorio. Se dibujan dentro de la transformación de la mascota,
 * así que siguen su espejo, inclinación y escala sin lógica duplicada.
 */
object LumiMagicPainter {
    /** A tired fox keeps a soft light. A stronger bond brightens an awake fox's orb. */
    fun intensity(base: Float, energy: Int, bond: Int, quiet: Boolean): Float {
        if (quiet || energy <= 25) return minOf(base, .24f)
        if (base >= 1f || base <= .45f) return base
        return (base * (.55f + energy.coerceIn(0, 100) * .004f + bond.coerceIn(0, 100) * .002f)).coerceAtMost(.85f)
    }

    fun drawAffection(canvas: Canvas, x: Float, y: Float, size: Float, progress: Float) {
        if (progress <= 0f || progress >= 1f) return
        val alpha: Float = sin(progress * PI) * 235f
        val radius: Float = size * (.045f + .019f * progress)
        val centerY: Float = y - progress * size * .16f
        drawGlow(canvas, x, centerY, radius * 2.2f, goldShader, alpha * .7f)
        for (i in 0 until 24) {
            val angle: Float = i * PI / 12f
            val s: Float = sin(angle)
            val dy: Float = (13f * cos(angle) - 5f * cos(2 * angle) - 2f * cos(3 * angle) - cos(4 * angle)) / 16f
            drawDot(canvas, x + radius * s * s * s, centerY - radius * dy, radius * .2f, 0xffff9285.toInt(), alpha)
        }
    }

    /** A warm pulse at the tail followed by three rising sparks after a meal. */
    /** A single glint on the actual orb. It is never a playable star. */
    fun drawFarewell(canvas: Canvas, x: Float, y: Float, size: Float, progress: Float) {
        val phase = (progress - .52f) / .32f
        if (phase !in 0f..1f) return
        val strength = sin(PI * phase)
        drawGlow(canvas, x, y, size * .13f, goldShader, 145f * strength)
        drawGlint(canvas, x + size * .036f, y - size * .042f, size * .046f * strength, gold, 255f * strength)
    }

    fun drawMealGlow(canvas: Canvas, x: Float, y: Float, size: Float, progress: Float) {
        if (progress <= 0f || progress >= 1f) return
        val warmth = sin(PI * progress)
        drawGlow(canvas, x, y, size * (.16f + .06f * warmth), goldShader, 245f * warmth)
        for (index in 0..2) {
            val t = (progress - .11f * index) / .77f
            if (t <= 0f || t >= 1f) continue
            val px = x + size * (index - 1) * .075f
            val py = y - size * (.085f + .15f * t)
            val intensity = sin(PI * t)
            drawGlint(canvas, px, py, size * (.024f + .014f * intensity), gold, 252f * intensity)
        }
    }

    private val starShape: Path = Path().apply {
        moveTo(0f, -39f)
        quadTo(5f, -5f, 35f, 0f)
        quadTo(5f, 5f, 0f, 39f)
        quadTo(-5f, 5f, -35f, 0f)
        quadTo(-5f, -5f, 0f, -39f)
        close()
    }

    /** A little moving lure ahead of the muzzle, distinct from the catchable play star. */
    fun drawTrail(canvas: Canvas, x: Float, y: Float, size: Float, left: Boolean, seconds: Float) {
        val side = if (left) -1f else 1f
        for (i in 0..2) {
            val phase = seconds * 3f - .55f * i
            val px = x + side * size * (.43f - i * .05f + .026f * cos(phase))
            val py = y + size * (.07f * sin(phase) - .08f + .022f * i)
            val radius = size * (.027f - i * .006f)
            drawGlow(canvas, px, py, radius * 2.5f, cyanShader, 158f)
            drawGlint(canvas, px, py, radius, gold, 236f - i * 44f)
        }
    }

    fun drawPlayStar(canvas: Canvas, x: Float, y: Float, seconds: Float) {
        val pulse: Float = 1f + .13f * sin(seconds * 6f)
        drawGlow(canvas, x, y, 56f * pulse, cyanShader, 206f)
        canvas.save()
        canvas.translate(x, y)
        canvas.scale(pulse, pulse)
        canvas.rotate(12f * sin(seconds * 3f))
        motePaint.color = 0xffffb54a.toInt()
        canvas.drawPath(starShape, motePaint)
        canvas.scale(.78f, .78f)
        motePaint.color = Color.WHITE
        canvas.drawPath(starShape, motePaint)
        canvas.restore()
        for (i in 0..3) {
            val angle: Float = i * PI / 2f + seconds * 2f
            drawDot(canvas, x + 36f * cos(angle), y + 36f * sin(angle), 4f, gold, 235f)
        }
    }

    private const val PI: Float = 3.1415927f
    private val gold: Int = Color.rgb(255, 226, 150)
    private val cyan: Int = Color.rgb(126, 244, 255)
    private val goldShader: Shader = RadialGradient(
        0f, 0f, 64f,
        intArrayOf(Color.argb(255, 255, 226, 150), Color.argb(120, 255, 226, 150), Color.argb(0, 255, 226, 150)),
        floatArrayOf(0f, .55f, 1f), Shader.TileMode.CLAMP,
    )
    private val cyanShader: Shader = RadialGradient(
        0f, 0f, 64f,
        intArrayOf(Color.argb(255, 126, 244, 255), Color.argb(120, 126, 244, 255), Color.argb(0, 126, 244, 255)),
        floatArrayOf(0f, .55f, 1f), Shader.TileMode.CLAMP,
    )
    private val glowPaint: Paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val motePaint: Paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rayPaint: Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }

    /** Halo suave detrás del sprite y resplandor del orbe de la cola. */
    fun drawAura(
        canvas: Canvas,
        centerX: Float,
        centerY: Float,
        size: Float,
        seconds: Float,
        intensity: Float,
        reducedMotion: Boolean,
        orbXFraction: Float = .63f,
        orbYFraction: Float = .45f,
    ) {
        if (size <= 0f || intensity <= 0f) return
        val energy: Float = intensity.coerceIn(0f, 1f)
        val pulse: Float = if (reducedMotion) .88f else .82f + .18f * sin(seconds * 2.2f)
        drawGlow(
            canvas, centerX, centerY - size * .04f, size * (.34f + .02f * pulse),
            goldShader, (14f + 26f * energy) * pulse,
        )
        val orbX: Float = centerX + (orbXFraction - .5f) * size
        val orbY: Float = centerY + (orbYFraction - .5f) * size
        val orbPulse: Float = if (reducedMotion) .9f else .78f + .22f * sin(seconds * 3.6f)
        drawGlow(canvas, orbX, orbY, size * (.10f + .03f * orbPulse), cyanShader, (44f + 70f * energy) * orbPulse)
    }

    /** Motas y destellos orbitando alrededor de la mascota, por encima del sprite. */
    fun drawMotes(
        canvas: Canvas,
        centerX: Float,
        centerY: Float,
        size: Float,
        seconds: Float,
        intensity: Float,
        reducedMotion: Boolean,
        orbXFraction: Float = .63f,
        orbYFraction: Float = .45f,
        magicProgress: Float = 0f,
    ) {
        if (size <= 0f || intensity <= 0f) return
        val energy: Float = intensity.coerceIn(0f, 1f)
        if (reducedMotion) {
            drawGlint(canvas, centerX - size * .22f, centerY - size * .24f, size * .034f, gold, 70f * energy)
            drawGlint(canvas, centerX + size * .26f, centerY - size * .10f, size * .024f, cyan, 60f * energy)
            return
        }
        val orbitCenterY: Float = centerY - size * .12f
        val rx: Float = size * .38f
        val ry: Float = size * .28f
        val count: Int = 6
        for (i in 0 until count) {
            val angle: Float = i * (Math.PI.toFloat() * 2f / count) + seconds * (.55f + (i % 2) * .12f)
            val x: Float = centerX + cos(angle) * rx
            val y: Float = orbitCenterY + sin(angle) * ry + sin(seconds * 1.8f + i) * size * .02f
            val twinkle: Float = .35f + .65f * abs(sin(seconds * 2.5f + i * 1.7f))
            val alpha: Float = (50f + 155f * energy) * twinkle
            val color: Int = if (i % 2 == 0) gold else cyan
            if (i % 3 == 0) {
                drawGlint(canvas, x, y, size * (.018f + .008f * twinkle), color, alpha)
            } else {
                drawDot(canvas, x, y, size * (.007f + .004f * twinkle), color, alpha)
            }
        }
        if (energy > .85f) {
            val orbX: Float = centerX + (orbXFraction - .5f) * size
            val orbY: Float = centerY + (orbYFraction - .5f) * size
            val glint: Float = .55f + .45f * abs(sin(seconds * 4.2f))
            drawGlint(canvas, orbX, orbY, size * .032f * glint, cyan, 210f * glint)
            if (magicProgress > 0f) drawSpell(canvas, orbX, orbY, size, magicProgress)
        }
    }

    /** A spark leaves the orb on the paw lift and fades before the clip loops. */
    private fun drawSpell(canvas: Canvas, x: Float, y: Float, size: Float, progress: Float): Unit {
        for (i in 0..4) {
            val t: Float = (progress - .26f - .032f * i) / .60f
            if (t <= 0f || t >= 1f) continue
            val alpha: Float = sin(t * Math.PI.toFloat()) * (245f - 32f * i)
            val px: Float = x - size * .44f * t
            val py: Float = y - size * (.14f * t + .17f * 4f * t * (1f - t))
            if (i == 0) drawGlint(canvas, px, py, size * .038f, gold, alpha)
            else drawDot(canvas, px, py, size * (.012f - .0015f * i), cyan, alpha)
        }
    }

    private fun drawGlow(canvas: Canvas, x: Float, y: Float, radius: Float, shader: Shader, alpha: Float) {
        if (radius <= 0f || alpha <= 0f) return
        canvas.save()
        canvas.translate(x, y)
        canvas.scale(radius / 64f, radius / 64f)
        glowPaint.shader = shader
        glowPaint.alpha = alpha.toInt().coerceIn(0, 255)
        canvas.drawCircle(0f, 0f, 64f, glowPaint)
        canvas.restore()
    }

    private fun drawGlint(canvas: Canvas, x: Float, y: Float, radius: Float, color: Int, alpha: Float) {
        if (radius <= 0f || alpha <= 0f) return
        val a: Int = alpha.toInt().coerceIn(0, 255)
        rayPaint.color = color
        rayPaint.alpha = a
        rayPaint.strokeWidth = (radius * .32f).coerceAtLeast(1f)
        canvas.drawLine(x - radius, y, x + radius, y, rayPaint)
        canvas.drawLine(x, y - radius, x, y + radius, rayPaint)
        motePaint.color = color
        motePaint.alpha = a
        canvas.drawCircle(x, y, radius * .38f, motePaint)
    }

    private fun drawDot(canvas: Canvas, x: Float, y: Float, radius: Float, color: Int, alpha: Float) {
        if (radius <= 0f || alpha <= 0f) return
        motePaint.color = color
        motePaint.alpha = alpha.toInt().coerceIn(0, 255)
        canvas.drawCircle(x, y, radius, motePaint)
    }
}
