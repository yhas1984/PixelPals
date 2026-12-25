package com.pixelpals.app.core.visuals

import android.content.Context
import android.content.res.AssetManager
import android.graphics.Bitmap
import com.pixelpals.app.R
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage

/** A purchase covers both ages. A preview never changes the active selection. */
enum class PetLook(
    val pet: PetType,
    val product: String,
    val price: Int,
    val title: Int,
    val description: Int,
    val style: Int,
    val coverage: Int,
) {
    EXPLORER(PetType.CORGI, CorgiExplorer.PRODUCT, CorgiExplorer.PRICE,
        R.string.explorer_title, R.string.explorer_description, R.string.explorer_look, R.string.explorer_both),
    COQUETTE(PetType.GINGER, "look_ginger_coquette", 200,
        R.string.coquette_title, R.string.coquette_description, R.string.coquette_look, R.string.coquette_both),
    ASTRAL(PetType.LUMI, "look_lumi_guardian_astral", 250,
        R.string.astral_title, R.string.astral_description, R.string.astral_look, R.string.astral_both),
    NINJA(PetType.MOKI, "look_moki_ninja_bambu", 250,
        R.string.ninja_title, R.string.ninja_description, R.string.ninja_look, R.string.ninja_both),
    GARDENER(PetType.TARO, "look_taro_jardinero", 250,
        R.string.gardener_title, R.string.gardener_description, R.string.gardener_look, R.string.gardener_both);

    val selection get() = when (this) {
        EXPLORER -> CorgiExplorer.selection
        COQUETTE -> GingerCoquette.selection
        ASTRAL -> LumiAstral.selection
        NINJA -> MokiNinja.selection
        GARDENER -> TaroGardener.selection
    }

    fun equipped(): Boolean = when (this) {
        EXPLORER -> CorgiExplorer.equipped(pet)
        COQUETTE -> GingerCoquette.equipped(pet)
        ASTRAL -> LumiAstral.equipped(pet)
        NINJA -> MokiNinja.equipped(pet)
        GARDENER -> TaroGardener.equipped(pet)
    }

    internal fun prepare(assets: AssetManager, stage: PetStage): Boolean = when (this) {
        EXPLORER -> CorgiExplorer.prepare(assets, stage)
        COQUETTE -> GingerCoquette.prepare(assets)
        ASTRAL -> LumiAstral.prepare(assets)
        NINJA -> MokiNinja.prepare(assets)
        GARDENER -> TaroGardener.prepare(assets)
    }

    internal fun saveSelection(context: Context, enabled: Boolean) = when (this) {
        EXPLORER -> CorgiExplorer.saveSelection(context, enabled)
        COQUETTE -> GingerCoquette.saveSelection(context, enabled)
        ASTRAL -> LumiAstral.saveSelection(context, enabled)
        NINJA -> MokiNinja.saveSelection(context, enabled)
        GARDENER -> TaroGardener.saveSelection(context, enabled)
    }

    internal fun portrait(assets: AssetManager, stage: PetStage): Bitmap? = when (this) {
        EXPLORER -> CorgiExplorer.portrait(assets, stage)
        COQUETTE -> GingerCoquette.portrait(assets, stage)
        ASTRAL -> LumiAstral.portrait(assets, stage)
        NINJA -> MokiNinja.portrait(assets, stage)
        GARDENER -> TaroGardener.portrait(assets, stage)
    }

    internal fun retry() = when (this) {
        EXPLORER -> CorgiExplorer.retry()
        COQUETTE -> GingerCoquette.retry()
        ASTRAL -> LumiAstral.retry()
        NINJA -> MokiNinja.retry()
        GARDENER -> TaroGardener.retry()
    }

    companion object {
        fun forPet(pet: PetType?): PetLook? = entries.firstOrNull { it.pet == pet }
    }
}
