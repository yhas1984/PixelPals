package com.pixelpals.app.feature.care

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.view.View
import android.view.WindowManager
import kotlin.math.min
import kotlin.math.roundToInt

class GingerYarnBallOverlay(context: Context, windowManager: WindowManager, spriteSize: Int) {
    private val view = BallView(context).apply {
        contentDescription = context.getString(com.pixelpals.app.R.string.desktop_bounce_yarn)
    }
    private val window = DesktopToyWindow(windowManager, view,
        (spriteSize * .40f).roundToInt().coerceAtLeast(1), spriteSize * .12f)

    fun render(frame: GingerYarnDesktopFrame?): Boolean {
        if (frame == null) { close(); return true }
        view.ballRotation = frame.ballRotation
        val bounce = if (view.hasArtwork) frame.bounceScale else 0f
        return window.render(frame.ballX, frame.ballY, .92f, bounce)
    }

    fun close(): Unit = window.close()

    private class BallView(context: Context) : View(context) {
        private val bitmap: Bitmap? = try {
            context.assets.open("home3d/starters/ginger_toy.webp").use { BitmapFactory.decodeStream(it) }
        } catch (_: Exception) {
            null
        }
        val hasArtwork: Boolean get() = bitmap != null
        private val paint: Paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        var ballRotation: Float = 0f
        override fun onDraw(canvas: Canvas): Unit {
            super.onDraw(canvas)
            val image: Bitmap = bitmap ?: return
            // Keep the full touch target. Roll at paw level with room for the rotating loose end.
            val scale = .72f * min(width.toFloat() / image.width, height.toFloat() / image.height)
            val drawnWidth: Float = image.width * scale
            val drawnHeight: Float = image.height * scale
            val left: Float = width / 2f - drawnWidth / 2f
            val centerY = height * .60f
            val top = centerY - drawnHeight / 2f
            canvas.save()
            canvas.rotate(ballRotation, width / 2f, centerY)
            canvas.drawBitmap(image, null, android.graphics.RectF(left, top, left + drawnWidth, top + drawnHeight), paint)
            canvas.restore()
        }
    }
}
