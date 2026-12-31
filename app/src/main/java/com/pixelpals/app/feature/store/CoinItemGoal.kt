package com.pixelpals.app.feature.store

import android.content.Context
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.feature.home.DecorationCatalog
import com.pixelpals.app.feature.home.RoomThemes
import com.pixelpals.app.feature.home.DecorationPresentation
import com.pixelpals.app.navigation.StoreSection

internal data class CoinItemGoal(val id: String, val origin: StoreSection, val pet: PetType) {
    fun resolve(context: Context, state: StoreUiState): Pair<String, Int>? {
        if (pet != state.selectedPet) return null
        return when (origin) {
            StoreSection.COSMETICS -> state.cosmetics.find {
                it.id == id && !it.retired && it.productId !in state.ownedCosmeticIds
            }?.let { item -> item.coinPrice?.let { item.displayName to it } }
            StoreSection.DECORATIONS -> DecorationCatalog.find(id)?.takeIf {
                it.price > 0 && it.expedition == null && id !in state.ownedDecorations
            }?.let {
                DecorationPresentation.title(context, it, pet) to it.price
            } ?: RoomThemes.find(id)?.takeUnless { id in state.themes.owned }?.let {
                context.getString(it.title) to it.price
            }
            StoreSection.COINS -> null
        }
    }
}

internal fun CoinCatalogState.needsRetry(): Boolean = when (this) {
    is CoinCatalogState.Unavailable -> true
    is CoinCatalogState.Available -> com.pixelpals.app.data.catalog.CoinProduct.CATALOG.any {
        prices[it.productId].isNullOrBlank()
    }
    else -> false
}
