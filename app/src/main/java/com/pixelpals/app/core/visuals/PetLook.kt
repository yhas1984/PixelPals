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
        R.string.seamstress_title, R.string.seamstress_description, R.string.seamstress_look, R.string.seamstress_both),
    FIREFIGHTER(PetType.CORGI, "look_corgi_bombero", 250,
        R.string.firefighter_title, R.string.firefighter_description, R.string.firefighter_look, R.string.explorer_both),
    PAINTER(PetType.GINGER, "look_ginger_pintora", 280,
        R.string.painter_title, R.string.painter_description, R.string.painter_look, R.string.coquette_both),
    DAWN(PetType.LUMI, "look_lumi_del_alba", 320,
        R.string.dawn_title, R.string.dawn_description, R.string.dawn_look, R.string.astral_both),
    RANGER(PetType.MOKI, "look_moki_guardabosques", 300,
        R.string.ranger_title, R.string.ranger_description, R.string.ranger_look, R.string.ninja_both),
    CARTOGRAPHER(PetType.TARO, "look_taro_cartografo", 300,
        R.string.cartographer_title, R.string.cartographer_description, R.string.cartographer_look, R.string.gardener_both),
    RAINCOAT(PetType.PATITO, "look_patito_de_lluvia", 260,
        R.string.raincoat_title, R.string.raincoat_description, R.string.raincoat_look, R.string.sailor_both),
    ICE_CREAM(PetType.BLOOP, "look_bloop_heladero", 270,
        R.string.ice_cream_title, R.string.ice_cream_description, R.string.ice_cream_look, R.string.illusionist_both),
    CONDUCTOR(PetType.ANGEL, "look_angel_director", 320,
        R.string.conductor_title, R.string.conductor_description, R.string.conductor_look, R.string.messenger_both),
    ROCKSTAR(PetType.DIABLILLO, "look_diablillo_rock", 300,
        R.string.rockstar_title, R.string.rockstar_description, R.string.rockstar_look, R.string.pirate_both),
    MOUNTAIN_GUIDE(PetType.YUKI, "look_yuki_guia", 300,
        R.string.mountain_guide_title, R.string.mountain_guide_description, R.string.mountain_guide_look, R.string.aviator_both),
    SILK_DANCER(PetType.MENTA, "look_menta_bailarina", 320,
        R.string.silk_dancer_title, R.string.silk_dancer_description, R.string.silk_dancer_look, R.string.princess_both),
    CLOCKMAKER(PetType.TELA, "look_tela_relojera", 330,
        R.string.clockmaker_title, R.string.clockmaker_description, R.string.clockmaker_look, R.string.seamstress_both);

    private val wardrobe: LookWardrobe get() = when (this) {
        SAILOR, RAINCOAT -> PatitoSheets.forLook(this)
        ILLUSIONIST, ICE_CREAM -> BloopWardrobe.forLook(this)
        else -> requireNotNull(AtlasOutfit.forLook(this))
    }

    private val slot: LookSlot? get() = when (pet) {
        PetType.CORGI -> CorgiWardrobe
        PetType.GINGER -> GingerWardrobe
        PetType.LUMI -> LumiWardrobe
        PetType.MOKI -> MokiWardrobe
        PetType.TARO -> TaroWardrobe
        else -> null
    }

    internal val selection: StateFlow<*>? get() = slot?.selection

    /** Permanent selection only, independent of temporary passes and preview availability. */
    internal fun saved(): Boolean = slot?.let { it.selection.value == this }
        ?: wardrobe.equipped()

    fun equipped(): Boolean = when (this) {
        EXPLORER -> CorgiExplorer.equipped(pet)
        FIREFIGHTER -> BomberoSheets.equipped(pet)
        COQUETTE, PAINTER -> GingerSheets.forLook(this).equipped(pet)
        ASTRAL, DAWN -> LumiSheets.forLook(this).equipped(pet)
        NINJA, RANGER -> MokiSheets.forLook(this).equipped(pet)
        GARDENER, CARTOGRAPHER -> TaroSheets.forLook(this).equipped(pet)
        else -> TrialAppearance.visible(this, wardrobe.equipped())
    }

    internal fun prepare(assets: AssetManager, stage: PetStage = PetStageRegistry.stageOf(pet)): Boolean = when (this) {
        EXPLORER -> CorgiExplorer.prepare(assets, stage)
        FIREFIGHTER -> BomberoSheets.prepare(assets)
        COQUETTE, PAINTER -> GingerSheets.forLook(this).prepare(assets)
        ASTRAL, DAWN -> LumiSheets.forLook(this).prepare(assets)
        NINJA, RANGER -> MokiSheets.forLook(this).prepare(assets)
        GARDENER, CARTOGRAPHER -> TaroSheets.forLook(this).prepare(assets)
        else -> wardrobe.use(assets, pet, requested = true)
    }

    internal fun saveSelection(context: Context, enabled: Boolean) = when (this) {
        EXPLORER -> CorgiExplorer.saveSelection(context, enabled)
        FIREFIGHTER -> CorgiWardrobe.save(context, this, enabled)
        COQUETTE, PAINTER -> GingerSheets.forLook(this).saveSelection(context, enabled)
        ASTRAL, DAWN -> LumiSheets.forLook(this).saveSelection(context, enabled)
        NINJA, RANGER -> MokiSheets.forLook(this).saveSelection(context, enabled)
        GARDENER, CARTOGRAPHER -> TaroSheets.forLook(this).saveSelection(context, enabled)
        else -> wardrobe.saveSelection(enabled)
    }

    internal fun portrait(assets: AssetManager, stage: PetStage): Bitmap? = when (this) {
        EXPLORER -> CorgiExplorer.portrait(assets, stage)
        FIREFIGHTER -> if (BomberoSheets.prepare(assets)) BomberoSheets.portrait(assets, stage) else null
        COQUETTE, PAINTER -> GingerSheets.forLook(this).portrait(assets, stage)
        ASTRAL, DAWN -> LumiSheets.forLook(this).portrait(assets, stage)
        NINJA, RANGER -> MokiSheets.forLook(this).portrait(assets, stage)
        GARDENER, CARTOGRAPHER -> TaroSheets.forLook(this).portrait(assets, stage)
        else -> runCatching { if (prepare(assets, stage)) wardrobe.portrait(assets, stage) else null }.getOrNull()
    }

    internal fun retry() = when (this) {
        EXPLORER -> CorgiExplorer.retry()
        FIREFIGHTER -> BomberoSheets.retry()
        COQUETTE, PAINTER -> GingerSheets.forLook(this).retry()
        ASTRAL, DAWN -> LumiSheets.forLook(this).retry()
        NINJA, RANGER -> MokiSheets.forLook(this).retry()
        GARDENER, CARTOGRAPHER -> TaroSheets.forLook(this).retry()
        else -> wardrobe.retry()
    }

    companion object {
        internal fun selected(pet: PetType?): Boolean = pet != null && allFor(pet).any {
            if (it.selection != null) it.equipped() else it.wardrobe.selected(pet)
        }

        internal val catalogue = WardrobeIndex(
            entries,
            listOf(EXPLORER, COQUETTE, ASTRAL, NINJA, GARDENER, SAILOR,
                ILLUSIONIST, MESSENGER, PIRATE, AVIATOR, PRINCESS, SEAMSTRESS),
            PetLook::pet, PetLook::product,
        )

        internal val storage = WardrobeStorage(catalogue)

        fun allFor(pet: PetType): List<PetLook> = catalogue.allFor(pet)
        fun byProduct(id: String?): PetLook? = catalogue.find(id)
        fun savedFor(pet: PetType): PetLook? = allFor(pet).singleOrNull { it.saved() }

        /** Home must also invalidate the scene on a dressed-to-dressed transition. */
        internal fun alternative(pet: PetType): PetLook? = allFor(pet).firstOrNull {
            it != forPet(pet) && it.equipped()
        }

        /** For the legacy single-look surfaces. Never use to resolve a checkout or restore. */
        fun forPet(pet: PetType?): PetLook? = catalogue.legacyFor(pet)
    }
}
