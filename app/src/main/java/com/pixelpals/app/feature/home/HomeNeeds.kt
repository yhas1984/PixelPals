package com.pixelpals.app.feature.home

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.PathParser
import com.pixelpals.app.R
import com.pixelpals.app.status.PetStatusSnapshot

/** Numeric labels remain visible at every level. TalkBack reads the localized summary once. */
internal class HomeNeeds(context: Context) : LinearLayout(context) {
    private val food = Meter(context, R.string.care_delta_fullness, 0xffc15c29.toInt(),
        "M2,9 H22 C21,16 17,19 12,19 C7,19 3,16 2,9 Z M7,20 H17 V22 H7 Z M5,7 Q6,3 10,5 Q13,0 16,5 Q19,4 20,7 Z")
    private val energy = Meter(context, R.string.care_delta_energy, 0xffb57a08.toInt(),
        "M14,1 L3,14 H10 L9,23 L21,9 H14 Z")
    private val hygiene = Meter(context, R.string.care_delta_cleanliness, 0xff3784bf.toInt(),
        "M11,2 C9,6 4,11 4,15 A7,7 0,1 0,18 15 C18,11 13,6 11,2 Z M19,1 L20,4 L23,5 L20,6 L19,9 L18,6 L15,5 L18,4 Z")
    private val bond = Meter(context, R.string.care_delta_bond, 0xffd24970.toInt(),
        "M12,21 C9,18 2,14 2,8 C2,2 9,1 12,6 C15,1 22,2 22,8 C22,14 15,18 12,21 Z")

    private val meters = arrayOf(food, energy, hygiene, bond)
    private var owner: String? = null
    private val transition: ValueAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 310L
        interpolator = android.view.animation.DecelerateInterpolator()
        addUpdateListener { frame -> meters.forEach { it.drawLevel(frame.animatedFraction) } }
    }

    init {
        orientation = VERTICAL
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
        visibility = GONE
        addView(HomeUi.row(context, food, energy))
        addView(HomeUi.row(context, hygiene, bond))
    }

    fun render(status: PetStatusSnapshot) {
        val values = intArrayOf(status.hunger, status.energy, status.hygiene, status.bond)
        val animate = owner == status.petId && isShown && UiMotion.enabled(context)
        if (animate && meters.indices.all { meters[it].target == values[it] }) return
        transition.cancel()
        owner = status.petId
        meters.forEachIndexed { index, meter -> meter.update(values[index]) }
        if (animate) transition.start() else finishTransition()
        contentDescription = context.getString(R.string.home_needs, status.hunger, status.energy, status.hygiene, status.bond)
        visibility = VISIBLE
    }

    fun finishTransition() {
        transition.cancel()
        meters.forEach { it.drawLevel(1f) }
    }

    override fun onDetachedFromWindow() {
        finishTransition()
        super.onDetachedFromWindow()
    }

    private class Meter(context: Context, private val label: Int, tint: Int, shape: String) : LinearLayout(context) {
        private val caption: TextView = HomeUi.text(context, "", 13f)
        private val meter = Gauge(context, tint)
        init {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
            val icon = object : View(context) {
                val path: Path = requireNotNull(PathParser.createPathFromPathData(shape))
                val brush = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = meter.fill }
                override fun onDraw(canvas: Canvas) {
                    canvas.save()
                    canvas.scale(width / 24f, height / 24f)
                    canvas.drawPath(path, brush)
                    canvas.restore()
                }
            }
            val side = HomeUi.dp(context, 20)
            addView(icon, LayoutParams(side, side).apply { marginEnd = HomeUi.dp(context, 7) })
            caption.setTextColor(ContextCompat.getColor(context, R.color.text_primary))
            caption.setPadding(0, 0, 0, HomeUi.dp(context, 4))
            addView(LinearLayout(context).apply {
                orientation = VERTICAL
                addView(caption, LayoutParams(-1, -2))
                addView(meter, LayoutParams(-1, HomeUi.dp(context, 5)))
            }, LayoutParams(0, -2, 1f))
            setPadding(0, HomeUi.dp(context, 3), 0, HomeUi.dp(context, 5))
        }

        private var start: Float = 0f
        var target: Int = 0
            private set

        fun update(value: Int) {
            caption.text = context.getString(R.string.home_need_level, context.getString(label), value)
            start = meter.level
            target = value.coerceIn(0, 100)
        }

        fun drawLevel(fraction: Float) {
            meter.level = if (fraction == 1f) target.toFloat() else start + fraction * (target - start)
        }
    }

    private class Gauge(context: Context, tint: Int) : View(context) {
        private val surface = ContextCompat.getColor(context, R.color.surface_elevated)
        private val track = ColorUtils.blendARGB(surface, tint, .18f)
        val fill: Int = if (ColorUtils.calculateLuminance(surface) < .5)
            ColorUtils.blendARGB(tint, android.graphics.Color.WHITE, .35f) else tint
        private val brush = Paint(Paint.ANTI_ALIAS_FLAG)
        var level: Float = 0f
            set(value) {
                if (field == value) return
                field = value
                invalidate()
            }
        override fun onDraw(canvas: Canvas) {
            val radius = height / 2f
            val amount = width * level / 100f
            val left = if (layoutDirection == LAYOUT_DIRECTION_RTL) width - amount else 0f
            brush.color = track
            canvas.drawRoundRect(0f, 0f, width.toFloat(), height.toFloat(), radius, radius, brush)
            brush.color = fill
            canvas.drawRoundRect(left, 0f, left + amount, height.toFloat(), radius, radius, brush)
        }
    }
}
