package com.pixelpals.app.feature.store

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.pixelpals.app.R
import com.pixelpals.app.data.catalog.CoinProduct

data class CoinPackRow(
    val product: CoinProduct,
    val formattedPrice: String?,
    val isEnabled: Boolean,
    val isActive: Boolean,
    val pending: Boolean = false,
    val confirmed: Boolean = false,
)

class CoinPackAdapter(
    private val onPurchase: (CoinProduct) -> Unit,
) : ListAdapter<CoinPackRow, CoinPackAdapter.CoinPackViewHolder>(DIFF_CALLBACK) {
    companion object {
        private val DIFF_CALLBACK = object : DiffUtil.ItemCallback<CoinPackRow>() {
            override fun areItemsTheSame(oldItem: CoinPackRow, newItem: CoinPackRow): Boolean =
                oldItem.product.productId == newItem.product.productId

            override fun areContentsTheSame(oldItem: CoinPackRow, newItem: CoinPackRow): Boolean =
                oldItem == newItem
        }
    }

    init {
        setHasStableIds(true)
    }

    override fun getItemId(position: Int): Long =
        getItem(position).product.productId.hashCode().toLong()

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): CoinPackViewHolder {
        val view: View = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_coin_pack, parent, false)
        return CoinPackViewHolder(view)
    }

    override fun onBindViewHolder(holder: CoinPackViewHolder, position: Int) {
        holder.bind(getItem(position), onPurchase)
    }

    class CoinPackViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val title: TextView = itemView.findViewById(R.id.txtCoinPackTitle)
        private val amount: TextView = itemView.findViewById(R.id.txtCoinPackAmount)
        private val bonus: TextView = itemView.findViewById(R.id.txtCoinPackBonus)
        private val purchase: Button = itemView.findViewById(R.id.btnCoinPackBuy)
        private val status: TextView = itemView.findViewById(R.id.txtPackStatus)

        fun bind(row: CoinPackRow, onPurchase: (CoinProduct) -> Unit) {
            val context = itemView.context
            title.setText(row.product.displayNameResId)
            amount.text = context.coinNumber(row.product.coinAmount)
            amount.contentDescription = context.coinQuantity(row.product.coinAmount)
            bonus.visibility = if (row.product.bonusCoins > 0) View.VISIBLE else View.GONE
            if (row.product.bonusCoins > 0) {
                val base: Int = row.product.coinAmount - row.product.bonusCoins
                bonus.text = context.getString(
                    R.string.store_pack_bonus, context.coinNumber(base),
                    context.coinNumber(row.product.bonusCoins), row.product.bonusCoins * 100 / base,
                )
            }
            purchase.text = when {
                row.isActive -> context.getString(R.string.store_purchase_processing)
                row.pending -> context.getString(R.string.checkout_check)
                row.formattedPrice.isNullOrBlank() -> context.getString(R.string.store_product_unavailable)
                else -> context.getString(R.string.store_buy_with_real_money, row.formattedPrice)
            }
            purchase.contentDescription = context.getString(
                R.string.store_pack_action, purchase.text, amount.contentDescription,
            )
            status.visibility = if (row.pending || row.confirmed) View.VISIBLE else View.GONE
            status.setText(if (row.pending) R.string.checkout_pending else R.string.checkout_received)
            purchase.isEnabled = row.isEnabled && !row.isActive && (row.pending || !row.formattedPrice.isNullOrBlank())
            purchase.alpha = if (purchase.isEnabled) 1f else 0.6f
            purchase.setOnClickListener { onPurchase(row.product) }
        }
    }
}
