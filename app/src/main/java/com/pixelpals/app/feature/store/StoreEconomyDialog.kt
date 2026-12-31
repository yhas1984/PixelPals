package com.pixelpals.app.feature.store

import com.pixelpals.app.feature.rewards.CoinVideo
import com.pixelpals.app.feature.rewards.DAILY_COIN_VIDEOS
import com.pixelpals.app.feature.rewards.RewardKind
import android.app.Dialog
import android.os.Bundle
import androidx.fragment.app.DialogFragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.pixelpals.app.R
import com.pixelpals.app.core.economy.economySummaryText
import kotlinx.coroutines.launch

class StoreEconomyDialog : DialogFragment() {
    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val store: StoreFragment = requireParentFragment() as StoreFragment
        val dialog = MaterialAlertDialogBuilder(requireContext(), R.style.PixelPalsStoreDialog)
            .setTitle(R.string.store_economy_info)
            .setMessage(R.string.store_loading)
            .setNeutralButton(R.string.coin_earn) { _, _ -> store.openCoinsTab() }
            .setPositiveButton(android.R.string.ok, null)
            .create()
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                store.getStoreViewModel().uiState.collect { state ->
                    if (!state.hasLoadedBalance) {
                        val message = if (state.isInitialLoading) R.string.store_loading else R.string.store_balance_unknown
                        dialog.setMessage(getString(message))
                        return@collect
                    }
                    val pets = state.lockedPremiumPets.mapNotNull { pet ->
                        pet.coinPrice?.let { pet.displayName to it }
                    }
                    val summary: String = economySummaryText(requireContext(), state.balance, pets)
                    val video = if (CoinVideo.configured) getString(R.string.video_explain, RewardKind.COINS.amount, DAILY_COIN_VIDEOS) + "\n\n" else ""
                    dialog.setMessage(video + getString(R.string.store_economy_detail, summary))
                }
            }
        }
        return dialog
    }
}
