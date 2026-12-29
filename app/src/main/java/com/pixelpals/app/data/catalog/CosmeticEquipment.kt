package com.pixelpals.app.data.catalog

/** Durable selection for a species. An older floating item uses the single animated slot. */
data class CosmeticEquipment(
    val tint: Cosmetic? = null,
    val animated: Cosmetic? = null,
) {
    init {
        require(tint == null || tint.effect is CosmeticEffect.TintEffect)
        require(animated == null || animated.effect !is CosmeticEffect.TintEffect)
    }

    operator fun contains(id: String): Boolean = tint?.id == id || animated?.id == id

    fun selectedFor(item: Cosmetic): Cosmetic? =
        if (item.effect is CosmeticEffect.TintEffect) tint else animated

    fun equip(item: Cosmetic): CosmeticEquipment =
        if (item.effect is CosmeticEffect.TintEffect) copy(tint = item) else copy(animated = item)

    fun remove(id: String): CosmeticEquipment = when (id) {
        tint?.id -> copy(tint = null)
        animated?.id -> copy(animated = null)
        else -> this
    }

    /** Never persist this projection. A look only pauses effects that would alter its art. */
    fun visible(wearingLook: Boolean): CosmeticEquipment =
        if (!wearingLook) this else CosmeticEquipment(animated = animated?.takeIf { it.effect is CosmeticEffect.AuraEffect })
}
