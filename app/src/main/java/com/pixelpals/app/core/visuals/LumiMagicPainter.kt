package com.pixelpals.app.core.visuals

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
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
