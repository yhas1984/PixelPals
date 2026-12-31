package com.pixelpals.app.feature.store

import com.pixelpals.app.R
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.visuals.PetLook
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.data.catalog.Cosmetic
import com.pixelpals.app.data.catalog.CosmeticEffect
import com.pixelpals.app.data.catalog.CosmeticEquipment

internal enum class ExtraType(val label: Int) {
    ALL(R.string.extra_types), LOOK(R.string.explorer_looks), NEW(R.string.extra_latest),
    TOUCH(R.string.extra_touches), TRAIL(R.string.extra_trails), AURA(R.string.store_category_auras),
    TINT(R.string.store_category_tints), WISH(R.string.extra_wishes), FLOAT(R.string.extra_legacy);

    companion object {
        fun of(effect: CosmeticEffect): ExtraType = when (effect) {
            is CosmeticEffect.TouchEffect -> TOUCH
            is CosmeticEffect.TrailEffect -> TRAIL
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
    val wishes: List<String> = emptyList(),
    val rotation: Int = 0,
) {
    fun types(state: StoreUiState): List<ExtraType> = ExtraType.entries.filter { option ->
        when (option) {
            ExtraType.WISH -> collection == ExtraCollection.ALL && wishes.isNotEmpty()
            ExtraType.NEW -> collection == ExtraCollection.ALL && state.cosmetics.any { it.pilot && it.productId !in state.ownedCosmeticIds }
            ExtraType.TOUCH, ExtraType.TRAIL -> state.cosmetics.any { ExtraType.of(it.effect) == option }
            ExtraType.LOOK -> PetLook.allFor(state.selectedPet).isNotEmpty()
            ExtraType.FLOAT -> collection == ExtraCollection.OWNED && state.cosmetics.any { it.retired && accepts(it, state) }
            else -> true
        }
    }

    fun rows(state: StoreUiState, stage: PetStage, portrait: android.graphics.Bitmap? = null,
             icons: Map<PetLook, android.graphics.Bitmap?> = emptyMap(),
             visibleLook: PetLook? = state.equippedLook): List<CosmeticCatalogRow> = buildList {
        val wearingLook = visibleLook?.pet == state.selectedPet
        if (!state.isInitialLoading && (type == ExtraType.ALL || type == ExtraType.LOOK)) {
            for (look in PetLook.allFor(state.selectedPet)) {
                val owned = look in state.ownedLooks
                if (collection == ExtraCollection.OWNED && !owned) continue
                if (collection == ExtraCollection.AFFORDABLE && (owned || state.balance < look.price)) continue
                add(CosmeticCatalogRow.Look(look, stage, state.lookAction(look),
                    state.activeOperation == null && !state.isRefreshing, icons[look],
                    balance = state.balance, temporary = look == visibleLook && !owned,
                    aura = state.equipment.visible(wearingLook = true).animated))
            }
        }
        val showNew = (type == ExtraType.ALL || type == ExtraType.NEW) && collection == ExtraCollection.ALL
        val candidates = if (showNew) state.cosmetics.filter { it.pilot && it.productId !in state.ownedCosmeticIds } else emptyList()
        val featured = if (candidates.isEmpty()) emptyList() else {
            val ordered = candidates.indices.map { candidates[(it + rotation) % candidates.size] }
            if (type == ExtraType.ALL) ordered.take(3) else ordered
        }
        if (type == ExtraType.ALL && collection == ExtraCollection.OWNED &&
            (state.equipment != CosmeticEquipment() || state.equippedLook != null)) {
            add(CosmeticCatalogRow.Header("reset", R.string.extra_reset))
        }
        val groups = if (type == ExtraType.WISH) {
            mapOf(ExtraType.WISH to wishes.mapNotNull { id -> state.cosmetics.find { it.id == id } })
        } else state.cosmetics.groupBy {
            if (it in featured) ExtraType.NEW else ExtraType.of(it.effect)
        }
        for (category in ExtraType.entries) {
            if (type != ExtraType.ALL && category != type) continue
            val items = if (category == ExtraType.NEW) featured else groups[category].orEmpty().filter { accepts(it, state) }
            if (items.isEmpty()) continue
            add(if (category == ExtraType.NEW && type == ExtraType.ALL)
                CosmeticCatalogRow.Header("header_NEW", category.label, state.selectedPet, candidates.size)
            else CosmeticCatalogRow.Header("header_${category.name}", category.label))
            for (extra in items) {
                val action = StoreCatalogPolicy.cosmeticAction(extra.productId in state.ownedCosmeticIds,
                    extra.id in state.equipment)
                val available = action != CosmeticAction.BUY || extra.coinPrice != null
                val showOutfit = wearingLook && !extra.retired && extra.effect !is CosmeticEffect.TintEffect
                add(CosmeticCatalogRow.Item(extra, action, state.activeOperation == null && available,
                    state.selectedPet, stage, state.balance, if (showOutfit) icons[visibleLook] else portrait,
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
