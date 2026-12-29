package com.pixelpals.app.feature.store

import android.app.Dialog
import android.os.Bundle
import androidx.core.os.bundleOf
import androidx.fragment.app.DialogFragment
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.pixelpals.app.BuildConfig
import com.pixelpals.app.R
import com.pixelpals.app.data.catalog.CoinProduct

internal fun StoreUiState.priceFor(id: String): String? {
    if (!hasLoadedBalance || isInitialLoading || isRefreshing || savingReward || activeOperation != null || id in pendingPackIds) return null
    return (coinCatalogState as? CoinCatalogState.Available)?.prices?.get(id)?.takeIf(String::isNotBlank)
}

/** A restored dialog is just a quote. Only a fresh positive tap can open Play. */
class PackConfirmation : DialogFragment() {
    private val coins get() = requireParentFragment() as CoinsTabFragment

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val args = requireArguments()
        val id = args.getString("product")
        val pack = CoinProduct.CATALOG.firstOrNull { it.productId == id }
            ?: return MaterialAlertDialogBuilder(requireContext(), R.style.PixelPalsStoreDialog)
                .setMessage(R.string.store_product_unavailable).setNegativeButton(android.R.string.cancel, null).create()
        val price = args.getString("price").orEmpty()
        val balance = args.getInt("balance")
        val context = requireContext()
        val total = balance.toLong() + pack.coinAmount
        val message = buildList {
            add(getString(if (BuildConfig.DEBUG) R.string.checkout_debug else R.string.checkout_cost, price))
            if (total <= Int.MAX_VALUE) add(getString(R.string.checkout_balance,
                context.coinQuantity(balance), context.coinQuantity(total.toInt())))
            if (args.getBoolean("goal")) add(getString(R.string.checkout_target))
            add(getString(R.string.coins_consumable_notice))
        }
        return MaterialAlertDialogBuilder(context, R.style.PixelPalsStoreDialog)
            .setIcon(R.drawable.ic_store_coin)
            .setTitle(getString(R.string.checkout_pack, getString(pack.displayNameResId), context.coinQuantity(pack.coinAmount)))
            .setMessage(message.joinToString("\n\n"))
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(if (BuildConfig.DEBUG) R.string.checkout_simulate else R.string.checkout_continue) { _, _ ->
                if (isResumed) coins.confirmPack(pack, price, balance)
            }.create()
    }

    companion object {
        const val TAG = "reviewPack"

        fun create(pack: CoinProduct, price: String, balance: Int, hasGoal: Boolean) = PackConfirmation().apply {
            arguments = bundleOf("product" to pack.productId, "price" to price, "balance" to balance, "goal" to hasGoal)
        }
    }
}
