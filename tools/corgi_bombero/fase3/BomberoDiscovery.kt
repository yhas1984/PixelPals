package com.pixelpals.app.feature.home

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF

/** Pequeño hallazgo del escritorio, con la misma goma turquesa que el juguete de Inicio. */
internal class BomberoDiscovery {
    private val art = CorgiBonePainter.create()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val dest = RectF()

    fun draw(canvas: Canvas, cx: Float, floor: Float, cell: Float, elapsed: Float) {
        val x = cx + cell*.33f
        val p = (elapsed/.28f).coerceIn(0f,1f)
        val arc = 4f*p*(1f-p)
        val y = floor - cell*(.046f + .065f*arc)
        val half = cell*.139f
        dest.set(x-half, y-half*7/16, x+half, y+half*7/16)
        canvas.save()
        canvas.rotate(-9f+arc*21f,x,y)
        canvas.drawBitmap(art,null,dest,paint)
        canvas.restore()
    }
}
