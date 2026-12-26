package com.pixelpals.app.feature.store

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import com.pixelpals.app.core.visuals.PetLook
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.feature.home.CompanionMotion
import com.pixelpals.app.feature.home.HomeLocomotion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.graphics.ColorMatrixColorFilter
import android.util.AttributeSet
import androidx.appcompat.widget.AppCompatImageView
import com.pixelpals.app.data.catalog.CosmeticEffect
import com.pixelpals.app.feature.home.CompanionStyle
import com.pixelpals.app.feature.home.SceneCosmeticPainter

/** Static catalogue portrait. No timer or live room per recycled card. */
class ExtraPortrait(context: Context, attrs: AttributeSet?) : AppCompatImageView(context, attrs) {
    private val painter = SceneCosmeticPainter(context)
    private var effect: CosmeticEffect? = null

    internal fun bind(row: CosmeticCatalogRow.Item): Unit {
        val next = row.cosmetic.effect
        effect = next
        CompanionStyle(context, row.pet, row.stage).bindPortrait(this, row.portrait)
        colorFilter = (next as? CosmeticEffect.TintEffect)?.let { ColorMatrixColorFilter(it.toColorMatrix()) }
        val inset = (resources.displayMetrics.density * when (next) {
            is CosmeticEffect.TintEffect -> 6f
            is CosmeticEffect.AuraEffect -> 21f
            is CosmeticEffect.FloatEffect -> 16f
        }).toInt()
        setPadding(inset, inset, inset, inset)
        invalidate()
    }

    override fun onDraw(canvas: Canvas): Unit {
        super.onDraw(canvas)
        val size = (width - paddingLeft - paddingRight).toFloat()
        painter.drawAt(canvas, effect, width * .5f, height * .5f, size, size,
            width.toFloat(), height.toFloat(), 0f, 1f)
    }
}

/** Render one idle pose off the UI thread, then share only its cropped pixels across the cards. */
internal suspend fun renderExtraPose(context: Context, pet: PetType, stage: PetStage): Bitmap =
    withContext(Dispatchers.Default) {
        val look = PetLook.forPet(pet)
        if (look != null && look.equipped()) {
            look.portrait(context.assets, stage)?.let { return@withContext it }
        }
        val motion = HomeLocomotion.load(context, pet, stage)
        val side = 384
        val sheet = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
        motion.draw(Canvas(sheet), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG),
            RectF(64f, 64f, 320f, 320f), CompanionMotion(), reduced = true)
        val pixels = IntArray(side * side)
        sheet.getPixels(pixels, 0, side, 0, 0, side, side)
        val bounds = android.graphics.Rect()
        for (i in pixels.indices) if (pixels[i] ushr 24 > 16) {
            val x = i % side
            val y = i / side
            bounds.union(x, y, x + 1, y + 1)
        }
        check(!bounds.isEmpty)
        Bitmap.createBitmap(sheet, bounds.left, bounds.top, bounds.width(), bounds.height())
    }
