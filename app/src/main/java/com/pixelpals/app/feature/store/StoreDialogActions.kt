package com.pixelpals.app.feature.store

import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.appcompat.app.AlertDialog
import com.pixelpals.app.feature.home.HomeUi

/** The default stacked button bar reserves just the first row plus a peek of the next.
 * Keep the original buttons and listeners, but reserve every row above the window inset. */
internal fun AlertDialog.showStoreActions() {
    show()
    val config = context.resources.configuration
    val wide = config.screenWidthDp >= 480
    if (wide && config.screenHeightDp >= 480 && config.fontScale <= 1.2f) return
    if (config.screenWidthDp >= 360 && config.fontScale <= 1.1f &&
        config.screenHeightDp >= 660) return
    window?.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
    val positive = getButton(AlertDialog.BUTTON_POSITIVE)
    val neutral = getButton(AlertDialog.BUTTON_NEUTRAL)
    val negative = getButton(AlertDialog.BUTTON_NEGATIVE)
    val order = if (wide) listOfNotNull(neutral, negative, positive) else listOfNotNull(positive, neutral, negative)
    val actions = order.filter { it.visibility == View.VISIBLE }
    val bar = actions.firstOrNull()?.parent as? LinearLayout ?: return
    val host = bar.parent as? ViewGroup ?: return
    if (actions.any { it.parent !== bar }) return
    val panel = object : LinearLayout(context) {
        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            super.onMeasure(widthMeasureSpec, heightMeasureSpec)
            if (MeasureSpec.getMode(heightMeasureSpec) == MeasureSpec.UNSPECIFIED &&
                minimumHeight != measuredHeight) minimumHeight = measuredHeight
        }
    }.apply {
        id = bar.id
        orientation = if (wide) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
        val inset = HomeUi.dp(context, 8)
        setPadding(inset, 0, inset, inset)
    }
    for (button in actions) {
        bar.removeView(button)
        button.isSingleLine = false
        button.ellipsize = null
        button.minimumHeight = HomeUi.dp(context, 48)
        if (wide) {
            val pad = HomeUi.dp(context, 4)
            button.setPaddingRelative(pad, button.paddingTop, pad, button.paddingBottom)
            val weight = if (button === negative) .72f else 1f
            panel.addView(button, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, weight))
        } else {
            panel.addView(button, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
    }
    val index = host.indexOfChild(bar)
    val layout = bar.layoutParams
    host.removeView(bar)
    host.addView(panel, index, layout)
}
