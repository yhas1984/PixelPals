package com.pixelpals.app.feature.evolution

import com.pixelpals.app.core.visuals.BomberoSheets

import com.pixelpals.app.core.visuals.AtlasOutfit
import com.pixelpals.app.core.visuals.BloopWardrobe
import com.pixelpals.app.core.visuals.PatitoSheets
import android.content.Context
import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.pixelpals.app.core.visuals.CorgiExplorer
import com.pixelpals.app.core.visuals.LumiSheets
import com.pixelpals.app.core.visuals.MokiSheets
import com.pixelpals.app.core.visuals.TaroSheets
import com.pixelpals.app.core.visuals.GingerSheets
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
        TaroSheets.active(pet)?.let { outfit ->
            outfit.evolution(assets)?.let { return@withContext EvolutionSprites(it.first, it.second) }
        }
        MokiSheets.active(pet)?.let { outfit ->
            outfit.evolution(assets)?.let { return@withContext EvolutionSprites(it.first, it.second) }
        }
        LumiSheets.active(pet)?.let { outfit ->
            outfit.evolution(assets)?.let { return@withContext EvolutionSprites(it.first, it.second) }
        }
        GingerSheets.active(pet)?.let { outfit ->
            outfit.evolution(assets)?.let { return@withContext EvolutionSprites(it.first, it.second) }
        }
        if (BomberoSheets.equipped(pet)) {
            val baby = BomberoSheets.portrait(assets, PetStage.BABY)
            try {
                return@withContext EvolutionSprites(baby, BomberoSheets.portrait(assets, PetStage.ADULT))
            } catch (failure: Throwable) {
                baby.recycle()
                throw failure
            }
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
        val duck = PatitoSheets.resolve(assets, pet)
        val ghost = BloopWardrobe.resolve(assets, pet)
        fun image(stage: PetStage): Bitmap = when {
            outfit != null -> outfit.portrait(assets, stage)
            duck != null -> duck.portrait(assets, stage)
            ghost != null -> ghost.portrait(assets, stage)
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
