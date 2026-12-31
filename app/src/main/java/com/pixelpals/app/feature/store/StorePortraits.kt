package com.pixelpals.app.feature.store

import android.content.Context
import android.graphics.Bitmap
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.visuals.PetLook
import com.pixelpals.app.core.visuals.CorgiExplorer
import com.pixelpals.app.core.visuals.GingerSheets
import com.pixelpals.app.core.visuals.LumiSheets
import com.pixelpals.app.core.visuals.MokiSheets
import com.pixelpals.app.core.visuals.TaroSheets
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext

/** Keep the current pet's two thumbnails while the store is visible, never the animation sheets. */
internal class StorePortraits(private val context: Context, private val scope: CoroutineScope) {
    private var current: Pair<PetType, PetStage>? = null
    private val requests = mutableMapOf<PetLook?, Deferred<Bitmap?>>()

    /** The second Corgi card uses the same full-body art without evicting the active effects portrait. */
    suspend fun card(look: PetLook, stage: PetStage, featured: PetLook?): Bitmap? =
        if (look == featured) load(look.pet, stage, look) else look.showcasePortrait(context, stage)

    suspend fun load(pet: PetType, stage: PetStage, look: PetLook?): Bitmap? {
        require(look == null || look.pet == pet)
        val key = pet to stage
        if (key != current) {
            requests.values.forEach { it.cancel() }
            requests.clear()
            current = key
        }
        requests[look]?.let { pending ->
            val cached = pending.await()
            if (current != key || requests[look] !== pending) return null
            if (cached == null) requests.remove(look)
            return cached
        }
        // Retain Original plus at most one outfit. Never reuse A as B.
        if (look != null) {
            requests.keys.firstOrNull { it != null && it != look }?.let { requests.remove(it)?.cancel() }
        }
        val job = scope.async {
            try {
                if (look != null) {
                    look.showcasePortrait(context, stage)
                } else renderExtraPose(context, pet, stage)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                null
            }
        }
        requests[look] = job
        val result = job.await()
        if (current != key || requests[look] !== job) return null
        if (result == null) requests.remove(look)
        return result
    }
}

/** Use a single high-resolution pose instead of stretching a 128 px menu icon. */
internal suspend fun PetLook.showcasePortrait(context: Context, stage: PetStage): Bitmap? =
    withContext(Dispatchers.IO) {
        val assets = context.assets
        val pose = when (this@showcasePortrait) {
            PetLook.EXPLORER -> CorgiExplorer.evolution(assets, stage)
            PetLook.COQUETTE, PetLook.PAINTER -> GingerSheets.forLook(this@showcasePortrait).evolution(assets, stage)
            PetLook.ASTRAL, PetLook.DAWN -> LumiSheets.forLook(this@showcasePortrait).evolution(assets, stage)
            PetLook.NINJA, PetLook.RANGER -> MokiSheets.forLook(this@showcasePortrait).evolution(assets, stage)
            PetLook.GARDENER, PetLook.CARTOGRAPHER -> TaroSheets.forLook(this@showcasePortrait).evolution(assets, stage)
            else -> null
        }
        val bitmap = pose ?: portrait(assets, stage) ?: return@withContext null
        if (bitmap.config == Bitmap.Config.HARDWARE) bitmap else bitmap.visiblePortrait()
    }
