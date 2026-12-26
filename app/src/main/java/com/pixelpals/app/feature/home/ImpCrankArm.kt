package com.pixelpals.app.feature.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import com.pixelpals.app.core.motion.GroundGait

/** Local shoulder, elbow and palm weights for the side pose. The palm follows the
 * eccentric handle, the elbow takes part of the travel and the head stays still. */
internal class ImpCrankArm(source: Pair<Bitmap, Rect>) {
    private val texture = Bitmap.createBitmap(192, 192, Bitmap.Config.ARGB_8888)
    private val vertices = FloatArray(2 * 33 * 33)
    private val weights = FloatArray(33 * 33)

    init {
        Canvas(texture).drawBitmap(source.first, source.second, Rect(0, 0, 192, 192), Paint(Paint.FILTER_BITMAP_FLAG))
        for (i in weights.indices) {
            val x = i % 33 * 6f
            val y = i / 33 * 6f
            vertices[2 * i] = x
            weights[i] = GroundGait.progress(x - 100f, 42f) *
                GroundGait.progress(y - 93f, 14f) * (1f - GroundGait.progress(y - 124f, 16f))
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
