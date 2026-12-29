package com.pixelpals.app.feature.store

import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.isVisible
import com.pixelpals.app.R
import com.pixelpals.app.core.stage.PetStageRegistry
import com.pixelpals.app.core.visuals.PetLook
import com.pixelpals.app.core.visuals.PetStageVisuals
import com.pixelpals.app.feature.rewards.*

internal class RewardPanel(private val store: StoreFragment, private val compact: Boolean = false) :
    LinearLayout(store.requireContext()) {
    private fun dp(value: Int): Int = (value * resources.displayMetrics.density + .5f).toInt()
    private fun section(): LinearLayout = LinearLayout(context).apply {
        orientation = VERTICAL
        if (!compact) {
            setBackgroundResource(R.drawable.bg_card)
            setPadding(dp(16), dp(12), dp(16), dp(12))
        }
        this@RewardPanel.addView(this, LayoutParams(-1, -2).apply { bottomMargin = dp(10) })
    }

    private fun LinearLayout.label(title: Int = 0, heading: Boolean = false): TextView =
        TextView(context).also { text ->
            if (title != 0) text.setText(title)
            text.textSize = if (heading) 17f else 14f
            text.setTextColor(context.getColor(if (heading) R.color.text_primary else R.color.text_secondary))
            if (heading) text.setTypeface(null, Typeface.BOLD)
            text.setPadding(0, dp(4), 0, dp(4))
            addView(text, -1, -2)
        }

    private fun LinearLayout.button(kind: RewardKind? = null): Button = Button(context).also { button ->
        button.isAllCaps = false
        button.textSize = 14f
        button.minHeight = dp(48)
        button.setPadding(dp(10), dp(10), dp(10), dp(10))
        button.setOnClickListener {
            if (kind == null) store.previewInvite() else store.rewardAds.tap(kind, it)
        }
        button.background = android.graphics.drawable.GradientDrawable().apply {
            cornerRadius = dp(18).toFloat()
            setColor(context.getColor(R.color.brand_primary))
        }
        button.setTextColor(context.getColor(R.color.on_brand))
        addView(button, LayoutParams(-1, -2).apply { topMargin = dp(8) })
    }

    init { orientation = VERTICAL }
    private val goal = section()
    private val goalText = goal.label()
    private val back = goal.button().apply {
        setText(R.string.reward_return)
        setOnClickListener { store.returnToFitting() }
    }
    private val ads = section()
    private val top = LinearLayout(context).apply {
        gravity = Gravity.CENTER_VERTICAL
        ads.addView(this, -1, -2)
    }
    private var lastIcon = 0
    private val icon = ImageView(context).also { top.addView(it, dp(44), dp(44)) }
    init { top.label(R.string.reward_title, true).setPadding(dp(10), 0, 0, 0) }
    private val summary = ads.label(R.string.reward_summary)
    private val notice = ads.label().apply { accessibilityLiveRegion = ACCESSIBILITY_LIVE_REGION_POLITE }
    private val coin = ads.button(RewardKind.COINS)
    private val coinsDone = ads.label(R.string.reward_collected)
    private val experience = ads.label(R.string.reward_experience, true)
    private val duration = ads.label(R.string.reward_duration)
    private val pass = ads.button(RewardKind.LOOK)
    private val lights = ads.button(RewardKind.AURORA)
    private val active = ads.label()
    private val invite = section()
    private val inviteTitle = invite.label(R.string.invite_title, true)
    private val condition = invite.label()
    private val preview = invite.button()
    private val packs = label(R.string.reward_packs, true)

    init {
        isVisible = false
        top.isVisible = !compact
        summary.isVisible = !compact
        inviteTitle.isVisible = !compact
        packs.isVisible = !compact
        condition.isVisible = !compact
    }

    fun render(state: StoreUiState, offers: OfferState) {
        val status = offers.status ?: return
        val look = PetLook.forPet(state.selectedPet) ?: return
        val gap = look.price - state.balance
        val interactive = !state.isRefreshing && state.activeOperation == null && !state.isInitialLoading &&
            !offers.presenting && offers.loading == null
        val mayOffer = !compact || !state.lookOwned && gap in 1..RewardKind.INVITE.amount
        val showAd = RewardKind.COINS in offers.enabled && status.allows(RewardKind.COINS) &&
            (!compact || gap <= RewardKind.COINS.amount) && offers.failed != RewardKind.COINS
        goal.isVisible = !compact && store.goal?.first == look && !state.lookOwned
        if (goal.isVisible) goalText.text = if (gap > 0) context.getString(R.string.reward_gap, gap, context.getString(look.title))
            else context.getString(R.string.reward_goal_ready, context.getString(look.title))
        back.isEnabled = !offers.presenting && state.activeOperation == null
        ads.isVisible = if (compact) showAd else offers.enabled.isNotEmpty() || status.active != null
        if (!compact) {
            val res = PetStageVisuals.iconRes(look.pet, PetStageRegistry.stageOf(look.pet))
            if (res != lastIcon) {
                lastIcon = res
                icon.setImageResource(res)
            }
        }
        val completed = status.coinsTaken && status.experienceTaken
        notice.text = when {
            completed -> context.getString(R.string.reward_all_done)
            offers.failed != null -> context.getString(R.string.reward_unavailable)
            status.busy -> context.getString(R.string.reward_saving)
            status.pause > 0 -> context.getString(R.string.reward_pause, minutes(status.pause))
            else -> ""
        }
        notice.isVisible = !compact && notice.text.isNotEmpty()
        coin.isVisible = showAd
        summary.isVisible = !compact && !completed
        coinsDone.isVisible = !compact && !completed && RewardKind.COINS in offers.enabled && status.coinsTaken
        val canPass = !compact && RewardKind.LOOK in offers.enabled && status.canTryLook && status.repeatWait == 0L
        val canLight = !compact && RewardKind.AURORA in offers.enabled
        experience.setText(if (status.active == null) R.string.reward_experience else R.string.reward_active_title)
        experience.isVisible = !compact && (status.active != null ||
            (canPass || canLight) && !status.experienceTaken && status.pause == 0L && !status.busy)
        pass.isVisible = canPass && status.allows(RewardKind.LOOK)
        lights.isVisible = canLight && status.allows(RewardKind.AURORA)
        duration.isVisible = pass.isVisible || lights.isVisible
        active.isVisible = !compact && (status.active != null || !completed && status.experienceTaken)
        active.text = status.active?.let { record ->
            val name = PetLook.entries.find { it.product == record.product }?.title ?: R.string.reward_aurora_name
            context.getString(R.string.reward_active, context.getString(name), minutes(status.remaining))
        } ?: context.getString(R.string.reward_experience_done)
        fun bind(button: Button, kind: RewardKind, benefit: String) {
            button.text = when (kind) {
                offers.loading -> context.getString(R.string.reward_loading)
                offers.ready -> context.getString(R.string.reward_watch, benefit)
                else -> context.getString(R.string.reward_prepare, benefit)
            }
            button.isEnabled = interactive && offers.failed != kind
            button.alpha = if (button.isEnabled) 1f else .65f
        }
        bind(coin, RewardKind.COINS, context.getString(R.string.reward_coins))
        bind(pass, RewardKind.LOOK, context.getString(R.string.reward_look, context.getString(look.title)))
        bind(lights, RewardKind.AURORA, context.getString(R.string.reward_aurora))
        invite.isVisible = !compact || !showAd && !status.invited
        condition.setText(if (status.invited) R.string.invite_claimed else R.string.invite_condition)
        preview.setText(if (status.invited) R.string.invite_again else R.string.invite_preview)
        preview.isEnabled = !state.isInitialLoading && state.activeOperation == null && !offers.presenting
        isVisible = mayOffer && (ads.isVisible || invite.isVisible)
    }

    private fun minutes(value: Long): Long = (value + MINUTE - 1) / MINUTE
}
