package com.pixelpals.app.feature.care

import com.pixelpals.app.core.visuals.AtlasOutfit
import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.runtime.pets.YukiRuntimeDefinition
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.visuals.PetStageVisuals
import com.pixelpals.app.feature.overlay.behavior.PetAtlasSpec
import org.json.JSONObject

/** Runtime Yuki melt frames reused by the care room while the device is hot. */
data class YukiMeltArt(
    val stage: PetStage,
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

    fun load(assets: AssetManager, stage: PetStage): YukiMeltArt? {
        return try {
            val outfit = AtlasOutfit.resolve(assets, PetType.YUKI)
            val path = outfit?.folder(stage)?.plus("/motion.json") ?: PetStageVisuals.stageAssetPath(PetType.YUKI, stage, SPEC_PATH)
            val json: String = assets.open(path).bufferedReader(Charsets.UTF_8).use { it.readText() }
            val spec: PetAtlasSpec = PetAtlasSpec.fromJson(JSONObject(json))
            val clip = spec.clip("melt") ?: return null
            val bitmap: Bitmap = outfit?.motion(assets, stage) ?: assets.open(PetStageVisuals.stageAssetPath(PetType.YUKI, stage, spec.atlasPath)).use { input ->
                BitmapFactory.decodeStream(input) ?: return null
            }
            YukiMeltArt(stage, bitmap, spec.frameWidth, spec.frameHeight, spec.columns, clip.frames)
        } catch (exception: Exception) {
            android.util.Log.w("YukiMeltArt", "load failed", exception)
            null
        }
    }
}
