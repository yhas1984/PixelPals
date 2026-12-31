package com.pixelpals.app.feature.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import kotlin.math.sin

/** Uses scene coordinates; the host owns scaling, clipping and the habitat background. */
internal class TelaHomeWebPainter {
    // The outermost thread ends at x=60/940, y=70/690. Remove one *empty*
    // grid cell on each side so every remaining vertex keeps its scene coordinates.
    private companion object {
        const val STEP_X = 50
        const val STEP_Y = 38
        const val GRID = 18
        const val STRIDE = GRID + 1
        val LEGS = floatArrayOf(
            -5f, -2f, -12f, 3f, 5f, -2f, 12f, 3f,
            -5f, 4f, -12f, 9f, 5f, 4f, 12f, 9f,
            -5f, 9f, -12f, 14f, 5f, 9f, 12f, 14f,
        )
    }

    private val paint: Paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path: Path = Path()
    private val threads: Bitmap by lazy {
        Bitmap.createBitmap(STEP_X * GRID, STEP_Y * GRID, Bitmap.Config.ARGB_8888).also {
            val canvas = Canvas(it)
            canvas.translate(-STEP_X.toFloat(), -STEP_Y.toFloat())
            drawThreads(canvas)
        }
    }
    private val mesh: FloatArray by lazy { FloatArray(STRIDE * STRIDE * 2) }
    fun draw(canvas: Canvas, web: TelaHomeWeb, seconds: Float, reduced: Boolean, loom: TelaLoomPlay? = null): Unit {
        if (loom == null || loom.spring == 0f) canvas.drawBitmap(threads, STEP_X.toFloat(), STEP_Y.toFloat(), null)
        else drawTension(canvas, loom)
        // A meal is drawn above Tela by the host, so its silk remains visible.
        if (!web.isEating) drawFlies(canvas, web, seconds, reduced, loom)
    }
    /** Keep the outer web and the feeding nodes fixed when the centre rebounds. */
    private fun drawTension(canvas: Canvas, loom: TelaLoomPlay) {
        val points: FloatArray = mesh
        for (i: Int in 0 until STRIDE * STRIDE) {
            val x = ((i % STRIDE + 1) * STEP_X).toFloat()
            val y = ((i / STRIDE + 1) * STEP_Y).toFloat()
            points[i * 2] = x
            points[i * 2 + 1] = y + loom.deflection(x, y)
        }
        canvas.drawBitmapMesh(threads, GRID, GRID, points, 0, null, 0, null)
    }
    private fun drawThreads(canvas: Canvas): Unit {
        paint.style = Paint.Style.STROKE; paint.strokeCap = Paint.Cap.ROUND
        // A muted outline keeps the fine silk readable in every daylight environment.
        for (outline: Boolean in listOf(true, false)) {
            paint.color = if (outline) 0x55637662 else 0xd9fff0d9.toInt()
            paint.strokeWidth = if (outline) 4f else 1.7f
            for (point: WebPoint in TelaHomeWeb.BOUNDARY)
                canvas.drawLine(500f, 380f, point.x, point.y, paint)
            for (scale: Float in listOf(.16f, .32f, .47f, .62f, .76f, .90f, 1f)) {
                path.reset()
                TelaHomeWeb.BOUNDARY.forEachIndexed { i: Int, p: WebPoint ->
                    val x: Float = 500f + (p.x - 500f) * scale
                    val y: Float = 380f + (p.y - 380f) * scale
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close(); canvas.drawPath(path, paint)
            }
        }
        paint.style = Paint.Style.FILL; paint.color = 0xddf3f7eb.toInt()
        for ((index: Int, point: WebPoint) in TelaHomeWeb.NODES.withIndex()) {
            if (index % 3 == 0) canvas.drawCircle(point.x, point.y, 3.4f, paint)
        }
    }
    fun drawFlies(canvas: Canvas, web: TelaHomeWeb, seconds: Float, reduced: Boolean, loom: TelaLoomPlay? = null): Unit {
        for (index: Int in web.flies.indices) if (web.isFlyVisible(index)) {
            val point: WebPoint = web.flies[index]
            val y: Float = loom?.flyY(point) ?: point.y
            if (y <= -24f) continue
            canvas.save()
            canvas.translate(point.x, y)
            val wing: Float = if (reduced || web.isEating) 0f else sin(seconds * 9f + index) * 1.8f
            paint.style = Paint.Style.FILL; paint.color = 0xcfe1eef0.toInt()
            canvas.drawOval(-18f, -17f - wing, -1f, 1f, paint)
            canvas.drawOval(1f, -17f + wing, 18f, 1f, paint)
            paint.color = 0xff42564c.toInt()
            canvas.drawOval(-6f, -7f, 6f, 12f, paint)
            canvas.drawCircle(0f, -9f, 6f, paint)
            paint.style = Paint.Style.STROKE; paint.strokeWidth = 2f
            canvas.drawLines(LEGS, paint)
            if (web.isEating && kotlin.math.hypot(web.x - point.x, web.y - point.y) < 1f) {
                paint.color = 0xddfff6e9.toInt(); paint.strokeWidth = 2f
                val count: Int = (web.clipSeconds / TelaHomeWeb.MEAL_SECONDS * 6f).toInt().coerceIn(1, 6)
                for (line: Int in 0 until count) canvas.drawLine(-13f, -12f + line * 5f,
                    13f, -7f + line * 4f, paint)
            }
            canvas.restore()
        }
        paint.style = Paint.Style.FILL
    }
}
