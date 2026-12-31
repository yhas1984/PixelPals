package com.pixelpals.app.core.visuals

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF

/** Artwork for the far side is drawn inside the host's mirrored coordinate system. */
internal class FirefighterReverse(val reverse: Bitmap) {
    private val side = reverse.width / 3
    private fun slot(frame: Int): Int = when (frame) {
        0 -> 0
        2 -> 1
        3 -> 2
        in 10..13 -> frame - 7
        20 -> 7
        21 -> 8
        else -> -1
    }

    fun hit(frame: Int, x: Int, y: Int): Boolean? {
        val index = slot(frame)
        if (index < 0) return null
        val col = if (frame == 21) side - 1 - x else x
        return col in 0 until side && y in 0 until side &&
            reverse.getPixel(index % 3 * side + col, index / 3 * side + y) ushr 24 >= 32
    }

    private val source = Rect()

    fun drawReverse(canvas: Canvas, paint: Paint, cell: RectF, frame: Int): Boolean {
        val slot = slot(frame)
        if (slot < 0) return false
        val x = slot % 3 * side
        val y = slot / 3 * side
        source.set(x, y, x + side, y + side)
        if (frame == 21) {
            canvas.save()
            canvas.scale(-1f, 1f, cell.centerX(), cell.centerY())
        }
        canvas.drawBitmap(reverse, source, cell, paint)
        if (frame == 21) canvas.restore()
        return true
    }
}
