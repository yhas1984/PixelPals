package com.pixelpals.app.feature.care

import com.pixelpals.app.core.visuals.BomberoSheets

import com.pixelpals.app.core.motion.CorgiArtworkScale
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.motion.PetArtworkScale
import com.pixelpals.app.core.domain.PetType
import android.graphics.Canvas
import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import com.pixelpals.app.core.care.scene.CarePoint
import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.care.scene.CareSceneController
import com.pixelpals.app.core.care.scene.CareWashMotion
import kotlin.math.PI
import kotlin.math.sin

class CareSceneRenderer {
    private val paint: Paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val source: Rect = Rect()
    private val actor: RectF = RectF()
    private val props: CarePropPainter = CarePropPainter()
    private val species: SpeciesCareRenderer = SpeciesCareRenderer()
    private var preview3d: PetCare3dPreview.Art? = null
    internal var bloop3d: PetCare3dPreview.Art?
        get() = preview3d
        set(value) { preview3d = value; species.bloop3d = value }
    var bedDecorationId: String?
        get() = props.bedDecorationId
        set(value) { props.bedDecorationId = value; species.bedDecorationId = value }
    var toyDecorationId: String?
        get() = props.toyDecorationId
        set(value) { props.toyDecorationId = value; species.toyDecorationId = value }

    private val foam: CareFoamPainter = CareFoamPainter()

    private fun getPlayDestination(pack: CarePosePack, scene: CareSceneController): Float =
        scene.prop?.x?.coerceIn(.22f, .78f) ?: if (pack.spec.anchors[4].mouth.x < .5f) .24f else .76f

    private fun isPlayMirrored(pack: CarePosePack, scene: CareSceneController): Boolean =
        scene.action == CareSceneAction.PLAY && scene.hasContact &&
            (pack.spec.anchors[4].mouth.x - .5f) * (getPlayDestination(pack, scene) - .5f) < 0f

    private fun moveActor(pack: CarePosePack, scene: CareSceneController, width: Float): Unit {
        if (scene.action != CareSceneAction.PLAY || !scene.hasContact) return
        val approach: Float = (scene.progress / .65f).coerceIn(0f, 1f)
        val smooth: Float = approach * approach * (3f - 2f * approach)
        val offset: Float = (getPlayDestination(pack, scene) - .5f) * width * .6f * smooth
        actor.offset(offset, 0f)
    }

    fun getActorBounds(width: Float, height: Float, action: CareSceneAction = CareSceneAction.PET,
                       stage: PetStage = PetStage.ADULT): RectF {
        val size: Float = minOf(height * .90f, width * .70f) *
            PetArtworkScale.growthScale(PetType.CORGI, stage) * CorgiArtworkScale.careCell(action) / CorgiArtworkScale.SEATED_CARE_CELL
        val baseline: Float = height * .90f
        actor.set((width - size) / 2f, baseline - size * .93f, (width + size) / 2f, baseline + size * .07f)
        return actor
    }

    fun getTarget(pack: CarePosePack, scene: CareSceneController, width: Float, height: Float,
                  elapsedMs: Long = scene.animationMs, stationary: Boolean = false): CarePoint {
        if (pack.spec.atlas.petId != "corgi") return species.getTarget(pack, scene, width, height, elapsedMs, stationary)
        val frame: Int = pack.spec.getFrame(scene.action, elapsedMs)
        val anchors: CarePoseAnchors = pack.spec.anchors[frame]
        val point: CarePoint = when (scene.action) {
            CareSceneAction.FEED, CareSceneAction.MEDICINE, CareSceneAction.PLAY -> anchors.mouth
            CareSceneAction.PET -> anchors.head
            CareSceneAction.CLEAN -> anchors.body
            CareSceneAction.REST -> anchors.ground
        }
        val rect: RectF = getActorBounds(width, height, scene.action, pack.stage)
        if (!stationary) moveActor(pack, scene, width)
        val x: Float = if (!stationary && isPlayMirrored(pack, scene)) 1f - point.x else point.x
        return CarePoint((rect.left + x * rect.width()) / width, (rect.top + point.y * rect.height()) / height)
    }

    fun draw(canvas: Canvas, pack: CarePosePack, scene: CareSceneController?, reducedMotion: Boolean, gentle: Boolean,
             idleMs: Long = 0L, yukiMelt: YukiMeltArt? = null, yukiMeltSeconds: Float = 0f): Unit {
        if (pack.spec.atlas.petId != "corgi") {
            species.draw(canvas, pack, scene, reducedMotion, gentle, idleMs,
                yukiMelt = yukiMelt, yukiMeltSeconds = yukiMeltSeconds)
            return
        }
        val width: Float = canvas.width.toFloat()
        val height: Float = canvas.height.toFloat()
        val action: CareSceneAction = scene?.action ?: CareSceneAction.PET
        val rect: RectF = getActorBounds(width, height, action, pack.stage)
        val elapsed: Long = when {
            reducedMotion -> if (scene?.isComplete == true) scene.timing.durationMs else 0L
            scene != null -> scene.animationMs
            idleMs % 4_500L > 4_250L -> 500L
            else -> 0L
        }
        val frame: Int = pack.spec.getFrame(action, elapsed)
        val target: CarePoint? = scene?.let { getTarget(pack, it, width, height, elapsed, reducedMotion) }
        val progress: Float = scene?.progress ?: 0f
        if (scene != null && target != null && action == CareSceneAction.REST) drawProp(canvas, scene, target, reducedMotion, pack.stage)
        val spec: com.pixelpals.app.feature.overlay.behavior.PetAtlasSpec = pack.spec.atlas
        source.set((frame % spec.columns) * spec.frameWidth, (frame / spec.columns - pack.firstRow) * spec.frameHeight,
            (frame % spec.columns + 1) * spec.frameWidth, (frame / spec.columns - pack.firstRow + 1) * spec.frameHeight)
        paint.alpha = 255
        paint.isFilterBitmap = spec.renderHints.filterBitmap
        canvas.save()
        if (scene != null && !reducedMotion && isPlayMirrored(pack, scene)) canvas.scale(-1f, 1f, rect.centerX(), rect.centerY())
        canvas.drawBitmap(pack.bitmap, source, rect, paint)
        canvas.restore()
        if (scene != null && target != null && action == CareSceneAction.CLEAN && scene.hasContact) {
            foam.draw(canvas, CarePoint(target.x * width, target.y * height), rect.width(), CareWashMotion.sample(progress, reducedMotion))
        }
        if (scene != null && target != null && action != CareSceneAction.REST) {
            val art = preview3d?.takeIf { BomberoSheets.owns(pack.spec.atlas.atlasPath) }
            when {
                art != null && scene.hasContact && action == CareSceneAction.FEED ->
                    BomberoTools.bowl(canvas, art, paint, rect.left + pack.spec.anchors[0].mouth.x * rect.width(),
                        rect.top + rect.height() * .93f, rect.width())
                art != null && scene.hasContact && action == CareSceneAction.MEDICINE ->
                    BomberoTools.medicine(canvas, art, paint, rect, pack, progress, reducedMotion, false)
                else -> drawProp(canvas, scene, target, reducedMotion, pack.stage, art != null)
            }
        }
    }

    private fun drawProp(canvas: Canvas, scene: CareSceneController, target: CarePoint, reduced: Boolean, stage: PetStage, firefighter: Boolean = false): Unit {
        val progress: Float = scene.progress
        val manual: CarePoint? = scene.prop?.takeIf { !scene.hasContact || scene.action == CareSceneAction.PLAY }
        var x: Float = manual?.x ?: target.x
        var y: Float = manual?.y ?: target.y
        if (!scene.hasContact && manual == null) { x = .83f; y = .70f }
        if (!reduced && scene.hasContact) {
            when (scene.action) {
                CareSceneAction.PLAY -> {
                    // Throw, approach, then a visible catch attached to the mouth.
                    val aim: Float = manual?.x?.coerceIn(.22f, .78f) ?: if (target.x < .5f) .24f else .76f
                    val catch: Float = ((progress - .3f) / .35f).coerceIn(0f, 1f)
                    x = aim + (target.x - aim) * catch
                    y = .76f + (target.y - .76f) * catch - .18f * sin((progress / .3f).coerceIn(0f, 1f) * PI).toFloat()
                }
                CareSceneAction.CLEAN, CareSceneAction.PET -> x += .05f * sin(progress * PI * 6).toFloat()
                CareSceneAction.FEED -> y += .06f
                CareSceneAction.MEDICINE -> Unit
                CareSceneAction.REST -> Unit
            }
        }
        val propSize: Float = if (scene.action == CareSceneAction.REST) minOf(canvas.width * .48f, canvas.height * .76f)
            else minOf(canvas.width * .20f, canvas.height * .30f) * if (scene.action == CareSceneAction.PLAY) .6f else 1f
        val size = when {
            !firefighter -> propSize * PetArtworkScale.growthScale(PetType.CORGI, stage)
            scene.action == CareSceneAction.PET -> {
                y -= actor.height() * .052f / canvas.height
                actor.width() * .57f
            }
            scene.action == CareSceneAction.CLEAN -> {
                y -= actor.height() * .035f / canvas.height
                actor.width() * .65f
            }
            scene.action == CareSceneAction.PLAY -> {
                if (scene.hasContact) {
                    x += (if (x > .5f) 1f else -1f) * .047f * actor.width() / canvas.width
                    y += .032f * actor.width() / canvas.height
                }
                actor.width() * .178f
            }
            else -> propSize * PetArtworkScale.growthScale(PetType.CORGI, stage)
        }
        val origin: CarePoint = if (scene.action == CareSceneAction.MEDICINE && scene.hasContact)
            com.pixelpals.app.core.care.scene.CareSpoonGeometry.originAt(
                CarePoint(target.x * canvas.width, target.y * canvas.height), size)
            else CarePoint(x * canvas.width, y * canvas.height)
        val amount: Float = when (scene.action) {
            CareSceneAction.FEED -> (1f - progress * 1.25f).coerceAtLeast(0f)
            CareSceneAction.MEDICINE -> (1f - progress).coerceIn(0f, 1f)
            else -> 1f
        }
        val preview: PetCare3dPreview.Art? = preview3d
        if (preview != null) {
            val bitmap: Bitmap = when (scene.action) {
                CareSceneAction.REST -> preview.bedFor(bedDecorationId)
                CareSceneAction.PLAY -> preview.toyFor(toyDecorationId)
                else -> preview.iconFor(scene.action)
            }
            val box = RectF(origin.x - size / 2f, origin.y - size / 2f, origin.x + size / 2f, origin.y + size / 2f)
            if (scene.action == CareSceneAction.REST) PetCare3dPreview.fitCorgiBed(box, canvas.width, canvas.height)
            PetCare3dPreview.drawFitted(canvas, bitmap, box, paint)
        } else {
            props.draw(canvas, scene.action, origin.x, origin.y, size, amount)
        }
    }
}
