package com.pixelpals.app.feature.home

import android.content.Context
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.drawable.Drawable
import com.pixelpals.app.R
import com.pixelpals.app.data.catalog.CosmeticEffect
import com.pixelpals.app.data.catalog.PilotAura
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
    private val motifTransform = Matrix()
    private val motifPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private var pilotImage: Bitmap? = null

    fun draw(canvas: Canvas, effect: CosmeticEffect?, actor: RectF, seconds: Float): Unit {
        // The smallest babies still need a legible orbit at room scale (1000 × 760).
        val size = if (effect is CosmeticEffect.AuraEffect) maxOf(actor.width() * .82f, 124f)
            else actor.width() * .75f
        drawAt(canvas, effect, actor.centerX(), actor.centerY(), size, size, 1000f, 760f, seconds, 1f)
    }

    fun drawAt(canvas: Canvas, effect: CosmeticEffect?, cx: Float, cy: Float, sizeX: Float, sizeY: Float,
               width: Float, height: Float, seconds: Float, opacity: Float,
               reactionX: Float = 0f, reactionY: Float = 0f, reactionRadius: Float = 0f,
               taroDesktop: Boolean = false, horizontalInset: Float = 0f): Unit {
        if (width <= 0f || height <= 0f || opacity <= 0f) return
        val limit = minOf(width, height)
        when (effect) {
            is CosmeticEffect.AuraEffect -> {
                select(effect.artwork)
                // The cap protects the viewport, while the motif keeps its body-relative size.
                val size = minOf(sizeX * effect.sizeRatio, limit * .28f)
                val motif = pilotImage
                if (motif == null && icon == null) paint.textSize = size
                val radius = minOf(sizeX * effect.radiusRatio, (limit * .5f - size * .61f).coerceAtLeast(0f))
                val lanterns = current == "aura_lanterns"
                val prism = current == "aura_prism"
                val flankOrbit = prism && taroDesktop
                val pulsing = current == "aura_fire" || current == "aura_stars" || current == "aura_hearts"
                val flutter = current == "aura_butterflies"
                val spins = prism || current == "aura_leaves" || current == "aura_snow"
                if (motif != null) motifPaint.alpha = (opacity * .92f * 255f).toInt().coerceIn(0, 255)
                val margin = size * .60f
                val inset = (margin + horizontalInset).coerceAtMost(width * .5f)
                for (i in 0 until effect.count) {
                    val angle = seconds * effect.speed + 2f * PI.toFloat() * i / effect.count
                    val wave = if (pulsing || flutter) sin(2f * angle + seconds) else 0f
                    val vertical = sin(angle)
                    val horizontal = if (lanterns) 0f else cos(angle)
                    // Taro's shell and hat leave less headroom than a single prism. Keep
                    // two spinning at his flanks and let the third sweep below his feet.
                    val side = if (i == 0) 1f else -1f
                    val x = when {
                        lanterns -> cx + radius * side * (.89f + .07f * vertical)
                        flankOrbit && i == 2 -> cx + radius * .52f * horizontal
                        flankOrbit -> cx + radius * side * (.96f + .035f * horizontal)
                        else -> cx + horizontal * radius
                    }
                    val y = when {
                        lanterns -> cy + radius * (vertical * .19f - .54f + .32f * i)
                        flankOrbit && i == 2 -> minOf(height - size * .62f, cy + radius * 1.28f) -
                            radius * (.04f + .04f * vertical)
                        flankOrbit -> cy + radius * (.14f + .43f * vertical)
                        else -> cy + vertical * radius
                    }
                    val tilt = when {
                        spins -> angle * 57.3f
                        lanterns -> vertical * 11f
                        flutter -> 24f * wave
                        else -> 0f
                    }
                    val pulse = if (pulsing) .89f + .11f * wave else 1f
                    // Leave a clear ring around the desktop reaction even while it fades away.
                    val avoid = reactionRadius > 0f && (lanterns || prism) &&
                        kotlin.math.abs(x - reactionX) < reactionRadius + size * .63f
                    val safeY = if (avoid) maxOf(y, reactionY + reactionRadius + size * .65f) else y
                    if (motif != null) {
                        // Reuse the orbit's sine and cosine for each spinning prism.
                        if (prism) motifTransform.setSinCos(vertical, horizontal)
                        else motifTransform.setRotate(tilt)
                        motifTransform.preTranslate(-48f, -48f)
                        motifTransform.postScale(size / 96f, size / 96f)
                        motifTransform.postTranslate(x.coerceIn(inset, width - inset),
                            safeY.coerceIn(margin, height - margin))
                        canvas.drawBitmap(motif, motifTransform, motifPaint)
                    } else {
                        drawIcon(canvas, effect.emoji, x, safeY, width, height, size * pulse, tilt, opacity * .92f)
                    }
                }
            }
            is CosmeticEffect.FloatEffect -> {
                select(effect.artwork)
                val size = minOf(sizeX * effect.sizeRatio, limit * .8f)
                if (icon == null) paint.textSize = size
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
        val pilot = PilotAura.find(id)
        pilotImage = pilot?.render(context)
        if (pilot != null) {
            // A single 36 KiB texture per painter. Owned items keep a glyph if decoding fails.
            icon = null
            return
        }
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
