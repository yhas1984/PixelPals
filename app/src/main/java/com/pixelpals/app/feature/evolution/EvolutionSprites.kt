package com.pixelpals.app.feature.evolution

import com.pixelpals.app.core.visuals.PatitoSailor
import android.content.Context
import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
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
        val sailor: Boolean = PatitoSailor.use(assets, pet)
        val baby: Bitmap = if (sailor) PatitoSailor.portrait(assets, PetStage.BABY) else decode(assets, assetPath(pet, "baby"))
        try {
            val adult: Bitmap = if (sailor) PatitoSailor.portrait(assets, PetStage.ADULT) else decode(assets, assetPath(pet, "adult"))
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
