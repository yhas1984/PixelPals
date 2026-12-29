package com.pixelpals.app.feature.store

import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.pixelpals.app.R
import kotlin.math.roundToInt

internal fun View.coinDp(value: Int): Int = (resources.displayMetrics.density * value).roundToInt()

internal fun View.rounded(color: Int, radius: Int = 16): GradientDrawable = GradientDrawable().apply {
    setColor(color)
    cornerRadius = coinDp(radius).toFloat()
}

internal fun LinearLayout.group(horizontal: Boolean = false, weight: Boolean = false): LinearLayout =
    LinearLayout(context).also {
        it.orientation = if (horizontal) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
        it.gravity = Gravity.CENTER_VERTICAL
        val params = if (weight) LinearLayout.LayoutParams(0, -2, 1f) else LinearLayout.LayoutParams(-1, -2)
        addView(it, params)
    }

internal fun LinearLayout.label(
    title: Int = 0, bold: Boolean = false, size: Int = if (bold) 17 else 14,
): TextView = TextView(context).also {
    if (title != 0) it.setText(title)
    it.textSize = size.toFloat()
    it.setTextColor(context.getColor(if (bold) R.color.text_primary else R.color.text_secondary))
    if (bold) it.setTypeface(null, Typeface.BOLD)
    it.setPadding(0, coinDp(2), 0, coinDp(2))
    addView(it, -1, -2)
}

internal fun LinearLayout.badge(image: Int, color: Int, inset: Int = 9): ImageView =
    ImageView(context).also {
        it.background = rounded(color)
        if (image != 0) it.setImageResource(image)
        val padding = coinDp(inset)
        it.setPadding(padding, padding, padding, padding)
        addView(it, LinearLayout.LayoutParams(coinDp(46), coinDp(46)).apply { marginEnd = coinDp(12) })
    }

internal fun LinearLayout.chevron(): ImageView = ImageView(context).also {
    it.setImageResource(R.drawable.ic_coin_chevron)
    addView(it, LinearLayout.LayoutParams(coinDp(20), coinDp(20)).apply { marginStart = coinDp(4) })
}

internal fun View.disclose(expanded: Boolean, arrow: ImageView, summary: String) {
    arrow.rotation = if (expanded) 90f else 0f
    val action = context.getString(if (expanded) R.string.coin_collapse else R.string.coin_expand)
    contentDescription = context.getString(R.string.coin_confirmed, summary, action)
}
