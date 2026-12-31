package com.pixelpals.app.data.catalog

import com.pixelpals.app.BuildConfig

/** A build can pause one family. Entitlements, restoration and rendering use the full catalogue. */
internal class ExtraSales(private val enabled: Set<Family>) {
    enum class Family { TOUCH, TRAIL, AURA }

    val offersPilotAuras get() = Family.AURA in enabled

    fun offers(item: Cosmetic): Boolean {
        if (item.retired || item.coinPrice == null) return false
        if (!item.pilot) return true
        if (item.productId != "cos_${item.id}" || item.coinPrice <= 0) return false
        val family = when (val effect = item.effect) {
            is CosmeticEffect.TouchEffect -> if (effect.style.id == item.id) Family.TOUCH else return false
            is CosmeticEffect.TrailEffect -> if (effect.style.id == item.id) Family.TRAIL else return false
            is CosmeticEffect.AuraEffect -> {
                val kind = PilotAura.find(item.id) ?: return false
                if (effect.artwork != kind.id || effect.count != kind.motifs ||
                    effect.sizeRatio !in .01f..1f || effect.radiusRatio !in .01f..1f ||
                    !effect.speed.isFinite() || effect.speed <= 0f) return false
                Family.AURA
            }
            else -> return false
        }
        return family in enabled
    }

    fun visible(item: Cosmetic, owned: Set<String>, missingArt: Set<String> = emptySet()) =
        !item.pilot || item.productId in owned || (item.id !in missingArt && offers(item))

    companion object {
        // Release sales require the pilot's commerce, compatibility and artwork sign-off.
        val current = ExtraSales(if (BuildConfig.DEBUG) Family.entries.toSet() else emptySet())
    }
}
