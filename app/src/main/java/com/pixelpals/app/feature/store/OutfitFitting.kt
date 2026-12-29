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
    private val columns: Int = when (outfit) {
        AtlasOutfit.PIRATE -> 5
        AtlasOutfit.SEAMSTRESS -> 8
        else -> 4
    }

    private val clips = when (outfit) {
        AtlasOutfit.MESSENGER -> arrayOf(intArrayOf(0, 1, 2, 3, 2, 1), intArrayOf(4, 5, 6, 7),
            intArrayOf(8, 9, 9, 8), intArrayOf(10, 11, 10))
        AtlasOutfit.PIRATE -> arrayOf(intArrayOf(0, 1), intArrayOf(2, 3),
            intArrayOf(4, 5, 6, 5), intArrayOf(7, 8, 9, 8))
        AtlasOutfit.AVIATOR -> arrayOf(intArrayOf(0, 1, 2, 1, 0, 3), intArrayOf(4, 5, 6, 7),
            intArrayOf(8, 9, 10, 11), intArrayOf(14, 13, 12, 12, 13, 14))
        AtlasOutfit.PRINCESS -> arrayOf(intArrayOf(0, 1, 2, 1, 0, 3), intArrayOf(4, 5, 6, 7),
            intArrayOf(8, 9, 10, 11), intArrayOf(12, 13, 14, 15))
        AtlasOutfit.SEAMSTRESS -> arrayOf(intArrayOf(0, 1, 2, 3), intArrayOf(4, 5, 6, 7, 8, 9, 10, 11),
            intArrayOf(24, 25, 26, 27), intArrayOf(36, 37, 38, 39, 39, 38, 37, 36))
    }

    fun draw(canvas: Canvas, model: Bitmap, stage: PetStage, pose: Int, elapsed: Long?, width: Int, height: Int, tint: android.graphics.ColorFilter?) {
        val clip: IntArray = clips[pose]
        val interval: Long = if (pose == 1) 145L else 220L
        val step: Int = if (elapsed == null) clip.size / 2 else (elapsed / interval % clip.size).toInt()
        val frame: Int = clip[step] + if (outfit == AtlasOutfit.SEAMSTRESS && pose == 3 && stage == PetStage.ADULT) 3 else 0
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
        fun labels(look: PetLook): IntArray = when (requireNotNull(AtlasOutfit.forPet(look.pet))) {
            AtlasOutfit.MESSENGER -> intArrayOf(R.string.outfit_hover, R.string.outfit_flap, R.string.outfit_grace, R.string.outfit_prayer)
            AtlasOutfit.PIRATE -> intArrayOf(R.string.outfit_hover, R.string.outfit_flap, R.string.outfit_climb, R.string.outfit_fire)
            AtlasOutfit.AVIATOR -> intArrayOf(R.string.outfit_idle, R.string.outfit_leap, R.string.outfit_smile, R.string.outfit_melt)
            AtlasOutfit.PRINCESS -> intArrayOf(R.string.outfit_idle, R.string.outfit_right, R.string.outfit_left, R.string.outfit_glide)
            AtlasOutfit.SEAMSTRESS -> intArrayOf(R.string.outfit_idle, R.string.explorer_walk, R.string.outfit_hang, R.string.outfit_rest)
        }

        fun load(context: Context, look: PetLook, age: PetStage, dressed: Boolean): Bitmap? {
            val outfit = requireNotNull(AtlasOutfit.forPet(look.pet))
            if (dressed) return outfit.motion(context.assets, age)
            val file = when (outfit) {
                AtlasOutfit.MESSENGER -> "angel_sheet_v4.png"
                AtlasOutfit.PIRATE -> if (age == PetStage.ADULT) return originalImp(context) else "diablillo_frames.png"
                AtlasOutfit.AVIATOR -> "yuki_sheet_v1.png"
                AtlasOutfit.PRINCESS -> "menta_sheet_v1.png"
                AtlasOutfit.SEAMSTRESS -> if (age == PetStage.ADULT) "tela_rest_v2.png" else "tela_motion_v2.png"
            }
            val folder: String = PetStageVisuals.assetFolder(look.pet, age)
            val sample: Int = if (outfit == AtlasOutfit.AVIATOR || outfit == AtlasOutfit.PRINCESS) 1 else 2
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
