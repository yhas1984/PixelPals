package com.pixelpals.app.feature.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF

/** Two 192px room illustrations. Split along the underside of the blades, keeping the pot planted. */
internal class PinwheelArtwork {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val cell = RectF(0f, 0f, 192f, 192f)
    private class Layers(val x: Float, val y: Float, val stemX: Float, val stemY: Float,
                         seam: Path.() -> Unit) {
        val rotor = Path().apply {
            seam()
            lineTo(192f, 0f)
            lineTo(0f, 0f)
            close()
        }
        val stand = Path().apply {
            seam()
            lineTo(192f, 192f)
            lineTo(0f, 192f)
            close()
        }
    }

    private val potted = Layers(94f, 62f, 98f, 112f) {
        moveTo(0f, 112f)
        lineTo(75f, 112f)
        quadTo(99f, 110f, 108f, 98f)
        lineTo(192f, 98f)
    }
    private val loose = Layers(98f, 76f, 96f, 139f) {
        moveTo(0f, 143f)
        lineTo(64f, 143f)
        quadTo(108f, 135f, 121f, 113f)
        lineTo(192f, 130f)
    }

    fun draw(canvas: Canvas, bitmap: Bitmap, dst: RectF, starter: Boolean, degrees: Float) {
        val parts = if (starter) potted else loose
        canvas.save()
        canvas.translate(dst.left, dst.top)
        canvas.scale(dst.width() / cell.width(), dst.height() / cell.height())
        // Fill the portion of the pole uncovered as the blades turn.
        paint.color = 0xffb97838.toInt()
        paint.strokeWidth = if (starter) 9f else 13f
        canvas.drawLine(parts.x, parts.y, parts.stemX, parts.stemY, paint)
        canvas.save()
        canvas.clipPath(parts.stand)
        canvas.drawBitmap(bitmap, null, cell, paint)
        canvas.restore()
        canvas.rotate(degrees, parts.x, parts.y)
        canvas.clipPath(parts.rotor)
        canvas.drawBitmap(bitmap, null, cell, paint)
        canvas.restore()
    }
}
