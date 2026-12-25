package com.pixelpals.app.core.visuals

import android.content.res.AssetManager
import android.graphics.Bitmap
import com.pixelpals.app.R
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage

/** Products are independent from the cosmetic slot and cover both growth stages. */
enum class PetLook(
    val pet: PetType,
    val product: String,
    val price: Int,
    val title: Int,
    val description: Int,
    val style: Int,
    val coverage: Int,
) {
    SAILOR(PetType.PATITO, "look_patito_marinero", 250,
        R.string.sailor_title, R.string.sailor_description, R.string.sailor_look, R.string.sailor_both);

    fun equipped(): Boolean = PatitoSailor.equipped()
    internal fun prepare(assets: AssetManager): Boolean = PatitoSailor.use(assets, pet, requested = true)
    internal fun saveSelection(enabled: Boolean): Unit = PatitoSailor.saveSelection(enabled)
    internal fun retry(): Unit = PatitoSailor.retry()
    internal fun portrait(assets: AssetManager, stage: PetStage): Bitmap? =
        runCatching { if (prepare(assets)) PatitoSailor.portrait(assets, stage) else null }.getOrNull()

    companion object {
        fun forPet(pet: PetType?): PetLook? = entries.firstOrNull { it.pet == pet }
    }
}
