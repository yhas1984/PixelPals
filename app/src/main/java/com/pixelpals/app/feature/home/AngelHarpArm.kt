package com.pixelpals.app.feature.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import com.pixelpals.app.core.motion.GroundGait
import kotlin.math.cos
import kotlin.math.sin

/** A single private copy of the reach pose. Only the sleeve beyond the cheek
 * and the hand turn at the elbow. The face, halo, satchel and wings stay rigid. */
internal class AngelHarpArm(source: Pair<Bitmap, Rect>) {
    private val texture = Bitmap.createBitmap(SIDE, SIDE, Bitmap.Config.ARGB_8888)
    private val vertices = FloatArray(2 * (GRID + 1) * (GRID + 1))
    private val weights = FloatArray(GRID + 1) { GroundGait.progress(it * STEP - 150f, 19f) }

    init {
        Canvas(texture).drawBitmap(source.first, source.second, Rect(0, 0, SIDE, SIDE), Paint(Paint.FILTER_BITMAP_FLAG))
    }

    fun draw(canvas: Canvas, cell: RectF, paint: Paint, baby: Boolean, bend: Float) {
        val angle = .62f * bend
        val s = sin(angle)
        val c = cos(angle) - 1f
        var i = 0
        for (row in 0..GRID) {
            val y = row * STEP
            val dy = y - if (baby) 96f else 89f
            for (column in 0..GRID) {
                val x = column * STEP
                val dx = x - 151f
                val weight = weights[column]
                vertices[i++] = x + weight * (c * dx - s * dy)
                vertices[i++] = y + weight * (s * dx + c * dy)
            }
        }
        canvas.save()
        canvas.translate(cell.left, cell.top)
        canvas.scale(cell.width() / SIDE, cell.height() / SIDE)
        canvas.drawBitmapMesh(texture, GRID, GRID, vertices, 0, null, 0, paint)
        canvas.restore()
    }

    private companion object {
        const val SIDE = 192
        const val GRID = 32
        const val STEP = 6f
    }
}
