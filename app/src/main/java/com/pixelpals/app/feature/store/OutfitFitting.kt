package com.pixelpals.app.feature.store

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import com.pixelpals.app.R
import com.pixelpals.app.core.visuals.PetLook
import com.pixelpals.app.core.motion.PetArtworkScale
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.visuals.AtlasOutfit
import com.pixelpals.app.core.visuals.FlightFrames
import com.pixelpals.app.core.visuals.PetMotionAtlas
import com.pixelpals.app.core.visuals.PetStageVisuals

/** Both sides of the comparison share a camera and animation clock. */
internal class OutfitFitting(private val outfit: AtlasOutfit) {
    private val source = Rect()
    private val target = RectF()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val columns: Int = when (outfit.layout) {
        AtlasOutfit.Layout.DIABLILLO -> 5
        AtlasOutfit.Layout.TELA -> 8
        else -> 4
    }

    private val clips = when (outfit.layout) {
        AtlasOutfit.Layout.ANGEL -> arrayOf(intArrayOf(0, 1, 2, 3, 2, 1), intArrayOf(4, 5, 6, 7),
            intArrayOf(8, 9, 9, 8), intArrayOf(10, 11, 10))
        AtlasOutfit.Layout.DIABLILLO -> arrayOf(intArrayOf(0, 1), intArrayOf(2, 3),
            intArrayOf(4, 5, 6, 5), intArrayOf(7, 8, 9, 8))
        AtlasOutfit.Layout.YUKI -> arrayOf(intArrayOf(0, 1, 2, 1, 0, 3), intArrayOf(4, 5, 6, 7),
            intArrayOf(8, 9, 10, 11), intArrayOf(14, 13, 12, 12, 13, 14))
        AtlasOutfit.Layout.MENTA -> arrayOf(intArrayOf(0, 1, 2, 1, 0, 3), intArrayOf(4, 5, 6, 7),
            intArrayOf(8, 9, 10, 11), intArrayOf(12, 13, 14, 15))
        AtlasOutfit.Layout.TELA -> arrayOf(intArrayOf(0, 1, 2, 3), intArrayOf(4, 5, 6, 7, 8, 9, 10, 11),
            intArrayOf(24, 25, 26, 27), intArrayOf(36, 37, 38, 39, 39, 38, 37, 36))
    }

    fun draw(canvas: Canvas, model: Bitmap, stage: PetStage, pose: Int, elapsed: Long?, width: Int, height: Int, tint: android.graphics.ColorFilter?) {
        val clip: IntArray = clips[pose]
        val interval: Long = if (pose == 1) 145L else 220L
        val step: Int = if (elapsed == null) clip.size / 2 else (elapsed / interval % clip.size).toInt()
        val frame: Int = clip[step] + if (outfit.layout == AtlasOutfit.Layout.TELA && pose == 3 && stage == PetStage.ADULT) 3 else 0
        val cell: Int = model.width / columns
        val left: Int = frame % columns * cell
        val top: Int = frame / columns * cell
        source.set(left, top, left + cell, top + cell)
        val side: Float = minOf(width * .86f, height * .96f) * PetArtworkScale.growthScale(outfit.pet, stage)
        val x: Float = (width - side) / 2f
        val y: Float = (height - side) / 2f
        target.set(x, y, x + side, y + side)
        paint.colorFilter = tint
        canvas.drawBitmap(model, source, target, paint)
        paint.colorFilter = null
    }

    companion object {
        fun labels(look: PetLook): IntArray = when (requireNotNull(AtlasOutfit.forLook(look)).layout) {
            AtlasOutfit.Layout.ANGEL -> intArrayOf(R.string.outfit_hover, R.string.outfit_flap,
                if (look == PetLook.CONDUCTOR) R.string.conductor_direct else R.string.outfit_grace, R.string.outfit_prayer)
            AtlasOutfit.Layout.DIABLILLO -> intArrayOf(R.string.outfit_hover, R.string.outfit_flap, R.string.outfit_climb, R.string.outfit_fire)
            AtlasOutfit.Layout.YUKI -> intArrayOf(R.string.outfit_idle, R.string.outfit_leap, R.string.outfit_smile, R.string.outfit_melt)
            AtlasOutfit.Layout.MENTA -> intArrayOf(R.string.outfit_idle, R.string.outfit_right, R.string.outfit_left, R.string.outfit_glide)
            AtlasOutfit.Layout.TELA -> intArrayOf(R.string.outfit_idle, R.string.explorer_walk, R.string.outfit_hang, R.string.outfit_rest)
        }

        fun load(context: Context, look: PetLook, age: PetStage, dressed: Boolean): Bitmap? {
            val outfit = requireNotNull(AtlasOutfit.forLook(look))
            if (dressed) return outfit.motion(context.assets, age)
            val file = when (outfit.layout) {
                AtlasOutfit.Layout.ANGEL -> "angel_sheet_v4.png"
                AtlasOutfit.Layout.DIABLILLO -> if (age == PetStage.ADULT) return originalImp(context) else "diablillo_frames.png"
                AtlasOutfit.Layout.YUKI -> "yuki_sheet_v1.png"
                AtlasOutfit.Layout.MENTA -> "menta_sheet_v1.png"
                AtlasOutfit.Layout.TELA -> if (age == PetStage.ADULT) "tela_rest_v2.png" else "tela_motion_v2.png"
            }
            val folder: String = PetStageVisuals.assetFolder(look.pet, age)
            val sample: Int = if (outfit.layout == AtlasOutfit.Layout.YUKI || outfit.layout == AtlasOutfit.Layout.MENTA) 1 else 2
            return PetMotionAtlas.decode(context.assets, "$folder/$file", sample)
        }

        private fun originalImp(context: Context): Bitmap {
            val side = 192
            val sheet = Bitmap.createBitmap(side * 5, side * 2, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(sheet)
            val paint = Paint(Paint.FILTER_BITMAP_FLAG)
            val opts = BitmapFactory.Options().apply { inSampleSize = 4; inScaled = false }
            FlightFrames.imp.forEachIndexed { index, id ->
                val cell = requireNotNull(FlightFrames.decode(context.resources, id, opts))
                val x = index % 5 * side
                val y = index / 5 * side
                canvas.drawBitmap(cell, null, Rect(x, y, x + side, y + side), paint)
                cell.recycle()
            }
            return sheet
        }
    }
}
