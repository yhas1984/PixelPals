package com.pixelpals.app.feature.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import com.pixelpals.app.core.motion.GroundGait

/** Local shoulder, elbow and palm weights for the side pose. The palm follows the
 * eccentric handle, the elbow takes part of the travel and the head stays still. */
internal class ImpCrankArm(source: Pair<Bitmap, Rect>, rock: Boolean = false) {
    private val texture = Bitmap.createBitmap(192, 192, Bitmap.Config.ARGB_8888)
    private val vertices = FloatArray(2 * 33 * 33)
    private val weights = FloatArray(33 * 33)

    init {
        Canvas(texture).drawBitmap(source.first, source.second, Rect(0, 0, 192, 192), Paint(Paint.FILTER_BITMAP_FLAG))
        // In the rocker jacket the adult reaches above the zipper. Bend the cuff, not the wing tip.
        val palmY = if (!rock) 114f else if (source.second.height() == 176) 117f else 101f
        for (i in weights.indices) {
            val x = i % 33 * 6f
            val y = i / 33 * 6f
            vertices[2 * i] = x
            weights[i] = GroundGait.progress(x - (if (rock) 124f else 100f), if (rock) 28f else 42f) *
                GroundGait.progress(y - palmY + 21f, 14f) * (1f - GroundGait.progress(y - palmY - 10f, 16f))
        }
    }

    fun draw(canvas: Canvas, cell: RectF, paint: Paint, dy: Float) {
        val travel = dy * 192f / cell.height()
        for (i in weights.indices) vertices[2 * i + 1] = i / 33 * 6f + travel * weights[i]
        canvas.save()
        canvas.translate(cell.left, cell.top)
        canvas.scale(cell.width() / 192f, cell.height() / 192f)
        canvas.drawBitmapMesh(texture, 32, 32, vertices, 0, null, 0, paint)
        canvas.restore()
    }
}
