package com.pixelpals.app.feature.home

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.drawable.Drawable
import com.pixelpals.app.R
import com.pixelpals.app.data.catalog.CosmeticEffect
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** One illustration per equipped item. Home, catalogue portraits and overlays share the motion. */
internal class SceneCosmeticPainter(
    private val context: Context,
    private val paint: Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER },
) {
    private var current: String = ""
    private var icon: Drawable? = null

    fun draw(canvas: Canvas, effect: CosmeticEffect?, actor: RectF, seconds: Float): Unit {
        // The smallest babies still need a legible orbit at room scale (1000 × 760).
        val size = if (effect is CosmeticEffect.AuraEffect) maxOf(actor.width() * .82f, 124f)
            else actor.width() * .75f
        drawAt(canvas, effect, actor.centerX(), actor.centerY(), size, size, 1000f, 760f, seconds, 1f)
    }

    fun drawAt(canvas: Canvas, effect: CosmeticEffect?, cx: Float, cy: Float, sizeX: Float, sizeY: Float,
               width: Float, height: Float, seconds: Float, opacity: Float): Unit {
        if (width <= 0f || height <= 0f || opacity <= 0f) return
        val limit = minOf(width, height)
        when (effect) {
            is CosmeticEffect.AuraEffect -> {
                select(effect.artwork)
                val size = minOf(sizeX * effect.sizeRatio, limit * .115f)
                paint.textSize = size
                val radius = minOf(sizeX * effect.radiusRatio, (limit * .5f - size * .61f).coerceAtLeast(0f))
                for (i in 0 until effect.count) {
                    val angle = seconds * effect.speed + 2f * PI.toFloat() * i / effect.count
                    val wave = sin(2f * angle + seconds)
                    val x = cx + cos(angle) * radius
                    val y = cy + sin(angle) * radius
                    val tilt = when (current) {
                        "aura_leaves", "aura_snow" -> angle * 57.3f
                        "aura_butterflies" -> 24f * wave
                        else -> 0f
                    }
                    val pulse = when (current) {
                        "aura_fire", "aura_stars", "aura_hearts" -> .89f + .11f * wave
                        else -> 1f
                    }
                    drawIcon(canvas, effect.emoji, x, y, width, height, size * pulse, tilt, opacity * .92f)
                }
            }
            is CosmeticEffect.FloatEffect -> {
                select(effect.artwork)
                val size = minOf(sizeX * effect.sizeRatio, limit * .8f)
                paint.textSize = size
                val phase = seconds * effect.bobSpeed
                val x = cx + sizeX * effect.xRatio
                val y = cy + sizeY * (effect.yRatio + sin(phase) * effect.bobAmplitude)
                val tilt = when (current) {
                    "float_cherry" -> phase * 42f
                    "float_wand", "float_fish", "float_balloon", "float_umbrella" -> 12f * sin(phase)
                    else -> 0f
                }
                drawIcon(canvas, effect.emoji, x, y, width, height, size, tilt, opacity)
            }
            else -> Unit
        }
    }

    private fun select(id: String): Unit {
        if (current == id) return
        current = id
        val resource: Int = when (id) {
            "aura_stars" -> R.drawable.extra_stars
            "aura_fire" -> R.drawable.extra_fire
            "aura_bubbles" -> R.drawable.extra_bubbles
            "aura_butterflies" -> R.drawable.extra_butterflies
            "aura_hearts" -> R.drawable.extra_hearts
            "aura_leaves" -> R.drawable.extra_leaves
            "aura_snow" -> R.drawable.extra_snow
            "float_crown" -> R.drawable.extra_crown
            "float_wand" -> R.drawable.extra_wand
            "float_umbrella" -> R.drawable.extra_umbrella
            "float_tophat" -> R.drawable.extra_tophat
            "float_bow" -> R.drawable.extra_bow
            "float_bone" -> R.drawable.extra_bone
            "float_fish" -> R.drawable.extra_fish
            "float_cloud" -> R.drawable.extra_cloud
            "float_bolt" -> R.drawable.extra_bolt
            "float_cherry" -> R.drawable.extra_cherry
            "float_moon" -> R.drawable.extra_moon
            "float_balloon" -> R.drawable.extra_balloon
            else -> 0
        }
        icon = if (resource == 0) null else context.getDrawable(resource)?.mutate()?.apply {
            setBounds(-48, -48, 48, 48)
        }
    }

    private fun drawIcon(canvas: Canvas, glyph: String, x: Float, y: Float, width: Float, height: Float,
                         size: Float, tilt: Float, opacity: Float): Unit {
        if (size <= 0f) return
        val alpha: Int = (opacity.coerceIn(0f, 1f) * 255f).toInt()
        val margin: Float = size * .60f
        val px: Float = x.coerceIn(margin, width - margin)
        val py: Float = y.coerceIn(margin, height - margin)
        val image: Drawable? = icon
        if (image == null) {
            paint.alpha = alpha
            canvas.drawText(glyph, px, py - (paint.ascent() + paint.descent()) / 2f, paint)
            return
        }
        canvas.save()
        canvas.translate(px, py)
        canvas.rotate(tilt)
        canvas.scale(size / 96f, size / 96f)
        if (image.alpha != alpha) image.alpha = alpha
        image.draw(canvas)
        canvas.restore()
    }
}
