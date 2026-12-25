package com.pixelpals.app.feature.care

import com.pixelpals.app.core.visuals.BloopIllusionist
import com.pixelpals.app.core.visuals.PatitoSailor
import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.pixelpals.app.core.visuals.PetMotionAtlas
import com.pixelpals.app.core.visuals.SailorRegion
import com.pixelpals.app.core.care.scene.CarePoint
import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.care.scene.CareSceneTiming
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.stage.PetStageRegistry
import com.pixelpals.app.core.visuals.PetStageVisuals
import com.pixelpals.app.feature.overlay.behavior.PetAtlasSpec
import com.pixelpals.app.feature.overlay.behavior.PetClipSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

data class CarePoseAnchors(val mouth: CarePoint, val head: CarePoint, val body: CarePoint, val ground: CarePoint)

data class CarePoseSpec(
    val atlas: PetAtlasSpec,
    val timings: Map<CareSceneAction, CareSceneTiming>,
    val anchors: List<CarePoseAnchors>,
) {
    fun getFrame(action: CareSceneAction, elapsedMs: Long): Int {
        val clip: PetClipSpec = requireNotNull(atlas.clip(action.name.lowercase()))
        return clip.frames[(elapsedMs / clip.frameDurationMs).toInt().coerceIn(0, clip.frames.lastIndex)]
    }

    companion object {
        fun parse(json: JSONObject): CarePoseSpec {
            val atlas: PetAtlasSpec = PetAtlasSpec.fromJson(json)
            val actions: JSONObject = json.getJSONObject("careActions")
            val timings: Map<CareSceneAction, CareSceneTiming> = CareSceneAction.entries.associateWith { action ->
                val metadata: JSONObject = actions.getJSONObject(action.name.lowercase())
                val clip: PetClipSpec = requireNotNull(atlas.clip(action.name.lowercase()))
                CareSceneTiming(clip.frames.size * clip.frameDurationMs.toLong(), metadata.getLong("completionMs"))
            }
            val anchors: List<CarePoseAnchors> = (0 until atlas.frameCount).map { index ->
                val item: JSONObject = json.getJSONArray("anchors").getJSONObject(index)
                fun point(name: String): CarePoint {
                    val value: org.json.JSONArray = item.getJSONArray(name)
                    val x: Float = value.getDouble(0).toFloat()
                    val y: Float = value.getDouble(1).toFloat()
                    require(x.isFinite() && y.isFinite() && x in 0f..1f && y in 0f..1f)
                    return CarePoint(x, y)
                }
                CarePoseAnchors(point("mouth"), point("head"), point("body"), point("ground"))
            }
            require(atlas.frameWidth.toLong() * atlas.columns * atlas.frameHeight * atlas.rows * 4 <= MAX_BYTES)
            return CarePoseSpec(atlas, timings, anchors)
        }
        const val MAX_BYTES: Long = 16L * 1024L * 1024L
    }
}

/** Owned by one visible stage; never retained in the locomotion/global bitmap caches. */
data class CarePosePack(val spec: CarePoseSpec, val bitmap: Bitmap, val stage: PetStage, val firstFrame: Int = 0)

object CarePoseLoader {
    fun isAvailable(assets: AssetManager, pet: PetType): Boolean =
        isAvailable(assets, pet, PetStageRegistry.stageOf(pet))

    fun isAvailable(assets: AssetManager, pet: PetType, stage: PetStage): Boolean {
        val folder: String = PetStageVisuals.assetFolder(pet, stage)
        val files: List<String> = assets.list(folder)?.toList().orEmpty()
        return "care_v1.json" in files && "care_v1.png" in files
    }

    suspend fun load(assets: AssetManager, pet: PetType): CarePosePack =
        load(assets, pet, PetStageRegistry.stageOf(pet))

    suspend fun load(assets: AssetManager, pet: PetType, stage: PetStage, action: CareSceneAction? = null): CarePosePack = withContext(Dispatchers.IO) {
        val specPath: String = when {
            PatitoSailor.use(assets, pet) -> PatitoSailor.folder(stage) + "/care_v1.json"
            BloopIllusionist.use(assets, pet) -> BloopIllusionist.folder(stage) + "/care_v1.json"
            else -> PetStageVisuals.careSpecPath(pet, stage)
        }
        val spec: CarePoseSpec = assets.open(specPath)
            .bufferedReader().use { CarePoseSpec.parse(JSONObject(it.readText())) }
        require(spec.atlas.petId == pet.name.lowercase())
        if (action != null && (SailorRegion.supports(spec.atlas) || SailorRegion.isBloop(spec.atlas))) {
            val cells = requireNotNull(spec.atlas.clip(action.name.lowercase())).frames
            // Rest recovery uses C12 from the clean row after C16–C19.
            val start: Int = if (action == CareSceneAction.REST) 12 else cells.min() / 4 * 4
            val count: Int = cells.max() / 4 * 4 + 4 - start
            val strip: Bitmap? = SailorRegion.read(assets, spec.atlas, start, count)
            if (strip != null) return@withContext CarePosePack(spec, strip, stage, start)
        }
        val options: BitmapFactory.Options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        assets.open(spec.atlas.atlasPath).use { BitmapFactory.decodeStream(it, null, options) }
        require(options.outWidth == spec.atlas.frameWidth * spec.atlas.columns)
        require(options.outHeight == spec.atlas.frameHeight * spec.atlas.rows)
        val bitmap: Bitmap = requireNotNull(PetMotionAtlas.decode(assets, spec.atlas.atlasPath))
        require(bitmap.hasAlpha()) { "Care atlas must contain real transparency" }
        require(bitmap.allocationByteCount <= CarePoseSpec.MAX_BYTES)
        CarePosePack(spec, bitmap, stage)
    }
}
