package com.pixelpals.app.feature.store

import com.pixelpals.app.feature.home.SceneCosmeticPainter
import com.pixelpals.app.data.catalog.CosmeticEffect
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.drawable.GradientDrawable
import android.util.AttributeSet
import androidx.appcompat.widget.AppCompatImageView
import androidx.core.graphics.ColorUtils
import com.pixelpals.app.R
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.visuals.CompanionPalette

/** A light, static stage for the existing outfit portraits. */
class LookShowcase(context: Context, attrs: AttributeSet) : AppCompatImageView(context, attrs) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val sparkle = Path().apply {
        moveTo(0f, -1f)
        quadTo(.08f, -.08f, 1f, 0f)
        quadTo(.08f, .08f, 0f, 1f)
        quadTo(-.08f, .08f, -1f, 0f)
        quadTo(-.08f, -.08f, 0f, -1f)
        close()
    }
    private val extras = SceneCosmeticPainter(context)
    private var aura: CosmeticEffect? = null
    private var light: Int = 0

    internal fun bind(row: CosmeticCatalogRow.Look) {
        aura = row.aura?.effect
        val palette = CompanionPalette.forPet(row.look.pet, row.stage)
        val surface = context.getColor(R.color.surface_elevated)
        light = ColorUtils.blendARGB(surface, context.getColor(R.color.golden_accent), .22f)
        background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(
            ColorUtils.blendARGB(surface, palette.accent, .20f),
            ColorUtils.blendARGB(context.getColor(R.color.surface_subtle), palette.accent, .09f),
        )).apply { cornerRadius = 16f * resources.displayMetrics.density }
        val density = resources.displayMetrics.density
        val top = if (row.stage == PetStage.BABY) 36 else 12
        val side = (density * 36).toInt()
        setPadding(side, (density * top).toInt(), side, (density * 19).toInt())
        setImageBitmap(row.icon)
    }

    override fun onDraw(canvas: Canvas) {
        val center = width * .5f
        val radius = height * .44f
        paint.color = light
        canvas.drawCircle(center, height * .49f, radius, paint)
        paint.color = 0x185D522D
        canvas.drawOval(center - radius, height * .84f, center + radius, height * .93f, paint)
        if (aura == null) {
            paint.color = 0xE2DF9826.toInt()
            star(canvas, .19f, .52f, .056f)
            star(canvas, .77f, .28f, .042f)
            star(canvas, .83f, .63f, .062f)
        } else {
            extras.drawAt(canvas, aura, center, height * .5f, radius * 1.6f, radius * 1.6f,
                width.toFloat(), height.toFloat(), 0f, 1f)
        }
        super.onDraw(canvas)
    }

    private fun star(canvas: Canvas, x: Float, y: Float, scale: Float) {
        val size = height * scale
        canvas.save()
        canvas.translate(width * x, height * y)
        canvas.scale(size, size)
        canvas.drawPath(sparkle, paint)
        canvas.restore()
    }
}
