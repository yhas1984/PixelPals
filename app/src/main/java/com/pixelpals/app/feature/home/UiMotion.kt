package com.pixelpals.app.feature.home

import android.animation.ValueAnimator
import android.content.Context
import android.util.AttributeSet
import android.view.View
import android.view.animation.DecelerateInterpolator
import androidx.appcompat.widget.AppCompatButton
import com.google.android.material.button.MaterialButton

/** Short, interruptible feedback. Visibility and actions never wait for animation callbacks. */
internal object UiMotion {
    private val easeOut = DecelerateInterpolator(1.4f)

    fun enabled(context: Context): Boolean =
        ValueAnimator.areAnimatorsEnabled() && !CompanionPreferences(context).reducedMotion

    fun enter(view: View?, riseDp: Int = 0) {
        if (view == null) return
        finish(view)
        if (!view.isShown || !enabled(view.context)) return
        view.alpha = .55f
        view.translationY = HomeUi.dp(view.context, riseDp).toFloat()
        view.animate().alpha(1f).translationY(0f).setDuration(180L).setInterpolator(easeOut).start()
    }

    fun finish(view: View?) {
        if (view == null) return
        view.animate().cancel()
        view.alpha = 1f
        view.translationY = 0f
    }

    fun press(view: View, down: Boolean) {
        view.animate().cancel()
        if (!view.isShown || !enabled(view.context)) {
            resetPress(view)
            return
        }
        // Limit the inset on wide buttons while keeping their layout and hit area stable.
        val inset = 3f * view.resources.displayMetrics.density
        val scale = if (down) 1f - (2f * inset / view.width.coerceAtLeast(1)).coerceAtMost(.025f) else 1f
        view.animate().scaleX(scale).scaleY(scale).setDuration(if (down) 75L else 135L)
            .setInterpolator(easeOut).start()
    }

    fun resetPress(view: View) {
        view.animate().cancel()
        view.scaleX = 1f
        view.scaleY = 1f
    }
}

// Keep the existing button styles and native press semantics (touch, keyboard and cancellation).
internal class HomeActionButton(context: Context) : AppCompatButton(context) {
    override fun setPressed(pressed: Boolean) {
        if (isPressed != pressed) UiMotion.press(this, pressed)
        super.setPressed(pressed)
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        UiMotion.resetPress(this)
    }
}

internal class CatalogActionButton(context: Context, attrs: AttributeSet) : MaterialButton(context, attrs) {
    override fun setPressed(pressed: Boolean) {
        if (isPressed != pressed) UiMotion.press(this, pressed)
        super.setPressed(pressed)
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        UiMotion.resetPress(this)
    }
}
