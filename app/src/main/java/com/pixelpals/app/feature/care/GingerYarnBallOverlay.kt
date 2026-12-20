package com.pixelpals.app.feature.care

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PixelFormat
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import kotlin.math.min
import kotlin.math.roundToInt

/** Only the yarn ball has another window. It cannot capture touches or input focus. */
class GingerYarnBallOverlay(context: Context, private val windowManager: WindowManager, spriteSize: Int) {
    private val size: Int = (spriteSize * .40f).roundToInt().coerceAtLeast(1)
    private val view: BallView = BallView(context)
    private var attached: Boolean = false
    private val params: WindowManager.LayoutParams = WindowManager.LayoutParams(
        size, size, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
        PixelFormat.TRANSLUCENT,
    ).apply {
        gravity = Gravity.TOP or Gravity.START
        alpha = .92f
        softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING
    }

    fun render(frame: GingerYarnDesktopFrame?): Boolean {
        if (frame == null) { close(); return true }
        params.x = (frame.ballX - size / 2f).roundToInt()
        params.y = (frame.ballY - size / 2f).roundToInt()
        view.ballRotation = frame.ballRotation
        return try {
            if (!attached) {
                windowManager.addView(view, params)
                attached = true
            } else windowManager.updateViewLayout(view, params)
            view.invalidate()
            true
        } catch (exception: RuntimeException) {
            Log.w("GingerYarnBall", "Unable to display yarn prop", exception)
            close()
            false
        }
    }

    fun close(): Unit {
        if (!attached) return
        attached = false
        try {
            if (view.isAttachedToWindow) windowManager.removeViewImmediate(view)
        } catch (exception: IllegalArgumentException) {
            Log.w("GingerYarnBall", "Yarn prop already detached", exception)
        }
    }

    private class BallView(context: Context) : View(context) {
        private val bitmap: Bitmap? = try {
            context.assets.open("home3d/starters/ginger_toy.webp").use { BitmapFactory.decodeStream(it) }
        } catch (_: Exception) {
            null
        }
        private val paint: Paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        var ballRotation: Float = 0f
        init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
        override fun onDraw(canvas: Canvas): Unit {
            super.onDraw(canvas)
            val image: Bitmap = bitmap ?: return
            val scale: Float = min(width.toFloat() / image.width, height.toFloat() / image.height)
            val drawnWidth: Float = image.width * scale
            val drawnHeight: Float = image.height * scale
            val left: Float = width / 2f - drawnWidth / 2f
            val top: Float = height / 2f - drawnHeight / 2f
            canvas.save()
            canvas.rotate(ballRotation, width / 2f, height / 2f)
            canvas.drawBitmap(image, null, android.graphics.RectF(left, top, left + drawnWidth, top + drawnHeight), paint)
            canvas.restore()
        }
    }
}