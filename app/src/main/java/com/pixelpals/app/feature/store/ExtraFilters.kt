package com.pixelpals.app.feature.store

import com.pixelpals.app.R
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.visuals.PetLook
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.data.catalog.Cosmetic
import com.pixelpals.app.data.catalog.CosmeticEffect

internal enum class ExtraType(val label: Int) {
    ALL(R.string.extra_types), LOOK(R.string.explorer_looks), AURA(R.string.store_category_auras),
    TINT(R.string.store_category_tints), FLOAT(R.string.extra_legacy);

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
    fun types(state: StoreUiState): List<ExtraType> = ExtraType.entries.filter { option ->
        when (option) {
            ExtraType.LOOK -> PetLook.forPet(state.selectedPet) != null
            ExtraType.FLOAT -> collection == ExtraCollection.OWNED && state.cosmetics.any { it.retired && accepts(it, state) }
            else -> true
        }
    }

    fun rows(state: StoreUiState, stage: PetStage, portrait: android.graphics.Bitmap? = null,
             lookIcon: android.graphics.Bitmap? = null, wearingLook: Boolean = state.lookEquipped): List<CosmeticCatalogRow> = buildList {
        val look = PetLook.forPet(state.selectedPet)
        if (!state.isInitialLoading && look != null &&
            (type == ExtraType.ALL || type == ExtraType.LOOK) && when (collection) {
                ExtraCollection.ALL -> true
                ExtraCollection.OWNED -> state.lookOwned
                ExtraCollection.AFFORDABLE -> !state.lookOwned && state.balance >= look.price
            }) {
            add(CosmeticCatalogRow.Look(look, stage, state.lookAction, state.activeOperation == null && !state.isRefreshing, lookIcon,
                balance = state.balance, temporary = wearingLook && !state.lookOwned,
                aura = state.equipment.visible(wearingLook = true).animated))
        }
        val groups = state.cosmetics.groupBy { ExtraType.of(it.effect) }
        for (category in ExtraType.entries) {
            if (type != ExtraType.ALL && category != type) continue
            val items = groups[category].orEmpty().filter { accepts(it, state) }
            if (items.isEmpty()) continue
            add(CosmeticCatalogRow.Header("header_${category.name}", category.label))
            for (extra in items) {
                val action = StoreCatalogPolicy.cosmeticAction(extra.productId in state.ownedCosmeticIds,
                    extra.id in state.equipment)
                val available = action != CosmeticAction.BUY || extra.coinPrice != null
                val showOutfit = wearingLook && category == ExtraType.AURA
                add(CosmeticCatalogRow.Item(extra, action, state.activeOperation == null && available,
                    state.selectedPet, stage, state.balance, if (showOutfit) lookIcon else portrait,
                    pausedByLook = wearingLook && !showOutfit,
                    preview = state.equipment.equip(extra).visible(showOutfit)))
            }
        }
    }

    private fun accepts(item: Cosmetic, state: StoreUiState): Boolean {
        val owned = item.productId in state.ownedCosmeticIds || item.id in state.equipment
        if (item.retired) return collection == ExtraCollection.OWNED && owned
        return when (collection) {
            ExtraCollection.ALL -> true
            ExtraCollection.OWNED -> owned
            ExtraCollection.AFFORDABLE -> !owned && item.coinPrice?.let { it <= state.balance } == true
        }
    }
}
