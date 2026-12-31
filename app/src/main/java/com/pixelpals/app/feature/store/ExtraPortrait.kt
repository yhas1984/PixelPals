package com.pixelpals.app.feature.store

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.feature.home.CompanionMotion
import com.pixelpals.app.feature.home.HomeLocomotion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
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
    private val sample = com.pixelpals.app.feature.home.ExtraMotionPainter()
    private var pet = PetType.CORGI

    internal fun bind(row: CosmeticCatalogRow.Item): Unit {
        val next = row.preview.animated?.effect ?: row.cosmetic.effect
        effect = row.preview.animated?.effect
        pet = row.pet
        sample.configure(com.pixelpals.app.data.catalog.CosmeticEquipment().equip(row.cosmetic))
        sample.motion.touch?.let { sample.motion.trigger(it.trigger, false, 0) }
        CompanionStyle(context, row.pet, row.stage).bindPortrait(this, row.portrait)
        colorFilter = (row.preview.tint?.effect as? CosmeticEffect.TintEffect)?.let { ColorMatrixColorFilter(it.toColorMatrix(row.pet)) }
        val inset = (resources.displayMetrics.density * when (next) {
            is CosmeticEffect.TintEffect -> 6f
            is CosmeticEffect.TouchEffect, is CosmeticEffect.TrailEffect -> 13f
            is CosmeticEffect.AuraEffect -> 15f
            is CosmeticEffect.FloatEffect -> 13f
        }).toInt()
        setPadding(inset, inset, inset, inset)
        invalidate()
    }

    override fun onDraw(canvas: Canvas): Unit {
        val size = (width - paddingLeft - paddingRight).toFloat()
        val cx = width * .5f
        val cy = height * .5f
        if (effect is CosmeticEffect.AuraEffect)
            painter.drawAt(canvas, effect, cx, cy, size, size, width.toFloat(), height.toFloat(), 0f, 1f)
        if (sample.motion.trail != null && size > 0) {
            sample.motion.clearTrail()
            val base = cy + size * .42f
            for (i in 3 downTo 1) sample.motion.sample(cx - size * .105f * i, base, size, 100L - i * 30L)
            sample.behind(canvas, pet, cx, base, size, 100, false)
        }
        super.onDraw(canvas)
        if (effect is CosmeticEffect.FloatEffect)
            painter.drawAt(canvas, effect, cx, cy, size, size, width.toFloat(), height.toFloat(), 0f, 1f)
        sample.front(canvas, cx + size * .21f, cy + size * .10f, size, 260L, false)
    }
}

/** Keep only the most recent base thumbnail across store visits, never a sheet, context or outfit. */
private object LastPortrait {
    val lock = Mutex()
    var entry: Triple<PetType, PetStage, Bitmap>? = null
}

internal suspend fun renderExtraPose(context: Context, pet: PetType, stage: PetStage): Bitmap =
    LastPortrait.lock.withLock {
        LastPortrait.entry?.let { (species, age, bitmap) ->
            if (pet == species && stage == age && !bitmap.isRecycled) return@withLock bitmap
        }
        withContext(Dispatchers.Default) {
            val pose = HomeLocomotion.load(context, pet, stage, plainPortrait = true).extraPose()
            LastPortrait.entry = Triple(pet, stage, pose)
            pose
        }
    }

internal fun HomeLocomotion.extraPose(): Bitmap {
    val sheet = Bitmap.createBitmap(384, 384, Bitmap.Config.ARGB_8888)
    draw(Canvas(sheet), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG),
        RectF(64f, 64f, 320f, 320f), CompanionMotion(), reduced = true)
    return sheet.visiblePortrait()
}

/** Ignore transparent cell margins when comparing portraits from different species. */
internal fun Bitmap.visiblePortrait(): Bitmap {
    val bounds = android.graphics.Rect()
    val line = IntArray(width)
    for (y in 0 until height) {
        getPixels(line, 0, width, 0, y, width, 1)
        val start = line.indexOfFirst { it ushr 24 > 16 }
        if (start >= 0) bounds.union(start, y, line.indexOfLast { it ushr 24 > 16 } + 1, y + 1)
    }
    check(!bounds.isEmpty)
    bounds.inset(-2, -2)
    bounds.intersect(0, 0, width, height)
    return Bitmap.createBitmap(this, bounds.left, bounds.top, bounds.width(), bounds.height())
}
