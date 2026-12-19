package com.pixelpals.app.core.visuals

import com.pixelpals.app.R
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage

/**
 * Asset layout contract for visible pet stages.
 *
 * Adult artwork keeps the existing flat layout: `pets/<pet>/...`.
 * Baby artwork lives under `pets/<pet>/baby/...` using the same filenames and JSON
 * clip names. Any pet-scoped path is rewritten to the baby folder when needed,
 * and paths that already contain the stage folder are left untouched.
 *
 * Gameplay never calls this object; only renderers and visual loaders do.
 */
object PetStageVisuals {
    fun assetFolder(pet: PetType, stage: PetStage): String {
        val base: String = "pets/" + pet.name.lowercase()
        return if (stage == PetStage.ADULT) base else base + "/" + stage.id
    }

    fun careSpecPath(pet: PetType, stage: PetStage): String = assetFolder(pet, stage) + "/care_v1.json"

    fun stageAssetPath(pet: PetType, stage: PetStage, adultPath: String): String {
        val base: String = "pets/" + pet.name.lowercase()
        val folder: String = assetFolder(pet, stage)
        if (folder == base || !adultPath.startsWith(base + "/")) return adultPath
        if (adultPath.startsWith(folder + "/")) return adultPath
        return folder + "/" + adultPath.removePrefix(base + "/")
    }

    fun iconRes(pet: PetType, stage: PetStage): Int {
        if (stage == PetStage.ADULT) return pet.spriteResId
        return babyIconRes[pet] ?: pet.spriteResId
    }

    /** Baby icons are registered here when their stage pack is produced (part 2 onwards). */
    private val babyIconRes: Map<PetType, Int> = mapOf(
        PetType.CORGI to R.drawable.pet_corgi_baby,
        PetType.BLOOP to R.drawable.pet_bloop_baby,
    )
}
