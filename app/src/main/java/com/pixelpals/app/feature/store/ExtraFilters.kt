package com.pixelpals.app.feature.store

import com.pixelpals.app.R
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.data.catalog.Cosmetic
import com.pixelpals.app.data.catalog.CosmeticEffect

internal enum class ExtraType(val label: Int) {
    ALL(R.string.extra_types), TINT(R.string.store_category_tints),
    AURA(R.string.store_category_auras), FLOAT(R.string.store_category_floats);

    companion object {
        fun of(effect: CosmeticEffect): ExtraType = when (effect) {
            is CosmeticEffect.TintEffect -> TINT
            is CosmeticEffect.AuraEffect -> AURA
            is CosmeticEffect.FloatEffect -> FLOAT
        }
    }
}

internal enum class ExtraCollection(val label: Int) {
    ALL(R.string.extra_all), OWNED(R.string.extra_owned), AFFORDABLE(R.string.extra_affordable)
}

internal data class ExtraFilters(
    val type: ExtraType = ExtraType.ALL,
    val collection: ExtraCollection = ExtraCollection.ALL,
) {
    fun rows(state: StoreUiState, stage: PetStage, portrait: android.graphics.Bitmap? = null): List<CosmeticCatalogRow> = buildList {
        val groups = state.cosmetics.groupBy { ExtraType.of(it.effect) }
        for (category in ExtraType.entries) {
            if (type != ExtraType.ALL && category != type) continue
            val items = groups[category].orEmpty().filter { accepts(it, state) }
            if (items.isEmpty()) continue
            add(CosmeticCatalogRow.Header("header_${category.name}", category.label))
            for (extra in items) {
                val action = StoreCatalogPolicy.cosmeticAction(extra.productId in state.ownedCosmeticIds,
                    extra.id == state.equippedCosmeticId)
                val available = action != CosmeticAction.BUY || extra.coinPrice != null
                add(CosmeticCatalogRow.Item(extra, action, state.activeOperation == null && available,
                    state.selectedPet, stage, state.balance, portrait))
            }
        }
    }

    private fun accepts(item: Cosmetic, state: StoreUiState): Boolean {
        val owned = item.productId in state.ownedCosmeticIds || state.equippedCosmeticId == item.id
        return when (collection) {
            ExtraCollection.ALL -> true
            ExtraCollection.OWNED -> owned
            ExtraCollection.AFFORDABLE -> !owned && item.coinPrice?.let { it <= state.balance } == true
        }
    }
}
