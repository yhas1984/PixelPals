package com.pixelpals.app.core.visuals

import android.content.Context
import com.pixelpals.app.core.stage.PetStageRegistry
import kotlinx.coroutines.flow.StateFlow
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
    EXPLORER(PetType.CORGI, CorgiExplorer.PRODUCT, CorgiExplorer.PRICE,
        R.string.explorer_title, R.string.explorer_description, R.string.explorer_look, R.string.explorer_both),
    COQUETTE(PetType.GINGER, "look_ginger_coquette", 200,
        R.string.coquette_title, R.string.coquette_description, R.string.coquette_look, R.string.coquette_both),
    ASTRAL(PetType.LUMI, "look_lumi_guardian_astral", 250,
        R.string.astral_title, R.string.astral_description, R.string.astral_look, R.string.astral_both),
    NINJA(PetType.MOKI, "look_moki_ninja_bambu", 250,
        R.string.ninja_title, R.string.ninja_description, R.string.ninja_look, R.string.ninja_both),
    GARDENER(PetType.TARO, "look_taro_jardinero", 250,
        R.string.gardener_title, R.string.gardener_description, R.string.gardener_look, R.string.gardener_both),
    SAILOR(PetType.PATITO, "look_patito_marinero", 250,
        R.string.sailor_title, R.string.sailor_description, R.string.sailor_look, R.string.sailor_both),
    ILLUSIONIST(PetType.BLOOP, "look_bloop_ilusionista", 250,
        R.string.illusionist_title, R.string.illusionist_description, R.string.illusionist_look, R.string.illusionist_both),
    MESSENGER(PetType.ANGEL, "look_angel_mensajero", 250,
        R.string.messenger_title, R.string.messenger_description, R.string.messenger_look, R.string.messenger_both),
    PIRATE(PetType.DIABLILLO, "look_diablillo_pirata", 250,
        R.string.pirate_title, R.string.pirate_description, R.string.pirate_look, R.string.pirate_both),
    AVIATOR(PetType.YUKI, "look_yuki_aviador", 250,
        R.string.aviator_title, R.string.aviator_description, R.string.aviator_look, R.string.aviator_both),
    PRINCESS(PetType.MENTA, "look_menta_princesa", 250,
        R.string.princess_title, R.string.princess_description, R.string.princess_look, R.string.princess_both),
    SEAMSTRESS(PetType.TELA, "look_tela_costurera", 250,
        R.string.seamstress_title, R.string.seamstress_description, R.string.seamstress_look, R.string.seamstress_both);

    private val wardrobe: LookWardrobe get() = when (this) {
        SAILOR -> PatitoSailor
        ILLUSIONIST -> BloopIllusionist
        else -> requireNotNull(AtlasOutfit.forPet(pet))
    }

    internal val selection: StateFlow<Boolean>? get() = when (this) {
        EXPLORER -> CorgiExplorer.selection
        COQUETTE -> GingerCoquette.selection
        ASTRAL -> LumiAstral.selection
        NINJA -> MokiNinja.selection
        GARDENER -> TaroGardener.selection
        else -> null
    }

    fun equipped(): Boolean = when (this) {
        EXPLORER -> CorgiExplorer.equipped(pet)
        COQUETTE -> GingerCoquette.equipped(pet)
        ASTRAL -> LumiAstral.equipped(pet)
        NINJA -> MokiNinja.equipped(pet)
        GARDENER -> TaroGardener.equipped(pet)
        else -> wardrobe.equipped() || TrialAppearance.wears(pet)
    }

    internal fun prepare(assets: AssetManager, stage: PetStage = PetStageRegistry.stageOf(pet)): Boolean = when (this) {
        EXPLORER -> CorgiExplorer.prepare(assets, stage)
        COQUETTE -> GingerCoquette.prepare(assets)
        ASTRAL -> LumiAstral.prepare(assets)
        NINJA -> MokiNinja.prepare(assets)
        GARDENER -> TaroGardener.prepare(assets)
        else -> wardrobe.use(assets, pet, requested = true)
    }

    internal fun saveSelection(context: Context, enabled: Boolean) = when (this) {
        EXPLORER -> CorgiExplorer.saveSelection(context, enabled)
        COQUETTE -> GingerCoquette.saveSelection(context, enabled)
        ASTRAL -> LumiAstral.saveSelection(context, enabled)
        NINJA -> MokiNinja.saveSelection(context, enabled)
        GARDENER -> TaroGardener.saveSelection(context, enabled)
        else -> wardrobe.saveSelection(enabled)
    }

    internal fun portrait(assets: AssetManager, stage: PetStage): Bitmap? = when (this) {
        EXPLORER -> CorgiExplorer.portrait(assets, stage)
        COQUETTE -> GingerCoquette.portrait(assets, stage)
        ASTRAL -> LumiAstral.portrait(assets, stage)
        NINJA -> MokiNinja.portrait(assets, stage)
        GARDENER -> TaroGardener.portrait(assets, stage)
        else -> runCatching { if (prepare(assets, stage)) wardrobe.portrait(assets, stage) else null }.getOrNull()
    }

    internal fun retry() = when (this) {
        EXPLORER -> CorgiExplorer.retry()
        COQUETTE -> GingerCoquette.retry()
        ASTRAL -> LumiAstral.retry()
        NINJA -> MokiNinja.retry()
        GARDENER -> TaroGardener.retry()
        else -> wardrobe.retry()
    }

    companion object {
        internal fun selected(pet: PetType?): Boolean = forPet(pet)?.let { if (it.selection != null) it.equipped() else it.wardrobe.selected(pet) } == true

        fun forPet(pet: PetType?): PetLook? = entries.firstOrNull { it.pet == pet }
    }
}
