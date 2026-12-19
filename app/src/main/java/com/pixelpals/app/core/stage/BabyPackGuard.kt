package com.pixelpals.app.core.stage

import android.content.res.AssetManager
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.visuals.PetStageVisuals

/** Complete-pack guard: never start or show a baby stage without every required asset. */
object BabyPackGuard {
    private fun assetPack(pet: PetType, motionFile: String): List<String> {
        val folder: String = PetStageVisuals.assetFolder(pet, PetStage.BABY)
        val id: String = pet.name.lowercase()
        return listOf(
            "$folder/care_v1.json",
            "$folder/care_v1.png",
            "$folder/$motionFile.json",
            "$folder/$motionFile.png",
            "evolution/${id}_baby.png",
            "evolution/${id}_adult.png",
        )
    }

    fun requiredAssets(pet: PetType): List<String>? = when (pet) {
        PetType.CORGI -> assetPack(pet, "corgi_motion_v2")
        PetType.BLOOP -> {
            val folder: String = PetStageVisuals.assetFolder(pet, PetStage.BABY)
            listOf(
                "$folder/care_v1.json",
                "$folder/care_v1.png",
                "evolution/bloop_baby.png",
                "evolution/bloop_adult.png",
            )
        }
        PetType.ANGEL -> assetPack(pet, "angel_sheet_v4")
        PetType.PATITO -> assetPack(pet, "patito_motion_v2")
        PetType.DIABLILLO -> {
            val folder: String = PetStageVisuals.assetFolder(pet, PetStage.BABY)
            listOf(
                "$folder/care_v1.json",
                "$folder/care_v1.png",
                "$folder/diablillo_frames.json",
                "$folder/diablillo_frames.png",
                "evolution/diablillo_baby.png",
                "evolution/diablillo_adult.png",
            )
        }
        PetType.GINGER -> assetPack(pet, "ginger_motion_v2")
        PetType.LUMI -> assetPack(pet, "lumi_motion_v2")
        PetType.MENTA -> assetPack(pet, "menta_sheet_v1")
        PetType.MOKI -> assetPack(pet, "moki_sheet_v1")
        PetType.TARO -> assetPack(pet, "taro_motion_v2")
        PetType.TELA -> assetPack(pet, "tela_motion_v2")
        PetType.YUKI -> assetPack(pet, "yuki_sheet_v1")
        else -> null
    }

    fun isComplete(assets: AssetManager, pet: PetType): Boolean {
        val required: List<String> = requiredAssets(pet) ?: return false
        return required.all { path ->
            runCatching { assets.open(path).use { true } }.getOrDefault(false)
        }
    }
}
