package com.pixelpals.app.feature.store

import android.content.Context
import android.util.AttributeSet
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.isVisible
import com.pixelpals.app.R
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStageRegistry
import com.pixelpals.app.core.visuals.PetStageVisuals
import com.pixelpals.app.status.DailyTask
import com.google.android.material.progressindicator.LinearProgressIndicator

internal data class DailyProgress(val tasks: List<DailyTask>) {
    val total: Int = tasks.sumOf { it.rewardCoins }
    val earned: Int = tasks.filter { it.completed }.sumOf { it.rewardCoins }
    val remaining: Int = total - earned
}

class DailyCareCard(context: Context, attrs: AttributeSet) : LinearLayout(context, attrs) {
    init {
        orientation = VERTICAL
        setBackgroundResource(R.drawable.bg_store_surface)
        setPadding(coinDp(15), coinDp(8), coinDp(15), coinDp(8))
    }
    private val summary = group(horizontal = true).apply {
        minimumHeight = coinDp(78)
        isFocusable = true
    }
    private val icon = summary.badge(0, context.getColor(R.color.surface_subtle), 2)
    private val captions = summary.group(weight = true)
    private val title = captions.label(bold = true)
    private val progress = captions.label(R.string.store_loading).apply { id = R.id.dailyProgressLabel }
    private val meter = LinearProgressIndicator(context).apply {
        trackThickness = coinDp(7)
        trackCornerRadius = coinDp(4)
        trackColor = context.getColor(R.color.surface_tinted)
        setIndicatorColor(context.getColor(R.color.brand_primary))
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        captions.addView(this, LayoutParams(-1, coinDp(8)).apply { topMargin = coinDp(6) })
    }
    private val arrow = summary.chevron()
    private val details = group().apply { id = R.id.dailyDetails }
    private var displayed: DailyProgress? = null
    private var displayedIcon = 0
    private var displayedPet: PetType? = null
    internal var expanded: Boolean = false
        set(value) {
            field = value
            val daily = displayed
            if (value && daily != null && details.childCount == 0) {
                daily.tasks.forEach(::addTask)
                details.label(R.string.coin_daily_hint)
            }
            details.isVisible = value && daily != null
            summary.disclose(details.isVisible, arrow, "${title.text}. ${progress.text}")
        }
    internal fun render(pet: PetType, daily: DailyProgress?, retry: () -> Unit) {
        val iconRes = PetStageVisuals.iconRes(pet, PetStageRegistry.stageOf(pet))
        if (daily != null && daily == displayed && pet == displayedPet && iconRes == displayedIcon) return
        displayed = daily
        displayedPet = pet
        displayedIcon = iconRes
        title.text = context.getString(R.string.coin_daily_title, context.getString(pet.displayNameResId))
        icon.setImageResource(iconRes)
        meter.isVisible = daily != null
        details.removeAllViews()
        if (daily == null) {
            progress.setText(R.string.coin_daily_failed)
        } else {
            meter.max = daily.total
            meter.progress = daily.earned
            progress.text = context.getString(
                if (daily.remaining == 0) R.string.coin_daily_done else R.string.coin_daily_progress,
                context.coinNumber(daily.earned), context.coinNumber(daily.total), context.coinNumber(daily.remaining),
            )
        }
        expanded = expanded && daily != null
        summary.setOnClickListener { if (daily == null) retry() else expanded = !expanded }
        if (daily == null) summary.contentDescription = progress.text
    }
    private fun addTask(task: DailyTask) {
        val row = details.group(horizontal = true)
        val label = when (task.id) {
            "check_in" -> R.string.coin_daily_visit
            "feed" -> R.string.coin_daily_food
            "play" -> R.string.coin_daily_play
            "clean" -> R.string.coin_daily_clean
            "rest" -> R.string.coin_daily_rest
            else -> null
        }
        row.minimumHeight = coinDp(36)
        row.group(weight = true).label(size = 15).apply {
            text = label?.let { context.getString(it) } ?: task.title
        }
        val reward: TextView = row.label(bold = true, size = 14)
        reward.layoutParams.width = LayoutParams.WRAP_CONTENT
        val amount = context.getString(R.string.coin_daily_reward, task.rewardCoins)
        reward.text = if (task.completed) context.getString(R.string.coin_confirmed,
            context.getString(R.string.coin_task_done), amount) else amount
        reward.setTextColor(context.getColor(if (task.completed) R.color.brand_primary else R.color.price_text))
    }
}
