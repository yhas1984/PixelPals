package com.pixelpals.app.feature.store

import android.content.Context
import android.graphics.Bitmap
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.visuals.PetLook
import com.pixelpals.app.core.visuals.CorgiExplorer
import com.pixelpals.app.core.visuals.GingerCoquette
import com.pixelpals.app.core.visuals.LumiAstral
import com.pixelpals.app.core.visuals.MokiNinja
import com.pixelpals.app.core.visuals.TaroGardener
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext

/** Keep the current pet's two thumbnails while the store is visible, never the animation sheets. */
internal class StorePortraits(private val context: Context, private val scope: CoroutineScope) {
    private var current: Pair<PetType, PetStage>? = null
    private val requests = mutableMapOf<Boolean, Deferred<Bitmap?>>()

    suspend fun load(pet: PetType, stage: PetStage, dressed: Boolean): Bitmap? {
        val key = pet to stage
        if (key != current) {
            requests.values.forEach { it.cancel() }
            requests.clear()
            current = key
        }
        requests[dressed]?.let { return it.await() }
        val job = scope.async {
            try {
                if (dressed) {
                    PetLook.forPet(pet)?.showcasePortrait(context, stage)
                } else renderExtraPose(context, pet, stage)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                null
            }
        }
        requests[dressed] = job
        val result = job.await()
        if (result == null && requests[dressed] === job) requests.remove(dressed)
        return result
    }
}

/** Use a single high-resolution pose instead of stretching a 128 px menu icon. */
internal suspend fun PetLook.showcasePortrait(context: Context, stage: PetStage): Bitmap? =
    withContext(Dispatchers.IO) {
        val assets = context.assets
        val pose = when (this@showcasePortrait) {
            PetLook.EXPLORER -> CorgiExplorer.evolution(assets, stage)
            PetLook.COQUETTE -> GingerCoquette.evolution(assets, stage)
            PetLook.ASTRAL -> LumiAstral.evolution(assets, stage)
            PetLook.NINJA -> MokiNinja.evolution(assets, stage)
            PetLook.GARDENER -> TaroGardener.evolution(assets, stage)
            else -> null
        }
        val bitmap = pose ?: portrait(assets, stage) ?: return@withContext null
        if (bitmap.config == Bitmap.Config.HARDWARE) bitmap else bitmap.visiblePortrait()
    }
