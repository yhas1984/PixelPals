package com.pixelpals.app.core.visuals

import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapRegionDecoder
import android.graphics.Rect
import com.pixelpals.app.feature.overlay.behavior.PetAtlasSpec
import java.io.IOException

/** Decode a bounded care window off the render thread. Never retain the decoder. */
internal object SailorRegion {
    fun supports(spec: PetAtlasSpec): Boolean = spec.petId == "patito" &&
        spec.columns == 4 && spec.rows == 6 &&
        (spec.atlasPath.endsWith("/marinero_care_v1.webp") || spec.atlasPath.endsWith("/lluvia_care_v1.webp"))

    fun isOutfit(spec: PetAtlasSpec): Boolean = AtlasOutfit.owns(spec.atlasPath) &&
        spec.atlasPath.endsWith("/care_v1.webp") && spec.columns == 4 && spec.rows == 6

    fun isBloop(spec: PetAtlasSpec): Boolean = spec.petId == "bloop" && BloopWardrobe.fromPath(spec.atlasPath) != null &&
        spec.atlasPath.endsWith("_care_v1.webp") && spec.columns == 4 && spec.rows == 6

    @Suppress("DEPRECATION")
    fun read(assets: AssetManager, spec: PetAtlasSpec, first: Int, count: Int): Bitmap? {
        require((BomberoSheets.owns(spec.atlasPath) || supports(spec) || isBloop(spec) || isOutfit(spec)) && first >= 0 && first % spec.columns == 0)
        require(count in 1..spec.columns || count % spec.columns == 0 && count > 0)
        require(first + count <= spec.frameCount)
        val top: Int = first / spec.columns * spec.frameHeight
        val width: Int = minOf(count, spec.columns) * spec.frameWidth
        val height: Int = maxOf(1, count / spec.columns) * spec.frameHeight
        return try {
            assets.open(spec.atlasPath).use { stream ->
                val decoder: BitmapRegionDecoder = BitmapRegionDecoder.newInstance(stream, false) ?: return null
                try {
                    require(decoder.width == spec.frameWidth * spec.columns && decoder.height == spec.frameHeight * spec.rows)
                    val options: BitmapFactory.Options = BitmapFactory.Options().apply {
                        inPreferredConfig = Bitmap.Config.ARGB_8888
                        inScaled = false
                    }
                    decoder.decodeRegion(Rect(0, top, width, top + height), options)
                        ?.takeIf { it.width == width && it.height == height && it.hasAlpha() }
                } finally {
                    decoder.recycle()
                }
            }
        } catch (_: IOException) {
            null // Let the existing whole-atlas path handle unavailable region decoding.
        }
    }
}
