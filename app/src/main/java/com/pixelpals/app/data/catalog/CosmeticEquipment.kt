package com.pixelpals.app.data.catalog

/** Each species has its own choices. Prior floating props share the aura slot. */
data class CosmeticEquipment(
    val tint: Cosmetic? = null,
    val animated: Cosmetic? = null,
    val touch: Cosmetic? = null,
    val trail: Cosmetic? = null,
) {
    init {
        require(tint == null || tint.effect is CosmeticEffect.TintEffect)
        require(animated == null || animated.effect is CosmeticEffect.AuraEffect ||
            animated.effect is CosmeticEffect.FloatEffect)
        require(touch == null || touch.effect is CosmeticEffect.TouchEffect)
        require(trail == null || trail.effect is CosmeticEffect.TrailEffect)
    }

    operator fun contains(id: String): Boolean =
        tint?.id == id || animated?.id == id || touch?.id == id || trail?.id == id

    fun selectedFor(item: Cosmetic): Cosmetic? = when (item.effect) {
        is CosmeticEffect.TintEffect -> tint
        is CosmeticEffect.AuraEffect, is CosmeticEffect.FloatEffect -> animated
        is CosmeticEffect.TouchEffect -> touch
        is CosmeticEffect.TrailEffect -> trail
    }

    fun equip(item: Cosmetic): CosmeticEquipment = when (item.effect) {
        is CosmeticEffect.TintEffect -> copy(tint = item)
        is CosmeticEffect.AuraEffect, is CosmeticEffect.FloatEffect -> copy(animated = item)
        is CosmeticEffect.TouchEffect -> copy(touch = item)
        is CosmeticEffect.TrailEffect -> copy(trail = item)
    }

    fun remove(id: String): CosmeticEquipment = when (id) {
        tint?.id -> copy(tint = null)
        animated?.id -> copy(animated = null)
        touch?.id -> copy(touch = null)
        trail?.id -> copy(trail = null)
        else -> this
    }

    /** This projection must never replace the saved selection. */
    fun visible(wearingLook: Boolean): CosmeticEquipment =
        if (!wearingLook) this else copy(tint = null, animated = animated?.takeUnless { it.retired })
}
