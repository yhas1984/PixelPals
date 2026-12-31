package com.pixelpals.app.feature.care

import com.pixelpals.app.core.visuals.BomberoSheets

import com.pixelpals.app.core.visuals.AtlasOutfit
import com.pixelpals.app.core.visuals.BloopWardrobe
import com.pixelpals.app.core.visuals.PatitoSheets
import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.pixelpals.app.core.visuals.PetMotionAtlas
import com.pixelpals.app.core.visuals.CorgiExplorer
import com.pixelpals.app.core.visuals.LumiSheets
import com.pixelpals.app.core.visuals.MokiSheets
import com.pixelpals.app.core.visuals.TaroSheets
import com.pixelpals.app.core.visuals.GingerSheets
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
    // A native folded-wing sequence already includes the wake and the silhouette of the wings.
    internal val foldedWings = atlas.petId == "diablillo" && atlas.clip("rest")?.frames?.contains(19) == true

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

/** Look sheets may also be in use by the room and the desktop. */
data class CarePosePack(val spec: CarePoseSpec, val bitmap: Bitmap, val stage: PetStage, val shared: Boolean = false,
                        val firstRow: Int = 0, val cellSize: Int? = null,
                        val sourceFrames: List<Int>? = null, val firstFrame: Int = firstRow * spec.atlas.columns)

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
        val outfit = AtlasOutfit.resolve(assets, pet)
        val firefighter = BomberoSheets.equipped(pet)
        val duck = PatitoSheets.resolve(assets, pet)
        val ghost = BloopWardrobe.resolve(assets, pet)
        val specPath: String = when {
            firefighter -> BomberoSheets.folder(stage) + "/care_v1.json"
            outfit != null -> outfit.folder(stage) + "/care_v1.json"
            duck != null -> duck.folder(stage) + "/care_v1.json"
            ghost != null -> ghost.folder(stage) + "/care_v1.json"
            else -> PetStageVisuals.careSpecPath(pet, stage)
        }
        val spec: CarePoseSpec = assets.open(specPath)
            .bufferedReader().use { CarePoseSpec.parse(JSONObject(it.readText())) }
        require(spec.atlas.petId == pet.name.lowercase())
        if (firefighter && action != null) {
            val first = spec.getFrame(action, 0L) / 4 * 4
            val strip = SailorRegion.read(assets, spec.atlas, first, 4)
            if (strip != null) return@withContext CarePosePack(spec, strip, stage, firstRow = first / 4)
        }
        if (action != null && (SailorRegion.supports(spec.atlas) || SailorRegion.isBloop(spec.atlas) ||
                SailorRegion.isOutfit(spec.atlas))) {
            val cells = requireNotNull(spec.atlas.clip(action.name.lowercase())).frames
            // Recovery also needs the clean row. The imp reaches back to frames 9 and 11.
            val firstRow: Int = cells.min() / 4 * 4
            val start: Int = if (action == CareSceneAction.REST) minOf(12, firstRow) else firstRow
            val count: Int = cells.max() / 4 * 4 + 4 - start
            val strip: Bitmap? = SailorRegion.read(assets, spec.atlas, start, count)
            if (strip != null) return@withContext CarePosePack(spec, strip, stage, firstRow = start / spec.atlas.columns)
        }
        val options: BitmapFactory.Options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        assets.open(spec.atlas.atlasPath).use { BitmapFactory.decodeStream(it, null, options) }
        require(options.outWidth == spec.atlas.frameWidth * spec.atlas.columns)
        require(options.outHeight == spec.atlas.frameHeight * spec.atlas.rows)
        TaroSheets.active(pet)?.let { outfit ->
            outfit.care(assets, stage, action, spec.anchors)?.let { art ->
                return@withContext CarePosePack(spec.copy(anchors = art.anchors), art.sheet, stage,
                    sourceFrames = art.frames, cellSize = com.pixelpals.app.core.visuals.GardenerArt.SIDE)
            }
        }
        MokiSheets.active(pet)?.let { outfit ->
            outfit.care(assets, stage, action, spec.anchors)?.let { art ->
                return@withContext CarePosePack(spec.copy(anchors = art.anchors), art.sheet, stage,
                    sourceFrames = art.frames, cellSize = com.pixelpals.app.core.visuals.NinjaArt.SIDE)
            }
        }
        LumiSheets.active(pet)?.let { outfit ->
            val row = action?.let { spec.getFrame(it, 0L) / spec.atlas.columns }
            outfit.care(assets, stage, row)?.let { art ->
                val anchors = spec.anchors.mapIndexed { i, point ->
                    point.copy(mouth = art.mouth[i], head = art.head[i])
                }
                return@withContext CarePosePack(spec.copy(anchors = anchors), art.sheet, stage,
                    sourceFrames = art.frames, cellSize = art.side)
            }
        }
        GingerSheets.active(pet)?.let { outfit ->
            val row = action?.let { spec.getFrame(it, 0L) / spec.atlas.columns }
            outfit.care(assets, stage, row)?.let { sheet ->
                return@withContext CarePosePack(spec, sheet, stage, firstRow = if (row == 4) 3 else row ?: 0,
                    cellSize = sheet.width / spec.atlas.columns)
            }
        }
        val look = if (!firefighter && CorgiExplorer.equipped(pet)) CorgiExplorer.care(assets, stage) else null
        val bitmap: Bitmap = look ?: requireNotNull(PetMotionAtlas.decode(assets, spec.atlas.atlasPath))
        require(bitmap.hasAlpha()) { "Care atlas must contain real transparency" }
        require(bitmap.allocationByteCount <= CarePoseSpec.MAX_BYTES)
        CarePosePack(spec, bitmap, stage, shared = look != null)
    }
}
