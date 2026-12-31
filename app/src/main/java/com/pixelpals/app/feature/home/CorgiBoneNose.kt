package com.pixelpals.app.feature.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import kotlin.math.cos
import kotlin.math.sin

/** Neck pivot for the low pose. The adult's digging prop is excluded only from this crop. */
internal class CorgiBoneNose(source: Pair<Bitmap, Rect>, baby: Boolean, diggingProp: Boolean = true) {
    private val texture = Bitmap.createBitmap(SIDE, SIDE - TOP, Bitmap.Config.ARGB_8888)
    private val neckX = if (baby) 118f else 143f
    private val weights = FloatArray((COLUMNS + 1) * (ROWS + 1))
    private val vertices = FloatArray(weights.size * 2)

    // Prepared on the same worker as the other Home cells. Never edit a shared atlas.
    init {
        val canvas = Canvas(texture)
        canvas.translate(0f, -TOP.toFloat())
        if (!baby && diggingProp) {
            canvas.clipOutPath(Path().apply {
                moveTo(157f, 256f)
                lineTo(157f, 242f)
                lineTo(175f, 240f)
                lineTo(182f, 236f)
                lineTo(180f, 230f)
                lineTo(176f, 222f)
                quadTo(193f, 236f, 206f, 225f)
                lineTo(224f, 218f)
                lineTo(228f, 256f)
                close()
            })
        }
        canvas.drawBitmap(source.first, source.second, Rect(0, 0, SIDE, SIDE), null)
        for (i in weights.indices) {
            val x = (i % (COLUMNS + 1)) * STEP
            val y = TOP + (i / (COLUMNS + 1)) * STEP
            // Both eyes and the glasses turn as one. Fade across the diagonal
            // seam under the cheek, never through the middle of the face.
            val neck = smooth((x - neckX + 64f) / 60f)
            val jaw = x + if (baby) 126f else 66f
            weights[i] = neck * smooth((jaw - y) / 26f)
        }
    }

    fun draw(canvas: Canvas, cell: RectF, paint: Paint, lift: Float) {
        val angle = -.14f * lift
        val s = sin(angle)
        val c = cos(angle) - 1f
        for (i in weights.indices) {
            val x = (i % (COLUMNS + 1)) * STEP
            val y = TOP + (i / (COLUMNS + 1)) * STEP
            val dx = x - neckX
            val dy = y - 184f
            vertices[2 * i] = x + weights[i] * (dx * c - dy * s - 11f * lift)
            vertices[2 * i + 1] = y + weights[i] * (dx * s + dy * c - 9f * lift)
        }
        canvas.save()
        canvas.translate(cell.left, cell.top)
        canvas.scale(cell.width() / SIDE, cell.height() / SIDE)
        canvas.drawBitmapMesh(texture, COLUMNS, ROWS, vertices, 0, null, 0, paint)
        canvas.restore()
    }

    fun mapJaw(jaw: CorgiBonePlay.Jaw, point: android.graphics.PointF) {
        val x = jaw.x / STEP
        val y = (jaw.y - TOP) / STEP
        val index = (y.toInt() * (COLUMNS + 1) + x.toInt()) * 2
        val u = x - x.toInt()
        val v = y - y.toInt()
        fun component(i: Int): Float {
            val next = i + 2 * (COLUMNS + 1)
            val a = vertices[i] + u * (vertices[i + 2] - vertices[i])
            val b = vertices[next] + u * (vertices[next + 2] - vertices[next])
            return (a + v * (b - a)) / SIDE
        }
        point.set(component(index), component(index + 1))
    }

    private fun smooth(value: Float): Float {
        val t = value.coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    private companion object {
        const val SIDE = 256
        const val TOP = 112
        const val STEP = 8f
        const val COLUMNS = 32
        const val ROWS = 18
    }
}
