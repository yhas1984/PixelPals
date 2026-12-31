package com.pixelpals.app.feature.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF

/** Measures once when loading. Transparent atlas padding never changes the actor's floor contact. */
internal class HomeSpriteFrames(frames: List<Pair<Bitmap, Rect>>, private val anchor: android.graphics.PointF? = null,
    private val cellScale: Float? = null, private val frameScales: List<Float>? = null,
    private val frameMirrors: List<Boolean>? = null, referenceBounds: List<Rect>? = null,
    private val frameGroundY: List<Float>? = null,
    val mokiTip: com.pixelpals.app.core.care.scene.CarePoint? = null,
    val magicOrbs: List<com.pixelpals.app.core.visuals.LumiOrb>? = null) {
    private data class Frame(val bitmap: Bitmap, val visible: Rect, val cell: Rect)
    private val frames: List<Frame> = measure(frames, referenceBounds)

    private fun measure(cells: List<Pair<Bitmap, Rect>>, references: List<Rect>?): List<Frame> {
        // Scratch belongs to a single load, not to the sprite bank or a global pool.
        val pixels = if (references == null) IntArray(cells.maxOf { (_, cell) -> cell.width() * cell.height() }) else null
        return cells.mapIndexed { index, (bitmap, cell) ->
            measureFrame(index, bitmap, cell, references?.get(index), pixels)
        }
    }

    private fun measureFrame(index: Int, bitmap: Bitmap, cell: Rect, reference: Rect?, pixels: IntArray?): Frame {
        frameGroundY?.get(index)?.let { ground ->
            require(anchor == null && ground.isFinite() && ground in 0f..cell.height().toFloat())
        }
        if (reference != null) {
            require(reference.left >= 0 && reference.top >= 0 && reference.right <= cell.width() && reference.bottom <= cell.height() && !reference.isEmpty)
            return Frame(bitmap, Rect(reference).apply { offset(cell.left, cell.top) }, Rect(cell))
        }
        requireNotNull(pixels)
        bitmap.getPixels(pixels, 0, cell.width(), cell.left, cell.top, cell.width(), cell.height())
        var left = cell.width(); var top = cell.height(); var right = -1; var bottom = -1
        for (y in 0 until cell.height()) for (x in 0 until cell.width()) {
            if ((pixels[y * cell.width() + x] ushr 24) >= 16) {
                left = minOf(left, x); right = maxOf(right, x)
                top = minOf(top, y); bottom = maxOf(bottom, y)
            }
        }
        require(right >= left && bottom >= top) { "Home frame is transparent" }
        return Frame(bitmap, Rect(cell.left + left, cell.top + top, cell.left + right + 1, cell.top + bottom + 1), Rect(cell))
    }
    private val extent = this.frames.maxOf { maxOf(it.visible.width(), it.visible.height()) }.toFloat()
    private val destination = RectF()

    /** Map a source-cell landmark through the same crop and fixed camera as draw(). */
    fun mapPoint(target: RectF, index: Int, u: Float, v: Float, out: android.graphics.PointF): Unit {
        val frame = frames[index]
        val src = if (anchor != null) frame.cell else frame.visible
        bounds(target, index, destination)
        val x = (frame.cell.left - src.left + frame.cell.width() * u) / src.width()
        val y = (frame.cell.top - src.top + frame.cell.height() * v) / src.height()
        out.set(destination.left + destination.width() * x, destination.top + destination.height() * y)
    }

    /** Convert the home fit to a source-cell camera without using a changing pose's bounds. */
    fun targetSizeAdjustment(referenceCellScale: Float): Float =
        referenceCellScale / (cellScale ?: (.8f * frames.first().cell.width() / extent))

    fun draw(canvas: Canvas, paint: Paint, target: RectF, index: Int): Unit {
        val frame = frames[index]
        bounds(target, index, destination)
        canvas.save()
        if (frameMirrors?.getOrNull(index) == true) canvas.scale(-1f, 1f, target.centerX(), target.centerY())
        canvas.drawBitmap(frame.bitmap, if (anchor != null) frame.cell else frame.visible, destination, paint)
        canvas.restore()
    }

    /** Reconstruct the full source cell, including padding trimmed by the legacy camera. */
    fun cellBounds(target: RectF, index: Int, out: RectF): Unit {
        val frame: Frame = frames[index]
        bounds(target, index, out)
        if (anchor != null) return
        val scale: Float = out.width() / frame.visible.width()
        val left: Float = out.left - (frame.visible.left - frame.cell.left) * scale
        val top: Float = out.top - (frame.visible.top - frame.cell.top) * scale
        out.set(left, top, left + frame.cell.width() * scale, top + frame.cell.height() * scale)
    }

    fun bounds(target: RectF, index: Int, output: RectF): Unit {
        val frame = frames[index]
        val scale = (cellScale?.let { target.width() * it / frame.cell.width() }
            ?: (target.width() * .8f / extent)) * (frameScales?.get(index) ?: 1f)
        val width = frame.visible.width() * scale
        val height = frame.visible.height() * scale
        // A cleaned source can retain its original crop/scale while its painted
        // support no longer reaches that crop's bottom (e.g. an erased outline).
        val supportInset: Float = frameGroundY?.get(index)?.let {
            (frame.visible.bottom - frame.cell.top - it) * scale
        } ?: 0f
        val ground = target.bottom - target.height() * .04f + supportInset
        output.set(target.centerX() - width / 2, ground - height, target.centerX() + width / 2, ground)
        if (anchor != null) {
            output.set(target.centerX() - anchor.x * scale, ground - anchor.y * scale,
                target.centerX() + (frame.cell.width() - anchor.x) * scale, ground + (frame.cell.height() - anchor.y) * scale)
        }
    }
}
