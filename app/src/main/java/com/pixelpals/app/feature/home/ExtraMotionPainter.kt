package com.pixelpals.app.feature.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.MokiSurface
import com.pixelpals.app.data.catalog.CosmeticEffect
import com.pixelpals.app.data.catalog.CosmeticEquipment
import kotlin.math.sin

/** Pure decoration. Neither the live renderer nor the fitting room owns touch targets. */
internal class ExtraMotionPainter(private val desktopPet: PetType? = null) {
    val motion = ExtraMotion()
    private val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val path = Path()
    private val bounds = RectF()
    // Only the two petals are shared with Home. Do not retain a pose, tint or orientation.
    private val stamps = arrayOfNulls<Bitmap>(if (desktopPet != null) 4 else 2)
    private val stampPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val stampBox = RectF(-.08f, -.08f, .08f, .08f)

    private fun stamp(c: Canvas, index: Int) {
        val image = stamps[index] ?: Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888).also {
            val surface = Canvas(it)
            surface.translate(24f, 24f)
            surface.scale(300f, 300f)
            val alpha = opacity
            opacity = 1f
            when (index) {
                0, 1 -> petal(surface, index == 0)
                else -> honey(surface, checkNotNull(desktopPet), index == 3)
            }
            opacity = alpha
            stamps[index] = it
        }
        stampPaint.alpha = (255 * opacity).toInt().coerceIn(0, 255)
        c.drawBitmap(image, null, stampBox, stampPaint)
    }
    private var opacity = 1f
    private var screenX = 0f
    private var screenY = 0f

    fun configure(equipment: CosmeticEquipment) = motion.configure(equipment)

    private fun color(rgb: Int, stroke: Float = 0f) {
        ink.color = rgb
        ink.alpha = (255 * opacity).toInt().coerceIn(0, 255)
        ink.style = if (stroke > 0) Paint.Style.STROKE else Paint.Style.FILL
        ink.strokeWidth = stroke
    }

    /** In the overlay, the window origin moves while its Canvas stays local. */
    fun origin(x: Float, y: Float) {
        screenX = x
        screenY = y
    }

    private var lastSurface = MokiSurface.BOTTOM
    private var lastAirborne = false

    /** Rotate both the canvas and the world history. Moki walks along the local X axis
     * on each wall. A new plane or a landing starts a fresh set of marks. */
    fun desktopTrail(c: Canvas, pet: PetType, cx: Float, cy: Float, size: Float, now: Long,
                     reduced: Boolean, alpha: Float, airborne: Boolean, windowX: Int, windowY: Int,
                     surface: MokiSurface = MokiSurface.BOTTOM,
                     viewportWidth: Int = c.width, viewportHeight: Int = c.height,
                     localX: Int = 0, localY: Int = 0) {
        val style = motion.trail ?: return
        if (size <= 0f || alpha <= .05f) return motion.clearTrail()
        if (surface != lastSurface || airborne != lastAirborne) motion.clearTrail()
        lastSurface = surface
        lastAirborne = airborne
        val x = windowX + cx
        val y = windowY + cy
        when (surface) {
            MokiSurface.BOTTOM -> origin(x, y)
            MokiSurface.RIGHT -> origin(-y, x)
            MokiSurface.TOP -> origin(-x, -y)
            MokiSurface.LEFT -> origin(y, -x)
        }
        val base = size * .405f
        motion.sample(screenX, base + screenY, size, now)
        if (motion.count == 0) return
        // The drawable area rotates with the contact plane, independently of screen history.
        val left = cx + localX
        val top = cy + localY
        val right = viewportWidth - left
        val bottom = viewportHeight - top
        when (surface) {
            MokiSurface.BOTTOM -> bounds.set(-left, -top, right, bottom)
            MokiSurface.RIGHT -> bounds.set(-bottom, -left, top, right)
            MokiSurface.TOP -> bounds.set(-right, -bottom, left, top)
            MokiSurface.LEFT -> bounds.set(-top, -right, bottom, left)
        }
        c.save()
        c.translate(cx, cy)
        c.rotate(surface.rotationDegrees)
        drawTrail(c, style, pet, 0f, base, size, now, reduced, alpha, airborne)
        c.restore()
    }

    fun behind(c: Canvas, pet: PetType, cx: Float, base: Float, size: Float, now: Long,
               reduced: Boolean, alpha: Float = 1f, airborne: Boolean = false,
               viewportWidth: Float = c.width.toFloat(), viewportHeight: Float = c.height.toFloat()) {
        val style = motion.trail ?: return
        if (size <= 0f || alpha <= .05f) return motion.clearTrail()
        motion.sample(cx + screenX, base + screenY, size, now)
        if (motion.count == 0) return
        bounds.set(0f, 0f, viewportWidth, viewportHeight)
        drawTrail(c, style, pet, cx, base, size, now, reduced, alpha, airborne)
    }

    private fun drawTrail(c: Canvas, style: CosmeticEffect.Trail, pet: PetType, cx: Float, base: Float,
                          size: Float, now: Long, reduced: Boolean, alpha: Float, airborne: Boolean) {
        val isComet = style == CosmeticEffect.Trail.COMET
        val silk = pet == PetType.TELA
        val count = if (reduced) 1 else motion.count
        // Leave space for the entire rotated print or the curve, round caps and highlight.
        val margin = size * (if (isComet) .046f else .077f) + 1f
        bounds.inset(margin, margin)
        if (bounds.isEmpty || cx < bounds.left || cx > bounds.right) return
        val offset = motion.direction * size * .32f
        val room = if (motion.direction > 0f) cx - bounds.left else bounds.right - cx
        // Reserve three ordinary steps even as old samples expire. Compress the spacing,
        // never the artwork. A very fast jump can require more room than the usual stride.
        var reach = size * (if (reduced) .44f else .68f)
        for (i in 0 until count) {
            reach = maxOf(reach, (cx - (motion.xs[i] - screenX - offset)) * motion.direction)
        }
        // Keep the bright tip at the edge of the fur. Scaling it towards the centre
        // would hide it behind wide poses such as the adult Corgi's hip.
        val tip = if (isComet) minOf(size * .305f, room * .65f) else 0f
        val anchor = cx - motion.direction * tip
        val spacing = minOf(1f, (room - tip) / (reach - tip))
        if (spacing <= 0f) return
        var endX = anchor
        var endY = (base - size * .22f).coerceIn(bounds.top, bounds.bottom)
        for (i in 0 until count) {
            val progress = (now - motion.timestamps[i]).toFloat() / style.durationMs
            val fade = if (i == 0) 1f else (spacing * 2f).coerceAtMost(1f)
            opacity = alpha * fade * if (reduced) .8f else (1f - progress)
            val x = (anchor + (motion.xs[i] - screenX - offset - anchor) * spacing).coerceIn(bounds.left, bounds.right)
            val lift = if (isComet || airborne) .22f else .04f + (motion.step + i) % 2 * .045f
            val y = (motion.ys[i] - screenY - size * lift).coerceIn(bounds.top, bounds.bottom)
            if (isComet && (desktopPet != null || size <= 180f)) {
                // The quadratic bow is at most 0.006 body units, about 1 px for small actors.
                // Draw the short links in viewport space, retaining each tip and its fade.
                color(if (silk) 0xff322269.toInt() else 0xff5244a7.toInt(),
                    size * ((if (silk) .066f else .052f) - i * .013f))
                c.drawLine(x, y, endX, endY, ink)
                color(if (silk) 0xffe5eaff.toInt() else 0xffc7c2ff.toInt(),
                    size * ((if (silk) .032f else .022f) - i * .006f))
                c.drawLine(x, y, endX, endY, ink)
                color(0xfffff6c2.toInt())
                c.drawCircle(endX, endY, size * (if (i == 0) .027f else .011f), ink)
                endX = x
                endY = y
                continue
            }
            c.save()
            c.translate(x, y)
            c.scale(size, size)
            if (isComet) {
                comet(c, (endX - x) / size, (endY - y) / size, i, silk)
                endX = x
                endY = y
            } else if (pet == desktopPet) {
                if (motion.direction < 0f && !airborne && pet != PetType.BLOOP && pet != PetType.ANGEL &&
                    pet != PetType.MENTA && pet != PetType.YUKI && pet != PetType.TELA) c.scale(-1f, 1f)
                stamp(c, if (airborne) 3 else 2)
            } else {
                honey(c, pet, airborne)
            }
            c.restore()
        }
    }

    private fun honey(c: Canvas, pet: PetType, airborne: Boolean) {
        if (pet == PetType.TELA) {
            // A dark rim separates the gold from the amber room and the bright web threads.
            color(0xff482249.toInt(), .035f)
            c.drawOval(-.047f, -.022f, .047f, .022f, ink)
            color(0xffffdd64.toInt(), .017f)
            c.drawOval(-.047f, -.022f, .047f, .022f, ink)
            color(0xfffff8cd.toInt())
            c.drawCircle(.023f, -.048f, .018f, ink)
            return
        }
        color(0xff9a4f1b.toInt(), .016f)
        if (airborne || pet == PetType.BLOOP || pet == PetType.ANGEL || pet == PetType.MENTA ||
            pet == PetType.YUKI) {
            c.drawOval(-.048f, -.019f, .048f, .019f, ink)
            color(0xffffdf7b.toInt(), .009f)
            c.drawOval(-.048f, -.019f, .048f, .019f, ink)
            color(0xffffedaa.toInt())
            c.drawCircle(.023f, -.048f, .013f, ink)
            return
        }
        c.rotate(if (desktopPet != null) 65f else motion.direction * 65f)
        if (pet == PetType.PATITO) {
            path.rewind()
            path.moveTo(-.055f, -.034f)
            path.lineTo(-.016f, .028f)
            path.lineTo(.016f, .028f)
            path.lineTo(.055f, -.034f)
            path.lineTo(.017f, -.02f)
            path.lineTo(0f, -.055f)
            path.lineTo(-.017f, -.02f)
            path.close()
            c.drawPath(path, ink)
            color(0xffffc84a.toInt())
            c.drawPath(path, ink)
            return
        }
        for (layer in 0..1) {
            color(if (layer == 0) 0xff92481b.toInt() else 0xffffce58.toInt())
            val border = if (layer == 0) .006f else 0f
            c.drawCircle(0f, .018f, .029f + border, ink)
            for (toe in -1..1) c.drawCircle(toe * .034f, if (toe == 0) -.036f else -.019f, .012f + border, ink)
        }
    }

    private fun comet(c: Canvas, dx: Float, dy: Float, i: Int, silk: Boolean) {
        path.rewind()
        path.moveTo(0f, 0f)
        path.quadTo(dx * .5f, dy * .5f + .012f, dx, dy)
        color(if (silk) 0xff322269.toInt() else 0xff5244a7.toInt(), (if (silk) .066f else .052f) - i * .013f)
        c.drawPath(path, ink)
        color(if (silk) 0xffe5eaff.toInt() else 0xffc7c2ff.toInt(), (if (silk) .032f else .022f) - i * .006f)
        c.drawPath(path, ink)
        color(0xfffff6c2.toInt())
        c.drawCircle(dx, dy, if (i == 0) .027f else .011f, ink)
    }

    fun front(c: Canvas, cx: Float, cy: Float, size: Float, now: Long, reduced: Boolean, alpha: Float = 1f,
              viewport: Float = c.width.toFloat(), badgeBottom: Float = 0f, localX: Int = 0) {
        val style = motion.touch ?: return
        val age = motion.progress(now)
        if (age >= 1f || alpha <= .05f || size <= 0f) return
        val t = if (reduced) .42f else age
        opacity = alpha * minOf(1f, (1f - t) * 2.4f)
        c.save()
        val room = if (motion.side < 0) cx + localX else viewport - cx - localX
        val edge = if (desktopPet == null) .14f else if (style == CosmeticEffect.Touch.BLOOM) .205f else .21f
        val reach = minOf(size * .435f, room - size * edge)
        // Reserve the entire upward sweep on the badge side, including the rotated outline.
        val y = cy - size * .035f
        val top = if (style == CosmeticEffect.Touch.BLOOM) .30f else .215f
        c.translate(cx + motion.side * reach.coerceAtLeast(.12f * size),
            if (badgeBottom > 0) maxOf(y, badgeBottom + size * top) else y)
        c.scale(motion.side * size, size)
        when (style) {
            CosmeticEffect.Touch.BLOOM -> petals(c, t, size)
            CosmeticEffect.Touch.RIPPLE -> ripple(c, t)
        }
        c.restore()
    }

    private val petalPath by lazy(LazyThreadSafetyMode.NONE) {
        Path().apply {
            moveTo(0f, .065f)
            cubicTo(-.053f, .026f, -.064f, -.065f, 0f, -.036f)
            cubicTo(.055f, -.072f, .061f, .013f, 0f, .065f)
            close()
        }
    }

    private fun petal(c: Canvas, centre: Boolean) {
        color(0xff9d325d.toInt(), .015f)
        c.drawPath(petalPath, ink)
        color(if (centre) 0xffff8199.toInt() else 0xffffb3ca.toInt())
        c.drawPath(petalPath, ink)
        color(0xfffff0dd.toInt(), .012f)
        c.drawLine(-.019f, -.017f, -.013f, .008f, ink)
    }

    private fun petals(c: Canvas, t: Float, currentSize: Float) {
        val open = sin(t * 2.3f)
        val scale = .56f + .53f * open
        for (i in -1..1) {
            c.save()
            c.translate(open * (.052f + i * .072f), t * t * .31f - open * (.20f - i * .11f))
            c.rotate(130f * t + i * 58f)
            c.scale(scale, scale)
            // Preserve vector detail for large previews.
            if (desktopPet != null || c.isHardwareAccelerated && currentSize <= 270f)
                stamp(c, if (i == 0) 0 else 1) else petal(c, i == 0)
            c.restore()
        }
    }

    private fun ripple(c: Canvas, t: Float) {
        for (i in 0..1) {
            val r = .025f + (t - i * .23f) * .17f
            if (r <= .016f) continue
            color(0xff195998.toInt(), .025f)
            c.drawCircle(0f, 0f, r, ink)
            color(0xff93edff.toInt(), .013f)
            c.drawCircle(0f, 0f, r, ink)
            color(0xffffffff.toInt(), .011f)
            c.drawArc(-r, -r, r, r, 205f, 50f, false, ink)
        }
    }
}
