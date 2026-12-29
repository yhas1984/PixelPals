package com.pixelpals.app.feature.store

import com.pixelpals.app.data.catalog.CosmeticEquipment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import androidx.core.view.isVisible
import com.pixelpals.app.feature.home.CompanionStyle
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.pixelpals.app.R
import com.pixelpals.app.data.catalog.Cosmetic
import com.pixelpals.app.core.visuals.PetLook
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage

sealed interface CosmeticCatalogRow {
    val stableId: String

    data class Header(
        override val stableId: String,
        val titleResource: Int,
    ) : CosmeticCatalogRow

    data class Look(
        val look: PetLook,
        val stage: PetStage,
        val action: CosmeticAction,
        val enabled: Boolean,
        val icon: android.graphics.Bitmap?,
        val balance: Int = 0,
        val temporary: Boolean = false,
        val aura: Cosmetic? = null,
    ) : CosmeticCatalogRow {
        override val stableId = look.product
    }

    data class Item(
        val cosmetic: Cosmetic,
        val action: CosmeticAction,
        val isActionEnabled: Boolean,
        val pet: PetType = PetType.CORGI,
        val stage: PetStage = PetStage.ADULT,
        val balance: Int = 0,
        val portrait: android.graphics.Bitmap? = null,
        val pausedByLook: Boolean = false,
        val preview: CosmeticEquipment = CosmeticEquipment().equip(cosmetic),
    ) : CosmeticCatalogRow {
        override val stableId: String = cosmetic.id
    }
}

class CosmeticCatalogAdapter(
    private val onAction: (Cosmetic) -> Unit,
    private val onPreview: (Cosmetic) -> Unit,
    private val onLook: (PetLook, PetStage) -> Unit = { _, _ -> },
) : ListAdapter<CosmeticCatalogRow, RecyclerView.ViewHolder>(DIFF_CALLBACK) {
    companion object {
        private const val VIEW_TYPE_HEADER: Int = 0
        private const val VIEW_TYPE_LOOK = 2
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
        is CosmeticCatalogRow.Look -> VIEW_TYPE_LOOK
        is CosmeticCatalogRow.Header -> VIEW_TYPE_HEADER
        is CosmeticCatalogRow.Item -> VIEW_TYPE_ITEM
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater: LayoutInflater = LayoutInflater.from(parent.context)
        if (viewType == VIEW_TYPE_LOOK) return LookHolder(inflater.inflate(R.layout.item_explorer, parent, false))
        return if (viewType == VIEW_TYPE_HEADER) {
            HeaderViewHolder(inflater.inflate(R.layout.item_store_category_header, parent, false))
        } else {
            CosmeticViewHolder(inflater.inflate(R.layout.item_cosmetic, parent, false))
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val row: CosmeticCatalogRow = getItem(position)) {
            is CosmeticCatalogRow.Look -> (holder as LookHolder).bind(row, onLook)
            is CosmeticCatalogRow.Header -> (holder as HeaderViewHolder).bind(row)
            is CosmeticCatalogRow.Item -> (holder as CosmeticViewHolder).bind(row, onAction, onPreview)
        }
    }

    private class LookHolder(view: View) : RecyclerView.ViewHolder(view) {
        private val summary = view.findViewById<LinearLayout>(R.id.lookSummary)
        private val details = view.findViewById<LinearLayout>(R.id.lookDetails)

        init {
            // A long outfit name can push the price below the first viewport at large text sizes.
            if (view.resources.configuration.fontScale > 1.3f) {
                summary.bringChildToFront(details)
                val cost = view.findViewById<LinearLayout>(R.id.lookCost)
                cost.orientation = LinearLayout.HORIZONTAL
                cost.gravity = android.view.Gravity.CENTER_VERTICAL
                cost.layoutParams.width = ViewGroup.LayoutParams.MATCH_PARENT
                val gap = view.findViewById<TextView>(R.id.lookGap)
                gap.gravity = android.view.Gravity.END
                (gap.layoutParams as LinearLayout.LayoutParams).apply {
                    width = 0
                    weight = 1f
                    topMargin = 0
                    marginStart = (8 * view.resources.displayMetrics.density).toInt()
                }
            }
        }

        fun bind(row: CosmeticCatalogRow.Look, open: (PetLook, PetStage) -> Unit) {
            itemView.findViewById<TextView>(R.id.lookTitle).setText(row.look.title)
            val context = itemView.context
            val buying = row.action == CosmeticAction.BUY
            itemView.findViewById<LookShowcase>(R.id.lookIcon).bind(row)
            CompanionStyle(context, row.look.pet, row.stage).bindStage(itemView.findViewById(R.id.lookStage))
            val stacked = !buying || context.resources.configuration.fontScale > 1.15f
            summary.orientation = if (stacked) LinearLayout.VERTICAL else LinearLayout.HORIZONTAL
            (details.layoutParams as LinearLayout.LayoutParams).apply {
                width = if (stacked) ViewGroup.LayoutParams.MATCH_PARENT else 0
                weight = if (stacked) 0f else 1f
            }
            itemView.findViewById<TextView>(R.id.lookDescription).setText(
                if (row.temporary) R.string.look_temporary else R.string.look_stages)
            itemView.findViewById<TextView>(R.id.lookStatus).apply {
                showCoinIcon(buying)
                text = when (row.action) {
                    CosmeticAction.BUY -> context.coinNumber(row.look.price)
                    CosmeticAction.EQUIP -> context.getString(R.string.explorer_owned)
                    CosmeticAction.EQUIPPED -> context.getString(R.string.store_equipped_button)
                }
                textSize = if (buying) 18f else 14f
                setTextColor(context.getColor(if (buying) R.color.text_primary else R.color.brand_primary))
                contentDescription = if (buying) context.coinQuantity(row.look.price) else null
            }
            val gap = row.look.price - row.balance
            itemView.findViewById<TextView>(R.id.lookGap).apply {
                isVisible = buying && gap > 0
                if (isVisible) text = resources.getQuantityString(R.plurals.store_short_by, gap, gap)
            }
            itemView.findViewById<Button>(R.id.openExplorer).apply {
                setText(if (buying) R.string.look_action_try else R.string.explorer_wardrobe)
                isEnabled = row.enabled
                setOnClickListener { open(row.look, row.stage) }
            }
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
            subtitle.isVisible = row.pausedByLook
            subtitle.setText(R.string.look_pauses_effect)
            val cost = cosmetic.coinPrice
            val missing = ((cost ?: 0) - row.balance).coerceAtLeast(0)
            price.text = when (row.action) {
                CosmeticAction.EQUIPPED -> context.getString(R.string.store_equipped_button)
                CosmeticAction.EQUIP -> context.getString(R.string.store_owned_state)
                CosmeticAction.BUY -> when {
                    cost == null -> context.getString(R.string.store_catalog_unavailable)
                    missing > 0 -> context.resources.getQuantityString(R.plurals.extra_gap, missing, cost, missing)
                    else -> context.coinQuantity(cost)
                }
            }
            price.showCoinIcon(row.action == CosmeticAction.BUY && cost != null)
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
