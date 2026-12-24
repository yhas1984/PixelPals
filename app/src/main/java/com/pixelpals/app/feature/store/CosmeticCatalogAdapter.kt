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
import com.pixelpals.app.data.catalog.Cosmetic
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage

sealed interface CosmeticCatalogRow {
    val stableId: String

    data class Header(
        override val stableId: String,
        val titleResource: Int,
    ) : CosmeticCatalogRow

    data class Item(
        val cosmetic: Cosmetic,
        val action: CosmeticAction,
        val isActionEnabled: Boolean,
        val pet: PetType = PetType.CORGI,
        val stage: PetStage = PetStage.ADULT,
        val balance: Int = 0,
        val portrait: android.graphics.Bitmap? = null,
    ) : CosmeticCatalogRow {
        override val stableId: String = cosmetic.id
    }
}

class CosmeticCatalogAdapter(
    private val onAction: (Cosmetic) -> Unit,
    private val onPreview: (Cosmetic) -> Unit,
) : ListAdapter<CosmeticCatalogRow, RecyclerView.ViewHolder>(DIFF_CALLBACK) {
    companion object {
        private const val VIEW_TYPE_HEADER: Int = 0
        private const val VIEW_TYPE_ITEM: Int = 1
        private val DIFF_CALLBACK = object : DiffUtil.ItemCallback<CosmeticCatalogRow>() {
            override fun areItemsTheSame(
                oldItem: CosmeticCatalogRow,
                newItem: CosmeticCatalogRow,
            ): Boolean = oldItem.stableId == newItem.stableId

            override fun areContentsTheSame(
                oldItem: CosmeticCatalogRow,
                newItem: CosmeticCatalogRow,
            ): Boolean = oldItem == newItem
        }
    }

    init {
        setHasStableIds(true)
    }

    override fun getItemId(position: Int): Long = getItem(position).stableId.hashCode().toLong()

    override fun getItemViewType(position: Int): Int = when (getItem(position)) {
        is CosmeticCatalogRow.Header -> VIEW_TYPE_HEADER
        is CosmeticCatalogRow.Item -> VIEW_TYPE_ITEM
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater: LayoutInflater = LayoutInflater.from(parent.context)
        return if (viewType == VIEW_TYPE_HEADER) {
            HeaderViewHolder(inflater.inflate(R.layout.item_store_category_header, parent, false))
        } else {
            CosmeticViewHolder(inflater.inflate(R.layout.item_cosmetic, parent, false))
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val row: CosmeticCatalogRow = getItem(position)) {
            is CosmeticCatalogRow.Header -> (holder as HeaderViewHolder).bind(row)
            is CosmeticCatalogRow.Item -> (holder as CosmeticViewHolder).bind(row, onAction, onPreview)
        }
    }

    class HeaderViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val title: TextView = itemView.findViewById(R.id.storeCategoryTitle)

        fun bind(row: CosmeticCatalogRow.Header) {
            title.setText(row.titleResource)
        }
    }

    class CosmeticViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val portrait: ExtraPortrait = itemView.findViewById(R.id.extraPortrait)
        private val title: TextView = itemView.findViewById(R.id.txtCosmeticTitle)
        private val subtitle: TextView = itemView.findViewById(R.id.txtCosmeticSubtitle)
        private val price: TextView = itemView.findViewById(R.id.txtCosmeticPrice)
        private val preview: Button = itemView.findViewById(R.id.btnCosmeticPreview)
        private val action: Button = itemView.findViewById(R.id.btnCosmeticAction)

        fun bind(row: CosmeticCatalogRow.Item, onAction: (Cosmetic) -> Unit, onPreview: (Cosmetic) -> Unit) {
            val context = itemView.context
            val cosmetic: Cosmetic = row.cosmetic
            portrait.bind(row)
            preview.contentDescription = context.getString(R.string.store_preview_cosmetic_named, cosmetic.displayName)
            preview.setOnClickListener { onPreview(cosmetic) }
            title.text = cosmetic.displayName
            subtitle.text = cosmetic.description
            val cost = cosmetic.coinPrice
            val missing = ((cost ?: 0) - row.balance).coerceAtLeast(0)
            price.text = when (row.action) {
                CosmeticAction.EQUIPPED -> context.getString(R.string.store_equipped_button)
                CosmeticAction.EQUIP -> context.getString(R.string.store_owned_state)
                CosmeticAction.BUY -> when {
                    cost == null -> context.getString(R.string.store_catalog_unavailable)
                    missing > 0 -> context.resources.getQuantityString(R.plurals.extra_gap, missing, cost, missing)
                    else -> context.getString(R.string.cosmetic_price_format, cost)
                }
            }
            price.setTextColor(context.getColor(if (row.action == CosmeticAction.BUY) R.color.price_text else R.color.brand_primary))
            action.setText(when (row.action) {
                CosmeticAction.BUY -> if (missing > 0) R.string.extra_get_coins else R.string.store_buy_button
                CosmeticAction.EQUIP -> R.string.store_equip_button
                CosmeticAction.EQUIPPED -> R.string.store_unequip_button
            })
            action.contentDescription = context.getString(R.string.extra_action, action.text, cosmetic.displayName, price.text)
            action.isEnabled = row.isActionEnabled
            action.alpha = if (action.isEnabled) 1f else 0.55f
            action.setOnClickListener { onAction(cosmetic) }
        }
    }
}
