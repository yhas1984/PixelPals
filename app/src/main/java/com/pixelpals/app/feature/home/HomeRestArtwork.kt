package com.pixelpals.app.feature.home

import com.pixelpals.app.core.visuals.BomberoSheets

import com.pixelpals.app.core.visuals.AtlasOutfit
import com.pixelpals.app.core.visuals.PatitoSheets
import android.content.Context
import android.graphics.*
import com.pixelpals.app.core.visuals.ExplorerArt
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.stage.PetStageRegistry
import com.pixelpals.app.core.visuals.PetStageVisuals
import com.pixelpals.app.core.visuals.PetMotionAtlas
import com.pixelpals.app.core.visuals.SailorRegion
import com.pixelpals.app.feature.overlay.behavior.PetAtlasSpec
import org.json.JSONObject

/** Uses reviewed care poses only in builds that package the opt-in care artwork. */
internal class HomeRestArtwork(
    private val sprites: HomeSpriteFrames,
    private val sequence: List<Int>,
    private val wingWrap: Boolean,
    private val privateImage: Bitmap? = null,
) {
    // Recycle only our own decodes. A rest pose may also borrow the shared motion bank.
    fun releasePrivateImage() { privateImage?.recycle() }
    private val body: RectF = RectF()
    private val wings = com.pixelpals.app.feature.care.ImpWingPainter()
    fun draw(canvas: Canvas, paint: Paint, target: RectF, seconds: Float, waking: Boolean, reduced: Boolean,
             reachedSeconds: Float = Float.POSITIVE_INFINITY) {
        val step: Int = if (reduced) sequence.lastIndex else (seconds / .4f).toInt().coerceIn(0, sequence.lastIndex)
        val reached: Int = (reachedSeconds / .4f).toInt().coerceIn(0, sequence.lastIndex)
        val frame: Int = sequence[if (waking) (reached - step).coerceAtLeast(0) else step]
        if (!wingWrap) {
            sprites.draw(canvas, paint, target, frame)
            return
        }
        sprites.bounds(target, frame, body)
        val center = com.pixelpals.app.core.care.scene.CarePoint(body.centerX(), body.top + body.height() * .65f)
        val progress: Float = if (reduced) 1f else (seconds / .8f).coerceIn(0f, 1f)
        val fold: Float = if (waking) ((reachedSeconds / .8f).coerceIn(0f, 1f) - progress).coerceAtLeast(0f) else progress
        wings.draw(canvas, center, body.height(), fold, false)
        sprites.draw(canvas, paint, target, frame)
        wings.draw(canvas, center, body.height(), fold, true)
    }
    companion object {
        fun load(context: Context, pet: PetType, stage: PetStage = PetStageRegistry.stageOf(pet),
                 explorer: ExplorerArt? = PetStageVisuals.explorer(context.assets, pet, stage),
                 duck: PatitoSheets? = PatitoSheets.resolve(context.assets, pet),
                 firefighter: Boolean = BomberoSheets.equipped(pet),
                 outfit: AtlasOutfit? = AtlasOutfit.resolve(context.assets, pet)): HomeRestArtwork? {
            val sequence: List<Int> = when (pet) {
                PetType.CORGI -> listOf(16, 17, 18, 19)
                PetType.PATITO, PetType.BLOOP, PetType.MOKI, PetType.MENTA -> listOf(16, 17, 18)
                PetType.DIABLILLO -> if (outfit == AtlasOutfit.ROCKSTAR) listOf(16, 17, 18, 19) else listOf(3, 17, 9)
                else -> return null
            }
            val folder: String = if (firefighter) BomberoSheets.folder(stage) else outfit?.folder(stage)
                ?: duck?.folder(stage) ?: PetStageVisuals.assetFolder(pet, stage)
            if ("care_v1.json" !in context.assets.list(folder).orEmpty()) return null
            val metadata: JSONObject = context.assets.open("$folder/care_v1.json").bufferedReader().use {
                JSONObject(it.readText())
            }
            val spec: PetAtlasSpec = PetAtlasSpec.fromJson(metadata)
            val atlasPath: String = PetStageVisuals.stageAssetPath(pet, stage, spec.atlasPath)
            if (firefighter) {
                val strip = SailorRegion.read(context.assets, spec, 16, 4)
                if (strip != null) {
                    val side = spec.frameWidth
                    val frames = List(4) { i -> strip to Rect(i * side, 0, (i + 1) * side, side) }
                    return HomeRestArtwork(HomeSpriteFrames(frames, PointF(side * .5f, side * .93f),
                        com.pixelpals.app.core.motion.CorgiArtworkScale.SEATED_CARE_CELL),
                        sequence.indices.toList(), false, privateImage = strip)
                }
            }
            if (explorer != null) {
                val row: Bitmap = explorer.rest
                require(spec.columns == sequence.size && row.width == spec.frameWidth * spec.columns &&
                    row.height == spec.frameHeight && sequence == (16..19).toList())
                val cells = sequence.indices.map { index ->
                    row to Rect(index * spec.frameWidth, 0, (index + 1) * spec.frameWidth, row.height)
                }
                val frames = HomeSpriteFrames(cells, PointF(spec.frameWidth / 2f, row.height * .93f),
                    com.pixelpals.app.core.motion.CorgiArtworkScale.SEATED_CARE_CELL)
                return HomeRestArtwork(frames, sequence.indices.toList(), false)
            }
            if ((SailorRegion.supports(spec) || SailorRegion.isOutfit(spec)) && sequence.first() == 16) {
                val strip: Bitmap? = SailorRegion.read(context.assets, spec, sequence.first(), sequence.size)
                if (strip != null) {
                    val frames = sequence.indices.map { index ->
                        strip to Rect(index * spec.frameWidth, 0, (index + 1) * spec.frameWidth, spec.frameHeight)
                    }
                    val scale: Float? = if (duck != null) .94f * com.pixelpals.app.core.motion.PetArtworkScale.stageArtworkScale(pet, stage) else null
                    return HomeRestArtwork(HomeSpriteFrames(frames, cellScale = scale), sequence.indices.toList(), false,
                        privateImage = strip)
                }
            }
            val bitmap: Bitmap = requireNotNull(PetMotionAtlas.decode(context.assets, atlasPath))
            val width: Int = bitmap.width / spec.columns
            val height: Int = bitmap.height / spec.rows
            return HomeRestArtwork(HomeSpriteFrames((0 until spec.frameCount).map { index ->
                bitmap to Rect(index % spec.columns * width, index / spec.columns * height,
                    (index % spec.columns + 1) * width, (index / spec.columns + 1) * height)
            }, anchor = when {
                    pet == PetType.CORGI -> PointF(width / 2f, height * .93f)
                    else -> null
                }, cellScale = when {
                    pet == PetType.CORGI -> com.pixelpals.app.core.motion.CorgiArtworkScale.SEATED_CARE_CELL
                    pet == PetType.PATITO -> .94f * com.pixelpals.app.core.motion.PetArtworkScale.stageArtworkScale(PetType.PATITO, stage)
                    else -> null
                },
                referenceBounds = null, frameGroundY = null),
                sequence, pet == PetType.DIABLILLO && outfit != AtlasOutfit.ROCKSTAR, privateImage = bitmap)
        }
    }
}
