package com.pixelpals.app.feature.evolution

import com.pixelpals.app.core.visuals.AtlasOutfit
import com.pixelpals.app.core.visuals.BloopIllusionist
import com.pixelpals.app.core.visuals.PatitoSailor
import android.content.Context
import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.pixelpals.app.core.visuals.CorgiExplorer
import com.pixelpals.app.core.visuals.LumiAstral
import com.pixelpals.app.core.visuals.GingerCoquette
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.domain.PetType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

/** Decoded sprites owned by the evolution cutscene for the lifetime of its ViewModel. */
internal data class EvolutionSprites(
    val baby: Bitmap,
    val adult: Bitmap,
)


/**
 * Loads the cutscene art off the main thread and fails with an exception instead of crashing.
 *
 * Art is resolved per pet: `evolution/<pet>_baby.png` and `evolution/<pet>_adult.png`.
 */
internal object EvolutionSpritesLoader {
    suspend fun load(context: Context, pet: PetType): EvolutionSprites = withContext(Dispatchers.IO) {
        val assets: AssetManager = context.applicationContext.assets
        if (com.pixelpals.app.core.visuals.TaroGardener.equipped(pet)) {
            com.pixelpals.app.core.visuals.TaroGardener.evolution(assets)?.let { return@withContext EvolutionSprites(it.first, it.second) }
        }
        if (com.pixelpals.app.core.visuals.MokiNinja.equipped(pet)) {
            com.pixelpals.app.core.visuals.MokiNinja.evolution(assets)?.let { return@withContext EvolutionSprites(it.first, it.second) }
        }
        if (LumiAstral.equipped(pet)) {
            LumiAstral.evolution(assets)?.let { return@withContext EvolutionSprites(it.first, it.second) }
        }
        if (GingerCoquette.equipped(pet)) {
            GingerCoquette.evolution(assets)?.let { return@withContext EvolutionSprites(it.first, it.second) }
        }
        if (CorgiExplorer.equipped(pet)) {
            val babyLook = CorgiExplorer.evolution(assets, PetStage.BABY)
            val adultLook = CorgiExplorer.evolution(assets, PetStage.ADULT)
            if (babyLook != null && adultLook != null) {
                return@withContext EvolutionSprites(babyLook, adultLook)
            }
            babyLook?.recycle()
            adultLook?.recycle()
        }
        val outfit: AtlasOutfit? = AtlasOutfit.resolve(assets, pet)
        val sailor: Boolean = PatitoSailor.use(assets, pet)
        val illusionist: Boolean = BloopIllusionist.use(assets, pet)
        fun image(stage: PetStage): Bitmap = when {
            outfit != null -> outfit.portrait(assets, stage)
            sailor -> PatitoSailor.portrait(assets, stage)
            illusionist -> BloopIllusionist.portrait(assets, stage)
            else -> decode(assets, assetPath(pet, stage.id))
        }
        val baby: Bitmap = image(PetStage.BABY)
        try {
            val adult: Bitmap = image(PetStage.ADULT)
            EvolutionSprites(baby, adult)
        } catch (failure: Throwable) {
            baby.recycle()
            throw failure
        }
    }

    private fun assetPath(pet: PetType, suffix: String): String =
        "evolution/" + pet.name.lowercase() + "_" + suffix + ".png"

    private fun decode(assets: AssetManager, path: String): Bitmap {
        val options: BitmapFactory.Options = BitmapFactory.Options().apply { inScaled = false }
        return assets.open(path).use { stream ->
            BitmapFactory.decodeStream(stream, null, options)
        } ?: throw IOException("Unable to decode cutscene asset: " + path)
    }
}
