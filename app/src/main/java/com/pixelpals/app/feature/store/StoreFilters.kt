package com.pixelpals.app.feature.store

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.content.res.ColorStateList
import android.util.AttributeSet
import android.view.Gravity
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import androidx.appcompat.widget.AppCompatButton
import androidx.core.view.children
import com.pixelpals.app.R
import kotlin.math.roundToInt

/** Single-choice filters that can scroll independently of the product list at large font scales. */
class StoreFilters(context: Context, attrs: AttributeSet? = null) : HorizontalScrollView(context, attrs) {
    private val row = LinearLayout(context)
    private fun dp(value: Int): Int = (resources.displayMetrics.density * value).roundToInt()

    init {
        isHorizontalScrollBarEnabled = false
        isHorizontalFadingEdgeEnabled = true
        setFadingEdgeLength(dp(14))
        addView(row)
    }

    internal fun insetChoices(horizontal: Int) {
        row.setPadding(horizontal, 0, horizontal, 0)
    }

    internal fun setChoices(labels: List<Int>, selected: Int, onChoice: (Int) -> Unit) {
        row.removeAllViews()
        labels.forEachIndexed { index, label ->
            val button = AppCompatButton(context).apply {
                setText(label)
                isAllCaps = false
                textSize = 14f
                minWidth = 0
                minimumWidth = 0
                minHeight = dp(48)
                gravity = Gravity.CENTER
                stateListAnimator = null
                setOnClickListener {
                    select(index)
                    onChoice(index)
                }
            }
            row.addView(button, LinearLayout.LayoutParams(-2, -2).apply { if (index > 0) marginStart = dp(6) })
        }
        select(selected)
    }

    internal fun select(index: Int) {
        row.children.forEachIndexed { position, view ->
            val button = view as AppCompatButton
            val active = position == index
            button.isSelected = active
            button.setTextColor(context.getColor(if (active) R.color.on_brand else R.color.text_primary))
            val shape = GradientDrawable().apply {
                cornerRadius = dp(24).toFloat()
                setColor(context.getColor(if (active) R.color.brand_primary else R.color.surface_elevated))
                if (!active) setStroke(dp(1), context.getColor(R.color.stroke_soft))
            }
            val ripple = RippleDrawable(ColorStateList.valueOf(0x337F9888), shape, null)
            button.background = android.graphics.drawable.InsetDrawable(ripple, 0, dp(4), 0, dp(4))
            button.setPadding(dp(12), dp(6), dp(12), dp(6))
            if (active) button.post {
                if (button.parent === row && button.isSelected) {
                    // Keep the selected text clear of the fading edges, including the last choice.
                    val gutter = maxOf(row.paddingLeft, horizontalFadingEdgeLength)
                    if (button.left - gutter < scrollX) scrollTo(button.left - gutter, 0)
                    else if (button.right + gutter > scrollX + width) scrollTo(button.right + gutter - width, 0)
                }
            }
        }
    }
}
