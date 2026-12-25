package com.pixelpals.app.core.visuals

import android.content.res.AssetManager
import android.graphics.Bitmap
import com.pixelpals.app.R
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage

internal interface LookWardrobe {
    fun equipped(): Boolean
    fun selected(pet: PetType?): Boolean
    fun use(assets: AssetManager, pet: PetType?, requested: Boolean = selected(pet)): Boolean
    fun saveSelection(enabled: Boolean)
    fun retry()
    fun portrait(assets: AssetManager, stage: PetStage): Bitmap
}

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
        R.string.sailor_title, R.string.sailor_description, R.string.sailor_look, R.string.sailor_both),
    ILLUSIONIST(PetType.BLOOP, "look_bloop_ilusionista", 250,
        R.string.illusionist_title, R.string.illusionist_description, R.string.illusionist_look, R.string.illusionist_both);

    private val wardrobe: LookWardrobe get() = when (this) {
        SAILOR -> PatitoSailor
        ILLUSIONIST -> BloopIllusionist
    }

    fun equipped(): Boolean = wardrobe.equipped()
    internal fun prepare(assets: AssetManager): Boolean = wardrobe.use(assets, pet, requested = true)
    internal fun saveSelection(enabled: Boolean): Unit = wardrobe.saveSelection(enabled)
    internal fun retry(): Unit = wardrobe.retry()
    internal fun portrait(assets: AssetManager, stage: PetStage): Bitmap? =
        runCatching { if (prepare(assets)) wardrobe.portrait(assets, stage) else null }.getOrNull()

    companion object {
        fun forPet(pet: PetType?): PetLook? = entries.firstOrNull { it.pet == pet }
    }
}
