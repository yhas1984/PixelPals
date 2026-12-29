package com.pixelpals.app.feature.store

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.PetArtworkScale
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.visuals.BloopIllusionist
import com.pixelpals.app.core.visuals.BloopSheet
import com.pixelpals.app.core.visuals.FlightFrames
import com.pixelpals.app.core.visuals.FlightGesturePainter
import kotlin.math.sin

/** Compare both outfits at the same camera distance and point in the gesture. */
internal class BloopFitting {
    private val source: Rect = Rect()
    private val target: RectF = RectF()
    private val paint: Paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    fun draw(canvas: Canvas, model: Bitmap, stage: PetStage, dressed: Boolean, pose: Int,
             elapsed: Long?, width: Int, height: Int, tint: android.graphics.ColorFilter?): Unit {
        val clip: IntArray = clips[pose]
        val step: Int = if (elapsed == null) stills[pose] else (elapsed / intervals[pose] % clip.size).toInt()
        val frame: Int = clip[step]
        val index: Int = if (dressed || frame < 8) frame else if (pose == 3) 7 else 0
        val cell: Int = model.width / 4
        val left: Int = index % 4 * cell
        val top: Int = index / 4 * cell
        source.set(left, top, left + cell, top + cell)

        val field: Float = when {
            !dressed -> 384f
            stage == PetStage.BABY -> 352f
            else -> 320f
        }
        val scale: Float = PetArtworkScale.growthScale(PetType.BLOOP, stage)
        val side: Float = minOf(width * .8f, height * 1.07f) * scale * field / 384f
        val wave: Float = if (elapsed == null) 0f else sin((elapsed % 2800) * (2 * Math.PI / 2800)).toFloat()
        val x: Float = width * .5f
        val y: Float = height * (.48f + wave * scale * (if (pose == 3) .009f else .022f))
        val floor: Float = height * (.48f + scale * .42f)
        val radius: Float = height * .21f * scale * (1f + .06f * wave)
        paint.color = 0x372d194e
        canvas.drawOval(x - radius, floor - radius * .11f, x + radius, floor + radius * .11f, paint)
        target.set(x - side / 2, y - side / 2, x + side / 2, y + side / 2)
        paint.color = android.graphics.Color.WHITE
        paint.colorFilter = tint
        canvas.drawBitmap(model, source, target, paint)
        paint.colorFilter = null
        if (pose == 2 && frame == 6) {
            // The original adult has no intact poof sprite. Use its live wisps over the idle pose.
            val progress: Float = if (elapsed == null) .5f else
                ((elapsed % (clip.size * intervals[pose])).toFloat() / intervals[pose] - 2f) / 2f
            val camera: Float = side * 384f / field
            canvas.save()
            canvas.translate(x, y)
            canvas.scale(camera, camera)
            FlightGesturePainter.drawBloopAccents(canvas, progress, stage == PetStage.BABY, dressed)
            canvas.restore()
        }
    }

    companion object {
        private val clips: Array<IntArray> = arrayOf(
            intArrayOf(0, 0, 8, 0), intArrayOf(0, 1, 5, 5, 3),
            intArrayOf(0, 1, 6, 6, 2, 3, 0), intArrayOf(10, 7, 11, 11, 7, 10)
        )
        private val intervals: IntArray = intArrayOf(450, 325, 230, 450)
        private val stills: IntArray = intArrayOf(0, 2, 2, 2)
        private const val CELL: Int = 192

        fun load(context: Context, age: PetStage, dressed: Boolean): Bitmap {
            if (dressed) return BloopSheet.motion(context.assets,
                BloopIllusionist.folder(age) + "/ilusionista_motion_v2.webp")
            // Reuse the same masks as Home, decoding only one reduced original at a time.
            val sheet: Bitmap = Bitmap.createBitmap(CELL * 4, CELL * 2, Bitmap.Config.ARGB_8888)
            val canvas: Canvas = Canvas(sheet)
            val paint: Paint = Paint(Paint.FILTER_BITMAP_FLAG)
            val opts: BitmapFactory.Options = BitmapFactory.Options().apply {
                inSampleSize = 4
                inScaled = false
            }
            FlightFrames.bloop(age).forEachIndexed { index, id ->
                val cell: Bitmap = requireNotNull(FlightFrames.decode(context.resources, id, opts))
                val x: Int = index % 4 * CELL
                val y: Int = index / 4 * CELL
                try {
                    val bounds: Rect = Rect(x, y, x + CELL, y + CELL)
                    canvas.drawBitmap(cell, null, bounds, paint)
                } finally {
                    cell.recycle()
                }
            }
            return sheet
        }
    }
}
