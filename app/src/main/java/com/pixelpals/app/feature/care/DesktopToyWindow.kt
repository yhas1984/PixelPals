package com.pixelpals.app.feature.care

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.graphics.PixelFormat
import android.os.SystemClock
import android.util.Log
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import com.pixelpals.app.feature.home.CompanionPreferences
import com.pixelpals.app.feature.home.ToyBounce
import kotlin.math.hypot
import kotlin.math.roundToInt

/** A prop follows the care clock. Its optional bounce never moves the pet or commits care. */
@SuppressLint("ClickableViewAccessibility") // The gesture handler calls performClick on confirmed taps.
internal class DesktopToyWindow(
    private val manager: WindowManager,
    private val view: View,
    private val size: Int,
    private val lift: Float,
    private val clock: () -> Long = SystemClock::uptimeMillis,
) {
    private val preferences = CompanionPreferences(view.context)
    private val slop = ViewConfiguration.get(view.context).scaledTouchSlop
    private var registered = false
    private var pressed = false
    private var downX = 0f
    private var downY = 0f
    private var tappedAt: Long? = null
    private val params = WindowManager.LayoutParams(
        size, size, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
        PixelFormat.TRANSLUCENT,
    ).apply {
        gravity = Gravity.TOP or Gravity.START
        softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING
    }

    init {
        view.setOnClickListener {
            if (registered && view.isEnabled && tappedAt == null) tappedAt = clock()
        }
        // Local coordinates move with the toy. Measure finger travel in screen space.
        view.setOnTouchListener { _, event -> handleTouch(event) }
    }

    private fun handleTouch(event: MotionEvent): Boolean {
        if (!registered || !view.isEnabled) return false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.rawX
                downY = event.rawY
                pressed = true
            }
            MotionEvent.ACTION_MOVE, MotionEvent.ACTION_UP -> {
                if (hypot(event.rawX - downX, event.rawY - downY) > slop) pressed = false
                if (event.actionMasked == MotionEvent.ACTION_UP) {
                    if (pressed && event.eventTime - event.downTime < ViewConfiguration.getLongPressTimeout())
                        view.performClick()
                    pressed = false
                }
            }
            MotionEvent.ACTION_POINTER_DOWN, MotionEvent.ACTION_CANCEL -> pressed = false
        }
        return true
    }

    fun render(x: Float, y: Float, alpha: Float, bounceScale: Float): Boolean {
        val enabled = bounceScale > 0f && alpha > 0f && !preferences.reducedMotion && ValueAnimator.areAnimatorsEnabled()
        if (!enabled) {
            pressed = false
            tappedAt = null
        }
        view.isEnabled = enabled
        view.importantForAccessibility = if (enabled) View.IMPORTANT_FOR_ACCESSIBILITY_YES else View.IMPORTANT_FOR_ACCESSIBILITY_NO
        params.flags = if (enabled) params.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
            else params.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        val bounce = tappedAt?.let { start ->
            val seconds = (clock() - start) / 1000f
            if (seconds >= ToyBounce.DURATION) tappedAt = null
            lift * bounceScale * ToyBounce.fractionAt(seconds)
        } ?: 0f
        params.x = (x - size / 2f).roundToInt()
        val top = y - size / 2f
        params.y = (top - minOf(bounce, top.coerceAtLeast(0f))).roundToInt()
        params.alpha = alpha.coerceIn(0f, if (enabled) 1f else .8f)
        return try {
            if (!registered) {
                manager.addView(view, params)
                registered = true
            } else manager.updateViewLayout(view, params)
            view.invalidate()
            true
        } catch (exception: RuntimeException) {
            Log.w(TAG, "Unable to display toy", exception)
            close()
            false
        }
    }

    fun close() {
        pressed = false
        tappedAt = null
        if (!registered) return
        registered = false
        // A registered window must be removed even before its first draw.
        try {
            manager.removeViewImmediate(view)
        } catch (exception: IllegalArgumentException) {
            Log.w(TAG, "Toy already removed", exception)
        }
    }

    private companion object {
        const val TAG = "DesktopToyWindow"
    }
}
