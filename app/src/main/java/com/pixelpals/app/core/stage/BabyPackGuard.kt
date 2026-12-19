package com.pixelpals.app.core.stage

import android.content.res.AssetManager
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.visuals.PetStageVisuals

/** Complete-pack guard: never start or show a baby stage without every required asset. */
object BabyPackGuard {
    fun requiredAssets(pet: PetType): List<String>? = when (pet) {
        PetType.CORGI -> {
            val folder: String = PetStageVisuals.assetFolder(pet, PetStage.BABY)
            listOf(
                "$folder/care_v1.json",
                "$folder/care_v1.png",
                "$folder/corgi_motion_v2.json",
                "$folder/corgi_motion_v2.png",
            )
        }
        PetType.BLOOP -> {
            val folder: String = PetStageVisuals.assetFolder(pet, PetStage.BABY)
            listOf(
                "$folder/care_v1.json",
                "$folder/care_v1.png",
                "evolution/bloop_baby.png",
                "evolution/bloop_adult.png",
            )
        }
        else -> null
    }

    fun isComplete(assets: AssetManager, pet: PetType): Boolean {
        val required: List<String> = requiredAssets(pet) ?: return false
        return required.all { path ->
            runCatching { assets.open(path).use { true } }.getOrDefault(false)
        }
    }
}
