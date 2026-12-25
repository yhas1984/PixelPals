package com.pixelpals.app.core.review

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.View
import android.view.animation.DecelerateInterpolator
import androidx.core.graphics.ColorUtils
import com.pixelpals.app.R
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.visuals.CompanionPalette
import com.pixelpals.app.data.catalog.CosmeticEffect
import com.pixelpals.app.feature.home.SceneCosmeticPainter
import com.pixelpals.app.feature.home.UiMotion

/** A single welcome gesture. The illustration stays still afterwards. */
internal class ReviewIllustration(context: Context, attrs: AttributeSet) : View(context, attrs) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val props = SceneCosmeticPainter(context)
    private val path = Path()
    private val outline = Path()
    private val frame = RectF()
    private var progress = 1f
    private var animation: ValueAnimator? = null
    private var portrait: ReviewPortrait? = null
    private var tint: ColorFilter? = null
    private var sky: Shader? = null
    private var accent = 0
    private val paper = context.getColor(R.color.surface_elevated)

    fun bind(value: ReviewPortrait) {
        portrait = value
        accent = CompanionPalette.forPet(value.pet, value.stage).accent
        tint = (value.effect as? CosmeticEffect.TintEffect)?.let { ColorMatrixColorFilter(it.toColorMatrix()) }
        progress = if (UiMotion.enabled(context)) 0f else 1f
        invalidate()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (progress == 1f) return
        animation = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 540L
            interpolator = DecelerateInterpolator()
            addUpdateListener { progress = it.animatedValue as Float; invalidate() }
            start()
        }
    }

    override fun onDetachedFromWindow() {
        animation?.cancel()
        animation = null
        super.onDetachedFromWindow()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        val radius = 28f * resources.displayMetrics.density
        outline.reset()
        outline.addRoundRect(0f, 0f, w.toFloat(), h + radius, radius, radius, Path.Direction.CW)
        sky = LinearGradient(0f, 0f, 0f, h.toFloat(), mix(.24f), paper, Shader.TileMode.CLAMP)
    }

    private fun mix(amount: Float) = ColorUtils.blendARGB(paper, accent, amount)

    override fun onDraw(canvas: Canvas) {
        val pet = portrait ?: return
        val w = width.toFloat()
        val h = height.toFloat()
        canvas.save()
        canvas.clipPath(outline)
        paint.shader = sky
        canvas.drawRect(0f, 0f, w, h, paint)
        paint.shader = null
        paint.color = mix(.16f)
        canvas.drawCircle(w * .5f, h * .53f, h * .43f, paint)
        paint.color = mix(.09f)
        canvas.drawOval(-w * .25f, h * .70f, w * .77f, h * 1.4f, paint)
        canvas.drawOval(w * .36f, h * .76f, w * 1.27f, h * 1.4f, paint)
        paint.color = paper
        canvas.drawOval(-w * .32f, h * .84f, w * 1.32f, h * 1.75f, paint)
        drawDetails(canvas, w, h)
        canvas.restore()
        val side = minOf(w * .52f, h * if (pet.stage == PetStage.BABY) .65f else .78f)
        val scale = side / maxOf(pet.bounds.width(), pet.bounds.height())
        val half = pet.bounds.width() * scale / 2f
        val bottom = h * .89f
        paint.color = ColorUtils.setAlphaComponent(CompanionPalette.forPet(pet.pet, pet.stage).rim, 38)
        canvas.drawOval(w / 2 - half * .81f, bottom - h * .034f, w / 2 + half * .81f, bottom + h * .034f, paint)
        val y = bottom - h * .052f * kotlin.math.sin(progress * Math.PI).toFloat()
        frame.set(w / 2 - half, y - pet.bounds.height() * scale, w / 2 + half, y)
        paint.color = Color.WHITE
        paint.colorFilter = tint
        canvas.drawBitmap(pet.bitmap, pet.bounds, frame, paint)
        paint.colorFilter = null
        props.drawAt(canvas, pet.effect, frame.centerX(), frame.centerY(), side, side, w, h, 0f, 1f)
    }

    private fun drawDetails(canvas: Canvas, w: Float, h: Float) {
        paint.color = context.getColor(R.color.golden_accent)
        sparkle(canvas, w * .19f, h * .38f, h * .065f)
        sparkle(canvas, w * .83f, h * .54f, h * .044f)
        paint.color = mix(.76f)
        sparkle(canvas, w * .26f, h * .62f, h * .036f)
        canvas.drawCircle(w * .26f, h * .24f, h * .015f, paint)
        canvas.drawCircle(w * .78f, h * .63f, h * .014f, paint)
        canvas.save()
        canvas.translate(w * .76f, h * (.34f - progress * .08f))
        canvas.rotate(12f)
        val size = h * .065f
        canvas.scale(size, size)
        paint.color = 0xffe96976.toInt()
        path.reset()
        path.moveTo(0f, .92f)
        path.cubicTo(-2.1f, -.47f, -.55f, -1.42f, 0f, -.57f)
        path.cubicTo(.55f, -1.42f, 2.1f, -.47f, 0f, .92f)
        canvas.drawPath(path, paint)
        canvas.restore()
    }

    private fun sparkle(canvas: Canvas, x: Float, y: Float, r: Float) {
        path.reset()
        path.moveTo(x, y - r)
        path.quadTo(x + r * .12f, y - r * .12f, x + r * .76f, y)
        path.quadTo(x + r * .12f, y + r * .12f, x, y + r)
        path.quadTo(x - r * .12f, y + r * .12f, x - r * .76f, y)
        path.quadTo(x - r * .12f, y - r * .12f, x, y - r)
        canvas.drawPath(path, paint)
    }
}
