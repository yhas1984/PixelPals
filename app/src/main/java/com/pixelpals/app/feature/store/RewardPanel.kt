package com.pixelpals.app.feature.store

import com.pixelpals.app.BuildConfig
import android.content.res.ColorStateList
import android.widget.Button
import android.widget.LinearLayout
import androidx.core.view.isVisible
import com.google.android.material.button.MaterialButton
import com.pixelpals.app.R
import com.pixelpals.app.core.ads.ConsentAccess
import com.pixelpals.app.core.visuals.PetLook
import com.pixelpals.app.feature.rewards.*

/** Compact mode contains only a relevant shortcut in the fitting room. */
internal class RewardPanel(private val store: StoreFragment, private val compact: Boolean = false) :
    LinearLayout(store.requireContext()) {
    init {
        orientation = VERTICAL
        isVisible = false
    }

    private fun section(): LinearLayout = group().apply {
        if (!compact) {
            setBackgroundResource(R.drawable.bg_store_surface)
            setPadding(coinDp(15), coinDp(12), coinDp(15), coinDp(12))
        }
        (layoutParams as LayoutParams).bottomMargin = coinDp(10)
    }

    private fun LinearLayout.action(kind: RewardKind, buttonId: Int): MaterialButton =
        MaterialButton(context).apply {
            id = buttonId
            isAllCaps = false
            textSize = 15f
            minHeight = coinDp(50)
            insetTop = 0
            insetBottom = 0
            cornerRadius = coinDp(18)
            backgroundTintList = ColorStateList.valueOf(context.getColor(R.color.brand_primary))
            setTextColor(context.getColor(R.color.on_brand))
            setIconResource(R.drawable.ic_earn_video)
            iconGravity = MaterialButton.ICON_GRAVITY_TEXT_START
            iconTint = ColorStateList.valueOf(context.getColor(R.color.on_brand))
            setPadding(coinDp(10), coinDp(10), coinDp(10), coinDp(10))
            setOnClickListener { store.rewardAds.tap(kind, it) }
            this@action.addView(this, LayoutParams(-1, -2).apply { topMargin = coinDp(8) })
        }

    private val video = section()
    private val videoRow = video.group(horizontal = true).apply {
        badge(R.drawable.ic_store_coin, context.getColor(R.color.store_wallet_bg), 7)
        isVisible = !compact
    }
    private val videoCopy = videoRow.group(weight = true)
    private val coinReward = context.getString(R.string.reward_coins, RewardKind.COINS.amount)
    private val benefit = videoCopy.label(bold = true, size = 20).apply { text = coinReward }
    private val videoCaption = videoCopy.label()
    private val coin = video.action(RewardKind.COINS, R.id.coinRewardAction)
    private val privacy = MaterialButton(context).apply {
        id = R.id.coinPrivacyAction
        isAllCaps = false
        isVisible = false
        cornerRadius = coinDp(18)
        minHeight = coinDp(50)
        backgroundTintList = ColorStateList.valueOf(context.getColor(R.color.brand_primary))
        setTextColor(context.getColor(R.color.on_brand))
        setOnClickListener { store.rewardAds.recoverPrivacy() }
        video.addView(this, LayoutParams(-1, -2).apply { topMargin = coinDp(8) })
    }
    private val videoHint = video.label(R.string.coin_video_hint, size = 13).apply {
        setPadding(0, coinDp(8), 0, 0)
    }
    private val invite = section()
    private val inviteRow = invite.group(horizontal = true).apply {
        id = R.id.inviteRewardAction
        minimumHeight = coinDp(50)
        isFocusable = true
        badge(R.drawable.ic_invite_share, context.getColor(R.color.surface_warm))
        setOnClickListener { store.previewInvite() }
    }
    private val inviteCopy = inviteRow.group(weight = true)
    private val inviteTitle = inviteCopy.label(R.string.invite_title, true)
    private val inviteInfo = inviteCopy.label()
    private val passes = section()
    private val shortcut = passes.group(horizontal = true).apply {
        id = R.id.passShortcut
        minimumHeight = coinDp(50)
        isFocusable = true
        badge(R.drawable.ic_coin_pass, 0xFFEDE4FC.toInt())
    }
    private val passCopy = shortcut.group(weight = true)
    private val passName = passCopy.label(bold = true)
    private val passCaption = passCopy.label()
    private val arrow = shortcut.chevron()
    private val choices = passes.group()
    private val rule = choices.label(R.string.coin_pass_rule, bold = true, size = 14)
    private val scope = choices.label(R.string.coin_pass_scope)
    private val duration = choices.label(R.string.coin_pass_time)
    private val lookButton = choices.action(RewardKind.LOOK, R.id.passLookAction)
    private val auroraButton = choices.action(RewardKind.AURORA, R.id.passAuroraAction)
    private val notice = label().apply { accessibilityLiveRegion = ACCESSIBILITY_LIVE_REGION_POLITE }
    internal var expanded: Boolean = false
        set(value) {
            field = value
            choices.isVisible = value && shortcut.isEnabled
            shortcut.disclose(choices.isVisible, arrow, "${passName.text}. ${passCaption.text}")
        }

    init {
        inviteRow.chevron()
        shortcut.setOnClickListener { expanded = !expanded }
    }

    fun render(state: StoreUiState, offers: OfferState) {
        val status = offers.status
        val look = store.rewardLook(state)
        if (status == null || look == null || state.isInitialLoading) {
            isVisible = false
            return
        }
        val gap = look.price - state.balance
        val interactive = !state.isRefreshing && state.activeOperation == null &&
            !offers.presenting && offers.loading == null && !status.busy && !state.savingReward
        val showAd = !offers.offline && RewardKind.COINS in offers.enabled && status.allows(RewardKind.COINS) &&
            (!compact || gap <= RewardKind.COINS.amount && offers.failed != RewardKind.COINS)
        renderCoins(status, offers, showAd, interactive)
        if (!compact && videoHint.isVisible) {
            val target = store.goal?.first?.takeIf { it == look && look !in state.ownedLooks }
                ?.let { context.getString(it.title) to it.price } ?: (store.itemGoal ?: store.wishes.goal(state))?.resolve(context, state)
            val missing = target?.second?.minus(state.balance) ?: 0
            val after = missing - RewardKind.COINS.amount
            val detail = when {
                target == null || missing <= 0 -> null
                after <= 0 -> context.getString(R.string.coin_video_closes_gap, target.first)
                after == 1 -> context.getString(R.string.video_remaining_one)
                else -> context.getString(R.string.video_remaining, after)
            }
            videoHint.text = listOfNotNull(
                context.getString(R.string.coin_video_hint), detail, context.getString(R.string.coin_wait_note)
            ).joinToString(" ")
        }
        invite.isVisible = !compact || !showAd && !status.invited
        inviteTitle.setText(if (status.invited) R.string.coin_invite_again else R.string.invite_title)
        inviteInfo.text = if (status.invited) context.getString(R.string.invite_claimed)
            else context.getString(R.string.coin_invite_reward, RewardKind.INVITE.amount)
        inviteRow.contentDescription = "${inviteTitle.text}. ${inviteInfo.text}"
        inviteRow.isEnabled = interactive
        renderPasses(status, offers, look, interactive)
        notice.text = when {
            status.busy -> context.getString(R.string.reward_saving)
            offers.failed != null && offers.failed != RewardKind.COINS -> context.getString(R.string.coin_video_retry)
            else -> ""
        }
        notice.isVisible = !compact && notice.text.isNotEmpty()
        isVisible = !compact || look !in state.ownedLooks && gap in 1..RewardKind.INVITE.amount && (showAd || invite.isVisible)
    }

    private fun renderCoins(status: RewardStatus, offers: OfferState, showAd: Boolean, interactive: Boolean) {
        val configured = BuildConfig.ADS_ENABLED && BuildConfig.REWARDS_ENABLED && RewardKind.COINS.unitId.isNotBlank()
        video.isVisible = if (compact) showAd else configured || status.coinLimitReached || showAd
        val failed = offers.failed == RewardKind.COINS
        coin.isVisible = showAd && !failed
        val options: Boolean = offers.access == ConsentAccess.OPTIONS
        privacy.isVisible = !compact && configured && !showAd && !offers.offline && !offers.otherFlow &&
            !failed && status.allows(RewardKind.COINS) && (options || offers.access == ConsentAccess.RETRY)
        privacy.isEnabled = interactive
        privacy.setText(if (options) R.string.store_privacy_options else R.string.store_retry)
        // Keep the opt-in condition visible even when the fitting room hides the header.
        videoHint.isVisible = coin.isVisible
        benefit.text = if (status.coinLimitReached) {
            val total = context.getString(R.string.reward_coins, status.coinVideosEarned * RewardKind.COINS.amount)
            context.getString(R.string.coin_video_total, total)
        } else coinReward
        benefit.setTextColor(context.getColor(if (status.coinLimitReached) R.color.brand_primary else R.color.price_text))
        videoCaption.text = when {
            status.coinLimitReached -> context.getString(R.string.coin_video_received)
            status.busy -> context.getString(R.string.reward_saving)
            status.pause > 0 -> context.getString(R.string.coin_video_pause, status.coinVideosEarned,
                DAILY_COIN_VIDEOS, minutes(status.pause))
            offers.offline -> context.getString(R.string.coin_video_offline)
            failed -> context.getString(when (offers.coinFailure) {
                VideoFailure.NO_FILL -> R.string.coin_video_empty
                VideoFailure.NETWORK -> R.string.coin_video_network
                VideoFailure.UNEXPECTED_REWARD -> R.string.coin_video_mismatch
                else -> R.string.coin_video_retry
            })
            !showAd && offers.otherFlow -> context.getString(R.string.coin_video_busy)
            !showAd -> context.getString(when (offers.access) {
                ConsentAccess.CHECKING -> R.string.coin_video_checking
                ConsentAccess.RETRY -> R.string.coin_video_consent_retry
                ConsentAccess.OPTIONS -> R.string.coin_video_options
                ConsentAccess.RESTRICTED -> R.string.coin_video_restricted
                ConsentAccess.READY -> R.string.coin_video_mismatch
            })
            else -> context.getString(R.string.coin_video_label, status.coinVideosEarned, DAILY_COIN_VIDEOS)
        }
        bind(coin, offers, RewardKind.COINS, coinReward, interactive)
    }

    private fun renderPasses(status: RewardStatus, offers: OfferState, look: PetLook, interactive: Boolean) {
        val hasLook = RewardKind.LOOK in offers.enabled && status.canTryLook
        val hasAurora = RewardKind.AURORA in offers.enabled
        val mayWear = hasLook && status.repeatWait == 0L
        val active = status.active
        val available = !compact && (active != null || status.experienceTaken || hasLook || hasAurora)
        passes.isVisible = available
        if (!available) return
        passName.text = when {
            active != null -> context.getString(PetLook.byProduct(active.product)?.title ?: R.string.reward_aurora_name)
            status.experienceTaken -> context.getString(R.string.coin_pass_taken)
            else -> context.getString(R.string.coin_pass_title)
        }
        passCaption.text = when {
            active != null -> context.getString(if (minutes(status.remaining) == 1L) R.string.coin_goal_single
                else R.string.coin_active_minutes, minutes(status.remaining))
            status.experienceTaken -> context.getString(R.string.coin_pass_next)
            status.pause > 0 -> context.getString(R.string.reward_pause, minutes(status.pause))
            status.busy -> context.getString(R.string.reward_saving)
            !mayWear && !hasAurora -> repeatText(status.repeatWait)
            mayWear && hasAurora -> context.getString(R.string.coin_pass_choices)
            hasAurora -> context.getString(R.string.reward_aurora)
            else -> context.getString(R.string.reward_look, context.getString(look.title))
        }
        lookButton.isVisible = hasLook && status.allows(RewardKind.LOOK)
        auroraButton.isVisible = hasAurora && status.allows(RewardKind.AURORA)
        shortcut.isEnabled = lookButton.isVisible || auroraButton.isVisible
        arrow.isVisible = shortcut.isEnabled
        expanded = expanded && shortcut.isEnabled
        if (!shortcut.isEnabled) shortcut.contentDescription = "${passName.text}. ${passCaption.text}"
        rule.setPadding(0, coinDp(10), 0, coinDp(4))
        scope.setText(when {
            mayWear && hasAurora -> R.string.coin_pass_scope
            hasAurora -> R.string.coin_pass_single_aurora
            else -> R.string.coin_pass_single_look
        })
        val timing = when {
            mayWear -> context.getString(R.string.coin_pass_time)
            hasLook -> context.getString(R.string.coin_pass_aurora_time) + " " + repeatText(status.repeatWait)
            else -> context.getString(R.string.coin_pass_aurora_time)
        }
        duration.text = timing + " " + context.getString(R.string.coin_wait_note)
        bind(lookButton, offers, RewardKind.LOOK, context.getString(R.string.reward_look, context.getString(look.title)), interactive)
        bind(auroraButton, offers, RewardKind.AURORA, context.getString(R.string.reward_aurora), interactive)
    }

    private fun repeatText(wait: Long): String {
        val day = 24 * 60 * MINUTE
        return if (wait <= day) context.getString(R.string.coin_pass_tomorrow)
        else context.getString(R.string.coin_pass_wait, (wait + day - 1) / day)
    }

    private fun bind(button: Button, offers: OfferState, kind: RewardKind, reward: String, interactive: Boolean) {
        button.text = when {
            offers.loading == kind -> context.getString(R.string.reward_loading)
            else -> context.getString(R.string.reward_watch, reward)
        }
        button.isEnabled = interactive && button.isVisible && !offers.offline && offers.failed != kind
        button.alpha = if (button.isEnabled) 1f else .65f
    }

    private fun minutes(value: Long): Long = (value + MINUTE - 1) / MINUTE
}
