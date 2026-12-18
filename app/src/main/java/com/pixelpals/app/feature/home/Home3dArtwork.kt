package com.pixelpals.app.feature.home

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.pixelpals.app.core.domain.PetType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Raster look-development art for the 3D home and its objects.
 * Assets are keyed so the vector painters stay as a fallback when a file is missing.
 * Only COZY backdrops exist in this pass; GARDEN/NIGHT keep using HomeScenePainter.
 */
internal class Home3dArtwork(
    val backdrop: Bitmap?,
    private val decor: Map<String, Bitmap>,
    private val starters: Map<String, Bitmap>,
    val signature: Bitmap?,
) {
    fun decorationBitmap(id: String): Bitmap? = when (id) {
        "linen_bed" -> starters["bed"] ?: decor[id]
        "ball" -> starters["toy"] ?: decor[id]
        "ceramic_bowl" -> starters["bowl"] ?: decor[id]
        else -> decor[id]
    }
    internal val decorSpriteCount: Int get() = decor.size
    internal val starterSpriteCount: Int get() = starters.size

    companion object {
        private const val ROOT: String = "home3d"
        private val STARTER_LABELS: List<String> = listOf("bed", "toy", "bowl")
        private val STARTER_FILES: Map<String, String> = mapOf(
            "linen_bed" to "bed",
            "ball" to "toy",
            "ceramic_bowl" to "bowl",
        )

        private fun decode(assets: android.content.res.AssetManager, path: String, opaque: Boolean = false): Bitmap? = try {
            assets.open(path).use { stream ->
                val options = BitmapFactory.Options().apply {
                    inScaled = false
                    if (opaque) inPreferredConfig = Bitmap.Config.RGB_565
                }
                BitmapFactory.decodeStream(stream, null, options)
            }
        } catch (_: Exception) { null }

        suspend fun load(context: Context, pet: PetType): Home3dArtwork = withContext(Dispatchers.IO) {
            val assets = context.applicationContext.assets
            val petId: String = pet.name.lowercase()
            val backdrop = decode(assets, ROOT + "/backdrops/" + petId + "_cozy.webp", opaque = true)
            val decor = DecorationCatalog.all.mapNotNull { item ->
                decode(assets, ROOT + "/decor/" + item.id + ".webp")?.let { item.id to it }
            }.toMap()
            val starters = STARTER_LABELS.mapNotNull { label ->
                decode(assets, ROOT + "/starters/" + petId + "_" + label + ".webp")?.let { label to it }
            }.toMap()
            val signature = decode(assets, ROOT + "/starters/" + petId + "_signature.webp")
            Home3dArtwork(backdrop, decor, starters, signature)
        }

        /** Single-sprite loader for the decoration dialog preview. */
        suspend fun loadPreview(context: Context, pet: PetType, id: String): Bitmap? = withContext(Dispatchers.IO) {
            val petId: String = pet.name.lowercase()
            val starterFile: String? = STARTER_FILES[id]
            val path: String = if (starterFile != null) {
                ROOT + "/starters/" + petId + "_" + starterFile + ".webp"
            } else {
                ROOT + "/decor/" + id + ".webp"
            }
            decode(context.applicationContext.assets, path)
        }

        /** DEBUG-ONLY Bloop A static preview; release builds never call this. */
        suspend fun loadBloopPreview(context: Context): Bitmap? = withContext(Dispatchers.IO) {
            decode(context.applicationContext.assets, ROOT + "/pets/bloop_a.webp")
        }
    }
}
