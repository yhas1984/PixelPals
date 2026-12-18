package com.pixelpals.app.feature.care

import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.pixelpals.app.core.runtime.pets.YukiRuntimeDefinition
import com.pixelpals.app.feature.overlay.behavior.PetAtlasSpec
import org.json.JSONObject

/** Runtime Yuki melt frames reused by the care room while the device is hot. */
data class YukiMeltArt(
    val bitmap: Bitmap,
    val frameWidth: Int,
    val frameHeight: Int,
    val columns: Int,
    val frames: List<Int>,
) {
    fun frameAt(elapsedSeconds: Float): Int {
        if (frames.isEmpty()) return 0
        val progress: Float = (elapsedSeconds / YukiRuntimeDefinition.MELT_SECONDS).coerceIn(0f, 1f)
        return frames[(progress * frames.size).toInt().coerceIn(0, frames.lastIndex)]
    }
}

internal object YukiMeltArtLoader {
    private const val SPEC_PATH = "pets/yuki/yuki_sheet_v1.json"

    fun load(assets: AssetManager): YukiMeltArt? {
        return try {
            val json: String = assets.open(SPEC_PATH).bufferedReader(Charsets.UTF_8).use { it.readText() }
            val spec: PetAtlasSpec = PetAtlasSpec.fromJson(JSONObject(json))
            val clip = spec.clip("melt") ?: return null
            val bitmap: Bitmap = assets.open(spec.atlasPath).use { input ->
                BitmapFactory.decodeStream(input) ?: return null
            }
            YukiMeltArt(bitmap, spec.frameWidth, spec.frameHeight, spec.columns, clip.frames)
        } catch (exception: Exception) {
            android.util.Log.w("YukiMeltArt", "load failed", exception)
            null
        }
    }
}
