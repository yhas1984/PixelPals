package com.pixelpals.app.data.catalog

import com.pixelpals.app.core.stage.PetStage

/**
 * Chooses the artwork stage shown in selection surfaces.
 *
 * A pet with a recorded stage always reflects that stage (BABY until it evolves,
 * ADULT afterwards). Pets that have never been adopted and have no record yet are
 * previewed as BABY because a fresh adoption starts there; legacy adopted pets
 * without a record keep the ADULT default. Incomplete packs and a disabled growth
 * feature always fall back to ADULT.
 */
object PetCatalogPreviewPolicy {
    fun stageFor(
        currentStage: PetStage,
        hasRecord: Boolean,
        isAdopted: Boolean,
        growthEnabled: Boolean,
        packComplete: Boolean,
    ): PetStage {
        if (hasRecord) return currentStage
        if (!growthEnabled || !packComplete || isAdopted) return PetStage.ADULT
        return PetStage.BABY
    }
}
