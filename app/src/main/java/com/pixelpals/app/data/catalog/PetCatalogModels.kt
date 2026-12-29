package com.pixelpals.app.data.catalog

import androidx.annotation.DrawableRes
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage

enum class CatalogItemState {
    LOCKED,
    OWNED,
    SELECTED
}

/** A single ownership read for pets, cosmetics and the selected pet's outfit. */
data class StoreCatalogSnapshot(
    val pets: List<PetCatalogItem>,
    val ownedProductIds: Set<String>,
)

data class PetCatalogItem(
    val id: String,
    val displayName: String,
    val description: String,
    @param:DrawableRes val previewResId: Int,
    val petType: PetType?,
    val productId: String?,
    val isPremium: Boolean,
    val state: CatalogItemState,
    val badge: String? = null,
    val coinPrice: Int? = null,
    val previewStage: PetStage = PetStage.ADULT
)
