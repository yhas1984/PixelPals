package com.pixelpals.app.feature.care

import com.pixelpals.app.core.visuals.BomberoSheets

import com.pixelpals.app.core.motion.CorgiArtworkScale
import com.pixelpals.app.core.motion.PetArtworkScale
import com.pixelpals.app.core.domain.PetType
import android.graphics.ColorFilter
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.care.scene.CorgiFeedingMotion
import com.pixelpals.app.core.care.scene.CorgiAdditionalCareMotion
import com.pixelpals.app.core.care.scene.CorgiAdditionalCarePose
import com.pixelpals.app.core.care.scene.CarePoint
import com.pixelpals.app.core.care.scene.CareWashMotion
import kotlin.math.PI
import kotlin.math.sin

/** Drawn instead of locomotion in the existing PetView; no stage or second actor. */
class CorgiDesktopCareRenderer {
    private val paint: Paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val source: Rect = Rect()
    private val destination: RectF = RectF()
    private val props: CarePropPainter = CarePropPainter()
    private val previewPaint: Paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    internal var preview3d: PetCare3dPreview.Art? = null
    var bedDecorationId: String?
        get() = props.bedDecorationId
        set(value) { props.bedDecorationId = value }

    private val dreams: PetDreamPainter = PetDreamPainter(use3d = true)
    private val foam: CareFoamPainter = CareFoamPainter()

    fun draw(canvas: Canvas, pack: CarePosePack, spriteSize: Int, elapsedMs: Long,
             facingLeft: Boolean, reducedMotion: Boolean, action: CareSceneAction = CareSceneAction.FEED,
             fetchFrame: Int = 2, baselineOffsetY: Float = spriteSize * .46f, colorFilter: ColorFilter? = null): Unit {
        val bodySize = spriteSize * PetArtworkScale.growthScale(PetType.CORGI, pack.stage)
        val tools = preview3d?.takeIf { BomberoSheets.owns(pack.spec.atlas.atlasPath) }
        val size = bodySize * CorgiArtworkScale.careCell(action)
        val cx: Float = canvas.width / 2f
        // Match the feet of the regular Corgi sprites, not the bottom of the overlay window.
        val baseline: Float = canvas.height / 2f + baselineOffsetY
        val elapsed: Long = if (reducedMotion) 0L else elapsedMs
        val additional: CorgiAdditionalCarePose? = if (action in CorgiAdditionalCareMotion.actions)
            CorgiAdditionalCareMotion.getPose(action, elapsedMs, reducedMotion) else null
        val frame: Int = when (action) {
            CareSceneAction.FEED -> if (reducedMotion) 0 else CorgiFeedingMotion.frameAt(elapsed)
            CareSceneAction.PLAY -> fetchFrame
            else -> additional?.frame ?: pack.spec.getFrame(action, elapsed)
        }
        val duration: Long = pack.spec.timings.getValue(action).durationMs
        val progress: Float = (elapsedMs.toFloat() / duration).coerceIn(0f, 1f)
        val ground: Float = pack.spec.anchors[frame].ground.y
        destination.set(cx - size / 2f, baseline - ground * size,
            cx + size / 2f, baseline + (1f - ground) * size)
        val atlas: com.pixelpals.app.feature.overlay.behavior.PetAtlasSpec = pack.spec.atlas
        source.set(frame % atlas.columns * atlas.frameWidth, (frame / atlas.columns - pack.firstRow) * atlas.frameHeight,
            (frame % atlas.columns + 1) * atlas.frameWidth, (frame / atlas.columns - pack.firstRow + 1) * atlas.frameHeight)
        canvas.save()
        if (facingLeft) canvas.scale(-1f, 1f, cx, baseline)
        if (action == CareSceneAction.REST && additional != null) {
            drawFadedProp(canvas, action, cx, baseline + size * .015f, bodySize * .80f, additional)
        }
        canvas.save()
        if (additional != null) {
            canvas.rotate(additional.rotation, cx, baseline)
            canvas.scale(1f, additional.breathScale, cx, baseline)
        }
        paint.colorFilter = colorFilter
        canvas.drawBitmap(pack.bitmap, source, destination, paint)
        paint.colorFilter = null
        canvas.restore()
        when (action) {
            CareSceneAction.FEED -> {
                // The bowl stays on the ground while the head moves up to chew.
                val bowlX: Float = cx + (pack.spec.anchors[0].mouth.x - .5f) * size
                val bowlSize: Float = bodySize * .31f
                val art = tools
                if (art != null) BomberoTools.bowl(canvas, art, previewPaint, bowlX, baseline, size)
                else drawPreviewOrProp(canvas, action, bowlX, baseline - bowlSize * .32f, bowlSize, CorgiFeedingMotion.foodAt(elapsedMs))
            }
            CareSceneAction.PLAY -> Unit // The rolling/held ball is a separate non-touchable prop window.
            CareSceneAction.PET -> {
                val stroke: Float = if (reducedMotion) 0f else sin(progress * PI * 5).toFloat() * size * .055f
                val head = pack.spec.anchors[frame].head
                drawPreviewOrProp(canvas, action, destination.left + head.x * size + stroke,
                    destination.top + head.y * size - size * .05f, size * (if (tools == null) .26f else .57f))
            }
            CareSceneAction.CLEAN -> {
                val pose: CorgiAdditionalCarePose = requireNotNull(additional)
                val body = pack.spec.anchors[frame].body
                val bodyX: Float = destination.left + body.x * size
                val bodyY: Float = destination.top + body.y * size
                foam.draw(canvas, CarePoint(bodyX, bodyY), size, CareWashMotion.sample(progress, reducedMotion))
                drawFadedProp(canvas, action, bodyX + pose.propOffsetX * size,
                    bodyY + (pose.propOffsetY - if (tools != null) .035f else 0f) * size, size * (if (tools == null) .29f else .65f), pose)
            }
            CareSceneAction.REST -> Unit // The cushion is behind the sleeping pet.
            CareSceneAction.MEDICINE -> {
                val pose: CorgiAdditionalCarePose = requireNotNull(additional)
                val art = tools
                if (art != null) {
                    val t = elapsedMs.toFloat() / CorgiAdditionalCareMotion.getTiming(action).durationMs
                    BomberoTools.medicine(canvas, art, previewPaint, destination, pack, t, reducedMotion, true)
                } else {
                    val mouth = pack.spec.anchors[frame].mouth
                    val spoonSize: Float = size * .29f
                    val origin: CarePoint = com.pixelpals.app.core.care.scene.CareSpoonGeometry.originAt(
                        CarePoint(destination.left + mouth.x * size, destination.top + mouth.y * size), spoonSize)
                    drawFadedProp(canvas, action,
                        origin.x + pose.propOffsetX * size,
                        origin.y + pose.propOffsetY * size,
                        spoonSize, pose)
                }
            }
        }
        canvas.restore()
        if (action == CareSceneAction.REST && (reducedMotion || elapsedMs < CorgiAdditionalCareMotion.REST_WAKE_START_MS)) {
            dreams.drawDesktop(canvas, cx, baseline, size, elapsedMs / 1_000f, reducedMotion)
        }
    }

    private fun drawFadedProp(canvas: Canvas, action: CareSceneAction, x: Float, y: Float,
                              size: Float, pose: CorgiAdditionalCarePose): Unit {
        if (pose.propAlpha <= 0f) return
        val layer: Int = canvas.saveLayerAlpha(x - size, y - size, x + size, y + size,
            (pose.propAlpha * 255).toInt().coerceIn(0, 255))
        val preview: PetCare3dPreview.Art? = preview3d
        if (preview != null) {
            val bitmap = if (action == CareSceneAction.REST) preview.bedFor(bedDecorationId) else preview.iconFor(action)
            val box = RectF(x - size / 2f, y - size / 2f, x + size / 2f, y + size / 2f)
            if (action == CareSceneAction.REST) PetCare3dPreview.fitCorgiBed(box, canvas.width, canvas.height)
            PetCare3dPreview.drawFitted(canvas, bitmap, box, previewPaint)
        } else {
            props.draw(canvas, action, x, y, size, pose.contentAmount)
        }
        canvas.restoreToCount(layer)
    }

    private fun drawPreviewOrProp(canvas: Canvas, action: CareSceneAction, x: Float, y: Float, size: Float, amount: Float = 1f) {
        val preview: PetCare3dPreview.Art? = preview3d
        if (preview != null) {
            val box = RectF(x - size / 2f, y - size / 2f, x + size / 2f, y + size / 2f)
            PetCare3dPreview.drawFitted(canvas, preview.iconFor(action), box, previewPaint)
        } else {
            props.draw(canvas, action, x, y, size, amount)
        }
    }

}
