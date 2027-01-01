package com.pixelpals.app.feature.store

import android.content.Context
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.core.view.doOnNextLayout
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.tabs.TabLayout
import com.pixelpals.app.R
import com.pixelpals.app.databinding.ActivityStoreBinding
import java.text.NumberFormat

/** Format the shared wallet in the app language. Play prices are already localized. */
internal fun Context.coinNumber(amount: Int): String =
    NumberFormat.getIntegerInstance(resources.configuration.locales[0]).format(amount)

internal fun Context.coinQuantity(amount: Int): String =
    resources.getQuantityString(R.plurals.store_coin_quantity, amount, coinNumber(amount))

internal fun Context.coinRewardLabel(amount: Int): String =
    getString(R.string.reward_coins, coinQuantity(amount))

internal data class ExtraActionText(val label: String, val price: String, val description: String)

/** Keep the next step and spoken price identical on the card and in the fitting room. */
internal fun Context.extraActionText(
    item: com.pixelpals.app.data.catalog.Cosmetic,
    action: CosmeticAction,
    balance: Int,
): ExtraActionText {
    val cost = item.coinPrice
    val missing = ((cost ?: 0) - balance).coerceAtLeast(0)
    val price = when (action) {
        CosmeticAction.EQUIPPED -> getString(R.string.store_equipped_button)
        CosmeticAction.EQUIP -> getString(R.string.store_owned_state)
        CosmeticAction.BUY -> when {
            cost == null -> getString(R.string.store_catalog_unavailable)
            missing > 0 -> resources.getQuantityString(R.plurals.extra_gap, missing, cost, missing)
            else -> coinQuantity(cost)
        }
    }
    val label = getString(when (action) {
        CosmeticAction.BUY -> if (missing > 0) R.string.extra_get_coins else R.string.store_buy_button
        CosmeticAction.EQUIP -> R.string.store_equip_button
        CosmeticAction.EQUIPPED -> R.string.store_unequip_button
    })
    return ExtraActionText(label, price, getString(R.string.extra_action, label, item.displayName, price))
}

internal fun TextView.showCoinIcon(visible: Boolean) {
    if ((compoundDrawablesRelative[0] != null) == visible) return
    setCompoundDrawablesRelativeWithIntrinsicBounds(if (visible) R.drawable.ic_store_coin else 0, 0, 0, 0)
}

private const val LARGE_TEXT_SCALE: Float = 1.3f
private const val MAX_LABELED_DIGITS: Int = 6

internal fun ActivityStoreBinding.configureStoreHeader() {
    if (root.resources.configuration.fontScale > LARGE_TEXT_SCALE) {
        storeTabs.tabMode = TabLayout.MODE_SCROLLABLE
    }
}

internal fun ActivityStoreBinding.renderWallet(state: StoreUiState) {
    val context: Context = root.context
    val amount: String = when {
        state.hasLoadedBalance -> context.coinNumber(state.balance)
        state.isInitialLoading -> "…"
        else -> "—"
    }
    val balanceChanged = state.hasLoadedBalance && txtStoreWallet.text.toString() != amount
    if (balanceChanged || !state.hasLoadedBalance) txtStoreWallet.text = amount
    storeBalanceLabel.isVisible = root.resources.configuration.fontScale <= LARGE_TEXT_SCALE &&
        amount.count { it.isDigit() } <= MAX_LABELED_DIGITS
    val description = when {
        state.hasLoadedBalance -> context.getString(R.string.store_balance_description, context.coinQuantity(state.balance))
        state.isInitialLoading -> context.getString(R.string.store_loading)
        else -> context.getString(R.string.store_balance_unknown)
    }
    if (description != storeWalletCard.contentDescription) {
        val announce = balanceChanged && storeWalletCard.contentDescription != null &&
            state.notice?.type != StoreNoticeType.ITEM_BOUGHT
        storeWalletCard.accessibilityLiveRegion = if (announce) android.view.View.ACCESSIBILITY_LIVE_REGION_POLITE
            else android.view.View.ACCESSIBILITY_LIVE_REGION_NONE
        storeWalletCard.contentDescription = description
    }
}

/** Leave a visible origin in place. A restored adapter may still be laying out the row. */
internal fun RecyclerView.restoreStoreFocus(control: Int, locate: () -> Int) {
    fun focus() {
        if (!isShown) return
        val view = findViewHolderForAdapterPosition(locate())?.itemView?.findViewById<android.view.View>(control) ?: return
        if (!isInTouchMode) view.requestFocus()
        val accessibility = context.getSystemService(android.view.accessibility.AccessibilityManager::class.java)
        if (accessibility?.isTouchExplorationEnabled == true) {
            view.performAccessibilityAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS, null)
        }
    }
    post {
        val position = locate()
        if (!isShown || position < 0) return@post
        if (findViewHolderForAdapterPosition(position) != null) focus()
        else {
            doOnNextLayout { focus() }
            scrollToPosition(position)
        }
    }
}
